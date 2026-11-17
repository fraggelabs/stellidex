package com.stellidex.app.sky

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExpandedDockedSearchBar
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import com.stellidex.app.R
import com.stellidex.app.ui.HideStatusBarInDialogWindow
import com.stellidex.app.ui.LocalNightMode
import com.stellidex.app.ui.Spacing
import com.stellidex.app.ui.nightRenderEffect
import com.stellidex.app.ui.toNight
import com.stellidex.astro.SolarBody
import com.stellidex.catalog.PlaceIndex
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Något man kan söka fram, med den färg namnet har på himlen. */
class SearchTarget(val label: SkyLabel, val color: Color)

/**
 * Sökningen: Materials sökvy. Den växer ut från en osynlig sökrad högst upp ([SkySearchAnchor]), med
 * fältet överst och tangentbordet direkt. Bakåt, pilen eller ett val fäller ihop den igen.
 *  - telefon: helskärmssökning (ExpandedFullScreenSearchBar);
 *  - [docked] (platta och annan skärm som är minst medium bred och hög): dockad sökning
 *    (ExpandedDockedSearchBar) som fälls ut under sökraden, som Material rekommenderar där.
 *
 * Tomt fält: populära mål (månen och de ljusaste planeterna). Medan man skriver byts förslagen mot
 * de bästa träffarna bland allt som går att trycka på – solsystemet, namngivna stjärnor,
 * stjärnbilder och Andromedagalaxen. Ett tryck (eller Sök på tangentbordet) väljer, och en pil på
 * himlen visar sedan åt vilket håll man ska vända telefonen.
 *
 * Sökningen öppnas i ett eget fönster, utanför himlens filtrerade lager. Därför som i arken
 * (ui/Sheets.kt), och varje pixel färgas exakt en gång: ytan och avdelaren får nattschemats färg
 * ([toNight]), medan fältet och förslagen ritas med vanliga färger genom nattfiltret.
 *
 * @param docked dockad sökning i stället för helskärm
 * @param visible om sökningen ska vara utfälld
 * @param onClosed sökningen har fällts ihop av sig själv (bakåt, pilen)
 * @param targets allt som går att söka fram; räknas bara medan sökningen syns
 */
@Composable
fun SkySearch(
    state: SearchBarState,
    docked: Boolean,
    visible: Boolean,
    onClosed: () -> Unit,
    targets: @Composable () -> List<SearchTarget>,
    onPick: (SkyObject) -> Unit,
) {
    LaunchedEffect(visible) { if (visible) state.animateToExpanded() else state.animateToCollapsed() }
    // Fälls den ihop av sig själv (bakåt, pilen) släpps den också här.
    val latestOnClosed by rememberUpdatedState(onClosed)
    LaunchedEffect(state) {
        snapshotFlow { state.targetValue }.drop(1).collect { if (it == SearchBarValue.Collapsed) latestOnClosed() }
    }
    if (!visible && state.currentValue == SearchBarValue.Collapsed) return

    val night = LocalNightMode.current
    val filter = remember(night) { nightRenderEffect(if (night) 1f else 0f) }
    val base = SearchBarDefaults.colors()
    val colors = if (night) {
        SearchBarDefaults.colors(containerColor = base.containerColor.toNight(), dividerColor = base.dividerColor.toNight())
    } else {
        base
    }
    val all = targets()
    val popular = remember(all) { popularTargets(all) }
    val normalized = remember(all) { all.map { PlaceIndex.normalizeForSearch(it.label.text) } }
    // Ett nytt, tomt fält varje gång sökningen öppnas.
    val field = rememberTextFieldState()
    val shown = matches(all, normalized, popular, field.text.toString())
    val keyboard = LocalSoftwareKeyboardController.current
    val pick = { obj: SkyObject -> keyboard?.hide(); onPick(obj) }
    val scope = rememberCoroutineScope()
    // Texten glider och växer med fältet: utan fästa pixlar, så att den rör sig jämnt i stället för
    // att hoppa en pixel i taget.
    val textStyle = MaterialTheme.typography.bodyLarge.copy(textMotion = TextMotion.Animated)

    val inputField: @Composable () -> Unit = {
            Box(Modifier.graphicsLayer { renderEffect = filter }) {
                SearchBarDefaults.InputField(
                    textFieldState = field,
                    searchBarState = state,
                    onSearch = { shown.firstOrNull()?.let { pick(it.label.obj) } },
                    textStyle = textStyle,
                    placeholder = { Text(stringResource(R.string.search_hint), style = textStyle) },
                    leadingIcon = {
                        IconButton(onClick = { scope.launch { state.animateToCollapsed() } }) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                        }
                    },
                    trailingIcon = if (field.text.isNotEmpty()) {
                        {
                            IconButton(onClick = { field.clearText() }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.search_clear))
                            }
                        }
                    } else {
                        null
                    },
                    colors = colors.inputFieldColors,
                )
            }
    }
    val results: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().graphicsLayer { renderEffect = filter }) {
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.search_no_match),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.l),
                )
            }
            shown.forEach { target ->
                ListItem(
                    headlineContent = { Text(target.label.text, maxLines = 1) },
                    leadingContent = { Icon(painterResource(R.drawable.ic_my_direction), contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { pick(target.label.obj) },
                )
            }
        }
    }
    if (docked) {
        // En popup under sökraden; den rör inte systemfälten.
        ExpandedDockedSearchBar(state = state, inputField = inputField, colors = colors, content = results)
    } else {
        ExpandedFullScreenSearchBar(state = state, inputField = inputField, colors = colors) {
            // Fönstret har ett eget statusfält: i nattläget dolt, som över himlen.
            HideStatusBarInDialogWindow(night)
            results()
        }
    }
}

