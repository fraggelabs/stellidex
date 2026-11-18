package com.stellidex.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import com.stellidex.app.R

/**
 * En appikon: bakgrundens toning, motivets färg och motivet (sökarring, månskära och stjärnbild) som
 * i ikonfilerna (`ic_launcher_*`).
 */
class AppIcon(val id: String, val nameRes: Int, val top: Color, val bottom: Color, val stars: Color, val foreground: Int, val free: Boolean = false)

/**
 * Appikonerna. Varje ikon är ett alias för appens aktivitet i manifestet (`.icon.<id>`); den valda
 * slås på och de andra av, så att hemskärmen visar den valda.
 */
object AppIcons {
    val ALL = listOf(
        AppIcon("dusk", R.string.icon_dusk, Color(0xFF0B1026), Color(0xFF05060F), Color(0xFFB4C8A2), R.drawable.ic_launcher_foreground, free = true),
        AppIcon("violet", R.string.icon_violet, Color(0xFF3E3F75), Color(0xFF1C1D3F), Color.White, R.drawable.ic_launcher_fg_violet),
        AppIcon("deepsea", R.string.icon_deepsea, Color(0xFF1F4A63), Color(0xFF0E1E2E), Color.White, R.drawable.ic_launcher_fg_deepsea),
        AppIcon("sunset", R.string.icon_sunset, Color(0xFFC9706A), Color(0xFF3F2145), Color(0xFFFFF4EC), R.drawable.ic_launcher_fg_sunset),
        AppIcon("graphite", R.string.icon_graphite, Color(0xFF3A3C42), Color(0xFF141518), Color(0xFFF0F0F0), R.drawable.ic_launcher_fg_graphite),
        AppIcon("aurora", R.string.icon_aurora, Color(0xFF1F6B52), Color(0xFF0C1A1A), Color(0xFFE9F7F0), R.drawable.ic_launcher_fg_aurora),
        AppIcon("observatory", R.string.icon_observatory, Color(0xFF2E3247), Color(0xFF12141F), Color(0xFFF2D49A), R.drawable.ic_launcher_fg_observatory),
    )

    /** Slår på aliaset för [id] och av de andra. Okänt id blir standardikonen. */
    fun apply(context: Context, id: String) {
        val chosen = ALL.firstOrNull { it.id == id }?.id ?: "dusk"
        val pm = context.packageManager
        // Den nya först, så att appen aldrig står utan ikon på hemskärmen.
        val order = ALL.sortedBy { if (it.id == chosen) 0 else 1 }
        for (icon in order) {
            val state = if (icon.id == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val component = ComponentName(context.packageName, "com.stellidex.app.icon.${icon.id}")
            if (pm.getComponentEnabledSetting(component) == state) continue
            pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
}
