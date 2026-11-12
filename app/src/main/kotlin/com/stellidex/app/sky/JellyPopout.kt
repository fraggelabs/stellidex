package com.stellidex.app.sky

import android.graphics.RuntimeShader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.stellidex.app.ui.SkyColors
import com.stellidex.app.ui.SkyMotion
import kotlin.math.roundToInt

/** Åt vilket håll panelen fälls ut från knappen. */
enum class PopoutDirection {
    /** Till vänster om knappen (för knappar i högerkanten). Panelens överkant i höjd med knappen. */
    LEFT,

    /** Under knappen (för knappar i överkanten), vänsterkanterna i linje. */
    DOWN,
}

/**
 * En panel som sväller ut ur knappen och sitter fast i den – knapp och panel är ett enda stycke gelé.
 *
 * Formen ritas av en AGSL-shader: knappen och panelen beskrivs som avståndsfält (hur långt varje
 * pixel är från formens kant) och slås ihop med en "mjuk union", så att det bildas en hals mellan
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
    anchor: Rect?,
    anchorRadius: Dp,
    direction: PopoutDirection,
    onDismiss: () -> Unit,
    width: Dp = 280.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) progress.animateTo(1f, SkyMotion.wobble()) else progress.animateTo(0f, SkyMotion.settle())
    }
    if (anchor == null || (!visible && progress.value <= 0.001f)) return

    if (visible) {
        BackHandler(onBack = onDismiss)
        // Ett osynligt lager över himlen: ett tryck utanför stänger panelen.
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
    }

    var contentSize by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { RuntimeShader(POPOUT_SHADER) }

    with(density) {
        val gap = 5.dp.toPx()
        val widthPx = width.toPx()
        val heightPx = contentSize.height.toFloat().coerceAtLeast(1f)
        // Panelens slutliga läge.
        val target = when (direction) {
            PopoutDirection.LEFT -> Rect(anchor.left - gap - widthPx, anchor.top - 6.dp.toPx(), anchor.left - gap, anchor.top - 6.dp.toPx() + heightPx)
            PopoutDirection.DOWN -> Rect(anchor.left, anchor.bottom + gap, anchor.left + widthPx, anchor.bottom + gap + heightPx)
        }
        val t = progress.value
        // Panelen växer ut ur knappen. Kanterna närmast knappen följer utan översväng, så att panelen
        // aldrig lossnar; de bortre kanterna studsar förbi och svänger tillbaka, som gelé som sträcks ut.
        val near = t.coerceIn(0f, 1f)
        fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
        val panel = when (direction) {
            PopoutDirection.LEFT -> Rect(
                left = lerp(anchor.left, target.left, t),
                top = lerp(anchor.top, target.top, near),
                right = lerp(anchor.right, target.right, near),
                bottom = lerp(anchor.bottom, target.bottom, t),
            )
            PopoutDirection.DOWN -> Rect(
                left = lerp(anchor.left, target.left, near),
                top = lerp(anchor.top, target.top, near),
                right = lerp(anchor.right, target.right, t),
                bottom = lerp(anchor.bottom, target.bottom, t),
            )
        }
        val center = panel.center
        val halfW = panel.width / 2f
        val halfH = panel.height / 2f
        val panelRadius = 28.dp.toPx().coerceAtMost(minOf(halfW, halfH))

        Canvas(Modifier.fillMaxSize()) {
            shader.setFloatUniform("aC", anchor.center.x, anchor.center.y)
            shader.setFloatUniform("aH", anchor.width / 2f, anchor.height / 2f)
            shader.setFloatUniform("aR", anchorRadius.toPx())
            shader.setFloatUniform("pC", center.x, center.y)
            shader.setFloatUniform("pH", halfW.coerceAtLeast(1f), halfH.coerceAtLeast(1f))
            shader.setFloatUniform("pR", panelRadius)
            // Halsens mjukhet: störst mitt i öppningen, så att gelén "drar ut" sig.
            shader.setFloatUniform("k", (24.dp.toPx() + 12.dp.toPx() * (1f - t)).coerceAtLeast(1f))
            shader.setFloatUniform("dp", density.density)
            val top = minOf(anchor.top, center.y - halfH)
            val bottom = maxOf(anchor.bottom, center.y + halfH)
            shader.setFloatUniform("yRange", top, bottom)
            shader.setColorUniform("top", SkyColors.JellyTop.toArgbInt())
            shader.setColorUniform("bottom", SkyColors.JellyBottom.toArgbInt())
            shader.setColorUniform("shadowColor", SkyColors.Shadow.toArgbInt())
            drawRect(ShaderBrush(shader))
        }

        // Innehållet ligger på panelens slutliga plats och tonas in sist.
        Column(
            Modifier
                .offset { IntOffset(target.left.roundToInt(), target.top.roundToInt()) }
                .width(width)
                .onSizeChanged { contentSize = it }
                .graphicsLayer { alpha = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f) }
                // Tryck inuti panelen ska inte nå lagret under som stänger den.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(vertical = 16.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides SkyColors.OnSurface) { content() }
        }
    }
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int = android.graphics.Color.argb(alpha, red, green, blue)

/**
 * Avståndsfält för två rundade rektanglar (knappen och panelen), ihopslagna med mjuk union.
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

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sd(float2 p) {
    return smin(sdBox(p - aC, aH, aR), sdBox(p - pC, pH, pR), k);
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
        float2 n = g / max(length(g), 0.0001);
        float rim = 1.0 - clamp(-d / (11.0 * dp), 0.0, 1.0);
        float up = clamp(-n.y, 0.0, 1.0);
        float down = clamp(n.y, 0.0, 1.0);
        body += half3(0.30, 0.30, 0.42) * half(rim * rim * up * 0.75);
        body -= half3(0.07, 0.07, 0.10) * half(pow(rim, 1.5) * down);
        // En mjuk glans över övre delen.
        body += half3(0.10, 0.10, 0.14) * half(pow(1.0 - t, 3.0));

        float a = 1.0 - smoothstep(-1.0, 1.0, d);
        half4 jelly = half4(body * half(a), half(a));
        color = jelly + color * (1.0 - jelly.a);
    }
    return color;
}
"""
