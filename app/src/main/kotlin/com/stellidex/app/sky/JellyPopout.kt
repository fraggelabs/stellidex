package com.stellidex.app.sky

import android.graphics.RuntimeShader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyMotion
import kotlin.math.roundToInt

/**
 * Åt vilket håll panelen fälls ut från knappen. Panelen ligger i linje med knappens ytterkant
 * (den som vetter mot skärmkanten), så att det blir lika mycket luft på båda sidor om den.
 */
enum class PopoutDirection {
    /**
     * Nedåt ur en hörnknapp i överkant. Panelen går upp till knappens mitt, så att knappen sitter
     * i panelens hörn och anslutningen blir lika bred som knappen.
     */
    BELOW,

    /** Uppåt ur en hörnknapp i nederkant, på samma sätt som [BELOW]. */
    ABOVE,

    /** Strax under en bred knapp (kalibreringspillret), med en kort hals emellan. */
    UNDER_PILL,
}

/**
 * Hur långt ute en panel är (0 = inne i knappen, 1 = helt utfälld; strax över 1 under svikten).
 * Ligger hos den som äger knappen, så att knappen kan vara en del av gelén ända tills panelen är
 * helt inne igen – inte bara medan den är öppen.
 */
class PopoutState {
    internal val progress = Animatable(0f)

    /** Sant så länge någon del av panelen syns, även under stängningen. */
    val isShowing: Boolean get() = progress.value > 0.001f

    /**
     * Hur mycket av knappen som är en del av panelens gelé (0–1). Knappens egen gelé tonas bort
     * under början av öppningen och tillbaka under slutet av stängningen, i stället för att bytas
     * tvärt – de två är ritade på olika sätt och skulle annars hoppa i färg.
     */
    val mergeAmount: Float get() = (progress.value / 0.3f).coerceIn(0f, 1f)
}

@Composable
fun rememberPopoutState(visible: Boolean): PopoutState {
    val state = remember { PopoutState() }
    LaunchedEffect(visible) {
        // Samma fjädrar för alla paneler: rapp med en svikt ut, utan svikt in.
        state.progress.animateTo(if (visible) 1f else 0f, if (visible) SkyMotion.pop() else SkyMotion.popClose())
    }
    return state
}

/**
 * En panel som sväller ut ur knappen och sitter fast i den – knapp och panel är ett enda stycke gelé.
 *
 * Formen ritas av en AGSL-shader: knappen och panelen beskrivs som avståndsfält (hur långt varje
 * pixel är från formens kant) och slås ihop med en "rundad union", så att det bildas en lång, mjuk kurva mellan
 * dem i stället för en skarp skarv. Shadern ritar också gelén: toning, ljus överkant, mörkare
 * underkant och en violett skugga, utifrån hur kanten lutar.
 *
 * Öppning: halsen sträcker sig ut ur knappen och panelen sväller upp med en svängande fjäder;
 * innehållet tonas in när panelen nästan är framme.
 *
 * @param anchor knappens läge på skärmen (i pixlar), från [onGloballyPositioned][androidx.compose.ui.layout.onGloballyPositioned]
 * @param anchorRadius knappens hörnradie (halva höjden för en rund knapp eller pill)
 */
