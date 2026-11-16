package com.stellidex.app.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import com.stellidex.app.R
import com.stellidex.app.sky.JellyButton
import com.stellidex.app.ui.Nunito
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyMotion
import com.stellidex.app.ui.SkyShapes
import com.stellidex.app.ui.jelly
import com.stellidex.app.ui.jellyPress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Om Stellidex: var himlen kommer ifrån, vad appen gör med ens uppgifter och licenstexterna.
 *
 * Ett gelé-ark som glider upp över himlen (himlen anas överst), inte en egen sida – man lämnar
 * aldrig himlen. Varje källa står bredvid ikonen och färgen för det den ritar, som en
 * teckenförklaring till himlen: stjärnorna i stjärnvitt, planeterna i guld, satelliterna i isblått.
 */
@Composable
fun BoxScope.AboutSheet(
    visible: Boolean,
    topInset: androidx.compose.ui.unit.Dp,
    onClose: () -> Unit,
    premium: Boolean = false,
    onTestPremium: (Boolean) -> Unit = {},
) {
    JellySheet(visible, topInset, onClose) {
        AboutContent(onClose, premium, onTestPremium)
    }
}

/**
 * Ett gelé-ark över himlen: glider upp med svikt, mörkar himlen bakom (ett tryck där stänger), och
 * går att dra ner för att stänga – från handtaget eller från innehållet när det är rullat till toppen.
 */
@Composable
fun BoxScope.JellySheet(
    visible: Boolean,
    topInset: androidx.compose.ui.unit.Dp,
    onClose: () -> Unit,
    /** Står still överst medan innehållet rullar (rubrik och stängknapp), eller null. */
    header: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            shown = true
            progress.animateTo(1f, SkyMotion.pop())
        } else {
            progress.animateTo(0f, SkyMotion.popClose())
            shown = false
        }
    }
    BackHandler(enabled = visible, onBack = onClose)
    // Dra arket nedåt för att stänga: från handtaget, eller från innehållet när det är rullat till toppen.
    var dragPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) { if (visible) dragPx = 0f }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val closeDistance = with(density) { CLOSE_DRAG.toPx() }
    fun release(velocity: Float) {
        if (dragPx <= 0f) return
        if (dragPx > closeDistance || velocity > CLOSE_VELOCITY) {
            onClose()
        } else {
            scope.launch { animate(dragPx, 0f, animationSpec = SkyMotion.bouncy()) { v, _ -> dragPx = v } }
        }
    }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Uppåt medan arket är neddraget: arket först tillbaka, sedan rullar innehållet.
                if (available.y < 0f && dragPx > 0f) {
                    val used = maxOf(available.y, -dragPx)
                    dragPx += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Nedåt när innehållet redan är högst upp: arket följer fingret.
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    dragPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragPx > 0f) {
                    release(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    if (!shown) return

    val screenHeight = LocalWindowInfo.current.containerSize.height.toFloat()
    // Mörkare himmel bakom; ett tryck där stänger.
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) * (1f - dragPx / screenHeight.coerceAtLeast(1f)).coerceIn(0f, 1f) }
            .background(SkyColors.Shadow.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    )
    val shape = RoundedCornerShape(topStart = SkyShapes.Sheet, topEnd = SkyShapes.Sheet)
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(top = topInset + 24.dp)
            .imePadding()
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .fillMaxHeight()
            .graphicsLayer { translationY = (1f - progress.value) * screenHeight + dragPx }
            .jelly(shape, elevation = 24.dp)
            .clip(shape)
            // Tryck på arket ska inte nå himlen under som stänger.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            // Handtaget: visar att arket går att dra ner. Ritas ovanpå och står still när texten rullar,
            // så att det inte trycker ner rubriken och stängknappen.
            .drawWithContent {
                drawContent()
                val w = 40.dp.toPx()
                val h = 5.dp.toPx()
                drawRoundRect(
                    SkyColors.Muted.copy(alpha = 0.6f),
                    topLeft = Offset((size.width - w) / 2f, 10.dp.toPx()),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(h / 2f),
                )
            }
    ) {
        header?.invoke(this)
        Column(Modifier.weight(1f).nestedScroll(connection).verticalScroll(rememberScrollState())) {
            content()
            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.AboutContent(onClose: () -> Unit, premium: Boolean, onTestPremium: (Boolean) -> Unit) {
        Header(onClose, premium, onTestPremium)
        Section(stringResource(R.string.about_sources))
        Source(R.drawable.ic_star, SkyColors.Star, R.string.about_stars, R.string.about_stars_body, "CC BY-NC 3.0 IGO" to "https://creativecommons.org/licenses/by-nc/3.0/igo/")
        Source(R.drawable.ic_constellation, SkyColors.Constellation, R.string.about_lines, R.string.about_lines_body, "CC BY-SA" to "https://stellarium.org/")
        Source(R.drawable.ic_label, SkyColors.OnSurfaceVariant, R.string.about_names, R.string.about_names_body)
        Source(R.drawable.ic_planet, SkyColors.Wanderer, R.string.about_bodies, R.string.about_bodies_body, "Solar System Scope, CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/")
        Source(R.drawable.ic_satellite, SkyColors.Satellite, R.string.about_satellites, R.string.about_satellites_body)
        Source(R.drawable.ic_location, SkyColors.Aurora, R.string.about_places, R.string.about_places_body, "GeoNames, CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/")
        Source(R.drawable.ic_galaxy, SkyColors.Star, R.string.about_milky_way, R.string.about_milky_way_body, "ESA, Gaia DPAC" to "https://www.cosmos.esa.int/web/gaia-users/license")
        Source(R.drawable.ic_nebula, SkyColors.Aurora, R.string.about_messier, R.string.about_messier_body)
        Source(R.drawable.ic_camera, SkyColors.Aurora, R.string.about_clouds, R.string.about_clouds_body, "SMHI, CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/")

        Section(stringResource(R.string.about_privacy))
        Paragraph(stringResource(R.string.about_privacy_location))
        Paragraph(stringResource(R.string.about_privacy_network))
        Paragraph(stringResource(R.string.about_privacy_none))

        Section(stringResource(R.string.about_licenses))
        Paragraph(stringResource(R.string.about_licenses_body))
        Spacer(Modifier.height(6.dp))
        LicenseText(stringResource(R.string.about_license_apache), "Apache License 2.0", "licenses/apache-2.0.txt")
        LicenseText(stringResource(R.string.about_license_mit), "MIT License", "licenses/mit-astronomy-engine.txt")
        LicenseText(stringResource(R.string.about_license_ofl), "SIL Open Font License 1.1", "licenses/ofl-nunito.txt")
}

/**
 * Rubriken. Testbrytaren för Premium (tills Play Billing finns): tryck sju gånger på versionen.
 * Ska bort eller bindas till testbyggen före publicering.
 */
@Composable
private fun Header(onClose: () -> Unit, premium: Boolean, onTestPremium: (Boolean) -> Unit) {
    var taps by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).padding(top = 14.dp)) {
            Text("Stellidex", fontFamily = Nunito, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            val testOn = stringResource(R.string.premium_test_on)
            val testOff = stringResource(R.string.premium_test_off)
            Text(
                stringResource(R.string.about_version, version), fontFamily = Nunito, fontSize = 14.sp, fontWeight = FontWeight(700), color = SkyColors.Muted,
                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    taps++
                    if (taps >= 7) {
                        taps = 0
                        onTestPremium(!premium)
                        android.widget.Toast.makeText(context, if (!premium) testOn else testOff, android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
        JellyButton(R.drawable.ic_close, stringResource(R.string.action_close), onClick = onClose, size = 44.dp)
    }
    Text(
        stringResource(R.string.about_tagline),
        fontFamily = Nunito,
        fontSize = 17.sp,
        lineHeight = 25.sp,
        color = SkyColors.OnSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp),
    )
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        fontFamily = Nunito,
        fontSize = 21.sp,
        fontWeight = FontWeight(800),
        color = SkyColors.OnSurface,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 6.dp),
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text,
        fontFamily = Nunito,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = SkyColors.OnSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 5.dp),
    )
}

