package com.stellidex.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Notiser om klara, mörka nätter: om de är påslagna, och vilken natt det senast kom en notis för
 * (så att det blir högst en per natt).
 */
class ClearNightAlerts(private val context: Context, private val scope: CoroutineScope) {

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    init {
        scope.launch { _enabled.value = context.settingsStore.data.first()[ENABLED] ?: false }
    }

    fun setEnabled(on: Boolean) {
        _enabled.value = on
        scope.launch { context.settingsStore.edit { it[ENABLED] = on } }
    }

    /** Läser från fil (bakgrundsjobbet kan starta innan [enabled] hunnit läsas in). */
    suspend fun isEnabled(): Boolean = context.settingsStore.data.first()[ENABLED] ?: false

    suspend fun lastNotifiedNight(): LocalDate? =
        context.settingsStore.data.first()[LAST_NIGHT]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    suspend fun markNotified(night: LocalDate) {
        context.settingsStore.edit { it[LAST_NIGHT] = night.toString() }
    }

    private companion object {
        val ENABLED = booleanPreferencesKey("clear_night_alerts")
        val LAST_NIGHT = stringPreferencesKey("clear_night_last")
    }
}
