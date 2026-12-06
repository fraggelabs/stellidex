package com.stellidex.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stellidex.astro.GeoLocation
import com.stellidex.catalog.Place
import com.stellidex.catalog.PlaceIndex
import com.stellidex.catalog.PlaceMatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Var platsen kommer ifrån. */
enum class LocationSource {
    /** Telefonens plats (GPS/nätverk). */
    DEVICE,

    /** En ort man valt själv i ortlistan. */
    PLACE,

    /** Ingen plats än: himlen ritas från en standardplats och appen ber om en riktig. */
    NONE,
}

/**
 * @param placeName ortens namn för en vald ort, annars null
 * @param placeRegion län eller motsvarande för en vald ort
 * @param placeCountry landskod för en vald ort ("SE")
 */
data class UserLocation(
    val geo: GeoLocation,
    val source: LocationSource,
    val placeName: String? = null,
    val placeRegion: String? = null,
    val placeCountry: String? = null,
) {
    /** Appen vet inte var man är (varken telefonens plats eller en vald ort). */
    val missing: Boolean get() = source == LocationSource.NONE
}

/**
 * Håller reda på var användaren är: telefonens plats om man tillåter det, annars en ort man väljer
 * själv i den inbyggda ortlistan (GeoNames, offline). Ingen gissning: utan plats säger appen till.
 *
 * Bara UNGEFÄRLIG plats begärs (någon kilometers noggrannhet) – det räcker gott för stjärnhimlen.
 * Ortsökningen sker helt på enheten; inget skickas någonstans.
 */
class LocationRepository(private val context: Context, scope: CoroutineScope) {

    private val _location = MutableStateFlow(UserLocation(DEFAULT_LOCATION, LocationSource.NONE))
    val location: StateFlow<UserLocation> = _location

    /** Blir klar när sparade inställningar har lästs in. */
    private val loaded = kotlinx.coroutines.CompletableDeferred<Unit>()

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            val lat = saved[KEY_LATITUDE]
            val lon = saved[KEY_LONGITUDE]
            if (lat != null && lon != null) {
                when (saved[KEY_MODE]) {
                    // Telefonens plats bara så länge behörigheten finns; annars ber appen om en plats igen
                    // (himlen ritas från den senast kända så länge).
                    MODE_DEVICE -> _location.value = UserLocation(GeoLocation(lat, lon), if (hasPermission()) LocationSource.DEVICE else LocationSource.NONE)
                    MODE_PLACE -> _location.value = UserLocation(GeoLocation(lat, lon), LocationSource.PLACE, saved[KEY_PLACE_NAME], saved[KEY_PLACE_REGION], saved[KEY_PLACE_COUNTRY])
                }
            }
            loaded.complete(Unit)
        }
    }

    /** Platsen när den sparade har lästs in (för bakgrundsjobb, som kan starta innan dess). */
    suspend fun current(): UserLocation {
        loaded.await()
        return _location.value
    }

    /**
     * Anropas när appen kommer fram igen: har man tagit bort platsbehörigheten i Androids
     * inställningar slutar appen använda telefonens plats (och ber om en ny).
     */
    fun checkPermission() {
        val now = _location.value
        if (now.source == LocationSource.DEVICE && !hasPermission()) _location.value = now.copy(source = LocationSource.NONE)
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** true om användaren valt en ort – då frågar appen inte efter telefonens plats vid start. */
    suspend fun prefersPlace(): Boolean {
        loaded.await()
        return context.settingsStore.data.first()[KEY_MODE] == MODE_PLACE
    }

    /**
     * Hämtar platsen från enheten och börjar följa den. Kräver att användaren har gett behörighet.
     * @return true om en plats hittades
     */
    @SuppressLint("MissingPermission")
    suspend fun useDeviceLocation(): Boolean {
        if (!hasPermission()) return false
        loaded.await()
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        // Först den senast kända platsen (kommer direkt), annars en ny mätning via Androids inbyggda LocationManager.
        val found = freshestLastKnown(manager)
            ?: currentLocation(manager)
            ?: return false

        _location.value = UserLocation(GeoLocation(found.latitude, found.longitude, found.altitude), LocationSource.DEVICE)
        context.settingsStore.edit {
            it[KEY_MODE] = MODE_DEVICE
            it[KEY_LATITUDE] = found.latitude
            it[KEY_LONGITUDE] = found.longitude
            it.remove(KEY_PLACE_NAME)
        }
        return true
    }

    /** Använd en ort ur ortlistan. */
    suspend fun usePlace(place: Place) {
        loaded.await()
        _location.value = UserLocation(GeoLocation(place.latitudeDeg, place.longitudeDeg), LocationSource.PLACE, place.name, place.region, place.countryCode)
        context.settingsStore.edit {
            it[KEY_MODE] = MODE_PLACE
            it[KEY_LATITUDE] = place.latitudeDeg
            it[KEY_LONGITUDE] = place.longitudeDeg
            it[KEY_PLACE_NAME] = place.name
            it[KEY_PLACE_REGION] = place.region
            it[KEY_PLACE_COUNTRY] = place.countryCode
        }
    }

    private var index: PlaceIndex? = null

    /** Söker i ortlistan (läses in första gången, på bakgrundstråd). */
    suspend fun searchPlaces(query: String): List<PlaceMatch> = withContext(Dispatchers.Default) {
        val places = index ?: PlaceIndex.parse(context.assets.open("places.tsv").use { it.readBytes() }).also { index = it }
        // Orter i telefonens land först. Landet kommer från telefonens regioninställning, inte från
        // nätet (appens eget språkval saknar ofta land, därför systemets).
        val country = runCatching { context.getSystemService(android.app.LocaleManager::class.java).systemLocales[0].country }.getOrNull()
            ?.takeIf { it.length == 2 }
        places.search(query, limit = 20, preferCountry = country)
    }

    /** Senast kända plats som fortfarande är färsk (högst ett dygn gammal). */
    @SuppressLint("MissingPermission")
    private fun freshestLastKnown(manager: LocationManager): Location? {
        val now = System.currentTimeMillis()
        return manager.getProviders(true)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .filter { now - it.time < MAX_LAST_KNOWN_AGE }
            .maxByOrNull { it.time }
    }

    /** Begär en ny platsmätning från bästa tillgängliga inbyggda källa (utan Google Play Services). */
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(manager: LocationManager): Location? {
        val enabled = manager.getProviders(true)
        val provider = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).firstOrNull { it in enabled }
            ?: enabled.firstOrNull { it != LocationManager.PASSIVE_PROVIDER }
            ?: return null
        return withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                runCatching {
                    manager.getCurrentLocation(provider, signal, context.mainExecutor) { loc ->
                        if (continuation.isActive) continuation.resume(loc)
                    }
                }.onFailure {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
    }

    companion object {
        /** Stockholm – himlen ritas härifrån tills appen vet var man är. */
        val DEFAULT_LOCATION = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
        private const val MAX_LAST_KNOWN_AGE = 24 * 60 * 60_000L
        private const val LOCATION_TIMEOUT_MS = 15_000L
        private val KEY_LATITUDE = doublePreferencesKey("latitude")
        private val KEY_LONGITUDE = doublePreferencesKey("longitude")
        private val KEY_MODE = stringPreferencesKey("location_mode")
        private const val MODE_DEVICE = "device"
        private const val MODE_PLACE = "place"
        private val KEY_PLACE_NAME = stringPreferencesKey("place_name")
        private val KEY_PLACE_REGION = stringPreferencesKey("place_region")
        private val KEY_PLACE_COUNTRY = stringPreferencesKey("place_country")
    }
}
