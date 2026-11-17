package com.stellidex.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Materials modala bottenark, med nattläget rätt.
 *
 * Arket öppnas i ett eget fönster, utanför himlens filtrerade lager. Därför gäller nattläget här på
 * två sätt, och varje pixel färgas exakt en gång (se NightMode.kt):
 *  - arkets yta, scrim och handtag ritas med det nattröda schemat ([toNight]);
 *  - innehållet ritas med vanliga färger i ett lager med nattfiltret ([nightRenderEffect]), så att
 *    även himmelsfärger i innehållet blir röda. Innehållet har ingen egen bakgrund, så arkets yta
 *    under det filtreras aldrig.
 *
 * Allt annat är Materials eget: animationer, drag och tryck på handtaget, scrim, förutsägande bakåt,
 * maxbredd och insets.
 *
 * Arket visas medan [visible] gäller. När appen själv stänger det (en stängknapp, ett val, kompassen
 * som blivit kalibrerad) glider det ner med Materials animation innan det tas bort.
 */
@Composable
fun StellidexSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    /** Det som syns bakom statusfältet är ljust (en ljus sida, inte himlen): då mörka ikoner. */
    lightBehindStatusBar: Boolean = false,
    /** Står still överst medan resten rullar (rubrik och stängknapp), eller null. */
    header: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    // Arket finns kvar medan det glider ner, och tas bort först när det är dolt.
    var shown by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            // Öppnas det igen medan det höll på att glida ner: tillbaka upp.
            if (shown) sheetState.show() else shown = true
        } else if (shown) {
            sheetState.hide()
            shown = false
        }
    }
    if (!shown) return
    SheetWindow(sheetState, onDismissRequest, lightBehindStatusBar, header, content)
}

@Composable
private fun SheetWindow(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    lightBehindStatusBar: Boolean,
    header: (@Composable ColumnScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val night = LocalNightMode.current
    val scheme = MaterialTheme.colorScheme
    val windowScheme = remember(scheme, night) { if (night) scheme.toNight() else scheme }
    val filter = remember(night) { nightRenderEffect(if (night) 1f else 0f) }
    // Arkfönstret (yta, scrim, handtag) med det schema som gäller utanför filtret.
    MaterialExpressiveTheme(
        colorScheme = windowScheme,
        motionScheme = MaterialTheme.motionScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            containerColor = windowScheme.sheetContainer(LocalDarkTheme.current),
            contentColor = windowScheme.onSurface,
            scrimColor = BottomSheetDefaults.ScrimColor,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            // Systemfältens ikoner i arkets fönster: ljusa mot himlen, mörka mot en ljus sida; navigeringsfältet ligger på arket.
            properties = androidx.compose.material3.ModalBottomSheetProperties(
                isAppearanceLightStatusBars = lightBehindStatusBar && !night,
                isAppearanceLightNavigationBars = !LocalDarkTheme.current,
            ),
        ) {
            // Arket har ett eget fönster: i nattläget ska statusfältet vara dolt även där, som över
            // himlen (inget ljus från klockan och batteriet).
            HideStatusBarInDialogWindow(night)
            // Innehållet med vanliga färger, genom filtret.
            MaterialExpressiveTheme(
                colorScheme = scheme,
                motionScheme = MaterialTheme.motionScheme,
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes,
            ) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalInSheet provides true) {
                    Column(Modifier.fillMaxWidth().graphicsLayer { renderEffect = filter }) {
                        header?.invoke(this)
                        // Rullbart när innehållet inte ryms (liggande läge, stor text, tangentbordet); arket
                        // drar ihop sig först när innehållet är rullat till toppen (Materials nästlade rullning).
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            content()
                            Spacer(Modifier.height(Spacing.xl))
                        }
                    }
                }
            }
        }
    }
}

/** Om innehållet ligger i ett ark ([StellidexSheet]). */
val LocalInSheet = staticCompositionLocalOf { false }

/**
 * Arkets yta. I mörkt tema ett steg ljusare än Materials standard (surfaceContainerLow), samma som
 * dialogrutornas: annars får en sida med rader i surfaceContainerHigh under scrimmen exakt arkets
 * färg, och arkets överkant försvinner. I ljust tema standarden, som redan syns tydligt.
 */
fun ColorScheme.sheetContainer(dark: Boolean): Color = if (dark) surfaceContainerHigh else surfaceContainerLow

/** Ytan som innehållet just nu ligger på: arkets yta i ett ark, annars sidans. */
@Composable
fun currentBackground(): Color =
    if (LocalInSheet.current) MaterialTheme.colorScheme.sheetContainer(LocalDarkTheme.current) else MaterialTheme.colorScheme.surface

/** Rader, fält och kort: ett steg över ytan de ligger på (på en sida surfaceContainerHigh). */
@Composable
fun raisedContainer(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (LocalInSheet.current && LocalDarkTheme.current) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh
}

/** Materials sökfältsfärger, med behållaren ett steg över ytan fältet ligger på. */
@Composable
fun searchFieldColors() = androidx.compose.material3.SearchBarDefaults.inputFieldColors(
    focusedContainerColor = raisedContainer(),
    unfocusedContainerColor = raisedContainer(),
)

/**
 * Döljer statusfältet i ett eget dialogfönster (ett ark, helskärmssökningen) medan [hide] gäller, och
 * visar det igen efteråt.
 */
@Composable
fun HideStatusBarInDialogWindow(hide: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, hide) {
        // Fönstret: närmaste förälder som har ett eget dialogfönster.
        var parent = view.parent
        while (parent != null && parent !is DialogWindowProvider) parent = parent.parent
        val window = (parent as? DialogWindowProvider)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        if (hide && bars != null) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.statusBars())
        }
        onDispose { if (hide) bars?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}
