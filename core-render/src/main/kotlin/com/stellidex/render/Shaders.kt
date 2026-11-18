package com.stellidex.render

/**
 * Shaders: små program som körs på grafikkortet. En "vertex shader" räknar ut var på skärmen en
 * punkt hamnar, en "fragment shader" bestämmer färgen på varje pixel.
 *
 * Projektionen är STEREOGRAFISK (samma som i tryckta stjärnkartor och i Stellarium). En vanlig
 * perspektivprojektion drar ut allt mot bildens kanter när synfältet är brett – det ger en tydlig
 * "fisheye"-känsla på en hög telefonskärm. Den stereografiska bevarar formerna: en stjärnbild ser
 * likadan ut i kanten som i mitten.
 *
 * Gemensamt för alla: riktningen vrids till ögats koordinater (uToEye; −z = rakt fram) och plattas
 * sedan ut med PROJECT. uHalf = bildens halva bredd/höjd i projektionens enheter.
 * Det som ligger långt bakom oss (z > 0,5) ritas inte.
 */
internal object Shaders {

    private const val PROJECT = """
vec4 project(vec3 e, vec2 halfSize) {
    float d = max(1.0 - e.z, 0.02);
    return vec4(2.0 * e.x / d / halfSize.x, 2.0 * e.y / d / halfSize.y, 0.0, 1.0);
}
"""

    const val STAR_VERTEX = """#version 300 es
layout(location = 0) in vec3 aDir;
layout(location = 1) in float aMag;
layout(location = 2) in vec3 aColor;
layout(location = 3) in float aFigure;   // 0 = ritas inte, 1 = namngiven, 2 = namngiven och hörn i en figur
uniform mat3 uToEye;
uniform vec2 uHalf;
uniform float uLimitMag;   // ljussvagaste stjärna som visas (beror på zoom)
uniform float uDp;         // pixlar per dp (skärmens täthet)
out vec4 vColor;
$PROJECT
void main() {
    vec3 e = uToEye * aDir;
    // Hur mycket ljusare än gränsen. Namngivna stjärnor i en figur visas alltid, som en liten prick.
    float b = max(uLimitMag - aMag, step(1.5, aFigure) * 0.5);
    if (e.z > 0.5 || b <= 0.0 || aFigure < 0.5) {
        gl_Position = vec4(3.0, 3.0, 0.0, 1.0);          // utanför bilden
        gl_PointSize = 0.0;
        vColor = vec4(0.0);
        return;
    }
    gl_Position = project(e, uHalf);
    float radius = uDp * (0.8 + 0.5 * pow(b, 1.1));
    gl_PointSize = radius * 2.0 * 2.4;                   // 2.4 = plats för glöden runt kärnan
    float alpha = clamp(0.35 + 0.25 * b, 0.0, 1.0) * smoothstep(0.0, 0.5, b);
    vColor = vec4(aColor, alpha);
}"""

    const val STAR_FRAGMENT = """#version 300 es
precision mediump float;
in vec4 vColor;
uniform float uNight;
uniform float uWhiteStars;
out vec4 outColor;
void main() {
    float d = length(gl_PointCoord - 0.5) * 2.0;      // 0 i mitten, 1 vid kanten
    float core = 1.0 - smoothstep(0.28, 0.42, d);
    float glow = pow(max(1.0 - d, 0.0), 3.0) * 0.5;
    float a = (core + glow) * vColor.a;
    // Färgkodad himmel: alla stjärnor vita, så att färg betyder sort och inte stjärntyp.
    vec3 c = mix(mix(vColor.rgb, vec3(0.96), uWhiteStars), vec3(1.0), core * 0.5);
    c = mix(c, vec3(dot(c, vec3(0.45, 0.45, 0.10)), 0.0, 0.0), uNight);
    outColor = vec4(c * a, a);
}"""

    const val FLAT_VERTEX = """#version 300 es
layout(location = 0) in vec3 aDir;
uniform mat3 uToEye;
uniform vec2 uHalf;
out float vBehind;
$PROJECT
void main() {
    vec3 e = uToEye * aDir;
    vBehind = e.z;
    gl_Position = project(e, uHalf);
}"""

    const val FLAT_FRAGMENT = """#version 300 es
precision mediump float;
uniform vec4 uColor;
in float vBehind;
out vec4 outColor;
void main() {
    if (vBehind > 0.5) discard;                          // bakom oss
    outColor = uColor;
}"""

    const val SPRITE_VERTEX = """#version 300 es
uniform vec3 uEye;         // riktning i ögats koordinater (uträknad på processorn)
uniform vec2 uHalf;
uniform float uSize;
$PROJECT
void main() {
    gl_Position = project(uEye, uHalf);
    gl_PointSize = uSize;
}"""

