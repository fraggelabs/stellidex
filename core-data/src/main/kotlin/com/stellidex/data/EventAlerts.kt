package com.stellidex.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Notiserna i fotolägets Händelser-flik. */
enum class EventAlert(internal val key: String) { AURORA("alert_aurora"), ISS("alert_iss"), METEORS("alert_meteors") }

/**
 * Vilka händelsenotiser som är påslagna, och vad det senast kom notis om (så att samma natt, passage
 * eller svärm aldrig ger två).
 */
class EventAlerts(private val context: Context, private val scope: CoroutineScope) {

    private val _enabled = MutableStateFlow<Set<EventAlert>>(emptySet())
    val enabled: StateFlow<Set<EventAlert>> = _enabled

    init {
        scope.launch { _enabled.value = read(context.settingsStore.data.first()) }
    }

    fun set(alert: EventAlert, on: Boolean) {
        _enabled.value = if (on) _enabled.value + alert else _enabled.value - alert
        scope.launch { context.settingsStore.edit { it[booleanPreferencesKey(alert.key)] = on } }
    }

    /** Läser från fil (bakgrundsjobbet kan starta innan [enabled] hunnit läsas in). */
    suspend fun current(): Set<EventAlert> = read(context.settingsStore.data.first())

    /** Det senaste det kom notis om för [alert] (en natt, en passage, en svärm och år). */
    suspend fun lastNotified(alert: EventAlert): String? = context.settingsStore.data.first()[lastKey(alert)]

    suspend fun markNotified(alert: EventAlert, what: String) {
        context.settingsStore.edit { it[lastKey(alert)] = what }
    }

    private fun read(saved: Preferences) =
        EventAlert.entries.filter { saved[booleanPreferencesKey(it.key)] == true }.toSet()

    private fun lastKey(alert: EventAlert) = stringPreferencesKey(alert.key + "_last")
}
