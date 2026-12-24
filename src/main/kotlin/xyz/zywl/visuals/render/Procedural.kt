/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Rng

object Procedural {
    private val SPAN_X = DoubleArray(Vfx.MAX_POINTS)
    private val SPAN_Y = DoubleArray(Vfx.MAX_POINTS)
    private val SPAN_Z = DoubleArray(Vfx.MAX_POINTS)
    private val CX2 = DoubleArray(2)
    private val CY2 = DoubleArray(2)
    private val CZ2 = DoubleArray(2)

    private fun lattice(i: Int, seed: Int): Float = Rng.hash(i, seed) * 2.0f - 1.0f

    @JvmStatic
    fun noise(x: Float, seed: Int): Float {
        val i = floor(x.toDouble()).toInt()
        val f = x - i.toFloat()
        val u = f * f * (3.0f - 2.0f * f)
        val a = lattice(i, seed)
        val b = lattice(i + 1, seed)
        return a + (b - a) * u
    }

    @JvmStatic
    fun fbm(x: Float, seed: Int): Float =
        0.6f * noise(x, seed) + 0.28f * noise(x * 2.07f + 3.1f, seed + 17) + 0.12f * noise(x * 4.3f + 7.7f, seed + 31)

    @JvmStatic
    fun jagged(rng: Rng, offset: Int, cx: DoubleArray, cy: DoubleArray, cz: DoubleArray, controls: Int, depth: Int, jag: Double, flat: Boolean): Int {
        val per = 1 shl depth
        var out = offset
        var s = 0
        while (s + 1 < controls) {
            SPAN_X[0] = cx[s]
            SPAN_Y[0] = cy[s]
            SPAN_Z[0] = cz[s]
            SPAN_X[per] = cx[s + 1]
            SPAN_Y[per] = cy[s + 1]
            SPAN_Z[per] = cz[s + 1]
            val dx = cx[s + 1] - cx[s]
            val dy = cy[s + 1] - cy[s]
            val dz = cz[s + 1] - cz[s]
            var amp = sqrt(dx * dx + dy * dy + dz * dz) * jag
            var step = per
            while (step > 1) {
                val half = step shr 1
                var i = half
                while (i < per) {
                    val a = i - half
                    val b = i + half
                    val sx = SPAN_X[b] - SPAN_X[a]
                    val sy = SPAN_Y[b] - SPAN_Y[a]
                    val sz = SPAN_Z[b] - SPAN_Z[a]
                    val px: Double
                    val py: Double
                    val pz: Double
                    if (flat) {
                        px = -sz
                        py = 0.0
                        pz = sx
                    } else {
                        val rx = rng.signed().toDouble()
                        val ry = rng.signed().toDouble()
                        val rz = rng.signed().toDouble()
                        val len2 = sx * sx + sy * sy + sz * sz
                        val k = if (len2 < 1.0E-12) 0.0 else (rx * sx + ry * sy + rz * sz) / len2
                        px = rx - sx * k
                        py = ry - sy * k
                        pz = rz - sz * k
                    }
                    val pl = sqrt(px * px + py * py + pz * pz)
                    val push = if (pl < 1.0E-12) 0.0 else amp * rng.signed().toDouble() / pl
                    SPAN_X[i] = (SPAN_X[a] + SPAN_X[b]) * 0.5 + px * push
                    SPAN_Y[i] = (SPAN_Y[a] + SPAN_Y[b]) * 0.5 + py * push
                    SPAN_Z[i] = (SPAN_Z[a] + SPAN_Z[b]) * 0.5 + pz * push
                    i += step
                }
                amp *= 0.5
                step = step shr 1
            }
            var i = if (s == 0) 0 else 1
            while (i <= per && out < Vfx.MAX_POINTS) {
                Vfx.X[out] = SPAN_X[i]
                Vfx.Y[out] = SPAN_Y[i]
                Vfx.Z[out] = SPAN_Z[i]
                out++
                i++
            }
            s++
        }
        return out - offset
    }

    @JvmStatic
    fun bolt(rng: Rng, offset: Int, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, depth: Int, jag: Double): Int {
        CX2[0] = x0
        CY2[0] = y0
        CZ2[0] = z0
        CX2[1] = x1
        CY2[1] = y1
        CZ2[1] = z1
        return jagged(rng, offset, CX2, CY2, CZ2, 2, depth, jag, false)
    }

    @JvmStatic
    fun tendril(offset: Int, n: Int, x: Double, y: Double, z: Double, angle: Double, step: Double, wiggle: Float, freq: Float, seed: Int) {
        var px = x
        var pz = z
        var i = 0
        while (i < n && offset + i < Vfx.MAX_POINTS) {
            Vfx.X[offset + i] = px
            Vfx.Y[offset + i] = y
            Vfx.Z[offset + i] = pz
            val a = angle + (wiggle * fbm((i.toDouble() * step * freq.toDouble()).toFloat(), seed)).toDouble()
            px += cos(a) * step
            pz += sin(a) * step
            i++
        }
    }
}