    // uKind: 0 = planet, 1 = sol, 2 = måne, 3 = galax
    const val SPRITE_FRAGMENT = """#version 300 es
precision mediump float;
uniform int uKind;
uniform vec3 uColor;
uniform float uPhase;      // månens belysta andel 0–1
uniform vec2 uLimb;        // (cos, sin) för riktningen mot solen på skärmen
uniform float uNight;
out vec4 outColor;
void main() {
    vec2 p = (gl_PointCoord - 0.5) * 2.0;
    p.y = -p.y;                                        // y uppåt
    float d = length(p);
    vec3 c;
    float a;
    if (uKind == 2) {
        // Månen: en skiva där gränsen mellan ljus och skugga är en halv ellips.
        vec2 q = vec2(p.x * uLimb.x + p.y * uLimb.y, -p.x * uLimb.y + p.y * uLimb.x) / 0.62;
        float r = length(q);
        float disc = 1.0 - smoothstep(0.94, 1.0, r);
        float terminator = (1.0 - 2.0 * uPhase) * sqrt(max(1.0 - q.y * q.y, 0.0));
        float lit = smoothstep(terminator - 0.06, terminator + 0.06, q.x);
        vec3 surface = mix(vec3(0.09, 0.10, 0.13), uColor, lit);
        float glow = pow(max(1.0 - d, 0.0), 2.0) * 0.22 * uPhase * (1.0 - disc);
        c = surface * disc + uColor * glow;
        a = max(disc, glow);
    } else if (uKind == 1) {
        float disc = 1.0 - smoothstep(0.30, 0.36, d);
        float glow = pow(max(1.0 - d, 0.0), 2.2) * 0.8;
        a = clamp(disc + glow, 0.0, 1.0);
        c = mix(uColor, vec3(1.0), disc * 0.6) * a;
    } else if (uKind == 3) {
        // Galax: en mjuk, avlång dimfläck.
        vec2 q = vec2(p.x * uLimb.x + p.y * uLimb.y, (-p.x * uLimb.y + p.y * uLimb.x) * 2.6);
        a = exp(-dot(q, q) * 3.5) * 0.55;
        c = uColor * a;
    } else {
        float core = 1.0 - smoothstep(0.30, 0.44, d);
        float glow = pow(max(1.0 - d, 0.0), 3.0) * 0.55;
        a = clamp(core + glow, 0.0, 1.0);
        c = mix(uColor, vec3(1.0), core * 0.35) * a;
    }
    c = mix(c, vec3(dot(c, vec3(0.45, 0.45, 0.10)), 0.0, 0.0), uNight);
    outColor = vec4(c, a);
}"""

    /** Himlen: färgen tonar från horisonten (ljusare) till zenit (mörkare). aDir.z = sinus för höjden. */
    const val DOME_VERTEX = """#version 300 es
layout(location = 0) in vec3 aDir;
uniform mat3 uToEye;
uniform vec2 uHalf;
out float vBehind;
out float vUp;
out vec3 vDir;
$PROJECT
void main() {
    vec3 e = uToEye * aDir;
    vBehind = e.z;
    vUp = aDir.z;
    vDir = aDir;
    gl_Position = project(e, uHalf);
}"""

    const val DOME_FRAGMENT = """#version 300 es
precision mediump float;
uniform vec3 uZenith;
uniform vec3 uHorizon;
// Ett svagt sken längs horisonten i mycket mörka teman, så att trädlinjen syns mot himlen.
uniform vec3 uHorizonGlow;
// Vintergatan: en bild i himmelskoordinater (plate carrée, 0h i mitten, RA ökar åt vänster).
uniform sampler2D uMilkyWay;
uniform mat3 uLocalToEq;
uniform float uMilkyWayStrength;
uniform float uNight;
in float vBehind;
in float vUp;
in vec3 vDir;
out vec4 outColor;
const float PI = 3.14159265;
void main() {
    if (vBehind > 0.5) discard;
    // Det mesta av toningen sker de första 30° över horisonten.
    float t = pow(clamp(vUp, 0.0, 1.0), 0.55);
    vec3 color = mix(uHorizon, uZenith, t);
    // Skenet är starkast vid horisonten och har nästan klingat av 15° upp.
    color += uHorizonGlow * exp(-max(vUp, 0.0) / 0.09);
    if (uMilkyWayStrength > 0.0) {
        vec3 eq = normalize(uLocalToEq * vDir);
        float ra = atan(eq.y, eq.x);
        float dec = asin(clamp(eq.z, -1.0, 1.0));
        vec2 uv = vec2(fract(0.5 - ra / (2.0 * PI)), 0.5 - dec / PI);
        vec3 mw = texture(uMilkyWay, uv).rgb;
        // Bildens egna färger; röd i nattläget.
        float l = dot(mw, vec3(0.299, 0.587, 0.114));
        mw = mix(mw, vec3(l * 0.7, 0.0, 0.0), uNight);
        // Svagare ner mot horisonten, som i verkligheten (tjockare luft, ljusare himmel där).
        color += mw * uMilkyWayStrength * smoothstep(0.0, 0.35, vUp);
    }
    outColor = vec4(color, 1.0);
}"""
}
