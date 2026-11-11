package com.stellidex.app.sky

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stellidex.app.StellidexApp
import com.stellidex.astro.BodyState
import com.stellidex.astro.KM_PER_AU
import com.stellidex.astro.RiseSet
import com.stellidex.astro.SkyCalculator
import com.stellidex.astro.SkyFrame
import com.stellidex.astro.SolarBody
import com.stellidex.astro.unitVector
import com.stellidex.catalog.PlaceMatch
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

    val showConstellationLines = MutableStateFlow(true)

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

    @Volatile
    private var bodies: List<BodyState> = emptyList()

    @Volatile
    private var frame: SkyFrame? = null

    private var selected: SkyObject? = null
    private var selectedRiseSet: RiseSet? = null
    private var riseSetKnown = false
    private var riseSetJob: Job? = null

    init {
        // Klockan: räkna om himlen en gång per sekund. (Himlen vrider sig 0,004° per sekund.)
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                tick()
                delay(1000)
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
        val now = System.currentTimeMillis()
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
        if (obj is SkyObject.ConstellationFigure) return

        // Upp- och nedgång tar några millisekunder att räkna ut – gör det i bakgrunden.
        riseSetJob = viewModelScope.launch(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val where = location.value.geo
            val result = when (obj) {
                is SkyObject.Body -> SkyCalculator.riseSet(obj.body, now, where)
                is SkyObject.Star -> SkyCalculator.riseSet(stars.raDeg[obj.index].toDouble(), stars.decDeg[obj.index].toDouble(), now, where)
                SkyObject.AndromedaGalaxy -> SkyCalculator.riseSet(Andromeda.RA_DEG, Andromeda.DEC_DEG, now, where)
                is SkyObject.ConstellationFigure -> return@launch
            }
            if (selected == obj) {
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

    suspend fun isManualLocation(): Boolean = app.locations.isManual()

    suspend fun searchPlaces(query: String): List<PlaceMatch> = app.locations.searchPlaces(query)

    fun usePlace(match: PlaceMatch) {
        viewModelScope.launch { app.locations.usePlace(match) }
    }

    fun hasLocationPermission(): Boolean = app.locations.hasPermission()

    private fun describe(obj: SkyObject): ObjectDetails? {
        val frame = frame ?: return null
        return when (obj) {
            is SkyObject.Star -> {
                val i = obj.index
                val ra = stars.raDeg[i].toDouble()
                val dec = stars.decDeg[i].toDouble()
                val position = frame.horizontal(ra, dec)
                val hip = stars.hip[i]
                val name = names["hip:$hip"]
                val distance = stars.distanceLightYears[i]
                ObjectDetails(
                    obj = obj,
                    title = name ?: "HIP $hip",
                    kind = ObjectKind.STAR,
                    secondary = if (name != null) "HIP $hip" else null,
                    magnitude = stars.magnitude[i].toDouble(),
                    distance = if (distance.isNaN()) null else Distance.LightYears(distance.toDouble()),
                    riseSet = selectedRiseSet,
                    riseSetKnown = riseSetKnown,
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    illuminatedFraction = null,
                    direction = floatVector(ra, dec),
                )
            }

            is SkyObject.Body -> {
                val state = bodies.firstOrNull { it.body == obj.body } ?: return null
                val position = frame.horizontal(state.raDeg, state.decDeg)
                val km = state.distanceAu * KM_PER_AU
                ObjectDetails(
                    obj = obj,
                    title = names[obj.body.nameId] ?: obj.body.name,
                    kind = when (obj.body) {
                        SolarBody.SUN -> ObjectKind.SUN
                        SolarBody.MOON -> ObjectKind.MOON
                        else -> ObjectKind.PLANET
                    },
                    secondary = null,
                    magnitude = state.magnitude,
                    distance = if (obj.body == SolarBody.MOON) Distance.Kilometers(km) else Distance.MillionKilometers(km / 1e6),
                    riseSet = selectedRiseSet,
                    riseSetKnown = riseSetKnown,
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    illuminatedFraction = if (obj.body == SolarBody.MOON) state.illuminatedFraction else null,
                    direction = floatVector(state.raDeg, state.decDeg),
                )
            }

            is SkyObject.ConstellationFigure -> {
                val c = constellations[obj.index]
                val position = frame.horizontal(c.labelRaDeg.toDouble(), c.labelDecDeg.toDouble())
                val latin = latinNames[c.nameId]
                val title = names[c.nameId] ?: c.abbreviation
                ObjectDetails(
                    obj = obj,
                    title = title,
                    kind = ObjectKind.CONSTELLATION,
                    secondary = latin?.takeIf { it != title },
                    magnitude = null,
                    distance = null,
                    riseSet = null,
                    riseSetKnown = false,
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    illuminatedFraction = null,
                    direction = floatVector(c.labelRaDeg.toDouble(), c.labelDecDeg.toDouble()),
                )
            }

            SkyObject.AndromedaGalaxy -> {
                val position = frame.horizontal(Andromeda.RA_DEG, Andromeda.DEC_DEG)
                ObjectDetails(
                    obj = obj,
                    title = names[Andromeda.NAME_ID] ?: "M31",
                    kind = ObjectKind.GALAXY,
                    secondary = "M31",
                    magnitude = Andromeda.MAGNITUDE,
                    distance = Distance.MillionLightYears(Andromeda.DISTANCE_MILLION_LY),
                    riseSet = selectedRiseSet,
                    riseSetKnown = riseSetKnown,
                    altitudeDeg = position.altitudeDeg,
                    azimuthDeg = position.azimuthDeg,
                    illuminatedFraction = null,
                    direction = floatVector(Andromeda.RA_DEG, Andromeda.DEC_DEG),
                )
            }
        }
    }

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
        const val MOON_RADIUS_KM = 1_737.4
    }
}
