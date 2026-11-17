package com.stellidex.app.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SegmentedButton
import com.stellidex.app.ui.ListGroup
import com.stellidex.app.ui.Spacing
import com.stellidex.app.ui.StellidexSheet
import com.stellidex.app.ui.SwitchRow
import com.stellidex.data.ThemeMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.ui.AppIcon
import com.stellidex.app.ui.AppIcons
import com.stellidex.app.ui.SkyTheme
import com.stellidex.app.ui.SkyThemes
import com.stellidex.app.ui.ThemeState

/**
 * Utseende: färgteman och appikon. Varje tema visas som en liten bit himmel i sina egna färger. Ett
 * låst tema går att prova – hela appen byter färg medan arket är öppet – och försvinner när man
 * stänger, om man inte låser upp Premium.
 */
@Composable
fun AppearanceSheet(
    visible: Boolean,
    themeId: String,
    iconId: String,
    premium: Boolean,
    onTheme: (String) -> Unit,
    onIcon: (String) -> Unit,
    onPremium: () -> Unit,
    onClose: () -> Unit,
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    onThemeMode: (ThemeMode) -> Unit = {},
    onDynamicColor: (Boolean) -> Unit = {},
    lightBehindStatusBar: Boolean = false,
) {
    // Ett tema som provas släpps hur arket än stängs: krysset, nedåtdrag, scrimmen eller bakåt.
    val close = { ThemeState.preview = null; onClose() }
    StellidexSheet(visible, onDismissRequest = close, lightBehindStatusBar = lightBehindStatusBar) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.appearance_title), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = close) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        }
        Text(
            stringResource(R.string.appearance_intro),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
        )

        // Gränssnittets tema: mörkt (standard), ljust eller som telefonen, och telefonens färger.
        Title(stringResource(R.string.appearance_mode))
        val modes = listOf(
            ThemeMode.DARK to stringResource(R.string.appearance_mode_dark),
            ThemeMode.LIGHT to stringResource(R.string.appearance_mode_light),
            ThemeMode.SYSTEM to stringResource(R.string.appearance_mode_system),
        )
        androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.padding(horizontal = Spacing.l).fillMaxWidth()) {
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = themeMode == mode,
                    onClick = { onThemeMode(mode) },
                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                    label = { Text(label, maxLines = 1) },
                )
            }
        }
        ListGroup(count = 1, modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m)) { shapes ->
            SwitchRow(
                R.drawable.ic_palette,
                stringResource(R.string.appearance_dynamic),
                dynamicColor,
                shapes(0),
                supporting = stringResource(R.string.appearance_dynamic_summary),
            ) { onDynamicColor(it) }
        }

        // Premium står kvar på samma plats hela tiden, så att inget hoppar när man provar ett låst tema;
        // bara texten byter till det tema man provar.
        val trying = ThemeState.preview
        if (!premium) PremiumCard(trying?.let { SkyThemes.byId(it) }, onPremium)

        Title(stringResource(R.string.appearance_themes))
        Grid(SkyThemes.ALL, columns = 2) { theme ->
            val locked = !theme.free && !premium
            val selected = if (trying != null) theme.id == trying else theme.id == themeId
            ThemeCard(theme, selected = selected, locked = locked) {
                if (locked) {
                    // Ett låst tema provas; ett nytt tryck på samma tema låter det vara valt.
                    ThemeState.preview = theme.id
                } else {
                    ThemeState.preview = null
                    onTheme(theme.id)
                }
            }
        }
        if (ThemeState.current.colorCoded) {
            Text(
                stringResource(R.string.appearance_legend),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = Spacing.m),
            )
        }

        Title(stringResource(R.string.appearance_icons))
        Text(
            stringResource(R.string.appearance_icons_hint),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
        )
        Grid(AppIcons.ALL, columns = 4) { icon ->
            val locked = !icon.free && !premium
            IconTile(icon, selected = icon.id == iconId, locked = locked) {
                if (locked) onPremium() else onIcon(icon.id)
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** Ett rutnät utan rullning i sidled: korten bryts till nya rader. */
@Composable
private fun <T> Grid(items: List<T>, columns: Int, cell: @Composable (T) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Ett tema som en liten bit himmel: temats natt, en stjärnbild och en planet. */
@Composable
private fun ThemeCard(theme: SkyTheme, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedCard(
        onClick = onClick,
        // Ett val bland flera: TalkBack säger vilket tema som är valt.
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected; role = Role.RadioButton },
        border = androidx.compose.foundation.BorderStroke(if (selected) 3.dp else 1.dp, if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.5f)) {
            Canvas(Modifier.matchParentSize()) {
                drawRect(Brush.verticalGradient(listOf(theme.zenith, theme.horizon)))
                // Karlavagnen i temats linjefärg, stjärnorna i stjärnfärgen.
                val pts = listOf(0.14f to 0.34f, 0.30f to 0.28f, 0.44f to 0.36f, 0.58f to 0.42f, 0.62f to 0.66f, 0.84f to 0.62f, 0.80f to 0.40f)
                val p = pts.map { Offset(it.first * size.width, it.second * size.height) }
                val line = theme.constellation.copy(alpha = 0.6f)
                for (i in 0 until 6) drawLine(line, p[i], p[i + 1], strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(line, p[6], p[3], strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
                p.forEach { drawCircle(theme.star, 2.2.dp.toPx(), it) }
                // En planet, och i den färgkodade himlen en galax och en nebulosa.
                drawCircle(theme.wanderer, 4.dp.toPx(), Offset(size.width * 0.24f, size.height * 0.70f))
                if (theme.colorCoded) {
                    drawCircle(theme.galaxy, 3.dp.toPx(), Offset(size.width * 0.42f, size.height * 0.80f))
                    drawCircle(theme.nebula, 3.dp.toPx(), Offset(size.width * 0.70f, size.height * 0.20f))
                    drawCircle(theme.cluster, 3.dp.toPx(), Offset(size.width * 0.90f, size.height * 0.84f))
                }
            }
            if (locked) {
                Icon(
                    painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.appearance_locked),
                    // På temats egen himmel: i temats stjärnfärg.
                    tint = theme.star,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(18.dp),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(horizontal = Spacing.m, vertical = Spacing.s),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(stringResource(theme.nameRes), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else androidx.compose.material3.MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

/** En appikon: samma rundade form som på hemskärmen, med Karlavagnen. */
@Composable
private fun IconTile(icon: AppIcon, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.material3.MaterialTheme.shapes.medium)
            .selectable(selected = selected, interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Hemskärmens rundade ikonform: temats största hörn.
        val shape = MaterialTheme.shapes.extraLarge
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .border(if (selected) 3.dp else 0.dp, if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else Color.Transparent, shape),
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawRect(Brush.verticalGradient(listOf(icon.top, icon.bottom)))
                val pts = listOf(30f to 44f, 42f to 40f, 52f to 45f, 62f to 50f, 64f to 64f, 80f to 62f, 78f to 48f)
                val p = pts.map { Offset((it.first - 18f) / 72f * size.width, (it.second - 18f) / 72f * size.height) }
                for (i in 0 until 6) drawLine(icon.stars.copy(alpha = 0.45f), p[i], p[i + 1], strokeWidth = 1.dp.toPx())
                drawLine(icon.stars.copy(alpha = 0.45f), p[6], p[3], strokeWidth = 1.dp.toPx())
                p.forEach { drawCircle(icon.stars, 2.dp.toPx(), it) }
            }
            if (locked) {
                Icon(
                    painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.appearance_locked),
                    // På ikonens egen bakgrund: i ikonens stjärnfärg.
                    tint = icon.stars,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.s).size(14.dp),
                )
            }
        }
        Text(
            stringResource(icon.nameRes),
            style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.s, bottom = Spacing.xs),
        )
    }
}

/** Premium i Utseende: vad låsen betyder, eller det tema man provar, och vägen till att få behålla det. */
@Composable
private fun PremiumCard(trying: SkyTheme?, onPremium: () -> Unit) {
    androidx.compose.material3.Card(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (trying != null) stringResource(R.string.appearance_trying, stringResource(trying.nameRes)) else stringResource(R.string.appearance_premium_title),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(if (trying != null) R.string.appearance_trying_hint else R.string.appearance_premium_hint),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                // Två rader i båda lägena, så att kortet behåller sin höjd.
                minLines = 2,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            PremiumButton(Modifier.padding(top = 12.dp), onPremium)
        }
    }
}

/** Knappen till Premium: Materials fyllda knapp. */
@Composable
internal fun PremiumButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Button(onClick = onClick, modifier = modifier) {
        Icon(painterResource(R.drawable.ic_star), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.premium_title), modifier = Modifier.padding(start = 8.dp))
    }
}

