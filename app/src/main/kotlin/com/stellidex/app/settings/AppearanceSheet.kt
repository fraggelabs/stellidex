package com.stellidex.app.settings

import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.heightIn
import com.stellidex.app.ui.ListGroup
import com.stellidex.app.ui.Spacing
import com.stellidex.app.ui.StellidexSheet
import com.stellidex.app.ui.SwitchRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
 * Utseende: färgteman och appikon. Varje tema visas som en liten bit himmel i sina egna färger.
 */
@Composable
fun AppearanceSheet(
    visible: Boolean,
    themeId: String,
    iconId: String,
    onTheme: (String) -> Unit,
    onIcon: (String) -> Unit,
    onClose: () -> Unit,
    dynamicColor: Boolean = false,
    onDynamicColor: (Boolean) -> Unit = {},
) {
    StellidexSheet(visible, onDismissRequest = onClose) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.appearance_title), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        }
        Text(
            stringResource(R.string.appearance_intro),
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
        )

        // Telefonens färger i stället för temats.
        ListGroup(count = 1, modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m)) { shapes ->
            SwitchRow(
                R.drawable.ic_palette,
                stringResource(R.string.appearance_dynamic),
                dynamicColor,
                shapes(0),
                supporting = stringResource(R.string.appearance_dynamic_summary),
            ) { onDynamicColor(it) }
        }

        Title(stringResource(R.string.appearance_themes))
        Grid(SkyThemes.ALL, columns = 2) { theme ->
            ThemeCard(theme, selected = theme.id == themeId) {
                onTheme(theme.id)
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
            IconTile(icon, selected = icon.id == iconId) {
                onIcon(icon.id)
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

/**
 * Ett tema som en miniatyr av appen: temats himmel med en stjärnbild och en planet, och ovanpå
 * himlens knappar i temats färger (kompassen i accentfärgen, de runda knapparna i den tonade färgen,
 * verktygsraden i ytans färg med temats tre färger). Så syns det att temat färgar mer än himlen.
 */
@Composable
private fun ThemeCard(theme: SkyTheme, selected: Boolean, onClick: () -> Unit) {
    val ui = theme.scheme
    androidx.compose.material3.OutlinedCard(
        onClick = onClick,
        // Ett val bland flera: TalkBack säger vilket tema som är valt.
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected; role = Role.RadioButton },
        border = androidx.compose.foundation.BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.25f)) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.verticalGradient(listOf(theme.zenith, theme.horizon)))
                // Karlavagnen i temats linjefärg, stjärnorna i stjärnfärgen, mitt på himlen.
                val pts = listOf(0.14f to 0.42f, 0.29f to 0.37f, 0.42f to 0.44f, 0.56f to 0.49f, 0.60f to 0.68f, 0.82f to 0.65f, 0.78f to 0.47f)
                val p = pts.map { Offset(it.first * w, it.second * h) }
                val line = theme.constellation.copy(alpha = 0.6f)
                for (i in 0 until 6) drawLine(line, p[i], p[i + 1], strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(line, p[6], p[3], strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
                p.forEach { drawCircle(theme.star, 2.dp.toPx(), it) }
                // En planet, och i de färgkodade temana en galax, en nebulosa och en stjärnhop.
                drawCircle(theme.wanderer, 3.5.dp.toPx(), Offset(w * 0.24f, h * 0.66f))
                if (theme.colorCoded) {
                    drawCircle(theme.galaxy, 2.8.dp.toPx(), Offset(w * 0.40f, h * 0.60f))
                    drawCircle(theme.nebula, 2.8.dp.toPx(), Offset(w * 0.70f, h * 0.34f))
                    drawCircle(theme.cluster, 2.8.dp.toPx(), Offset(w * 0.90f, h * 0.56f))
                }
                // Himlens knappar i temats gränssnittsfärger.
                val m = w * 0.06f
                val bh = w * 0.11f
                // Kompassen: en kapsel i accentfärgen, med en prick i färgen på accenten.
                drawRoundRect(ui.primary, Offset(m, m), Size(w * 0.30f, bh), CornerRadius(bh / 2))
                drawCircle(ui.onPrimary, bh * 0.22f, Offset(m + bh / 2, m + bh / 2))
                // Tiden och sökningen: runda, tonade knappar.
                val r = bh / 2
                for (cx in listOf(w - m - r, w - m - 3.3f * r)) {
                    drawCircle(ui.secondaryContainer, r, Offset(cx, m + r))
                    drawCircle(ui.onSecondaryContainer, r * 0.32f, Offset(cx, m + r))
                }
                // Verktygsraden längst ner, i ytans färg, med temats tre färger (accent, sekundär och
                // tertiär) där appen har sina tre knappar.
                val tw = w * 0.42f
                val th = w * 0.13f
                val top = h - m - th
                drawRoundRect(ui.surfaceContainer, Offset((w - tw) / 2, top), Size(tw, th), CornerRadius(th / 2))
                listOf(ui.primary, ui.secondary, ui.tertiary).forEachIndexed { i, color ->
                    drawCircle(color, th * 0.2f, Offset(w / 2 + (i - 1) * tw * 0.27f, top + th / 2))
                }
            }
        }
        // Namnet på temats egen yta, med temats text- och accentfärg.
        Box(
            Modifier
                .fillMaxWidth()
                .background(ui.surfaceContainer)
                .heightIn(min = 40.dp)
                .padding(horizontal = Spacing.m, vertical = Spacing.s),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(stringResource(theme.nameRes), style = MaterialTheme.typography.labelLarge, color = if (selected) ui.primary else ui.onSurface, maxLines = 1)
        }
    }
}

/** En appikon: samma rundade form som på hemskärmen, med ikonens eget motiv. */
@Composable
private fun IconTile(icon: AppIcon, selected: Boolean, onClick: () -> Unit) {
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
            Canvas(Modifier.matchParentSize()) { drawRect(Brush.verticalGradient(listOf(icon.top, icon.bottom))) }
            // Ikonens eget förgrundslager. Hemskärmen visar den mittersta delen (72 av 108), därav
            // förstoringen.
            androidx.compose.foundation.Image(
                painterResource(icon.foreground),
                contentDescription = null,
                modifier = Modifier.matchParentSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
            )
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
