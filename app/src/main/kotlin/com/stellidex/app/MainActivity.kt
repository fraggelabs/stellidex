package com.stellidex.app

import androidx.compose.material3.MaterialTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.stellidex.app.photo.ClearNightWorker
import com.stellidex.app.photo.PhotoScreen
import com.stellidex.app.photo.PhotoViewModel
import com.stellidex.app.sky.SkyScreen
import com.stellidex.app.sky.SkyViewModel
import com.stellidex.app.ui.StellidexTheme

class MainActivity : ComponentActivity() {

    /** Fliken fotoläget ska öppnas på när appen öppnats från en notis, annars null. */
    private val openTab = mutableStateOf<com.stellidex.app.photo.PhotoTab?>(null)

    private fun tabFrom(intent: android.content.Intent?): com.stellidex.app.photo.PhotoTab? = when {
        intent == null -> null
        intent.getBooleanExtra(com.stellidex.app.photo.EventsWorker.EXTRA_OPEN_EVENTS, false) -> com.stellidex.app.photo.PhotoTab.EVENTS
        intent.getBooleanExtra(ClearNightWorker.EXTRA_OPEN_TONIGHT, false) -> com.stellidex.app.photo.PhotoTab.TONIGHT
        else -> null
    }

    /**
     * Appikonen byts här, när appen inte längre syns. Varje ikon är ett alias för den här skärmen, och
     * när aliaset som appen startades från stängs av stänger Android hela appen. Bytet medan man
     * väljer i Utseende fick därför appen att starta om. Här märks det inte, och ikonen följer
     * alltid det sparade valet.
     */
    override fun onStop() {
        super.onStop()
        val app = application as StellidexApp
        // Bara när valet är läst från fil: annars kunde standardikonen ta över.
        if (!isChangingConfigurations && app.appearance.isLoaded) {
            com.stellidex.app.ui.AppIcons.apply(this, app.appearance.appearance.value.iconId)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        tabFrom(intent)?.let { openTab.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rita under systemfälten (klocka, navigering) så att himlen går kant-i-kant.
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(transparent), SystemBarStyle.dark(transparent))
        // Hela fönstret i skärmens högsta bildfrekvens (120 Hz på S25 och Tab S9+), inte bara
        // himlens OpenGL-yta: namnen och siktet ovanpå ska följa med lika mjukt som stjärnorna.
        display?.supportedModes?.maxOfOrNull { it.refreshRate }?.let { fastest ->
            window.attributes = window.attributes.apply { preferredRefreshRate = fastest }
        }

        val app = application as StellidexApp
        // Temat och köpstatusen läses innan första bilden, så att appen inte blinkar i standardtemat.
        kotlinx.coroutines.runBlocking { app.appearance.ready(); app.premium.ready() }
        com.stellidex.app.ui.ThemeState.current = com.stellidex.app.ui.ThemeState.resolve(app.appearance.appearance.value.themeId, app.premium.unlocked.value)
        openTab.value = tabFrom(intent)
        setContent {
            val appearance by app.appearance.appearance.collectAsState()
            val premium by app.premium.unlocked.collectAsState()
            val theme = com.stellidex.app.ui.ThemeState.resolve(appearance.themeId, premium)
            androidx.compose.runtime.SideEffect { com.stellidex.app.ui.ThemeState.current = theme }
            val nightMode by app.layers.nightMode.collectAsState()
            StellidexTheme(dynamicColor = appearance.dynamicColor, night = nightMode) {
                // Appens språk följer systemet (eller valet i inställningarna).
                val language = LocalConfiguration.current.locales[0].language
                val skyViewModel: SkyViewModel = viewModel(
                    key = "sky-$language",
                    factory = viewModelFactory { initializer { SkyViewModel(app, language) } },
                )
                // Fotoläget läggs ovanpå himlen i stället för att ersätta den: himlen ligger kvar (bara
                // pausad), så att den är där direkt när man stänger – utan att byggas upp på nytt.
                var photoOpen by rememberSaveable { mutableStateOf(false) }
                // Från en notis: fotoläget öppnas på I natt (klar natt) eller Händelser.
                val fromNotification by openTab
                LaunchedEffect(fromNotification) { if (fromNotification != null) photoOpen = true }
                var photoFrom by remember { mutableStateOf(Offset.Unspecified) }
                val progress = remember { Animatable(if (photoOpen) 1f else 0f) }
                // Fotoläget fyller hela skärmen: Materials långsamma fjäder för helskärm.
                val openSpec = androidx.compose.material3.MaterialTheme.motionScheme.slowSpatialSpec<Float>()
                val closeSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                LaunchedEffect(photoOpen) {
                    // Öppnas med Materials fjäder, stängs utan svikt.
                    progress.animateTo(if (photoOpen) 1f else 0f, if (photoOpen) openSpec else closeSpec)
                }
                // Himlen pausas först när fotoläget täcker hela skärmen och har slutat gunga, och startar
                // igen så fort det stängs.
                val skyCovered by remember { derivedStateOf { photoOpen && !progress.isRunning && progress.value >= 0.99f } }
                Box(Modifier.fillMaxSize()) {
                    SkyScreen(skyViewModel, paused = skyCovered, onOpenPhoto = { from -> photoFrom = from; photoOpen = true })
                    if (photoOpen || progress.value > 0f) {
                        val photoViewModel: PhotoViewModel = viewModel(key = "photo-$language", factory = viewModelFactory { initializer { PhotoViewModel(app, language) } })
                        // Varje gång sidan öppnas börjar den på i natt (men inte när skärmen vrids).
                        var opened by rememberSaveable { mutableStateOf(false) }
                        LaunchedEffect(Unit) { if (!opened) { photoViewModel.showTonight(); opened = true } }
                        LaunchedEffect(fromNotification) {
                            fromNotification?.let { tab ->
                                photoViewModel.showTonight()
                                photoViewModel.selectTab(tab)
                                openTab.value = null
                            }
                        }
                        BackHandler(enabled = photoOpen) { photoOpen = false }
                        // Sidan växer fram ur fotoknappen.
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                val p = progress.value
                                alpha = (p * 1.6f).coerceIn(0f, 1f)
                                scaleX = 0.9f + 0.1f * p
                                scaleY = 0.9f + 0.1f * p
                                transformOrigin = if (photoFrom.isSpecified && size.width > 0f) {
                                    TransformOrigin(photoFrom.x / size.width, photoFrom.y / size.height)
                                } else {
                                    TransformOrigin(0.15f, 0.95f)
                                }
                                // Hörnen går från temats största (extraLarge, 28 dp) till raka när sidan fyller skärmen.
                                shape = RoundedCornerShape(28.dp * (1f - p).coerceIn(0f, 1f))
                                clip = p < 1f
                            },
                        ) {
                            PhotoScreen(photoViewModel, onClose = { photoOpen = false }, onShowOnSky = { id -> skyViewModel.showOnSky(id); photoOpen = false },
                                onShowPass = { millis -> skyViewModel.showIssAt(millis); photoOpen = false },
                            )
                        }
                    }
                }
            }
        }
    }
}
