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
 * vanliga gradienter kan inte dithras, så skenen ritas i en liten AGSL-shader.
 *
 * Varje ritställe har en egen [GlowShader] (en shader per anrop i samma bildruta), eftersom
 * shaderns värden läses när bilden ritas, inte när anropet görs.
 */

/** Ett runt sken: [inner] täckning i mitten, [middle] vid [middleAt] (0–1 av radien), noll i kanten. */
class GlowShader {
    private val shader = RuntimeShader(GLOW)
    private val cachedBrush = ShaderBrush(shader)

    fun brush(center: Offset, radius: Float, color: Color, inner: Float, middle: Float, middleAt: Float): ShaderBrush {
        shader.setFloatUniform("center", center.x, center.y)
        shader.setFloatUniform("radius", radius.coerceAtLeast(1f))
        shader.setColorUniform("color", color.copy(alpha = 1f).toArgb())
        shader.setFloatUniform("stops", inner, middle, middleAt.coerceIn(0.01f, 0.99f))
        return cachedBrush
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

