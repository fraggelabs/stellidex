package com.stellidex.app.sky

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stellidex.app.StellidexApp
import com.stellidex.astro.BodyState
import com.stellidex.astro.DeepSkyObject
import com.stellidex.astro.DeepSkyType
import com.stellidex.astro.KM_PER_AU
import com.stellidex.astro.RiseSet
import com.stellidex.astro.SkyCalculator
import com.stellidex.astro.SkyFrame
import com.stellidex.astro.SolarBody
import com.stellidex.astro.unitVector
import com.stellidex.data.Layers
import com.stellidex.data.SatelliteGroup
import com.stellidex.astro.OrbitalElements
import com.stellidex.astro.SatelliteLook
import com.stellidex.astro.SatelliteSky
import com.stellidex.astro.Sgp4
import com.stellidex.data.UserLocation
import com.stellidex.render.SkyScene
import com.stellidex.render.SkySprite
import com.stellidex.sensors.DeviceOrientationSource
import com.stellidex.sensors.HeadingQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan
import kotlin.math.roundToInt
import com.stellidex.astro.SPEED_OF_LIGHT_KM_S
import com.stellidex.astro.SolarSystemFacts

/**
 * Himmelsvyns "hjärna": håller reda på tid, plats, var planeterna står och vilket objekt som är valt.
 * Gränssnittet läser bara av tillståndet härifrån (StateFlow) och ritar.
 */
class SkyViewModel(private val app: StellidexApp, languageCode: String) : ViewModel() {

    val stars = app.stars
    val constellations = app.constellations
    private val names: Map<String, String> = app.loadNames(languageCode)

    /** Stjärnbildernas latinska namn (= de engelska i vår namnlista), för undertiteln på kortet. */
    private val latinNames: Map<String, String> by lazy {
        if (languageCode == "sv") app.loadNames("en").filterKeys { it.startsWith("con:") } else emptyMap()
    }

    val camera = SkyCameraController(app.orientation)
    val orientation: DeviceOrientationSource = app.orientation
    val headingQuality: StateFlow<HeadingQuality> = app.orientation.quality
    val location: StateFlow<UserLocation> = app.locations.location

    private val _scene = MutableStateFlow<SkyScene?>(null)
    val scene: StateFlow<SkyScene?> = _scene

    private val _bodyLabels = MutableStateFlow<List<SkyLabel>>(emptyList())
    val bodyLabels: StateFlow<List<SkyLabel>> = _bodyLabels

    private val _selection = MutableStateFlow<ObjectDetails?>(null)
    val selection: StateFlow<ObjectDetails?> = _selection

    private val _following = MutableStateFlow(camera.followDevice)
    val following: StateFlow<Boolean> = _following

    val layers: StateFlow<Layers> = app.layers.layers

    fun updateLayers(change: (Layers) -> Layers) = app.layers.update(change)

    val nightMode: StateFlow<Boolean> = app.layers.nightMode

    private val _fixedTime = MutableStateFlow<Long?>(null)

    /** Tiden himlen visar, eller null när den följer klockan (tidsreglaget). */
    val fixedTime: StateFlow<Long?> = _fixedTime

    /** Tiden himlen ska räknas för: den valda, eller just nu. */
    fun skyNow(): Long = _fixedTime.value ?: System.currentTimeMillis()

    /** Visa himlen vid [millis], eller just nu (null). */
    fun setSkyTime(millis: Long?) {
        _fixedTime.value = millis
    }

    private val _satellites = MutableStateFlow<List<SatelliteMark>>(emptyList())

    /** Satelliterna som visas på himlen just nu (ISS alltid när den är påslagen, Starlink när de syns). */
    val satellites: StateFlow<List<SatelliteMark>> = _satellites

    /** En uträknad SGP4-modell per satellit, så att den inte byggs om varje sekund. */
    private val propagators = HashMap<Int, Pair<OrbitalElements, Sgp4>>()

    /** Senaste läget för varje satellit som räknats ut, för faktan när den är vald. */
    @Volatile
    private var satelliteLooks: Map<Int, SatelliteInfo> = emptyMap()