@Composable
fun BoxScope.JellyPopout(
    visible: Boolean,
    state: PopoutState,
    anchor: Rect?,
    anchorRadius: Dp,
    direction: PopoutDirection,
    onDismiss: () -> Unit,
    width: Dp = 360.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val progress = state.progress
    // Innehållets storlek sparas även när panelen är stängd, så att nästa öppning vet sin höjd från start.
    var contentSize by remember { mutableStateOf(IntSize.Zero) }
    val screenWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    if (anchor == null || (!visible && !state.isShowing)) return

    if (visible) {
        BackHandler(onBack = onDismiss)
        // Ett osynligt lager över himlen: ett tryck utanför stänger panelen.
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
    }

    val shader = remember { RuntimeShader(POPOUT_SHADER) }

    with(density) {
        val gap = 5.dp.toPx()
        // Hörnknappar: panelen ligger snett bredvid knappen, med sin närmaste kant i höjd med
        // knappens mitt och lite in över knappen på höjden. Lika mycket luft på andra sidan som
        // mellan skärmkanten och panelen på knappens sida. På en bred skärm (surfplattan) stannar
        // panelen vid sin fulla bredd. Pillret: panelen under, i linje med pillrets vänsterkant.
        val alignRight = anchor.center.x > screenWidth / 2f
        val overlap = 20.dp.toPx()
        val nearEdge = when {
            direction == PopoutDirection.UNDER_PILL -> anchor.left
            alignRight -> anchor.center.x
            else -> anchor.center.x
        }
        val edgeMargin = if (alignRight) screenWidth - nearEdge else nearEdge
        val widthPx = width.toPx().coerceAtMost(screenWidth - 2f * edgeMargin).coerceAtLeast(1f)
        val widthDp = widthPx.toDp()
        val heightPx = contentSize.height.toFloat().coerceAtLeast(1f)
        val left = if (alignRight && direction != PopoutDirection.UNDER_PILL) nearEdge - widthPx else nearEdge
        // Panelens slutliga läge.
        val target = when (direction) {
            PopoutDirection.BELOW -> Rect(left, anchor.bottom - overlap, left + widthPx, anchor.bottom - overlap + heightPx)
            PopoutDirection.ABOVE -> Rect(left, anchor.top + overlap - heightPx, left + widthPx, anchor.top + overlap)
            PopoutDirection.UNDER_PILL -> Rect(left, anchor.bottom + gap, left + widthPx, anchor.bottom + gap + heightPx)
        }
        // Den bit av knappen som ligger inne i panelen får inte skymma sista raden.
        val buttonRoom = overlap.toDp()
        // Hela panelen – form och innehåll tillsammans – skalas upp ur knappens mitt, precis som
        // inställningssidan skalas upp ur sin knapp. Fjädern går lite över 1 (svikten), så att allt
        // sväller förbi sin storlek och sätter sig. Knappen själv behåller sin storlek.
        val t = progress.value.coerceIn(0f, 1f)
        val scale = POP_START_SCALE + (1f - POP_START_SCALE) * progress.value
        val origin = anchor.center
        val panel = Rect(
            left = origin.x + (target.left - origin.x) * scale,
            top = origin.y + (target.top - origin.y) * scale,
            right = origin.x + (target.right - origin.x) * scale,
            bottom = origin.y + (target.bottom - origin.y) * scale,
        )
        val center = panel.center
        val halfW = panel.width / 2f
        val halfH = panel.height / 2f
        // Rundningen krymper inte med panelen: en liten panel blir en pill och till sist en droppe
        // som glider in i knappen, inte en rak fyrkant.
        val panelRadius = 28.dp.toPx().coerceAtMost(minOf(halfW, halfH)).coerceAtLeast(0f)
        val reach = t

        // Allra sist tonas panelens gelé bort, när knappens egen gelé redan är framme – så att det
        // inte blir ett hack när panelen tas bort.
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = (progress.value / 0.08f).coerceIn(0f, 1f) }) {
            shader.setFloatUniform("aC", anchor.center.x, anchor.center.y)
            shader.setFloatUniform("aH", anchor.width / 2f, anchor.height / 2f)
            shader.setFloatUniform("aR", anchorRadius.toPx())
            shader.setFloatUniform("pC", center.x, center.y)
            shader.setFloatUniform("pH", halfW.coerceAtLeast(1f), halfH.coerceAtLeast(1f))
            shader.setFloatUniform("pR", panelRadius)
            // Rundningens radie i hörnen mellan knapp och panel: en stor, mjuk båge när panelen är
            // ute. Den växer med öppningen, så att knappen inte sväller medan panelen är liten.
            shader.setFloatUniform("k", (6.dp.toPx() + 50.dp.toPx() * reach).coerceAtLeast(1f))
            shader.setFloatUniform("dp", density.density)
            val top = minOf(anchor.top, center.y - halfH)
            val bottom = maxOf(anchor.bottom, center.y + halfH)
            shader.setFloatUniform("yRange", top, bottom)
            shader.setColorUniform("top", SkyColors.JellyTop.toArgbInt())
            shader.setColorUniform("bottom", SkyColors.JellyBottom.toArgbInt())
            shader.setColorUniform("shadowColor", SkyColors.Shadow.toArgbInt())
            drawRect(ShaderBrush(shader))
        }

        // Innehållet skalas med panelen kring samma punkt (knappens mitt) och tonas in tidigt,
        // så att det sväller upp tillsammans med gelén.
        Column(
            Modifier
                .offset { IntOffset(target.left.roundToInt(), target.top.roundToInt()) }
                .width(widthDp)
                .onSizeChanged { contentSize = it }
                .graphicsLayer {
                    alpha = (t / 0.35f).coerceIn(0f, 1f)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(
                        (origin.x - target.left) / target.width.coerceAtLeast(1f),
                        (origin.y - target.top) / target.height.coerceAtLeast(1f),
                    )
                }
                // Tryck inuti panelen ska inte nå lagret under som stänger den.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                // Knappen går en bit in i panelens hörn – lämna plats för den, så att första (nedåt)
                // eller sista (uppåt) raden inte hamnar under den.
                .padding(
                    top = 16.dp + if (direction == PopoutDirection.BELOW) buttonRoom else 0.dp,
                    bottom = 16.dp + if (direction == PopoutDirection.ABOVE) buttonRoom else 0.dp,
                ),
        ) {
            CompositionLocalProvider(LocalContentColor provides SkyColors.OnSurface) { content() }
        }
    }
}

