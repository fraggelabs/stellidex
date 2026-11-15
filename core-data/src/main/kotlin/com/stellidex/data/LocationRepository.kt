package com.stellidex.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import com.stellidex.astro.GeoLocation
import com.stellidex.catalog.PlaceIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.coroutines.resume

/** Var platsen kommer ifrån. */
enum class LocationSource {
    /** Ungefärlig plats: den största orten i telefonens tidszon (t.ex. Stockholm för Europe/Stockholm). */
    APPROXIMATE,

    /** Telefonens plats (GPS/nätverk). */
    DEVICE,
}

/**
 * @param placeName ortens namn för en ungefärlig plats, annars null
 */
data class UserLocation(val geo: GeoLocation, val source: LocationSource, val placeName: String? = null) {
    val isApproximate: Boolean get() = source == LocationSource.APPROXIMATE
}

/**
 * Håller reda på var användaren är: telefonens plats om man tillåter det, annars en ungefärlig plats.
 *
 * Bara UNGEFÄRLIG plats begärs (någon kilometers noggrannhet) – det räcker gott för stjärnhimlen.
 *
 * Utan platsbehörighet gissar appen utifrån telefonens tidszon och slår upp orten i den inbyggda
 * ortlistan. Det sker helt på enheten: ingen IP-adress eller annat skickas någonstans. Felet blir
 * ofta några hundra kilometer, vilket flyttar himlen några grader – nog för att hitta rätt, och
 * appen säger till att platsen är ungefärlig.
 */
class LocationRepository(private val context: Context, scope: CoroutineScope) {

    private val _location = MutableStateFlow(UserLocation(DEFAULT_LOCATION, LocationSource.APPROXIMATE, DEFAULT_NAME))
    val location: StateFlow<UserLocation> = _location

    /** Blir klar när sparade inställningar har lästs in. */
    private val loaded = kotlinx.coroutines.CompletableDeferred<Unit>()

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            val lat = saved[KEY_LATITUDE]
            val lon = saved[KEY_LONGITUDE]
            if (lat != null && lon != null && saved[KEY_MODE] == MODE_DEVICE) {
                _location.value = UserLocation(GeoLocation(lat, lon), LocationSource.DEVICE)
            } else {
                approximate()?.let { if (_location.value.isApproximate) _location.value = it }
            }
            loaded.complete(Unit)
        }
    }

    /** Platsen när den sparade har lästs in (för bakgrundsjobb, som kan starta innan dess). */
    suspend fun current(): UserLocation {
        loaded.await()
        return _location.value
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** true om användaren valt bort telefonens plats i inställningarna – då frågar appen inte igen. */
    suspend fun prefersApproximate(): Boolean {
        loaded.await()
        return context.settingsStore.data.first()[KEY_MODE] == MODE_APPROXIMATE
    }

    /**
     * Hämtar platsen från enheten och börjar följa den. Kräver att användaren har gett behörighet.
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
        }
        return true
    }

    /** Sluta använda telefonens plats och gå på tidszonen i stället. */
    suspend fun useApproximateLocation() {
        loaded.await()
        _location.value = approximate() ?: UserLocation(DEFAULT_LOCATION, LocationSource.APPROXIMATE, DEFAULT_NAME)
        context.settingsStore.edit {
            it[KEY_MODE] = MODE_APPROXIMATE
            it.remove(KEY_LATITUDE)
            it.remove(KEY_LONGITUDE)
        }
    }

    /**
     * Den ort tidszonen är uppkallad efter, t.ex. "America/New_York" → New York. Hittas den inte i
     * ortlistan blir det null (och appen stannar på Stockholm).
     */
    private suspend fun approximate(): UserLocation? = withContext(Dispatchers.Default) {
        val city = TimeZone.getDefault().id.substringAfterLast('/').replace('_', ' ')
        if (city.isBlank()) return@withContext null
        val index = runCatching { PlaceIndex.parse(context.assets.open("places.tsv").use { it.readBytes() }) }.getOrNull()
            ?: return@withContext null
        val wanted = PlaceIndex.normalizeForSearch(city)
        val match = index.search(city, limit = 10).firstOrNull { PlaceIndex.normalizeForSearch(it.place.name) == wanted }
            ?: return@withContext null
        UserLocation(GeoLocation(match.place.latitudeDeg, match.place.longitudeDeg), LocationSource.APPROXIMATE, match.place.name)
    }

    private suspend fun Task<Location>.awaitOrNull(): Location? = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resume(null) }
        addOnCanceledListener { continuation.resume(null) }
    }

    companion object {
        /** Stockholm – används tills vi vet mer. */
        val DEFAULT_LOCATION = GeoLocation(latitudeDeg = 59.3293, longitudeDeg = 18.0686)
        const val DEFAULT_NAME = "Stockholm"
        private val KEY_LATITUDE = doublePreferencesKey("latitude")
        private val KEY_LONGITUDE = doublePreferencesKey("longitude")
        private val KEY_MODE = stringPreferencesKey("location_mode")
        private const val MODE_DEVICE = "device"
        private const val MODE_APPROXIMATE = "approximate"
    }
}
