package com.stellidex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.stellidex.app.sky.SkyScreen
import com.stellidex.app.sky.SkyViewModel
import com.stellidex.app.ui.StellidexTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rita under systemfälten (klocka, navigering) så att himlen går kant-i-kant.
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(transparent), SystemBarStyle.dark(transparent))

        val app = application as StellidexApp
        setContent {
            StellidexTheme {
                // Appens språk följer systemet (eller valet under Inställningar > Appar > Språk).
                val language = LocalConfiguration.current.locales[0].language
                val skyViewModel: SkyViewModel = viewModel(
                    key = "sky-$language",
                    factory = viewModelFactory { initializer { SkyViewModel(app, language) } },
                )
                SkyScreen(skyViewModel)
            }
        }
    }
}