/**
 * Premium: vad som ingår, och köpknappen. Köpet kopplas in när Play-kontot finns; tills dess är
 * knapparna avstängda och en rad säger varför.
 */
@Composable
fun PremiumSheet(visible: Boolean, premium: Boolean, onClose: () -> Unit, lightBehindStatusBar: Boolean = false) {
    StellidexSheet(visible, onDismissRequest = onClose, lightBehindStatusBar = lightBehindStatusBar) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.premium_title), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        }
        Text(
            stringResource(R.string.premium_intro),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
        )
        Included(R.drawable.ic_camera, R.string.premium_photo, R.string.premium_photo_body)
        Included(R.drawable.ic_palette, R.string.premium_themes, R.string.premium_themes_body)
        Included(R.drawable.ic_star, R.string.premium_icons, R.string.premium_icons_body)
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            if (premium) {
                Text(stringResource(R.string.premium_unlocked), style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            } else {
                androidx.compose.material3.Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.premium_buy))
                }
                androidx.compose.material3.TextButton(onClick = {}, enabled = false, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
                    Text(stringResource(R.string.premium_restore))
                }
                Text(
                    stringResource(R.string.premium_not_yet),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Included(icon: Int, title: Int, body: Int) {
    Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Icon(painterResource(icon), contentDescription = null, tint = androidx.compose.material3.MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.xs).size(24.dp))
        Column {
            Text(stringResource(title), style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
            Text(stringResource(body), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
