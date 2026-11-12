package com.stellidex.app.ui

import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb

/*
 * Mjuka färgövergångar utan ränder.
 *
 * Ett sken som går från svagt till genomskinligt har bara ett fåtal färgsteg i 8 bitar, och då syns
 * stegen som ringar ("banding") – särskilt på mörka, mättade ytor som våra. Lösningen är dithering:
 * ett brus på under ett färgsteg per pixel, som ögat inte ser men som löser upp stegen. Compose
 * vanliga gradienter kan inte dithras, så skenen och gelé-ytornas toning ritas i små AGSL-shaders.
 *
 * Varje ritställe har en egen [GlowShader] (en shader per anrop i samma bildruta), eftersom
 * shaderns värden läses när bilden ritas, inte när anropet görs.
 */

/** Ett runt sken: [inner] täckning i mitten, [middle] vid [middleAt] (0–1 av radien), noll i kanten. */
class GlowShader {
    private val shader = RuntimeShader(GLOW)

    fun brush(center: Offset, radius: Float, color: Color, inner: Float, middle: Float, middleAt: Float): ShaderBrush {
        shader.setFloatUniform("center", center.x, center.y)
        shader.setFloatUniform("radius", radius.coerceAtLeast(1f))
        shader.setColorUniform("color", color.copy(alpha = 1f).toArgb())
        shader.setFloatUniform("stops", inner, middle, middleAt.coerceIn(0.01f, 0.99f))
        return ShaderBrush(shader)
    }
}

/** Gelé-ytans toning, glansfläck och ljusa överkant i ett svep – med dithering. */
class JellySurfaceShader {
    private val shader = RuntimeShader(JELLY_SURFACE)

    fun brush(
        height: Float,
        top: Color,
        bottom: Color,
        sheenCenter: Offset,
        sheenRadius: Float,
        sheenAlpha: Float,
        glowHeight: Float,
        glowAlpha: Float,
    ): ShaderBrush {
        shader.setFloatUniform("height", height.coerceAtLeast(1f))
        shader.setColorUniform("top", top.toArgb())
        shader.setColorUniform("bottom", bottom.toArgb())
        shader.setFloatUniform("sheen", sheenCenter.x, sheenCenter.y, sheenRadius.coerceAtLeast(1f), sheenAlpha)
        shader.setFloatUniform("glow", glowHeight.coerceAtLeast(1f), glowAlpha)
        return ShaderBrush(shader)
    }
}

// Brus utan mönster: en snabb hash av pixelns läge. Två hashar ger ett triangulärt brus, som döljer
// stegen jämnare än ett enkelt.
private const val NOISE = """
float hash(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float dither(float2 p) {
    return (hash(p) + hash(p + 17.13) - 1.0) / 255.0;
}
"""

private const val GLOW = """
uniform float2 center;
uniform float radius;
layout(color) uniform half4 color;
uniform float3 stops;
$NOISE
half4 main(float2 p) {
    float r = length(p - center) / radius;
    float a = r < stops.z
        ? mix(stops.x, stops.y, smoothstep(0.0, stops.z, r))
        : stops.y * (1.0 - smoothstep(stops.z, 1.0, r));
    a = clamp(a + dither(p), 0.0, 1.0);
    return half4(color.rgb * half(a), half(a));
}
"""

private const val JELLY_SURFACE = """
uniform float height;
layout(color) uniform half4 top;
layout(color) uniform half4 bottom;
uniform float4 sheen;
uniform float2 glow;
$NOISE
half4 main(float2 p) {
    half4 base = mix(top, bottom, half(clamp(p.y / height, 0.0, 1.0)));
    float3 c = float3(base.rgb);
    // Glansfläcken och den ljusa överkanten läggs på som vitt ljus.
    float s = sheen.w * (1.0 - clamp(length(p - sheen.xy) / sheen.z, 0.0, 1.0));
    float g = glow.y * (1.0 - clamp(p.y / glow.x, 0.0, 1.0));
    c = mix(c, float3(1.0), s);
    c = mix(c, float3(1.0), g);
    c += dither(p);
    float a = float(base.a);
    return half4(half3(clamp(c, 0.0, 1.0) * a), half(a));
}
"""
