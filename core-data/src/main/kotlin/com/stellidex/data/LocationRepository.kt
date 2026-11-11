package com.stellidex.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Task
import com.stellidex.astro.GeoLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private val Context.settingsStore by preferencesDataStore(name = "settings")

/**
 * @param isDefault true om vi inte vet var användaren är och visar himlen från standardplatsen.
 */
data class UserLocation(val geo: GeoLocation, val isDefault: Boolean)

/**
 * Håller reda på var användaren är.
 *
 * Bara UNGEFÄRLIG plats begärs (någon kilometers noggrannhet) – det räcker gott för stjärnhimlen.
 * Senaste platsen sparas på enheten så att appen kan rita direkt vid nästa start utan att vänta.
 * Platsen lämnar aldrig enheten härifrån.
 */
class LocationRepository(private val context: Context, scope: CoroutineScope) {

    private val _location = MutableStateFlow(UserLocation(DEFAULT_LOCATION, isDefault = true))
    val location: StateFlow<UserLocation> = _location

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            val lat = saved[KEY_LATITUDE]
            val lon = saved[KEY_LONGITUDE]
            if (lat != null && lon != null && _location.value.isDefault) {
                _location.value = UserLocation(GeoLocation(lat, lon), isDefault = false)
            }
        }
    }

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Hämtar platsen från enheten. Kräver att användaren har gett behörighet.
     * @return true om en plats hittades
     */
    @SuppressLint("MissingPermission")
    suspend fun refreshFromDevice(): Boolean {
        if (!hasPermission()) return false
        val client = LocationServices.getFusedLocationProviderClient(context)
        // Först den senast kända platsen (kommer direkt), annars en ny mätning.
        val found = client.lastLocation.awaitOrNull()
            ?: client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).awaitOrNull()
            ?: return false

        _location.value = UserLocation(GeoLocation(found.latitude, found.longitude, found.altitude), isDefault = false)
        context.settingsStore.edit {
            it[KEY_LATITUDE] = found.latitude
            it[KEY_LONGITUDE] = found.longitude
        }
        return true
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
    }
}
