/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.physics

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal object Quat {
    private val R = DoubleArray(9)

    fun toMatrix(q: DoubleArray, m: DoubleArray) {
        val x = q[0]
        val y = q[1]
        val z = q[2]
        val w = q[3]
        val xx = x * x
        val yy = y * y
        val zz = z * z
        val xy = x * y
        val xz = x * z
        val yz = y * z
        val wx = w * x
        val wy = w * y
        val wz = w * z
        m[0] = 1.0 - 2.0 * (yy + zz)
        m[1] = 2.0 * (xy - wz)
        m[2] = 2.0 * (xz + wy)
        m[3] = 2.0 * (xy + wz)
        m[4] = 1.0 - 2.0 * (xx + zz)
        m[5] = 2.0 * (yz - wx)
        m[6] = 2.0 * (xz - wy)
        m[7] = 2.0 * (yz + wx)
        m[8] = 1.0 - 2.0 * (xx + yy)
    }

    fun fromMatrix(m: DoubleArray, q: DoubleArray) {
        val trace = m[0] + m[4] + m[8]
        if (trace > 0.0) {
            val s = sqrt(trace + 1.0) * 2.0
            q[3] = 0.25 * s
            q[0] = (m[7] - m[5]) / s
            q[1] = (m[2] - m[6]) / s
            q[2] = (m[3] - m[1]) / s
        } else if (m[0] > m[4] && m[0] > m[8]) {
            val s = sqrt(1.0 + m[0] - m[4] - m[8]) * 2.0
            q[3] = (m[7] - m[5]) / s
            q[0] = 0.25 * s
            q[1] = (m[1] + m[3]) / s
            q[2] = (m[2] + m[6]) / s
        } else if (m[4] > m[8]) {
            val s = sqrt(1.0 + m[4] - m[0] - m[8]) * 2.0
            q[3] = (m[2] - m[6]) / s
            q[0] = (m[1] + m[3]) / s
            q[1] = 0.25 * s
            q[2] = (m[5] + m[7]) / s
        } else {
            val s = sqrt(1.0 + m[8] - m[0] - m[4]) * 2.0
            q[3] = (m[3] - m[1]) / s
            q[0] = (m[2] + m[6]) / s
            q[1] = (m[5] + m[7]) / s
            q[2] = 0.25 * s
        }
        normalize(q)
    }

    fun normalize(q: DoubleArray) {
        val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (l < 1.0E-12) {
            q[0] = 0.0
            q[1] = 0.0
            q[2] = 0.0
            q[3] = 1.0
            return
        }
        q[0] = q[0] / l
        q[1] = q[1] / l
        q[2] = q[2] / l
        q[3] = q[3] / l
    }

    fun extractRotation(a: DoubleArray, q: DoubleArray, iterations: Int) {
        for (it in 0 until iterations) {
            toMatrix(q, R)
            var ox = 0.0
            var oy = 0.0
            var oz = 0.0
            var dot = 0.0
            for (c in 0 until 3) {
                val rx = R[c]
                val ry = R[3 + c]
                val rz = R[6 + c]
                val ax = a[c]
                val ay = a[3 + c]
                val az = a[6 + c]
                ox += ry * az - rz * ay
                oy += rz * ax - rx * az
                oz += rx * ay - ry * ax
                dot += rx * ax + ry * ay + rz * az
            }
            val k = 1.0 / (abs(dot) + 1.0E-9)
            ox *= k
            oy *= k
            oz *= k
            val w = sqrt(ox * ox + oy * oy + oz * oz)
            if (w < 1.0E-9) {
                break
            }
            val s = sin(w * 0.5) / w
            val pw = cos(w * 0.5)
            val px = ox * s
            val py = oy * s
            val pz = oz * s
            val nx = pw * q[0] + px * q[3] + py * q[2] - pz * q[1]
            val ny = pw * q[1] - px * q[2] + py * q[3] + pz * q[0]
            val nz = pw * q[2] + px * q[1] - py * q[0] + pz * q[3]
            val nw = pw * q[3] - px * q[0] - py * q[1] - pz * q[2]
            q[0] = nx
            q[1] = ny
            q[2] = nz
            q[3] = nw
            normalize(q)
        }
    }

    fun nlerp(a: DoubleArray, b: DoubleArray, t: Double, out: DoubleArray) {
        val sign = if (a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3] < 0.0) -1.0 else 1.0
        for (i in 0 until 4) {
            out[i] = a[i] + (b[i] * sign - a[i]) * t
        }
        normalize(out)
    }
}
