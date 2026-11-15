package com.stellidex.app.photo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stellidex.app.StellidexApp
import com.stellidex.astro.Exposure
import com.stellidex.astro.MoonMonth
import com.stellidex.astro.MoonPlanner
import com.stellidex.astro.NightPlan
import com.stellidex.astro.NightPlanner
import com.stellidex.astro.SkyCalculator
import com.stellidex.astro.TargetNight
import com.stellidex.astro.TargetPlanner
import com.stellidex.data.CameraChoice
import com.stellidex.data.CloudForecast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Det sidan visar för en natt. */
class PhotoNight(
    val plan: NightPlan,
    /** Hur många nätter fram från i natt (0 = i natt). */
    val offset: Int,
    val placeName: String?,
    /** Nästa natt med astronomiskt mörker, när den här natten saknar det. */
    val nextDarkNight: LocalDate?,
    val nextNewMoonMillis: Long?,
    /** Messier-objekt som står bra till under natten. */
    val targets: TargetNight,
    /** Hur mycket av månen som är belyst i natt (inte den valda natten) – för kamerafliken. */
    val tonightMoonIllumination: Double,
)

/**
 * Fotoläget: räknar ut den valda natten (i natt, eller upp till [MAX_NIGHTS_AHEAD] fram), nattens mål,
 * månens kommande månad och molnprognosen för platsen man står på. Allt utom molnen räknas i
 * telefonen, på en bakgrundstråd.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoViewModel(private val app: StellidexApp, language: String) : ViewModel() {

    private val offset = MutableStateFlow(0)

    private val _tab = MutableStateFlow(PhotoTab.TONIGHT)
    val tab: StateFlow<PhotoTab> = _tab

    val nightMode: StateFlow<Boolean> = app.layers.nightMode

    val camera: StateFlow<CameraChoice> = app.camera.choice

    /** Namn på objekten ("dso:m31" → "Andromedagalaxen"). */
    val names: Map<String, String> = app.loadNames(language)

    val night: StateFlow<PhotoNight?> = combine(app.locations.location, offset) { location, days -> location to days }
        .mapLatest { (location, days) ->
            withContext(Dispatchers.Default) {
                val date = NightPlanner.tonight(System.currentTimeMillis(), location.geo).plusDays(days.toLong())
                val plan = NightPlanner.plan(date, location.geo)
                PhotoNight(
                    plan = plan,
                    offset = days,
                    placeName = location.placeName,
                    nextDarkNight = if (plan.darkWindow == null) NightPlanner.nextAstronomicalNight(date.plusDays(1), location.geo) else null,
                    nextNewMoonMillis = SkyCalculator.nextMoonPhase(0.0, plan.startMillis),
                    targets = TargetPlanner.tonight(plan, location.geo, app.messier),
                    tonightMoonIllumination = if (days == 0) plan.moonIllumination else NightPlanner.plan(date.minusDays(days.toLong()), location.geo).moonIllumination,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var lastMonth: MoonMonth? = null
    private var moonComputedFor: com.stellidex.astro.GeoLocation? = null

    /** Månen de kommande 30 nätterna, från i natt. Räknas först när Månen-fliken visas. */
    val moonMonth: StateFlow<MoonMonth?> = combine(app.locations.location, _tab.map { it == PhotoTab.MOON }.distinctUntilChanged()) { location, shown -> location to shown }
        .mapLatest { (location, shown) ->
            // Redan uträknad för platsen, eller fliken visas inte: inget nytt att räkna.
            if (moonComputedFor == location.geo || !shown) return@mapLatest lastMonth
            withContext(Dispatchers.Default) {
                val tonight = NightPlanner.tonight(System.currentTimeMillis(), location.geo)
                MoonPlanner.month(tonight, location.geo).also { lastMonth = it; moonComputedFor = location.geo }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _clouds = MutableStateFlow<CloudForecast?>(null)

    /** Molnprognosen för platsen, eller null medan den hämtas. */
    val clouds: StateFlow<CloudForecast?> = _clouds

    init {
        viewModelScope.launch {
            app.locations.location.map { it.geo }.distinctUntilChanged().collect { refreshClouds() }
        }
    }

    /** Hämtar molnen på nytt (prognosen sparas en timme, så ofta blir det inget anrop). */
    fun refreshClouds() {
        val geo = app.locations.location.value.geo
        viewModelScope.launch { _clouds.value = app.clouds.forecast(geo.latitudeDeg, geo.longitudeDeg) }
    }

    /**
     * Varje gång sidan öppnas: natten blir i natt igen, men fliken är den man senast valde – så att man
     * landar i Mål igen efter "Visa på himlen".
     */
    fun showTonight() {
        offset.value = 0
        refreshClouds()
    }

    fun step(days: Int) {
        offset.value = (offset.value + days).coerceIn(0, MAX_NIGHTS_AHEAD)
    }

    fun selectTab(tab: PhotoTab) {
        _tab.value = tab
    }

    fun updateCamera(change: (CameraChoice) -> CameraChoice) = app.camera.update(change)

    /** Notiser om klara, mörka nätter. */
    val alertsEnabled: StateFlow<Boolean> = app.clearNightAlerts.enabled

    fun setAlerts(on: Boolean) {
        app.clearNightAlerts.setEnabled(on)
        ClearNightWorker.schedule(app, on)
    }

    fun cameraBody() = Exposure.preset(camera.value.bodyId)

    companion object {
        const val MAX_NIGHTS_AHEAD = 30
    }
}
