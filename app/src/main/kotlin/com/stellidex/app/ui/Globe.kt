package com.stellidex.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.stellidex.astro.BodyState
import com.stellidex.astro.SolarBody
import com.stellidex.astro.SolarSystemFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ett roterande 3D-klot av en kropp i solsystemet, ritat i realtid med en AGSL-shader
 * (Android 13+). Ingen video: bara en liten textur per kropp (Solar System Scope, CC BY 4.0).
 *
 * - Månen visar sin verkliga fas just nu och vänder alltid samma sida mot oss.
 * - Planeterna belyses från rätt vinkel (Venus kan vara en skära) och lutar som de gör.
 * - Saturnus ringar lutar som de faktiskt gör sett från jorden just nu, och planeten kastar skugga på dem.
 * - Dra med fingret för att snurra och tippa klotet.
 */
@Composable
fun Globe(body: SolarBody, state: BodyState?, description: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var surface by remember(body) { mutableStateOf<Bitmap?>(null) }
    var rings by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(body) {
        withContext(Dispatchers.IO) {
            surface = context.assets.open("textures/${textureName(body)}").use { BitmapFactory.decodeStream(it) }
            if (body == SolarBody.SATURN && rings == null) {
                rings = context.assets.open("textures/planet_saturn_ring_alpha.png").use { BitmapFactory.decodeStream(it) }
            }
        }
    }

    val shader = remember { RuntimeShader(GLOBE_SHADER) }
    val emptyRings = remember { Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888) }

    // Tid för den automatiska rotationen, och fingrets egna vridning ovanpå.
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = it - start }
    }
    var dragSpin by remember(body) { mutableFloatStateOf(0f) }
    var dragPitch by remember(body) { mutableFloatStateOf(0f) }

    val facts = SolarSystemFacts.facts.getValue(body)
    val tilt = Math.toRadians(facts.axialTiltDeg).toFloat()
    // Saturnus: tippa planeten så att ringarna lutar som de gör sett härifrån just nu.
    val basePitch = if (body == SolarBody.SATURN) Math.toRadians(state?.ringTiltDeg ?: 12.0).toFloat() else 0.18f
    val light = lightDirection(body, state)
    val glowColor = when (body) {
        SolarBody.SUN -> Color(0xFFFFC870)
        SolarBody.MOON -> SkyColors.Star
        else -> SkyColors.Wanderer
    }

    Canvas(
        modifier
            .semantics { contentDescription = description }
            .pointerInput(body) {
                detectDragGestures { change, amount ->
                    change.consume()
                    dragSpin += amount.x / size.width * 4f
                    dragPitch = (dragPitch + amount.y / size.height * 2.5f).coerceIn(-1.2f, 1.2f)
                }
            },
    ) {
        val bitmap = surface ?: return@Canvas
        val hasRings = body == SolarBody.SATURN && rings != null
        val minSide = minOf(size.width, size.height)
        val radius = minSide * if (hasRings) 0.2f else 0.36f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Glöd bakom klotet. Solen lyser kraftigt, övriga bara svagt.
        val glowRadius = radius * if (body == SolarBody.SUN) 2.6f else 1.7f
        drawCircle(
            Brush.radialGradient(
                0f to glowColor.copy(alpha = if (body == SolarBody.SUN) 0.55f else 0.18f),
                0.45f to glowColor.copy(alpha = if (body == SolarBody.SUN) 0.18f else 0.05f),
                1f to Color.Transparent,
                center = center,
                radius = glowRadius,
            ),
            glowRadius,
            center,
        )

        // En automatisk varv per 40 sekunder; månen står still (vi ser alltid samma sida).
        val autoSpin = if (body == SolarBody.MOON) 0f else (time / 1e9f) * (2f * PI.toFloat() / 40f)
        val ringBitmap = if (hasRings) rings!! else emptyRings
        shader.setInputShader("surface", BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP))
        shader.setInputShader("rings", BitmapShader(ringBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        shader.setFloatUniform("texSize", bitmap.width.toFloat(), bitmap.height.toFloat())
        shader.setFloatUniform("ringSize", ringBitmap.width.toFloat(), ringBitmap.height.toFloat())
        shader.setFloatUniform("center", center.x, center.y)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("spin", autoSpin + dragSpin)
        shader.setFloatUniform("tilt", tilt)
        shader.setFloatUniform("pitch", basePitch + dragPitch)
        shader.setFloatUniform("light", light[0], light[1], light[2])
        shader.setFloatUniform("kind", if (body == SolarBody.SUN) 1f else 0f)
        shader.setFloatUniform("hasRings", if (hasRings) 1f else 0f)
        shader.setFloatUniform("rim", rimStrength(body))
        drawRect(ShaderBrush(shader))
    }
}

private fun textureName(body: SolarBody) = "planet_${body.name.lowercase()}.jpg"

/** Atmosfärens svaga kant: tydlig för Venus, Uranus och Neptunus, ingen för månen och Merkurius. */
private fun rimStrength(body: SolarBody) = when (body) {
    SolarBody.VENUS -> 0.55f
    SolarBody.URANUS, SolarBody.NEPTUNE -> 0.45f
    SolarBody.MARS, SolarBody.JUPITER, SolarBody.SATURN -> 0.2f
    else -> 0f
}