    private class SatelliteInfo(val name: String, val look: SatelliteLook, val dark: Boolean)
    fun setNightMode(on: Boolean) = app.layers.setNightMode(on)

    /** Valt tema och appikon. */
    val appearance: StateFlow<com.stellidex.data.Appearance> = app.appearance.appearance

    fun setTheme(id: String) = app.appearance.setTheme(id)

    fun setDynamicColor(on: Boolean) = app.appearance.setDynamicColor(on)

    /** Sparar valet; själva ikonen byts när man lämnar appen (se MainActivity.onStop). */
    fun setIcon(id: String) = app.appearance.setIcon(id)

    /** Namnetiketter för stjärnbilder (mitt i figuren). */
    val constellationLabels: List<SkyLabel> = constellations.mapIndexed { index, c ->
        val v = unitVector(c.labelRaDeg.toDouble(), c.labelDecDeg.toDouble())
        SkyLabel(names[c.nameId] ?: c.abbreviation, v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), 0f, SkyObject.ConstellationFigure(index))
    }

    /** Namnetiketter för stjärnor med eget namn, ljusast först. */
    val starLabels: List<SkyLabel> = (0 until stars.size).mapNotNull { index ->
        val name = names["hip:${stars.hip[index]}"] ?: return@mapNotNull null
        val v = unitVector(stars.raDeg[index].toDouble(), stars.decDeg[index].toDouble())
        SkyLabel(name, v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), stars.magnitude[index], SkyObject.Star(index))
    }

    /** true för stjärnor med eget namn. Bara de ritas och går att trycka på. */
    val isNamedStar: BooleanArray = BooleanArray(stars.size) { names.containsKey("hip:${stars.hip[it]}") }

    /** true för stjärnor som är hörn i en stjärnbildsfigur – de namngivna bland dem ritas oavsett zoom. */
    val isFigureStar: BooleanArray = BooleanArray(stars.size).also { flags ->
        constellations.forEach { c -> c.lineHipPairs.forEach { hip -> stars.indexOfHip(hip).let { if (it >= 0) flags[it] = true } } }
    }

    val andromedaLabel: SkyLabel = unitVector(Andromeda.RA_DEG, Andromeda.DEC_DEG).let { v ->
        SkyLabel(names[Andromeda.NAME_ID] ?: "M31", v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), Andromeda.MAGNITUDE.toFloat(), SkyObject.AndromedaGalaxy)
    }

    /** Messier-katalogen (galaxer, nebulosor, stjärnhopar), per id. */
    private val deepSky: Map<String, DeepSkyObject> = app.messier.associateBy { it.id }

    /** Typen för varje Messier-objekt på himlen, så att rätt symbol kan ritas. */
    val deepSkyTypes: Map<String, DeepSkyType> = deepSky.mapValues { it.value.type }

    /**
     * Namn på himlen för Messier-objekten (utom Andromedagalaxen, som har sin egen): de med eget namn
     * först, sedan ljusast först, så att de vinner när etiketter krockar. De utan eget namn heter "M13".
     * Hur svaga som visas beror på zoomen (se [deepSkyLimitMagnitude]).
     */
    val deepSkyLabels: List<SkyLabel> = app.messier
        .filter { it.id != "M31" }
        .sortedWith(compareBy({ !names.containsKey(it.nameId) }, { it.magnitude }))
        .map { obj ->
            val v = unitVector(obj.raDeg, obj.decDeg)
            SkyLabel(names[obj.nameId] ?: obj.id, v[0].toFloat(), v[1].toFloat(), v[2].toFloat(), obj.magnitude.toFloat(), SkyObject.DeepSky(obj.id))
        }


    /** Fotoläget: välj ett Messier-objekt, så att himlen pekar ut det. */
    /** Från fotolägets Händelser: himlen visar tiden för en ISS-passage, med ISS utpekad. */
    fun showIssAt(millis: Long) {
        if (!app.layers.layers.value.iss) app.layers.update { it.copy(iss = true) }
        setSkyTime(millis)
        select(SkyObject.Satellite(ISS_NORAD_ID))
    }

    fun showOnSky(id: String) {
        select(if (id == "M31") SkyObject.AndromedaGalaxy else SkyObject.DeepSky(id))
    }

    @Volatile
    private var bodies: List<BodyState> = emptyList()

    @Volatile
    private var frame: SkyFrame? = null

    private var selected: SkyObject? = null
    private var selectedRiseSet: RiseSet? = null
    private var riseSetKnown = false
    private var riseSetJob: Job? = null
    private var nextFullMoon: Long? = null

    /** Spektralklass per stjärna ("hip:27989" → "M2Ib"). */
    private val spectral: Map<String, String> by lazy { app.loadSpectralTypes() }

    /** false när appen är i bakgrunden eller täcks av fotoläget/inställningarna – pausar 1 s-looparna. */
    private val active = MutableStateFlow(true)

    fun setActive(on: Boolean) {
        active.value = on
    }

    init {
        // Klockan: räkna om himlen en gång per sekund medan himlen syns (pausas i bakgrunden).
        viewModelScope.launch(Dispatchers.Default) {
            active.collectLatest { running ->
                if (!running) return@collectLatest
                while (isActive) {
                    tick()
                    delay(1000)
                }
            }
        }
        // Satelliterna rör sig snabbt: räkna om dem varje sekund medan himlen syns (pausas i bakgrunden).
        viewModelScope.launch(Dispatchers.Default) {
            active.collectLatest { running ->
                if (!running) return@collectLatest
                while (isActive) {
                    runCatching { satelliteTick() }
                    delay(1000)
                }
            }
        }
        // Ny tid i tidsreglaget → räkna om direkt (den senaste vinner när man drar snabbt).
        viewModelScope.launch(Dispatchers.Default) {
            _fixedTime.collectLatest {
                tick()
                runCatching { satelliteTick() }
                selected?.let { select(it) } // upp- och nedgång räknas från den valda tiden
            }
        }
        // Ny plats → räkna om direkt, och uppdatera missvisningen för kompassen.
        viewModelScope.launch(Dispatchers.Default) {
            location.collectLatest { where ->
                camera.declinationDeg = DeviceOrientationSource.magneticDeclinationDeg(
                    where.geo.latitudeDeg, where.geo.longitudeDeg, where.geo.heightMeters, System.currentTimeMillis(),
                )
                tick()
                selected?.let { select(it) } // upp-/nedgångstider beror på platsen
            }
        }
    }

    private fun tick() {
        val now = skyNow()
        val where = location.value.geo
        val newFrame = SkyCalculator.skyFrame(now, where)
        val newBodies = SkyCalculator.solarSystem(now, where)
        frame = newFrame
        bodies = newBodies

        val sprites = ArrayList<SkySprite>(newBodies.size + 1)
        sprites += SkySprite(
            kind = SkySprite.Kind.GALAXY,
            direction = floatVector(Andromeda.RA_DEG, Andromeda.DEC_DEG),
            magnitude = Andromeda.MAGNITUDE.toFloat(),
            color = floatArrayOf(0.80f, 0.84f, 1.00f),
            angularDiameterDeg = Andromeda.ANGULAR_SIZE_DEG,
        )
        // Solen sist, så att den ritas överst.
        for (state in newBodies.sortedBy { it.body == SolarBody.SUN }) {
            sprites += SkySprite(
                kind = when (state.body) {
                    SolarBody.SUN -> SkySprite.Kind.SUN
                    SolarBody.MOON -> SkySprite.Kind.MOON
                    else -> SkySprite.Kind.PLANET
                },
                direction = floatVector(state.raDeg, state.decDeg),
                magnitude = state.magnitude.toFloat(),
                color = bodyColor(state.body),
                angularDiameterDeg = when (state.body) {
                    SolarBody.SUN -> angularDiameterDeg(SUN_RADIUS_KM, state.distanceAu)
                    SolarBody.MOON -> angularDiameterDeg(MOON_RADIUS_KM, state.distanceAu)
                    else -> 0f
                },
                illuminatedFraction = state.illuminatedFraction.toFloat(),
            )
        }
        val sun = newBodies.first { it.body == SolarBody.SUN }
        _scene.value = SkyScene(
            equatorialToLocal = FloatArray(9) { newFrame.equatorialToLocal[it].toFloat() },
            sprites = sprites,
            sunDirection = floatVector(sun.raDeg, sun.decDeg),
        )
        _bodyLabels.value = newBodies.map { state ->
            val v = floatVector(state.raDeg, state.decDeg)
            SkyLabel(names[state.body.nameId] ?: state.body.name, v[0], v[1], v[2], state.magnitude.toFloat(), SkyObject.Body(state.body))
        }
        selected?.let { _selection.value = describe(it) }
        _following.value = camera.followDevice
    }

    /**
     * Satelliterna: hämta banor som saknas eller är för gamla, och räkna ut var de syns.
     *  - ISS visas alltid när lagret är på, även under horisonten eller i skugga (svagare), så att
     *    man kan söka fram den och följa pilen.
     *  - Starlink visas bara när de faktiskt syns: solbelysta, mörk himmel, minst 10° upp. Annars
     *    skulle tusentals osynliga prickar täcka himlen.
     */
    private fun satelliteTick() {
        val shown = layers.value
        val groups = buildList {
            if (shown.iss) add(SatelliteGroup.ISS)
            if (shown.starlink) add(SatelliteGroup.STARLINK)
        }
        if (groups.isEmpty()) {
            _satellites.value = emptyList()
            satelliteLooks = emptyMap()
            if (selected is SkyObject.Satellite) _selection.value = null
            return
        }
        val now = skyNow()
        val moment = SatelliteSky.moment(now, location.value.geo)
        val dark = moment.sunAltitudeDeg < SatelliteSky.DARK_ENOUGH_SUN_ALTITUDE_DEG
        val marks = ArrayList<SatelliteMark>()
        val looks = HashMap<Int, SatelliteInfo>()
        for (group in groups) {
            app.satellites.ensure(group)
            for (elements in app.satellites.elements(group).value) {
                val isIss = elements.noradId == ISS_NORAD_ID
                val isSelected = (selected as? SkyObject.Satellite)?.noradId == elements.noradId
                val look = SatelliteSky.look(propagator(elements), moment) ?: continue
                val name = satelliteDisplayName(elements.name, elements.noradId)
                val onSky = isIss || (look.visible && look.altitudeDeg >= STARLINK_MIN_ALTITUDE_DEG)
                if (!onSky && !isSelected) continue
                looks[elements.noradId] = SatelliteInfo(name, look, dark)
                if (onSky) marks += SatelliteMark(SkyObject.Satellite(elements.noradId), name, isIss, look, now)
            }
        }
        satelliteLooks = looks
        _satellites.value = marks
        (selected as? SkyObject.Satellite)?.let { _selection.value = describe(it) }
    }

    private fun propagator(elements: OrbitalElements): Sgp4 {
        val cached = propagators[elements.noradId]
        if (cached != null && cached.first == elements) return cached.second
        return Sgp4(elements).also { propagators[elements.noradId] = elements to it }
    }

    /** Välj ett objekt (eller null för att stänga kortet). */
    fun select(obj: SkyObject?) {
        riseSetJob?.cancel()
        selected = obj
        selectedRiseSet = null
        riseSetKnown = false
        if (obj == null) {
            _selection.value = null
            return
        }
        _selection.value = describe(obj)
        // Stjärnbilder har ingen upp- och nedgång, och satelliter går över himlen på några minuter.
        if (obj is SkyObject.ConstellationFigure || obj is SkyObject.Satellite) return

        // Upp- och nedgång tar några millisekunder att räkna ut – gör det i bakgrunden.
        riseSetJob = viewModelScope.launch(Dispatchers.Default) {
            val now = skyNow()
            val where = location.value.geo
            val fullMoon = if (obj == SkyObject.Body(SolarBody.MOON)) SkyCalculator.nextMoonPhase(180.0, now) else null
            val result = when (obj) {
                is SkyObject.Body -> SkyCalculator.riseSet(obj.body, now, where)
                is SkyObject.Star -> SkyCalculator.riseSet(stars.raDeg[obj.index].toDouble(), stars.decDeg[obj.index].toDouble(), now, where)
                SkyObject.AndromedaGalaxy -> SkyCalculator.riseSet(Andromeda.RA_DEG, Andromeda.DEC_DEG, now, where)
                is SkyObject.DeepSky -> deepSky[obj.id]?.let { SkyCalculator.riseSet(it.raDeg, it.decDeg, now, where) } ?: return@launch
                is SkyObject.ConstellationFigure, is SkyObject.Satellite -> return@launch
            }
            if (selected == obj) {
                nextFullMoon = fullMoon
                selectedRiseSet = result
                riseSetKnown = true
                _selection.value = describe(obj)
            }
        }
    }

    fun followDevice() {
        camera.follow()
        _following.value = camera.followDevice
    }

    /** Anropas när användaren drar i himlen, så att knappen "följ telefonen" visar rätt läge. */
    fun onManualPan() {
        _following.value = camera.followDevice
    }

    suspend fun useDeviceLocation(): Boolean = app.locations.useDeviceLocation()

    suspend fun prefersPlace(): Boolean = app.locations.prefersPlace()

    fun usePlace(place: com.stellidex.catalog.Place) {
        viewModelScope.launch { app.locations.usePlace(place) }
    }

    suspend fun searchPlaces(query: String) = app.locations.searchPlaces(query)

    fun hasLocationPermission(): Boolean = app.locations.hasPermission()

    fun checkLocationPermission() = app.locations.checkPermission()

    /**
     * Faktan i faktarutan, i samma ordning för allt av samma slag:
     *  - Planet: avstånd, ljusets resa hit, diameter, massa, dygn, varv runt solen, månar,
     *    medeltemperatur, ljusstyrka, upp- och nedgång.
     *  - Solen: avstånd, ljusets resa hit, diameter, massa, ålder, temperatur, ljusstyrka, upp/ned.
     *  - Månen: avstånd, ljusets resa hit, belyst, nästa fullmåne, diameter, massa, varv runt
     *    jorden, temperatur, ljusstyrka, upp/ned.
     *  - Stjärna: avstånd, stjärntyp, ljusstyrka, plats bland de ljusaste, upp/ned.
     *  - Galax: avstånd, ljusstyrka, upp/ned.
     *  - Stjärnbild: ljusaste stjärna (det latinska namnet står under rubriken).
     *  - Satellit: höjd över marken, avstånd, fart och om den syns just nu.
     * Ljusets resa visas bara inom solsystemet, där den mäts i sekunder och minuter. För stjärnor
     * och galaxer är avståndet redan i ljusår och säger samma sak.
     */
    private fun describe(obj: SkyObject): ObjectDetails? {
        val frame = frame ?: return null
        val riseSetFacts = riseSetFacts()
        return when (obj) {
            is SkyObject.Star -> {
                val i = obj.index
                val ra = stars.raDeg[i].toDouble()
                val dec = stars.decDeg[i].toDouble()
                val position = frame.horizontal(ra, dec)
                val hip = stars.hip[i]
                val lightYears = stars.distanceLightYears[i].toDouble()
                val type = spectral["hip:$hip"]?.takeIf(::isReliableSpectralType)
                // Katalogen är sorterad ljusast först, så platsen i listan är stjärnans rang.
                val rank = i + 1
                val facts = buildList {
                    if (!lightYears.isNaN()) add(Fact(FactLabel.DISTANCE, FactValue.LightYears(lightYears)))
                    if (type != null) add(Fact(FactLabel.STAR_TYPE, FactValue.SpectralType(type)))
                    add(Fact(FactLabel.BRIGHTNESS, FactValue.Magnitude(stars.magnitude[i].toDouble())))
                    if (rank <= 100) add(Fact(FactLabel.BRIGHTNESS_RANK, FactValue.BrightnessRank(rank)))
                    addAll(riseSetFacts)
                }
                ObjectDetails(
                    obj = obj,
                    title = names["hip:$hip"] ?: "HIP $hip",
                    kind = ObjectKind.STAR,
                    inConstellation = constellationName(ra, dec),
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    direction = floatVector(ra, dec),
                    facts = facts,
                    colorIndexBV = stars.colorIndexBV[i],
                    brightnessRank = rank,
                    spectralType = type,
                )
            }

            is SkyObject.Body -> {
                val state = bodies.firstOrNull { it.body == obj.body } ?: return null
                val position = frame.horizontal(state.raDeg, state.decDeg)
                val km = state.distanceAu * KM_PER_AU
                val known = SolarSystemFacts.facts.getValue(obj.body)
                val facts = buildList {
                    add(Fact(FactLabel.DISTANCE, if (obj.body == SolarBody.MOON) FactValue.Kilometers(km) else FactValue.MillionKilometers(km / 1e6)))
                    add(Fact(FactLabel.LIGHT_TRAVEL, FactValue.LightSeconds(km / SPEED_OF_LIGHT_KM_S)))
                    if (obj.body == SolarBody.MOON) {
                        add(Fact(FactLabel.ILLUMINATED, FactValue.Percent((state.illuminatedFraction * 100).roundToInt())))
                        nextFullMoon?.let { add(Fact(FactLabel.NEXT_FULL_MOON, FactValue.Date(it))) }
                    }
                    add(Fact(FactLabel.DIAMETER, FactValue.Kilometers(known.diameterKm)))
                    add(Fact(FactLabel.MASS, FactValue.EarthMasses(known.massEarths)))
                    when (obj.body) {
                        SolarBody.SUN -> add(Fact(FactLabel.AGE, FactValue.BillionYears(SolarSystemFacts.SUN_AGE_BILLION_YEARS)))
                        SolarBody.MOON -> add(Fact(FactLabel.ORBIT_EARTH, FactValue.Days(known.orbitDays)))
                        else -> {
                            add(Fact(FactLabel.DAY_LENGTH, dayLength(known.rotationHours)))
                            add(Fact(FactLabel.YEAR_LENGTH, FactValue.Days(known.orbitDays)))
                            add(Fact(FactLabel.MOONS, FactValue.Count(known.moons, known.moonsAtLeast)))
                        }
                    }
                    known.meanTemperatureC?.let { add(Fact(FactLabel.TEMPERATURE, FactValue.Celsius(it))) }
                    add(Fact(FactLabel.BRIGHTNESS, FactValue.Magnitude(state.magnitude)))
                    addAll(riseSetFacts)
                }
                ObjectDetails(
                    obj = obj,
                    title = names[obj.body.nameId] ?: obj.body.name,
                    kind = when (obj.body) {
                        SolarBody.SUN -> ObjectKind.SUN
                        SolarBody.MOON -> ObjectKind.MOON
                        else -> ObjectKind.PLANET
                    },
                    inConstellation = constellationName(state.raDeg, state.decDeg),
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    direction = floatVector(state.raDeg, state.decDeg),
                    facts = facts,
                    bodyState = state,
                )
            }

            is SkyObject.ConstellationFigure -> {
                val c = constellations[obj.index]
                val position = frame.horizontal(c.labelRaDeg.toDouble(), c.labelDecDeg.toDouble())
                val title = names[c.nameId] ?: c.abbreviation
                // Ljusaste namngivna stjärnan bland figurens hörn.
                val brightest = c.lineHipPairs.toSet()
                    .map { stars.indexOfHip(it) }
                    .filter { it >= 0 && isNamedStar[it] }
                    .minByOrNull { stars.magnitude[it] }
                    ?.let { names["hip:${stars.hip[it]}"] }
                val facts = buildList {
                    latinNames[c.nameId]?.takeIf { it != title }?.let { add(Fact(FactLabel.LATIN_NAME, FactValue.Text(it))) }
                    brightest?.let { add(Fact(FactLabel.BRIGHTEST_STAR, FactValue.Text(it))) }
                }
                ObjectDetails(
                    obj = obj,
                    title = title,
                    kind = ObjectKind.CONSTELLATION,
                    inConstellation = null,
                    isZodiac = c.abbreviation in ZODIAC,
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    direction = floatVector(c.labelRaDeg.toDouble(), c.labelDecDeg.toDouble()),
                    facts = facts,
                    figure = c.lineHipPairs.map { hip ->
                        val s = stars.indexOfHip(hip)
                        floatVector(stars.raDeg[s].toDouble(), stars.decDeg[s].toDouble())
                    },
                )
            }

            is SkyObject.Satellite -> {
                val info = satelliteLooks[obj.noradId] ?: return null
                val look = info.look
                val visibility = when {
                    look.altitudeDeg < 0 -> SatelliteVisibility.BELOW_HORIZON
                    !info.dark -> SatelliteVisibility.DAYLIGHT
                    !look.sunlit -> SatelliteVisibility.IN_SHADOW
                    else -> SatelliteVisibility.VISIBLE
                }
                ObjectDetails(
                    obj = obj,
                    title = info.name,
                    kind = ObjectKind.SATELLITE,
                    inConstellation = null,
                    altitudeDeg = look.altitudeDeg,
                    azimuthDeg = look.azimuthDeg,
                    direction = FloatArray(3) { look.direction[it].toFloat() },
                    facts = listOf(
                        Fact(FactLabel.VISIBILITY, FactValue.Visibility(visibility)),
                        Fact(FactLabel.HEIGHT, FactValue.Kilometers(look.heightKm)),
                        Fact(FactLabel.DISTANCE, FactValue.Kilometers(look.rangeKm)),
                        Fact(FactLabel.SPEED, FactValue.KmPerSecond(look.speedKmS)),
                    ),
                )
            }

            is SkyObject.DeepSky -> {
                val d = deepSky[obj.id] ?: return null
                val position = frame.horizontal(d.raDeg, d.decDeg)
                val own = names[d.nameId]
                ObjectDetails(
                    obj = obj,
                    title = own ?: d.id,
                    kind = when (d.type) {
                        DeepSkyType.GALAXY -> ObjectKind.GALAXY
                        DeepSkyType.NEBULA -> ObjectKind.NEBULA
                        DeepSkyType.CLUSTER -> ObjectKind.CLUSTER
                    },
                    inConstellation = constellationName(d.raDeg, d.decDeg),
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    direction = floatVector(d.raDeg, d.decDeg),
                    facts = buildList {
                        distanceFact(d.distanceLightYears)?.let { add(it) }
                        // Numret står under rubriken när objektet har ett eget namn.
                        if (own != null) add(Fact(FactLabel.CATALOG, FactValue.Text(d.id)))
                        if (d.magnitude < DeepSkyObject.UNKNOWN_MAGNITUDE) add(Fact(FactLabel.BRIGHTNESS, FactValue.Magnitude(d.magnitude)))
                        if (d.sizeArcmin > 0) add(Fact(FactLabel.SIZE, FactValue.Arcminutes(d.sizeArcmin)))
                        addAll(riseSetFacts)
                    },
                )
            }

            SkyObject.AndromedaGalaxy -> {
                val position = frame.horizontal(Andromeda.RA_DEG, Andromeda.DEC_DEG)
                ObjectDetails(
                    obj = obj,
                    title = names[Andromeda.NAME_ID] ?: "M31",
                    kind = ObjectKind.GALAXY,
                    inConstellation = constellationName(Andromeda.RA_DEG, Andromeda.DEC_DEG),
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    direction = floatVector(Andromeda.RA_DEG, Andromeda.DEC_DEG),
                    facts = buildList {
                        add(Fact(FactLabel.DISTANCE, FactValue.MillionLightYears(Andromeda.DISTANCE_MILLION_LY)))
                        add(Fact(FactLabel.BRIGHTNESS, FactValue.Magnitude(Andromeda.MAGNITUDE)))
                        addAll(riseSetFacts)
                    },
                )
            }
        }
    }

    /** Upp- och nedgång, när de är uträknade. Tom lista medan beräkningen pågår. */
    private fun riseSetFacts(): List<Fact> {
        if (!riseSetKnown) return emptyList()
        val rs = selectedRiseSet
        if (rs?.riseEpochMillis == null && rs?.setEpochMillis == null) {
            // Ingen uppgång eller nedgång inom ett dygn: cirkumpolär eller ständigt under horisonten.
            val above = selected?.let { altitudeOf(it) }?.let { it > 0 } ?: true
            return listOf(Fact(FactLabel.RISE_SET, if (above) FactValue.NeverSets else FactValue.NeverRises))
        }
        return buildList {
            rs.riseEpochMillis?.let { add(Fact(FactLabel.RISES, FactValue.Clock(it))) }
            rs.setEpochMillis?.let { add(Fact(FactLabel.SETS, FactValue.Clock(it))) }
        }
    }

    private fun altitudeOf(obj: SkyObject): Double? {
        val frame = frame ?: return null
        return when (obj) {
            is SkyObject.Star -> frame.horizontal(stars.raDeg[obj.index].toDouble(), stars.decDeg[obj.index].toDouble()).altitudeDeg
            is SkyObject.Body -> bodies.firstOrNull { it.body == obj.body }?.let { frame.horizontal(it.raDeg, it.decDeg).altitudeDeg }
            SkyObject.AndromedaGalaxy -> frame.horizontal(Andromeda.RA_DEG, Andromeda.DEC_DEG).altitudeDeg
            is SkyObject.DeepSky -> deepSky[obj.id]?.let { frame.horizontal(it.raDeg, it.decDeg).altitudeDeg }
            is SkyObject.ConstellationFigure -> null
            is SkyObject.Satellite -> satelliteLooks[obj.noradId]?.look?.altitudeDeg
        }
    }

    /**
     * Avståndet till ett Messier-objekt, avrundat till två värdesiffror (mätningarna är inte noggrannare):
     * i ljusår för det i Vintergatan, i miljoner ljusår för andra galaxer.
     */
    private fun distanceFact(lightYears: Double): Fact? {
        if (lightYears.isNaN() || lightYears <= 0) return null
        val magnitude = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(lightYears)) - 1)
        val rounded = kotlin.math.round(lightYears / magnitude) * magnitude
        return Fact(
            FactLabel.DISTANCE,
            if (rounded >= 1_000_000) FactValue.MillionLightYears(rounded / 1_000_000) else FactValue.LightYears(rounded),
        )
    }

    /** Korta dygn visas i timmar, långa i jorddygn. */
    private fun dayLength(rotationHours: Double): FactValue {
        val hours = kotlin.math.abs(rotationHours)
        return if (hours < 48) FactValue.Hours(hours) else FactValue.Days(hours / 24.0)
    }

    private fun constellationName(raDeg: Double, decDeg: Double): String? =
        names["con:${SkyCalculator.constellationOf(raDeg, decDeg)}"]

    private fun floatVector(raDeg: Double, decDeg: Double): FloatArray =
        unitVector(raDeg, decDeg).let { floatArrayOf(it[0].toFloat(), it[1].toFloat(), it[2].toFloat()) }

    private fun angularDiameterDeg(radiusKm: Double, distanceAu: Double): Float =
        Math.toDegrees(2.0 * atan(radiusKm / (distanceAu * KM_PER_AU))).toFloat()

    private fun bodyColor(body: SolarBody): FloatArray = when (body) {
        SolarBody.SUN -> floatArrayOf(1.00f, 0.93f, 0.74f)
        SolarBody.MOON -> floatArrayOf(0.93f, 0.93f, 0.89f)
        SolarBody.MERCURY -> floatArrayOf(0.86f, 0.83f, 0.78f)
        SolarBody.VENUS -> floatArrayOf(1.00f, 0.97f, 0.88f)
        SolarBody.MARS -> floatArrayOf(1.00f, 0.62f, 0.42f)
        SolarBody.JUPITER -> floatArrayOf(1.00f, 0.93f, 0.80f)
        SolarBody.SATURN -> floatArrayOf(1.00f, 0.89f, 0.66f)
        SolarBody.URANUS -> floatArrayOf(0.70f, 0.93f, 0.95f)
        SolarBody.NEPTUNE -> floatArrayOf(0.60f, 0.72f, 1.00f)
    }

    private companion object {
        const val SUN_RADIUS_KM = 695_700.0
        const val STARLINK_MIN_ALTITUDE_DEG = 10.0
        const val MOON_RADIUS_KM = 1_737.4
    }
}
