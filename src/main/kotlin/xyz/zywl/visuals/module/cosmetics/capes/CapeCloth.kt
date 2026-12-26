/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.CosmeticMotion

internal class CapeCloth {
    @JvmField val x = DoubleArray(SIZE)
    @JvmField val y = DoubleArray(SIZE)
    @JvmField val z = DoubleArray(SIZE)
    @JvmField val nx = DoubleArray(SIZE)
    @JvmField val ny = DoubleArray(SIZE)
    @JvmField val nz = DoubleArray(SIZE)
    private val angle = DoubleArray(PARTS) { REST }
    private val speed = DoubleArray(PARTS)

    fun step(dt: Double, m: CosmeticMotion, time: Double, wind: Double) {
        val t = min(0.05, max(0.0, dt))
        val run = min(1.15, m.run)
        val fall = min(1.0, max(0.0, -m.climb - 1.0) / 9.0) * (1.0 - m.fly)
        val lean = REST + 0.90 * run * (1.0 - 0.45 * m.sneak) + 0.38 * m.fly + 1.45 * fall - 0.06 * min(1.0, max(0.0, m.climb) / 5.0)
        for (i in 0 until PARTS) {
            val u = i / (PARTS - 1.0)
            val gust = wind * (0.045 + 0.10 * run + 0.10 * fall) * sin(time * (1.9 + 4.2 * run + 5.0 * fall) - u * 3.4) * (0.30 + 0.70 * u)
            val goal = lean * (1.0 - 0.24 * u) + gust
            val toward = if (i == 0) goal else goal * 0.5 + angle[i - 1] * 0.5
            speed[i] += ((toward - angle[i]) * STIFF - speed[i] * DAMP) * t
            angle[i] = (angle[i] + speed[i] * t).coerceIn(0.02, 2.5)
        }
    }

    fun shape(c: CosmeticContext, width: Double, length: Double, wind: Double) {
        val m = c.move
        val run = min(1.0, m.run + m.fly * 0.6)
        val part = length / (ROWS - 1)
        val top = TOP_Z + if (c.worn) 0.055 else 0.0
        var cy = -0.004 + c.lift + m.bob * 0.12
        var cz = top
        for (r in 0 until ROWS) {
            val v = r / (ROWS - 1.0)
            val f = v * (PARTS - 1.0001)
            val i = f.toInt()
            val a = angle[i] + (angle[i + 1] - angle[i]) * (f - i)
            val sa = sin(a)
            val ca = cos(a)
            if (r > 0) {
                cy -= ca * part
                cz += sa * part
            }
            for (k in 0 until COLUMNS) {
                val u = 2.0 * k / (COLUMNS - 1) - 1.0
                val fold = (0.006 + 0.020 * v) * sin(u * 7.4 + 0.6 * sin(c.time * 0.7 + v * 2.0))
                val wave = wind * (0.010 + 0.030 * run) * v * sin(c.time * (2.2 + 5.0 * run) - v * 6.0 + u * 1.7)
                val off = fold + wave - 0.028 * u * u * (1.0 - 0.45 * v)
                val o = r * COLUMNS + k
                x[o] = u * width * 0.5 * (1.0 + 0.11 * v) + m.turn * 0.12 * v * v
                y[o] = cy + sa * off
                z[o] = max(top - 0.012, cz + ca * off)
            }
        }
        for (r in 0 until ROWS) for (k in 0 until COLUMNS) normal(r, k)
    }

    private fun normal(r: Int, k: Int) {
        val a = r * COLUMNS + max(0, k - 1)
        val b = r * COLUMNS + min(COLUMNS - 1, k + 1)
        val d = max(0, r - 1) * COLUMNS + k
        val e = min(ROWS - 1, r + 1) * COLUMNS + k
        val ux = x[b] - x[a]
        val uy = y[b] - y[a]
        val uz = z[b] - z[a]
        val vx = x[d] - x[e]
        val vy = y[d] - y[e]
        val vz = z[d] - z[e]
        val px = uy * vz - uz * vy
        val py = uz * vx - ux * vz
        val pz = ux * vy - uy * vx
        val l = max(1.0E-9, sqrt(px * px + py * py + pz * pz))
        val o = r * COLUMNS + k
        nx[o] = px / l
        ny[o] = py / l
        nz[o] = pz / l
    }

    companion object {
        const val PARTS = 9
        const val COLUMNS = 15
        const val ROWS = 21
        private const val SIZE = COLUMNS * ROWS
        private const val REST = 0.11
        private const val STIFF = 62.0
        private const val DAMP = 9.5
        private const val TOP_Z = 0.146
    }
}