/**
 * Hur liten panelen är när den börjar svälla ut. Noll: den växer ur knappens mitt och krymper
 * hela vägen in i den igen, så att inget av den syns utanför knappen när den tonas bort sist.
 */
private const val POP_START_SCALE = 0f

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int = android.graphics.Color.argb(alpha, red, green, blue)

/**
 * Avståndsfält för två rundade rektanglar (knappen och panelen), ihopslagna med rundad union.
 * Pixlar inuti formen får gelé-färg; kanten lyses upp där den lutar uppåt och skuggas där den
 * lutar nedåt. Under formen ligger en mjuk skugga, förskjuten nedåt.
 */
private const val POPOUT_SHADER = """
uniform float2 aC;
uniform float2 aH;
uniform float aR;
uniform float2 pC;
uniform float2 pH;
uniform float pR;
uniform float k;
uniform float dp;
uniform float2 yRange;
layout(color) uniform half4 top;
layout(color) uniform half4 bottom;
layout(color) uniform half4 shadowColor;

float sdBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

// Rundad union (som i hg_sdf): en cirkelbåge med radie r läggs bara i de inåtvända hörnen där
// formerna möts. Till skillnad från en mjuk union sväller den inte de utåtvända kanterna, så
// knappen behåller sin storlek medan övergången till panelen blir en lång, mjuk kurva.
float roundUnion(float a, float b, float r) {
    float2 u = max(float2(r - a, r - b), float2(0.0));
    return max(r, min(a, b)) - length(u);
}

float sd(float2 p) {
    return roundUnion(sdBox(p - aC, aH, aR), sdBox(p - pC, pH, pR), k);
}

half4 main(float2 p) {
    // Skuggan: samma form, förskjuten nedåt och utsuddad.
    float ds = sd(p - float2(0.0, 7.0 * dp));
    float shade = (1.0 - smoothstep(-6.0 * dp, 22.0 * dp, ds)) * 0.6;
    half4 color = shadowColor * half(shade);

    float d = sd(p);
    if (d < 1.5) {
        float t = clamp((p.y - yRange.x) / max(yRange.y - yRange.x, 1.0), 0.0, 1.0);
        half3 body = mix(top.rgb, bottom.rgb, half(t));

        // Kantens lutning: åt vilket håll pekar formens yta här?
        float e = 1.5 * dp;
        float2 g = float2(sd(p + float2(e, 0.0)) - sd(p - float2(e, 0.0)), sd(p + float2(0.0, e)) - sd(p - float2(0.0, e)));
        // Inte normaliserad: i skarven mellan knapp och panel tar formernas lutningar ut varandra,
        // och en normaliserad riktning blir där slumpmässig (en mörk fläck). Med lutningens egen
        // längd tonas ljussättningen i stället bort just där, så att knapp och panel får samma nyans.
        float2 n = g / (2.0 * e);
        n *= min(1.0, 1.0 / max(length(n), 0.0001));
        float rim = 1.0 - clamp(-d / (11.0 * dp), 0.0, 1.0);
        float up = clamp(-n.y, 0.0, 1.0);
        float down = clamp(n.y, 0.0, 1.0);
        body += half3(0.30, 0.30, 0.42) * half(rim * rim * up * 0.75);
        body -= half3(0.07, 0.07, 0.10) * half(pow(rim, 1.5) * down);
        // En mjuk glans över övre delen.
        body += half3(0.10, 0.10, 0.14) * half(pow(1.0 - t, 3.0));

        // Dithering: ett brus på under ett färgsteg, så att den stora toningen inte får ränder.
        float3 q = fract(float3(p.xyx) * 0.1031);
        q += dot(q, q.yzx + 33.33);
        body += half((fract((q.x + q.y) * q.z) - 0.5) / 255.0);
        float a = 1.0 - smoothstep(-1.0, 1.0, d);
        half4 jelly = half4(body * half(a), half(a));
        color = jelly + color * (1.0 - jelly.a);
    }
    return color;
}
"""
