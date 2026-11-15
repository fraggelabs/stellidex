package com.stellidex.data

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/** Kameran man fotograferar med: vilken kamera, brännvidd och bländare (fotoläget). */
data class CameraChoice(
    /** Id i [com.stellidex.astro.Exposure.presets]. */
    val bodyId: String = "ff24",
    val focalMm: Double = 20.0,
    val fNumber: Double = 2.8,
)

/** Sparar kameravalet på telefonen, i appens inställningsfil. */
class CameraSettings(private val context: Context, private val scope: CoroutineScope) {

    private val _choice = MutableStateFlow(CameraChoice())
    val choice: StateFlow<CameraChoice> = _choice

    init {
        scope.launch {
            val saved = context.settingsStore.data.first()
            _choice.value = CameraChoice(
                bodyId = saved[BODY] ?: "ff24",
                focalMm = saved[FOCAL] ?: 20.0,
                fNumber = saved[F_NUMBER] ?: 2.8,
            )
        }
    }

    fun update(change: (CameraChoice) -> CameraChoice) {
        val next = change(_choice.value)
        _choice.value = next
        scope.launch {
            context.settingsStore.edit {
                it[BODY] = next.bodyId
                it[FOCAL] = next.focalMm
                it[F_NUMBER] = next.fNumber
            }
        }
    }

    private companion object {
        val BODY = stringPreferencesKey("camera_body")
        val FOCAL = doublePreferencesKey("camera_focal")
        val F_NUMBER = doublePreferencesKey("camera_f_number")
    }
}
