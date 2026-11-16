package com.stellidex.app

import android.app.Application
import com.stellidex.catalog.CatalogFormat
import com.stellidex.catalog.Constellation
import com.stellidex.catalog.StarCatalog
import com.stellidex.data.LayerSettings
import com.stellidex.data.LocationRepository
import com.stellidex.data.SatelliteRepository
import com.stellidex.sensors.DeviceOrientationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Appens gemensamma delar, skapade en gång när appen startar. Skärmarna hämtar det de behöver
 * härifrån (enkel "beroendeinjektion" för hand, utan ramverk).
 *
 * Allt är `by lazy`: inget läses in förrän det faktiskt används.
 */
class StellidexApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val stars: StarCatalog by lazy { CatalogFormat.readStars(readAsset("stars.bin")) }

    val constellations: List<Constellation> by lazy { CatalogFormat.readConstellations(readAsset("constellations.bin")) }

    val orientation: DeviceOrientationSource by lazy { DeviceOrientationSource(this) }

    val locations: LocationRepository by lazy { LocationRepository(this, applicationScope) }

    val layers: LayerSettings by lazy { LayerSettings(this, applicationScope) }

    /** Satelliternas banor från CelesTrak, sparade på telefonen. */
    val satellites: SatelliteRepository by lazy { SatelliteRepository(this, applicationScope) }

    /** Fotoläget: vald kamera, brännvidd och bländare. */
    val camera: com.stellidex.data.CameraSettings by lazy { com.stellidex.data.CameraSettings(this, applicationScope) }

    /** Notiser om klara, mörka nätter (fotoläget). */
    val clearNightAlerts: com.stellidex.data.ClearNightAlerts by lazy { com.stellidex.data.ClearNightAlerts(this, applicationScope) }

    /** Stellidex Premium (fotoläget, teman, appikoner). */
    val premium: com.stellidex.data.Premium by lazy { com.stellidex.data.Premium(this, applicationScope) }

    /** Valt färgtema och appikon. */
    val appearance: com.stellidex.data.AppearanceSettings by lazy { com.stellidex.data.AppearanceSettings(this, applicationScope) }

    /** Fotoläget: Kp-index från NOAA (norrsken). */
    val spaceWeather: com.stellidex.data.SpaceWeatherRepository by lazy { com.stellidex.data.SpaceWeatherRepository(this) }

    /** Notiser om norrsken, ISS-passager och meteorsvärmar. */
    val eventAlerts: com.stellidex.data.EventAlerts by lazy { com.stellidex.data.EventAlerts(this, applicationScope) }

    /** Fotoläget: molnprognos från SMHI. */
    val clouds: com.stellidex.data.CloudRepository by lazy { com.stellidex.data.CloudRepository(this) }

    /** Messier-katalogen (fotolägets mål). */
    val messier: List<com.stellidex.astro.DeepSkyObject> by lazy {
        com.stellidex.astro.DeepSkyCatalog.parse(String(readAsset("messier.tsv"), Charsets.UTF_8))
    }

    /** Namn på himlaobjekt för ett språk ("sv" ger svenska, allt annat engelska). */
    fun loadNames(languageCode: String): Map<String, String> =
        CatalogFormat.readNames(readAsset(if (languageCode == "sv") "names_sv.tsv" else "names_en.tsv"))

    /** Spektralklass för stjärnor med namn ("hip:27989" → "M2Ib"). */
    fun loadSpectralTypes(): Map<String, String> = CatalogFormat.readNames(readAsset("spectral.tsv"))

    private fun readAsset(name: String): ByteArray = assets.open(name).use { it.readBytes() }
}
