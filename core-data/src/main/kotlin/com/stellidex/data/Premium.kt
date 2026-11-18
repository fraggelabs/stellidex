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

/**
 * Stellidex Premium: ett engångsköp som låser upp fotoläget, alla färgteman och alla appikoner.
 *
 * Play Billing kopplas in när Play-kontot finns. Tills dess finns bara en testbrytare (sparad på
 * telefonen) så att det låsta och det upplåsta går att prova. Den ska bort eller bindas till
 * testbyggen innan appen publiceras.
 */
class Premium(private val context: Context, private val scope: CoroutineScope) {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked

    /** Läst från fil; tills dess är allt låst (det som ändå syns först är himlen, som är gratis). */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    init {
        scope.launch {
            _unlocked.value = context.settingsStore.data.first()[TEST_UNLOCK] ?: false
            _loaded.value = true
        }
    }

    /** Väntar tills köpstatusen är läst från fil. */
    suspend fun ready() { _loaded.first { it } }

    /** Testbrytaren: lås upp eller lås igen utan köp. */
    fun setTestUnlocked(on: Boolean) {
        _unlocked.value = on
        scope.launch { context.settingsStore.edit { it[TEST_UNLOCK] = on } }
    }

    private companion object {
        val TEST_UNLOCK = booleanPreferencesKey("premium_test_unlock")
    }
}

/**
 * Utseendet: himmelstemat och appikonen (id:n; okända id:n blir standard) och om telefonens färger
 * (Material You) används i stället för Stellidex egna. Gränssnittet är alltid mörkt.
 */
data class Appearance(
    val themeId: String = "dusk",
    val iconId: String = "dusk",
    val dynamicColor: Boolean = false,
)

class AppearanceSettings(private val context: Context, private val scope: CoroutineScope) {

    private val _appearance = MutableStateFlow(Appearance())
    val appearance: StateFlow<Appearance> = _appearance

    private val loaded = MutableStateFlow(false)

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            _appearance.value = Appearance(
                themeId = saved[THEME] ?: "dusk",
                iconId = saved[ICON] ?: "dusk",
                dynamicColor = saved[DYNAMIC] ?: false,
            )
            loaded.value = true
        }
    }

    /** Väntar tills valet är läst från fil (så att appen inte blinkar i standardtemat vid start). */
    suspend fun ready() { loaded.first { it } }

    /** Om valet är läst från fil. */
    val isLoaded: Boolean get() = loaded.value

    fun setTheme(id: String) = update { it.copy(themeId = id) }

    fun setIcon(id: String) = update { it.copy(iconId = id) }

    fun setDynamicColor(on: Boolean) = update { it.copy(dynamicColor = on) }

    private fun update(change: (Appearance) -> Appearance) {
        val next = change(_appearance.value)
        _appearance.value = next
        scope.launch {
            context.settingsStore.edit {
                it[THEME] = next.themeId
                it[ICON] = next.iconId
                // Det gamla valet av ljust eller mörkt läge finns inte längre.
                it.remove(OLD_MODE)
                it[DYNAMIC] = next.dynamicColor
            }
        }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val ICON = stringPreferencesKey("app_icon")
        val OLD_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
    }
}
