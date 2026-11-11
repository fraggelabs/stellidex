package com.stellidex.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import com.stellidex.astro.GeoLocation
import com.stellidex.catalog.PlaceIndex
import com.stellidex.catalog.PlaceMatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Var platsen kommer ifrån. */
enum class LocationSource {
    /** Vi vet inte var användaren är och visar himlen från standardplatsen. */
    DEFAULT,

    /** Telefonens plats (GPS/nätverk). */
    DEVICE,

    /** En ort som användaren har valt själv. */
    MANUAL,
}

/**
 * @param placeName ortens namn när användaren valt en ort själv, annars null
 */
data class UserLocation(val geo: GeoLocation, val source: LocationSource, val placeName: String? = null) {
    val isDefault: Boolean get() = source == LocationSource.DEFAULT
}

/**
 * Håller reda på var användaren är: telefonens plats, eller en ort man valt själv.
 *
 * Bara UNGEFÄRLIG plats begärs (någon kilometers noggrannhet) – det räcker gott för stjärnhimlen.
 * Valet och senaste platsen sparas på enheten så att appen kan rita direkt vid nästa start.
 * Platsen lämnar aldrig enheten härifrån; ortsökningen sker helt offline.
 */
class LocationRepository(private val context: Context, scope: CoroutineScope) {

    private val _location = MutableStateFlow(UserLocation(DEFAULT_LOCATION, LocationSource.DEFAULT))
    val location: StateFlow<UserLocation> = _location

    /** Blir klar när sparade inställningar har lästs in. */
    private val loaded = kotlinx.coroutines.CompletableDeferred<Unit>()

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            val lat = saved[KEY_LATITUDE]
            val lon = saved[KEY_LONGITUDE]
            if (lat != null && lon != null && _location.value.isDefault) {
                val manual = saved[KEY_MODE] == MODE_MANUAL
                _location.value = UserLocation(
                    geo = GeoLocation(lat, lon),
                    source = if (manual) LocationSource.MANUAL else LocationSource.DEVICE,
                    placeName = if (manual) saved[KEY_PLACE_NAME] else null,
                )
            }
            loaded.complete(Unit)
        }
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** true om användaren har valt en ort själv – då ska telefonens plats inte skriva över den. */
    suspend fun isManual(): Boolean {
        loaded.await()
        return _location.value.source == LocationSource.MANUAL
    }

    /**
     * Hämtar platsen från enheten och börjar följa den (slutar använda en vald ort).
     * Kräver att användaren har gett behörighet.
     * @return true om en plats hittades
     */
    @SuppressLint("MissingPermission")
    suspend fun useDeviceLocation(): Boolean {
        if (!hasPermission()) return false
        loaded.await()
        val client = LocationServices.getFusedLocationProviderClient(context)
        // Först den senast kända platsen (kommer direkt), annars en ny mätning.
        val found = client.lastLocation.awaitOrNull()
            ?: client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).awaitOrNull()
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

    /** Använd en ort som användaren valt i sökningen. */
    suspend fun usePlace(match: PlaceMatch) {
        val place = match.place
        _location.value = UserLocation(GeoLocation(place.latitudeDeg, place.longitudeDeg), LocationSource.MANUAL, match.displayName)
        context.settingsStore.edit {
            it[KEY_MODE] = MODE_MANUAL
            it[KEY_LATITUDE] = place.latitudeDeg
            it[KEY_LONGITUDE] = place.longitudeDeg
            it[KEY_PLACE_NAME] = match.displayName
        }
    }

    // --- Ortsökning ---

    private val placesLock = Mutex()
    private var places: PlaceIndex? = null

    /** Söker bland orterna. Listan läses in första gången man söker (inte vid appstart). */
    suspend fun searchPlaces(query: String): List<PlaceMatch> = withContext(Dispatchers.Default) {
        val index = placesLock.withLock {
            places ?: PlaceIndex.parse(context.assets.open("places.tsv").use { it.readBytes() }).also { places = it }
        }
        index.search(query)
    }

    private suspend fun Task<Location>.awaitOrNull(): Location? = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resume(null) }
        addOnCanceledListener { continuation.resume(null) }
    }

    companion object {
        /** Stockholm – används tills vi vet var användaren är. */
        val DEFAULT_LOCATION = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
        private val KEY_LATITUDE = doublePreferencesKey("latitude")
        private val KEY_LONGITUDE = doublePreferencesKey("longitude")
        private val KEY_MODE = stringPreferencesKey("location_mode")
        private val KEY_PLACE_NAME = stringPreferencesKey("place_name")
        private const val MODE_DEVICE = "device"
        private const val MODE_MANUAL = "manual"
    }
}