/**
 * Ljusets riktning i bildens koordinater (x höger, y upp, z mot betraktaren).
 * Månen: från månfasen (0° = ny: ljus bakifrån, 90° = första kvarteret: ljus från höger, 180° = full).
 * Planeterna: från fasvinkeln (0° = helt belyst sett härifrån).
 */
private fun lightDirection(body: SolarBody, state: BodyState?): FloatArray {
    val v = when {
        body == SolarBody.SUN -> doubleArrayOf(0.0, 0.0, 1.0)
        body == SolarBody.MOON && state?.moonPhaseAngleDeg != null -> {
            val phase = Math.toRadians(state.moonPhaseAngleDeg!!)
            // Efter fullmåne (fas > 180°) lyser den från vänster i stället.
            doubleArrayOf(sin(phase), 0.0, -cos(phase))
        }
        else -> {
            // Lite från sidan även när fasvinkeln är liten, så att klotet ser runt ut.
            val angle = Math.toRadians(maxOf(state?.phaseAngleDeg ?: 0.0, 22.0))
            doubleArrayOf(sin(angle), 0.18, cos(angle))
        }
    }
    val length = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    return floatArrayOf((v[0] / length).toFloat(), (v[1] / length).toFloat(), (v[2] / length).toFloat())
}

/**
 * Shadern räknar ut varje pixel för sig: träffar den klotet slås färgen upp i texturen via longitud
 * och latitud, efter att punkten vridits tillbaka till kroppens egna axlar (snurr, axellutning, tippning).
 * Ringarna är ett plan genom klotets mitt; de syns där de ligger framför klotet eller bredvid det.
 */
private const val GLOBE_SHADER = """
uniform shader surface;
uniform shader rings;
uniform float2 texSize;
uniform float2 ringSize;
uniform float2 center;
uniform float radius;
uniform float spin;
uniform float tilt;
uniform float pitch;
uniform float3 light;
uniform float kind;
uniform float hasRings;
uniform float rim;

const float PI = 3.14159265;
const float RING_INNER = 1.24;
const float RING_OUTER = 2.33;

float3 rotX(float3 v, float a) { float c = cos(a), s = sin(a); return float3(v.x, c*v.y - s*v.z, s*v.y + c*v.z); }
float3 rotY(float3 v, float a) { float c = cos(a), s = sin(a); return float3(c*v.x + s*v.z, v.y, -s*v.x + c*v.z); }
float3 rotZ(float3 v, float a) { float c = cos(a), s = sin(a); return float3(c*v.x - s*v.y, s*v.x + c*v.y, v.z); }

/* Bildens koordinater -> kroppens egna (omvänd ordning mot hur kroppen vrids). */
float3 toBody(float3 v) { return rotY(rotZ(rotX(v, -pitch), -tilt), -spin); }

half4 main(float2 fc) {
    float2 p = (fc - center) / radius;
    p.y = -p.y;
    float r2 = dot(p, p);
    float edge = 1.5 / radius;

    half4 planet = half4(0.0);
    float zs = -10.0;
    if (r2 < 1.0) {
        float z = sqrt(1.0 - r2);
        zs = z;
        float3 n = float3(p, z);
        float3 b = toBody(n);
        float lon = atan(b.x, b.z);
        float lat = asin(clamp(b.y, -1.0, 1.0));
        float2 uv = float2(0.5 + lon / (2.0 * PI), 0.5 - lat / PI);
        half3 tex = surface.eval(uv * texSize).rgb;
        half3 color;
        if (kind > 0.5) {
            // Solen lyser själv och är mörkare mot kanten.
            color = tex * half(0.55 + 0.6 * pow(z, 0.45));
        } else {
            float d = dot(n, light);
            float lit = smoothstep(-0.06, 0.22, d);
            color = tex * half(0.035 + 0.965 * lit * (0.35 + 0.65 * max(d, 0.0)));
            float rimGlow = pow(1.0 - z, 2.5) * rim * smoothstep(-0.2, 0.4, d);
            color += half3(0.65, 0.78, 1.0) * half(rimGlow);
        }
        float a = smoothstep(1.0, 1.0 - edge * 2.0, sqrt(r2));
        planet = half4(color * half(a), half(a));
    }

    half4 ring = half4(0.0);
    float zr = -10.0;
    if (hasRings > 0.5) {
        float3 nrm = rotX(rotZ(float3(0.0, 1.0, 0.0), tilt), pitch);
        if (abs(nrm.z) > 0.0005) {
            zr = -(nrm.x * p.x + nrm.y * p.y) / nrm.z;
            float3 q = float3(p, zr);
            float r = length(q);
            if (r > RING_INNER && r < RING_OUTER) {
                float u = (r - RING_INNER) / (RING_OUTER - RING_INNER);
                half4 rt = rings.eval(float2(u * ringSize.x, ringSize.y * 0.5));
                // Planetens skugga på ringarna.
                float along = dot(q, light);
                float shadow = (along < 0.0 && dot(q, q) - along * along < 1.0) ? 0.22 : 1.0;
                float shade = 0.55 + 0.45 * abs(dot(nrm, light));
                ring = half4(rt.rgb * half(shade * shadow) * rt.a, rt.a);
            }
        }
    }

    // Ringen framför klotet ritas över det, ringen bakom klotet döljs av det.
    if (ring.a > 0.0 && (zr > zs || r2 >= 1.0)) {
        return ring + planet * (1.0 - ring.a);
    }
    return planet + ring * (1.0 - planet.a);
}
"""
