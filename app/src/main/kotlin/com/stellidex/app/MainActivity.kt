package com.stellidex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.stellidex.app.settings.SettingsScreen
import com.stellidex.app.sky.SkyScreen
import com.stellidex.app.sky.SkyViewModel
import com.stellidex.app.ui.StellidexTheme

/** Appens sidor. Navigation 3: en lista över öppna sidor, den sista är den som syns. */
private sealed interface Page {
    data object Sky : Page
    data object Settings : Page
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rita under systemfälten (klocka, navigering) så att himlen går kant-i-kant.
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(transparent), SystemBarStyle.dark(transparent))

        val app = application as StellidexApp
        setContent {
            StellidexTheme {
                // Appens språk följer systemet (eller valet i inställningarna).
                val language = LocalConfiguration.current.locales[0].language
                val skyViewModel: SkyViewModel = viewModel(
                    key = "sky-$language",
                    factory = viewModelFactory { initializer { SkyViewModel(app, language) } },
                )
                val pages = remember { mutableStateListOf<Page>(Page.Sky) }
                NavDisplay(
                    backStack = pages,
                    onBack = { if (pages.size > 1) pages.removeAt(pages.lastIndex) },
                    entryProvider = entryProvider {
                        entry<Page.Sky> { SkyScreen(skyViewModel, onOpenSettings = { pages.add(Page.Settings) }) }
                        entry<Page.Settings> { SettingsScreen(skyViewModel, onBack = { pages.removeAt(pages.lastIndex) }) }
                    },
                )
            }
        }
    }
}
