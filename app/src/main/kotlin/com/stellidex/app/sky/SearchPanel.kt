package com.stellidex.app.sky

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress
import com.stellidex.astro.SolarBody
import com.stellidex.catalog.PlaceIndex

/** Något man kan söka fram, med den färg namnet har på himlen. */
class SearchTarget(val label: SkyLabel, val color: Color)

/**
 * Sökpanelens innehåll: ett litet sökfält överst (närmast knappen) med några få förslag under.
 *
 * Tomt fält: populära mål (månen och de ljusaste planeterna). Medan man skriver byts förslagen
 * mot de bästa träffarna bland allt som går att trycka på – solsystemet, namngivna stjärnor,
 * stjärnbilder och Andromedagalaxen. Ett tryck (eller Sök på tangentbordet) väljer, och en pil
 * på himlen visar sedan åt vilket håll man ska vända telefonen.
 */
@Composable
fun ColumnScope.SearchPanelContent(
    targets: List<SearchTarget>,
    popular: List<SearchTarget>,
    onPick: (SkyObject) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // Jämförbar text: små bokstäver utan accenter, så att "manen" hittar Månen.
    val normalized = remember(targets) { targets.map { PlaceIndex.normalizeForSearch(it.label.text) } }
    val wanted = PlaceIndex.normalizeForSearch(query)
    val shown = if (wanted.isEmpty()) {
        popular
    } else {
        // Början av namnet först, sedan början av ett ord i namnet ("Lilla björnen" på "björn").
        targets.indices
            .mapNotNull { i ->
                val name = normalized[i]
                when {
                    name.startsWith(wanted) -> i to 0
                    name.split(' ', '-').any { it.startsWith(wanted) } -> i to 1
                    else -> null
                }
            }
            .sortedBy { it.second }
            .take(4)
            .map { targets[it.first] }
    }

    // Sökfältet: en nedsänkt gelé-yta. Tangentbordet kommer direkt när panelen öppnas.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(48.dp)
            .jelly(CircleShape, top = androidx.compose.ui.graphics.lerp(SkyColors.Dusk, SkyColors.JellyBottom, 0.5f), bottom = SkyColors.JellyBottom, recessed = true)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = SkyColors.Muted, modifier = Modifier.size(20.dp))
        Box(Modifier.padding(start = 10.dp).weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.search_hint), fontFamily = Nunito, fontSize = 16.sp, color = SkyColors.Muted)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(600), color = SkyColors.OnSurface),
                cursorBrush = SolidColor(SkyColors.Aurora),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { shown.firstOrNull()?.let { onPick(it.label.obj) } }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (shown.isEmpty()) {
            Text(
                stringResource(R.string.search_no_match),
                fontFamily = Nunito,
                fontSize = 15.sp,
                fontWeight = FontWeight(600),
                color = SkyColors.Muted,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
        shown.forEach { target -> TargetChip(target.label.text, target.color) { onPick(target.label.obj) } }
    }
}

/** De populära förslagen när fältet är tomt: månen och de planeter folk oftast letar efter. */
fun popularTargets(targets: List<SearchTarget>): List<SearchTarget> {
    val iss = targets.firstOrNull { (it.label.obj as? SkyObject.Satellite)?.noradId == ISS_NORAD_ID }
    val wanted = listOf(SolarBody.MOON, SolarBody.JUPITER, SolarBody.SATURN, SolarBody.VENUS)
    val bodies = wanted.mapNotNull { body -> targets.firstOrNull { (it.label.obj as? SkyObject.Body)?.body == body } }
    return (listOfNotNull(iss) + bodies).take(4)
}

/** Ett litet gelé-piller med objektets namn, i samma färg som namnet har på himlen. */
@Composable
private fun TargetChip(text: String, color: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Text(
        text,
        fontFamily = Nunito,
        fontSize = 15.sp,
        fontWeight = FontWeight(700),
        color = color,
        maxLines = 1,
        modifier = Modifier
            .jellyPress(interaction)
            .jelly(CircleShape, elevation = 3.dp, sheen = false)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
