package com.stellidex.app.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.sky.JellyButton
import com.stellidex.app.ui.AppIcon
import com.stellidex.app.ui.AppIcons
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.SkyTheme
import com.stellidex.app.ui.SkyThemes
import com.stellidex.app.ui.ThemeState
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress

/**
 * Utseende: färgteman och appikon. Varje tema visas som en liten bit himmel i sina egna färger. Ett
 * låst tema går att prova – hela appen byter färg medan arket är öppet – och försvinner när man
 * stänger, om man inte låser upp Premium.
 */
@Composable
fun BoxScope.AppearanceSheet(
    visible: Boolean,
    topInset: Dp,
    themeId: String,
    iconId: String,
    premium: Boolean,
    onTheme: (String) -> Unit,
    onIcon: (String) -> Unit,
    onPremium: () -> Unit,
    onClose: () -> Unit,
) {
    JellySheet(visible, topInset, onClose = { ThemeState.preview = null; onClose() }) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 14.dp)) {
                Text(stringResource(R.string.appearance_title), fontFamily = Nunito, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            }
            JellyButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = { ThemeState.preview = null; onClose() }, size = 44.dp)
        }
        Text(
            stringResource(R.string.appearance_intro),
            fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )

        val trying = ThemeState.preview
        if (trying != null && !premium) TryingCard(SkyThemes.byId(trying), onPremium)

        Title(stringResource(R.string.appearance_themes))
        Grid(SkyThemes.ALL, columns = 2) { theme ->
            val locked = !theme.free && !premium
            val selected = if (trying != null) theme.id == trying else theme.id == themeId
            ThemeCard(theme, selected = selected, locked = locked) {
                if (locked) {
                    ThemeState.preview = if (ThemeState.preview == theme.id) null else theme.id
                } else {
                    ThemeState.preview = null
                    onTheme(theme.id)
                }
            }
        }
        if (ThemeState.current.colorCoded) {
            Text(
                stringResource(R.string.appearance_legend),
                fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp),
            )
        }

        Title(stringResource(R.string.appearance_icons))
        Text(
            stringResource(R.string.appearance_icons_hint),
            fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted,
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
        fontFamily = Nunito, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 6.dp),
    )
}

/** Ett rutnät utan rullning i sidled: korten bryts till nya rader. */
@Composable
private fun <T> Grid(items: List<T>, columns: Int, cell: @Composable (T) -> Unit) {
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Ett tema som en liten bit himmel: temats natt, en stjärnbild, en planet och temats gelé. */
@Composable
private fun ThemeCard(theme: SkyTheme, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SkyShapes.Panel - 6.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .jellyPress(interaction, strength = 0.4f)
            .clip(shape)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) SkyColors.Aurora else SkyColors.Divider, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick),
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
                // Temats gelé-knapp med accenten.
                val r = 9.dp.toPx()
                val c = Offset(size.width - r - 8.dp.toPx(), r + 8.dp.toPx())
                drawCircle(Brush.verticalGradient(listOf(theme.jellyTop, theme.jellyBottom), startY = c.y - r, endY = c.y + r), r, c)
                drawCircle(theme.accent, 3.5.dp.toPx(), c)
            }
            if (locked) {
                Icon(
                    painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.appearance_locked),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(18.dp),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(stringResource(theme.nameRes), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = if (selected) SkyColors.Aurora else SkyColors.OnSurface, maxLines = 1)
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
            .jellyPress(interaction, strength = 0.5f)
            .clickable(interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .border(if (selected) 2.5.dp else 0.dp, if (selected) SkyColors.Aurora else Color.Transparent, shape),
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
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(14.dp),
                )
            }
        }
        Text(
            stringResource(icon.nameRes),
            fontFamily = Nunito, fontWeight = FontWeight(700), maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            color = if (selected) SkyColors.Aurora else SkyColors.OnSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Det man provar: vad det är, och vägen till att få behålla det. */
@Composable
private fun TryingCard(theme: SkyTheme, onPremium: () -> Unit) {
    Column(
        Modifier
            .padding(start = 18.dp, end = 18.dp, top = 16.dp)
            .fillMaxWidth()
            .jelly(RoundedCornerShape(SkyShapes.Panel), elevation = 12.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(stringResource(R.string.appearance_trying, stringResource(theme.nameRes)), fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
        Text(stringResource(R.string.appearance_trying_hint), fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted, modifier = Modifier.padding(top = 2.dp))
        PremiumButton(Modifier.padding(top = 12.dp), onPremium)
    }
}

/** Mint gelé-knapp: "Stellidex Premium". */
@Composable
internal fun PremiumButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .height(46.dp)
            .jellyPress(interaction)
            .jelly(RoundedCornerShape(23.dp), top = SkyColors.AuroraTop, bottom = SkyColors.Aurora, elevation = 6.dp, sheen = false)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_star), contentDescription = null, tint = SkyColors.OnAurora, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.premium_title), fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.OnAurora)
    }
}

/**
 * Premium: vad som ingår, och köpknappen. Köpet kopplas in när Play-kontot finns; tills dess är
 * knapparna avstängda och en rad säger varför.
 */
@Composable
fun BoxScope.PremiumSheet(visible: Boolean, topInset: Dp, premium: Boolean, onClose: () -> Unit) {
    JellySheet(visible, topInset, onClose) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.Top) {
            Text(
                stringResource(R.string.premium_title),
                fontFamily = Nunito, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface,
                modifier = Modifier.weight(1f).padding(top = 14.dp),
            )
            JellyButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = onClose, size = 44.dp)
        }
        Text(
            stringResource(R.string.premium_intro),
            fontFamily = Nunito, fontSize = 16.sp, lineHeight = 24.sp, color = SkyColors.OnSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
        )
        Included(R.drawable.ic_camera, R.string.premium_photo, R.string.premium_photo_body)
        Included(R.drawable.ic_palette, R.string.premium_themes, R.string.premium_themes_body)
        Included(R.drawable.ic_star, R.string.premium_icons, R.string.premium_icons_body)
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
            if (premium) {
                Text(stringResource(R.string.premium_unlocked), fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(800), color = SkyColors.Aurora)
            } else {
                Box(Modifier.fillMaxWidth().height(52.dp).jelly(RoundedCornerShape(26.dp), top = SkyColors.AuroraTop.copy(alpha = 0.5f), bottom = SkyColors.Aurora.copy(alpha = 0.5f), elevation = 2.dp, sheen = false), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.premium_buy), fontFamily = Nunito, fontSize = 17.sp, fontWeight = FontWeight(800), color = SkyColors.OnAurora.copy(alpha = 0.7f))
                }
                Text(
                    stringResource(R.string.premium_restore),
                    fontFamily = Nunito, fontSize = 15.sp, fontWeight = FontWeight(800), color = SkyColors.Muted,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp),
                )
                Text(
                    stringResource(R.string.premium_not_yet),
                    fontFamily = Nunito, fontSize = 14.sp, lineHeight = 20.sp, color = SkyColors.Muted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Included(icon: Int, title: Int, body: Int) {
    Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(painterResource(icon), contentDescription = null, tint = SkyColors.Aurora, modifier = Modifier.padding(top = 2.dp).size(24.dp))
        Column {
            Text(stringResource(title), fontFamily = Nunito, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            Text(stringResource(body), fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = SkyColors.OnSurfaceVariant)
        }
    }
}