/** En källa: ikonen i färgen den har på himlen, namnet, vad den ger och (om den har en) licensen som länk. */
@Composable
private fun Source(icon: Int, tint: Color, title: Int, body: Int, link: Pair<String, String>? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 24.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.padding(top = 1.dp).size(32.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), fontFamily = Nunito, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
            Text(stringResource(body), fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = SkyColors.OnSurfaceVariant)
            if (link != null) FlowRow(Modifier.padding(top = 8.dp)) { LinkChip(link.first, link.second) }
        }
    }
}

@Composable
private fun LinkChip(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SkyShapes.Chip)
    Text(
        label,
        fontFamily = Nunito,
        fontSize = 13.sp,
        fontWeight = FontWeight(700),
        color = SkyColors.OnChip,
        modifier = Modifier
            .jellyPress(interaction)
            .clip(shape)
            .jelly(shape, top = SkyColors.Chip, bottom = SkyColors.Chip, elevation = 0.dp, sheen = false)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { runCatching { uriHandler.openUri(url) } }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** En licenstext som fälls ut på plats när man trycker på raden. */
@Composable
private fun LicenseText(usedBy: String, name: String, asset: String) {
    val context = LocalContext.current
    var open by rememberSaveable(asset) { mutableStateOf(false) }
    var text by remember(asset) { mutableStateOf<String?>(null) }
    LaunchedEffect(open) {
        if (open && text == null) {
            text = withContext(Dispatchers.IO) { runCatching { context.assets.open(asset).bufferedReader().use { reflow(it.readText()) } }.getOrNull() }
        }
    }
    val turn by animateFloatAsState(if (open) 180f else 0f, SkyMotion.bouncy(), label = "pil")
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(SkyShapes.Inner)
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .jellyPress(interaction, strength = 0.3f)
            .jelly(shape, top = SkyColors.JellyInnerTop, bottom = SkyColors.JellyInnerBottom, elevation = 0.dp, sheen = false)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { open = !open },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight(800), color = SkyColors.OnSurface)
                Text(usedBy, fontFamily = Nunito, fontSize = 14.sp, lineHeight = 19.sp, color = SkyColors.Muted)
            }
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = null,
                tint = SkyColors.OnSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(-90f + turn),
            )
        }
        AnimatedVisibility(visible = open && text != null, enter = expandVertically(SkyMotion.settle()) + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                text.orEmpty().trim(),
                fontFamily = Nunito,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SkyColors.OnSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

/**
 * Licensfilerna har fasta radbrytningar för 80 tecken. På en smal skärm ger det taggiga rader, så
 * styckena får flyta: enkla radbrytningar blir mellanslag, tomma rader (styckesgränser) behålls.
 */
private fun reflow(text: String): String =
    text.replace("\r\n", "\n")
        .split(Regex("\n[ \t]*\n"))
        .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.replace(Regex(" {2,}"), " ").trim() }
        .trim()

/** Så långt (eller så snabbt, px/s) man drar ner arket för att det ska stängas. */
private val CLOSE_DRAG = 120.dp
private const val CLOSE_VELOCITY = 1800f
