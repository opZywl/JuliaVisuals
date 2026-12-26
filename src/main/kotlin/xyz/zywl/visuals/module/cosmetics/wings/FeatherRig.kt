/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.ColorUtil

internal class FeatherRig(private val bones: Bones, vararg layers: Row) {
    @JvmField val rows: Array<out Row> = layers
    @JvmField val count = layers.sumOf { it.count }
    @JvmField val x = DoubleArray(count)
    @JvmField val y = DoubleArray(count)
    @JvmField val z = DoubleArray(count)
    @JvmField val angle = DoubleArray(count)
    @JvmField val length = DoubleArray(count)
    @JvmField val width = DoubleArray(count)
    @JvmField val bow = DoubleArray(count)
    @JvmField val along = DoubleArray(count)
    @JvmField val row = IntArray(count)
    @JvmField val armX = DoubleArray(ARM)
    @JvmField val armY = DoubleArray(ARM)
    private val jx = DoubleArray(4)
    private val jy = DoubleArray(4)

    class Bones(
        val upper: Double = 0.36,
        val fore: Double = 0.44,
        val hand: Double = 0.34,
        val a1: Double = 58.0,
        val a2: Double = 16.0,
        val a3: Double = -14.0,
        val shut1: Double = 78.0,
        val shut2: Double = -30.0,
        val shut3: Double = -66.0,
        val x: Double = 0.0,
        val y: Double = 0.0,
    )

    class Row(
        val count: Int,
        val from: Double,
        val to: Double,
        val inner: Double,
        val outer: Double,
        val near: Double,
        val far: Double,
        val width: Double,
        val z: Double,
        val bow: Double = 0.25,
        val drop: Double = 0.12,
        val power: Double = 1.0,
        val shade: Double = 0.7,
        val shutInner: Double = -96.0,
        val shutOuter: Double = -80.0,
    )

    fun pose(spread: Double) {
        val k = spread.coerceIn(0.0, 1.25)
        val b = bones
        joint(0, b.x, b.y)
        step(1, b.upper, b.shut1 + (b.a1 - b.shut1) * k)
        step(2, b.fore, b.shut2 + (b.a2 - b.shut2) * k)
        step(3, b.hand, b.shut3 + (b.a3 - b.shut3) * k)
        for (i in 0 until ARM) {
            arm(i / (ARM - 1.0))
            armX[i] = atX
            armY[i] = atY
        }
        var n = 0
        for (r in rows.indices) {
            val row = rows[r]
            for (i in 0 until row.count) {
                val t = if (row.count == 1) 0.0 else i / (row.count - 1.0)
                arm(row.from + (row.to - row.from) * t)
                x[n] = atX
                y[n] = atY
                z[n] = row.z + i * Z_STEP
                val open = row.inner + (row.outer - row.inner) * t.pow(row.power)
                val shut = row.shutInner + (row.shutOuter - row.shutInner) * t
                angle[n] = Math.toRadians(shut + (open - shut) * k)
                val end = ((t - 0.8) / 0.2).coerceIn(0.0, 1.0)
                length[n] = (row.near + (row.far - row.near) * (1.0 - (1.0 - t).pow(1.35))) * (1.0 - row.drop * end * end)
                width[n] = row.width * (0.92 + 0.16 * t)
                bow[n] = row.bow * (0.35 + 0.65 * t)
                along[n] = t
                this.row[n] = r
                n++
            }
        }
    }

    private var atX = 0.0
    private var atY = 0.0

    private fun joint(i: Int, x: Double, y: Double) {
        jx[i] = x
        jy[i] = y
    }

    private fun step(i: Int, length: Double, degrees: Double) {
        val a = Math.toRadians(degrees)
        joint(i, jx[i - 1] + cos(a) * length, jy[i - 1] + sin(a) * length)
    }

    private fun arm(a: Double) {
        val f = (a * 3.0).coerceIn(0.0, 2.9999)
        val i = f.toInt()
        val t = f - i
        atX = curve(jx, i, t)
        atY = curve(jy, i, t)
    }

    private fun curve(p: DoubleArray, i: Int, t: Double): Double {
        val a = p[maxOf(0, i - 1)]
        val b = p[i]
        val c = p[i + 1]
        val d = p[minOf(3, i + 2)]
        return 0.5 * (2.0 * b + (c - a) * t + (2.0 * a - 5.0 * b + 4.0 * c - d) * t * t + (3.0 * b - a - 3.0 * c + d) * t * t * t)
    }

    inline fun each(behind: Boolean, action: (Int) -> Unit) {
        if (behind) {
            for (i in 0 until count) action(i)
        } else {
            for (i in count - 1 downTo 0) action(i)
        }
    }

    fun feather(s: Space, i: Int, color: Int, grow: Double = 1.0, wide: Double = 1.0) {
        strip(s, x[i], y[i], z[i], angle[i], length[i] * grow, width[i] * wide, bow[i], color, rows[row[i]].shade)
    }

    companion object {
        const val ARM = 17
        private const val Z_STEP = 0.0022
        private const val PARTS = 6
        private val TILT_COS = cos(0.62)
        private val TILT_SIN = sin(0.62)

        fun strip(
            s: Space, bx: Double, by: Double, bz: Double, angle: Double, length: Double, width: Double, bow: Double, color: Int, shade: Double,
        ) {
            var x = bx
            var y = by
            var first = -1
            for (i in 0..PARTS) {
                val t = i.toDouble() / PARTS
                val a = angle + bow * (t - 0.3)
                val dx = cos(a)
                val dy = sin(a)
                if (i > 0) {
                    x += dx * length / PARTS
                    y += dy * length / PARTS
                }
                val k = (shade + (1.0 - shade) * minOf(1.0, t * 2.4)).toFloat()
                val c = ColorUtil.shade(color, k)
                val half = width * 0.5
                for (j in -1..1) {
                    val side = -j * half
                    val nz = if (j == 0) 1.0 else TILT_COS
                    val nr = -j * TILT_SIN
                    s.map(x - dy * side, y + dx * side, bz - (if (j == 0) 0.0 else width * 0.075), -dy * nr, dx * nr, nz)
                    val at = ArtBatch.vertex(s, 0.5 + j * 0.5, t, c)
                    if (first < 0) first = at
                }
            }
            ArtBatch.grid(first, 3, PARTS + 1)
        }
    }
}
