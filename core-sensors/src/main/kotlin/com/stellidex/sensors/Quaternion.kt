package com.stellidex.sensors

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Kvaternioner: ett kompakt sätt att beskriva en vridning i 3D med fyra tal [x, y, z, w].
 * Till skillnad från vinklar (kompassriktning/lutning/rollning) går de att mjukt blanda mellan
 * två vridningar utan hack när telefonen pekar rakt upp – därför används de för utjämningen.
 */
object Quaternion {

    /** Gör om en 3×3-vridningsmatris (radvis, 9 tal) till en kvaternion. */
    fun fromRotationMatrix(m: FloatArray, out: FloatArray = FloatArray(4)): FloatArray {
        val trace = m[0] + m[4] + m[8]
        if (trace > 0f) {
            val s = sqrt(trace + 1f) * 2f
            out[3] = 0.25f * s
            out[0] = (m[7] - m[5]) / s
            out[1] = (m[2] - m[6]) / s
            out[2] = (m[3] - m[1]) / s
        } else if (m[0] > m[4] && m[0] > m[8]) {
            val s = sqrt(1f + m[0] - m[4] - m[8]) * 2f
            out[3] = (m[7] - m[5]) / s
            out[0] = 0.25f * s
            out[1] = (m[1] + m[3]) / s
            out[2] = (m[2] + m[6]) / s
        } else if (m[4] > m[8]) {
            val s = sqrt(1f + m[4] - m[0] - m[8]) * 2f
            out[3] = (m[2] - m[6]) / s
            out[0] = (m[1] + m[3]) / s
            out[1] = 0.25f * s
            out[2] = (m[5] + m[7]) / s
        } else {
            val s = sqrt(1f + m[8] - m[0] - m[4]) * 2f
            out[3] = (m[3] - m[1]) / s
            out[0] = (m[2] + m[6]) / s
            out[1] = (m[5] + m[7]) / s
            out[2] = 0.25f * s
        }
        return normalize(out)
    }

    /** Gör om en kvaternion till en 3×3-vridningsmatris (radvis, 9 tal). */
    fun toRotationMatrix(q: FloatArray, out: FloatArray = FloatArray(9)): FloatArray {
        val x = q[0]
        val y = q[1]
        val z = q[2]
        val w = q[3]
        out[0] = 1f - 2f * (y * y + z * z)
        out[1] = 2f * (x * y - z * w)
        out[2] = 2f * (x * z + y * w)
        out[3] = 2f * (x * y + z * w)
        out[4] = 1f - 2f * (x * x + z * z)
        out[5] = 2f * (y * z - x * w)
        out[6] = 2f * (x * z - y * w)
        out[7] = 2f * (y * z + x * w)
        out[8] = 1f - 2f * (x * x + y * y)
        return out
    }

    /** Vinkeln (i grader) mellan två vridningar. */
    fun angleBetweenDeg(a: FloatArray, b: FloatArray): Float {
        val dot = abs(a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]).coerceAtMost(1f)
        return (2.0 * acos(dot.toDouble()) * 180.0 / Math.PI).toFloat()
    }

    /** Mjuk blandning mellan två vridningar: t = 0 ger [a], t = 1 ger [b]. */
    fun slerp(a: FloatArray, b: FloatArray, t: Float, out: FloatArray = FloatArray(4)): FloatArray {
        var dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]
        // q och −q är samma vridning; välj den närmaste vägen.
        val sign = if (dot < 0f) -1f else 1f
        dot *= sign
        val wa: Float
        val wb: Float
        if (dot > 0.9995f) {
            // Nästan samma vridning: vanlig linjär blandning räcker och undviker division med noll.
            wa = 1f - t
            wb = t
        } else {
            val theta = acos(dot)
            val sinTheta = sin(theta)
            wa = sin((1f - t) * theta) / sinTheta
            wb = sin(t * theta) / sinTheta
        }
        for (i in 0..3) out[i] = wa * a[i] + wb * sign * b[i]
        return normalize(out)
    }

    /** Två vridningar efter varandra: först [b], sedan [a] (som matriserna a · b). */
    fun multiply(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(4)): FloatArray {
        val x = a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1]
        val y = a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0]
        val z = a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3]
        val w = a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
        out[0] = x; out[1] = y; out[2] = z; out[3] = w
        return normalize(out)
    }

    /** Den omvända vridningen. */
    fun inverse(q: FloatArray, out: FloatArray = FloatArray(4)): FloatArray {
        out[0] = -q[0]; out[1] = -q[1]; out[2] = -q[2]; out[3] = q[3]
        return out
    }

    private fun normalize(q: FloatArray): FloatArray {
        val length = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (length > 0f) for (i in 0..3) q[i] /= length
        return q
    }
}