/**
 * Sökningens hopfällda sökrad: osynlig, över knappraden högst upp (i full bredd på telefon, uppe till
 * höger vid dockad sökning). Sökvyn växer ut från den och fälls ihop mot den. Den utfällda sökningen tar sin bredd och höjd från den
 * hopfällda raden; med en rad i full bredd står fältet och texten still från första bildrutan, och
 * bara ytan växer nedåt (Materials övergång från sökrad till sökvy).
 *
 * Raden ligger underst, bakom himlen, så att den aldrig tar emot tryck. Själva knappen är en vanlig
 * knapp bland de andra.
 */
@Composable
fun SkySearchAnchor(state: SearchBarState, modifier: Modifier = Modifier) {
    SearchBar(
        state = state,
        inputField = { Spacer(Modifier.fillMaxWidth().height(SearchBarDefaults.InputFieldHeight)) },
        modifier = modifier.clearAndSetSemantics { },
        colors = SearchBarDefaults.colors(containerColor = Color.Transparent),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    )
}

/**
 * Förslagen: tomt fält ger de populära målen, annars de bästa träffarna. Början av namnet först,
 * sedan början av ett ord i namnet ("Lilla björnen" på "björn"). Jämförs utan accenter, så att
 * "manen" hittar Månen.
 */
private fun matches(targets: List<SearchTarget>, normalized: List<String>, popular: List<SearchTarget>, query: String): List<SearchTarget> {
    val wanted = PlaceIndex.normalizeForSearch(query)
    if (wanted.isEmpty()) return popular
    return targets.indices
        .mapNotNull { i ->
            val name = normalized[i]
            when {
                name.startsWith(wanted) -> targets[i] to 0
                name.split(' ', '-').any { it.startsWith(wanted) } -> targets[i] to 1
                else -> null
            }
        }
        .sortedBy { it.second }
        .take(MAX_MATCHES)
        .map { it.first }
}

/** Så många träffar som ryms ovanför tangentbordet på en telefon. */
private const val MAX_MATCHES = 6

/** De populära förslagen när fältet är tomt: ISS (när den syns), månen och de ljusaste planeterna. */
fun popularTargets(targets: List<SearchTarget>): List<SearchTarget> {
    val iss = targets.firstOrNull { (it.label.obj as? SkyObject.Satellite)?.noradId == ISS_NORAD_ID }
    val wanted = listOf(SolarBody.MOON, SolarBody.JUPITER, SolarBody.SATURN, SolarBody.VENUS)
    val bodies = wanted.mapNotNull { body -> targets.firstOrNull { (it.label.obj as? SkyObject.Body)?.body == body } }
    return (listOfNotNull(iss) + bodies).take(4)
}
