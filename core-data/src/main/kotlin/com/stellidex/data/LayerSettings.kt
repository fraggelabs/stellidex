package com.stellidex.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Det som går att slå av och på på himlen (filterknappen). */
data class Layers(
    val constellationLines: Boolean = true,
    val constellationNames: Boolean = true,
    val stars: Boolean = true,
    val solarSystem: Boolean = true,
    val galaxy: Boolean = true,
    /** Vintergatans band. */
    val milkyWay: Boolean = true,
    /** Rymdstationen ISS. */
    val iss: Boolean = true,
    /** Starlink: av från början, eftersom det kräver en större hämtning. */
    val starlink: Boolean = false,
)

/** Sparar valda lager på enheten, så att de är kvar nästa gång appen öppnas. */
class LayerSettings(private val context: Context, private val scope: CoroutineScope) {

    private val _layers = MutableStateFlow(Layers())
    val layers: StateFlow<Layers> = _layers

    /** Rött nattläge – en inställning, inte ett lager, men sparas på samma ställe. */
    private val _nightMode = MutableStateFlow(false)
    val nightMode: StateFlow<Boolean> = _nightMode

    fun setNightMode(on: Boolean) {
        _nightMode.value = on
        scope.launch { context.settingsStore.edit { it[NIGHT] = on } }
    }

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            _layers.value = Layers(
                constellationLines = saved[LINES] ?: true,
                constellationNames = saved[NAMES] ?: true,
                stars = saved[STARS] ?: true,
                solarSystem = saved[SOLAR] ?: true,
                galaxy = saved[GALAXY] ?: true,
                milkyWay = saved[MILKY_WAY] ?: true,
                iss = saved[ISS] ?: true,
                starlink = saved[STARLINK] ?: false,
            )
            _nightMode.value = saved[NIGHT] ?: false
        }
    }

    fun update(change: (Layers) -> Layers) {
        val next = change(_layers.value)
        _layers.value = next
        scope.launch {
            context.settingsStore.edit {
                it[LINES] = next.constellationLines
                it[NAMES] = next.constellationNames
                it[STARS] = next.stars
                it[SOLAR] = next.solarSystem
                it[GALAXY] = next.galaxy
                it[MILKY_WAY] = next.milkyWay
                it[ISS] = next.iss
                it[STARLINK] = next.starlink
            }
        }
    }

    private companion object {
        val LINES = booleanPreferencesKey("layer_constellation_lines")
        val NAMES = booleanPreferencesKey("layer_constellation_names")
        val STARS = booleanPreferencesKey("layer_stars")
        val SOLAR = booleanPreferencesKey("layer_solar_system")
        val GALAXY = booleanPreferencesKey("layer_galaxy")
        val MILKY_WAY = booleanPreferencesKey("layer_milky_way")
        val NIGHT = booleanPreferencesKey("night_mode")
        val ISS = booleanPreferencesKey("layer_iss")
        val STARLINK = booleanPreferencesKey("layer_starlink")
    }
}
