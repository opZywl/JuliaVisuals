/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal class ThrowClaims {
    private val x = DoubleArray(SIZE)
    private val y = DoubleArray(SIZE)
    private val z = DoubleArray(SIZE)
    private val yaw = FloatArray(SIZE)
    private val held = IntArray(SIZE)
    private val open = IntArray(SIZE)
    private var ticks = 0

    fun tick(eyeX: Double, eyeY: Double, eyeZ: Double, heading: Float, kind: Int, uses: Int) {
        val i = ticks++ % SIZE
        x[i] = eyeX
        y[i] = eyeY
        z[i] = eyeZ
        yaw[i] = heading
        held[i] = kind
        open[i] = uses
    }

    fun claim(kind: Int, atX: Double, atY: Double, atZ: Double, reach: Double, window: Int, heading: Float): Boolean {
        val newest = ticks - 1
        val oldest = max(0, newest - min(max(0, window), SIZE - 2))
        for (t in oldest..newest) {
            val i = t % SIZE
            if (open[i] <= 0 || !holds(t, kind) || !aims(t, heading) || distance(t, atX, atY, atZ) > reach) continue
            open[i]--
            return true
        }
        return false
    }

    fun clear() {
        ticks = 0
        open.fill(0)
    }

    private fun holds(t: Int, kind: Int): Boolean = held[t % SIZE] == kind || t > 0 && held[(t - 1) % SIZE] == kind

    private fun aims(t: Int, heading: Float): Boolean =
        heading.isNaN() || apart(yaw[t % SIZE], heading) <= AIM || t > 0 && apart(yaw[(t - 1) % SIZE], heading) <= AIM

    private fun distance(t: Int, px: Double, py: Double, pz: Double): Double {
        val i = t % SIZE
        val before = if (t > 0) (t - 1) % SIZE else i
        val after = if (t + 1 < ticks) (t + 1) % SIZE else i
        return sqrt(min(toStep(before, i, px, py, pz), toStep(i, after, px, py, pz)))
    }

    private fun toStep(a: Int, b: Int, px: Double, py: Double, pz: Double): Double {
        val dx = x[b] - x[a]
        val dy = y[b] - y[a]
        val dz = z[b] - z[a]
        val long = dx * dx + dy * dy + dz * dz
        val u = if (long < 1.0E-9) 0.0 else (((px - x[a]) * dx + (py - y[a]) * dy + (pz - z[a]) * dz) / long).coerceIn(0.0, 1.0)
        val ex = x[a] + dx * u - px
        val ey = y[a] + dy * u - py
        val ez = z[a] + dz * u - pz
        return ex * ex + ey * ey + ez * ez
    }

    companion object {
        const val SIZE = 40
        const val AIM = 25.0f

        fun apart(a: Float, b: Float): Float {
            val d = abs(a - b) % 360.0f
            return if (d > 180.0f) 360.0f - d else d
        }
    }
}
