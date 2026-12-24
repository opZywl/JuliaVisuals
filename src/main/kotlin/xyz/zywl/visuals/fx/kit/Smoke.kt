/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.fx.look.KeepVisible
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

object Smoke {
    const val CELLS = 4
    private val SHEET = KitTextures.Painted("smoke sheet") { paintSheet() }
    private val WISPS = KitTextures.Painted("smoke wisps") { paintWisps() }

    internal fun warmUp() {
        SHEET.warm()
        WISPS.warm()
    }

    @JvmStatic
    fun alphaOf(color: Int, a: Float): Int =
        (Math.round(255f * Easing.clamp01(a) * ((color ushr 24).toFloat() / 255f)) shl 24) or (color and 0xFFFFFF)

    @JvmStatic
    fun readable(keep: KeepVisible, cam: Camera, bodyX: Double, bodyZ: Double, x: Double, y: Double, z: Double, half: Double, a: Float, stack: Double): Float {
        val side = (x - bodyX) * cam.rightX + (z - bodyZ) * cam.rightZ
        val shift = min(abs(side), half) * sign(side)
        val f = keep.darkFront(x - cam.rightX * shift, y, z - cam.rightZ * shift)
        if (f <= 0f) {
            return a
        }
        val layer = 1f - (1f - keep.darkCap()).toDouble().pow(1.0 / stack).toFloat()
        return if (a > layer) a + (layer - a) * f else a
    }

    @JvmStatic
    fun mist(cx: Double, y: Double, cz: Double, half: Double, turn: Double, cell: Int, col: Int) {
        if ((col ushr 24) == 0) {
            return
        }
        val tex = sheet()
        val ca = cos(turn) * half
        val sa = sin(turn) * half
        val u0 = (cell.toFloat() / CELLS.toFloat()).toDouble()
        val u1 = ((cell + 1).toFloat() / CELLS.toFloat()).toDouble()
        Vfx.quadUV(
            tex,
            cx - ca + sa, y, cz - sa - ca, u0, 0.0, col,
            cx + ca + sa, y, cz + sa - ca, u1, 0.0, col,
            cx + ca - sa, y, cz + sa + ca, u1, 1.0, col,
            cx - ca - sa, y, cz - sa + ca, u0, 1.0, col,
        )
    }

    @JvmStatic
    fun crack(x0: Double, y: Double, z0: Double, x1: Double, z1: Double, w: Double, col: Int) {
        val dx = x1 - x0
        val dz = z1 - z0
        val l = sqrt(dx * dx + dz * dz)
        if (l < 1.0E-6 || (col ushr 24) == 0) {
            return
        }
        val nx = -dz / l * w * 0.5
        val nz = dx / l * w * 0.5
        Vfx.quadUV(
            Textures.LINE_GLOW,
            x0 - nx, y, z0 - nz, 0.0, 0.0, col,
            x1 - nx, y, z1 - nz, 1.0, 0.0, col,
            x1 + nx, y, z1 + nz, 1.0, 1.0, col,
            x0 + nx, y, z0 + nz, 0.0, 1.0, col,
        )
    }

    @JvmStatic
    fun ember(x: Double, y: Double, z: Double, glow: Float, spark: Float, color: Int, a: Float) {
        if (a <= 0.004f) {
            return
        }
        Vfx.sprite(Textures.GLOW, x, y, z, glow.toDouble(), 0f, ColorUtil.mulAlpha(color, 0.35f * a))
        Vfx.sprite(Textures.SPARK, x, y, z, spark.toDouble(), 0f, ColorUtil.mulAlpha(ColorUtil.core(color), 0.8f * a))
    }

    @JvmStatic
    fun curl(x: Double, y: Double, z: Double, t: Double, scale: Double, out: DoubleArray) {
        val e = 0.08
        val k = 1.0 / (2.0 * e)
        val w = t * 0.35
        val ys = y * scale
        val zs = z * scale
        val ahead = noise(x, ys + e, zs + w)
        val xs = x * scale
        val dAy = (ahead - noise(xs, ys - e, zs + w)) * k
        val dAz = (noise(xs, ys, zs + e + w) - noise(xs, ys, zs - e + w)) * k
        val dBx = (noise(xs + e + 31.4, ys, zs - w) - noise(xs - e + 31.4, ys, zs - w)) * k
        val dBz = (noise(xs + 31.4, ys, zs + e - w) - noise(xs + 31.4, ys, zs - e - w)) * k
        val dCx = (noise(xs + e - w, ys + 47.2, zs) - noise(xs - e - w, ys + 47.2, zs)) * k
        val dCy = (noise(xs - w, ys + e + 47.2, zs) - noise(xs - w, ys - e + 47.2, zs)) * k
        out[0] = (dCy - dBz) * 0.5
        out[1] = (dAz - dCx) * 0.5
        out[2] = (dBx - dAy) * 0.5
    }

    private fun noise(x: Double, y: Double, z: Double): Double {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val iz = floor(z).toInt()
        var fx = x - ix.toDouble()
        var fy = y - iy.toDouble()
        var fz = z - iz.toDouble()
        fx = fx * fx * (3.0 - 2.0 * fx)
        fy = fy * fy * (3.0 - 2.0 * fy)
        fz = fz * fz * (3.0 - 2.0 * fz)
        val a = lerp(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx)
        val b = lerp(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx)
        val c = lerp(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx)
        val d = lerp(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx)
        return lerp(lerp(a, b, fy), lerp(c, d, fy), fz)
    }

    private fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

    private fun hash(x: Int, y: Int, z: Int): Double {
        var h = x * 374761393 + y * 668265263 + z * 1274126177
        h = (h xor (h ushr 13)) * 1103515245
        return ((h xor (h ushr 16)) and 0xFFFF).toDouble() / 65535.0
    }

    @JvmStatic
    fun wisps(): Int = WISPS.texture()

    private fun paintWisps(): Array<KitTextures.Image> {
        val w = 256
        val h = 64
        val px = IntArray(w * h)
        val r = Random(14871L)
        val gu = intArrayOf(4, 8, 16)
        val gv = intArrayOf(2, 3, 5)
        val grids = Array(3) { o -> FloatArray(gu[o] * (gv[o] + 1)) }
        for (o in 0 until 3) {
            for (i in grids[o].indices) {
                grids[o][i] = r.nextFloat()
            }
        }
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val across = abs(v * 2f - 1f)
            val core = 1f - Easing.smoothstep(0f, 0.85f, across)
            for (x in 0 until w) {
                var n = 0f
                var amp = 0.55f
                var sum = 0f
                for (o in 0 until 3) {
                    val fx = (x * gu[o]).toFloat() / w.toFloat()
                    val fy = v * gv[o].toFloat()
                    val x0 = fx.toInt()
                    val y0 = min(gv[o] - 1, fy.toInt())
                    var tx = fx - x0.toFloat()
                    var ty = fy - y0.toFloat()
                    tx = tx * tx * (3f - 2f * tx)
                    ty = ty * ty * (3f - 2f * ty)
                    val x1 = (x0 + 1) % gu[o]
                    val g = grids[o]
                    val a = g[y0 * gu[o] + x0]
                    val b = g[y0 * gu[o] + x1]
                    val c = g[(y0 + 1) * gu[o] + x0]
                    val d = g[(y0 + 1) * gu[o] + x1]
                    n += amp * ((a + (b - a) * tx) * (1f - ty) + (c + (d - c) * tx) * ty)
                    sum += amp
                    amp *= 0.5f
                }
                n /= sum
                val a = Easing.clamp01((core - 0.2f) * 1.25f + (n - 0.5f) * 1.2f)
                val shade = Math.round((0.8f + 0.2f * n) * 255f)
                px[y * w + x] = (Math.round(a * 255f) shl 24) or (shade shl 16) or (shade shl 8) or shade
            }
        }
        return arrayOf(KitTextures.Image.argb(px, w, h, true, true))
    }

    @JvmStatic
    fun sheet(): Int = SHEET.texture()

    private fun paintSheet(): Array<KitTextures.Image> {
        val cell = 128
        val w = cell * CELLS
        val px = IntArray(w * cell)
        val r = Random(368846L)
        val sizes = intArrayOf(6, 12, 24)
        for (v in 0 until CELLS) {
            val grids = Array(3) { o -> FloatArray((sizes[o] + 1) * (sizes[o] + 1)) }
            for (o in 0 until 3) {
                for (i in grids[o].indices) {
                    grids[o][i] = r.nextFloat()
                }
            }
            for (y in 0 until cell) {
                for (x in 0 until cell) {
                    var n = 0f
                    var amp = 0.55f
                    var sum = 0f
                    for (o in 0 until 3) {
                        val g = sizes[o]
                        val fx = (x * g).toFloat() / cell.toFloat()
                        val fy = (y * g).toFloat() / cell.toFloat()
                        val x0 = fx.toInt()
                        val y0 = fy.toInt()
                        var tx = fx - x0.toFloat()
                        var ty = fy - y0.toFloat()
                        tx = tx * tx * (3f - 2f * tx)
                        ty = ty * ty * (3f - 2f * ty)
                        val gr = grids[o]
                        val row = g + 1
                        val a = gr[y0 * row + x0]
                        val b = gr[y0 * row + x0 + 1]
                        val cc = gr[(y0 + 1) * row + x0]
                        val d = gr[(y0 + 1) * row + x0 + 1]
                        n += amp * ((a + (b - a) * tx) * (1f - ty) + (cc + (d - cc) * tx) * ty)
                        sum += amp
                        amp *= 0.5f
                    }
                    n /= sum
                    val dx = (x.toFloat() + 0.5f) / cell.toFloat() * 2f - 1f
                    val dy = (y.toFloat() + 0.5f) / cell.toFloat() * 2f - 1f
                    val rr = sqrt(dx * dx + dy * dy)
                    var fall = max(0f, 1f - rr)
                    fall = fall * fall * (3f - 2f * fall)
                    val a = Easing.clamp01((n - 0.26f) * 3f) * fall
                    val shade = Math.round((0.82f + 0.18f * n) * 255f)
                    px[y * w + v * cell + x] = (Math.round(a * 255f) shl 24) or (shade shl 16) or (shade shl 8) or shade
                }
            }
        }
        return arrayOf(KitTextures.Image.argb(px, w, cell, true, false))
    }

    enum class EdgeLight(private val displayName: String, private val description: String) : Displayable {
        AUTO("Auto", "When it is dark round the target (Night Visibility)"),
        ON("On", "Always"),
        OFF("Off", "Never");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    class Puffs(capacity: Int) {
        @JvmField
        val x = DoubleArray(capacity)

        @JvmField
        val y = DoubleArray(capacity)

        @JvmField
        val z = DoubleArray(capacity)

        @JvmField
        val size = FloatArray(capacity)

        @JvmField
        val alpha = FloatArray(capacity)

        @JvmField
        val turn = FloatArray(capacity)

        @JvmField
        val cell = IntArray(capacity)

        @JvmField
        var count = 0

        private val depth = DoubleArray(capacity)
        private val order = IntArray(capacity)

        fun capacity(): Int = x.size

        fun sort(cam: Camera) {
            for (k in 0 until count) {
                depth[k] = (x[k] - cam.posX) * cam.forwardX + (y[k] - cam.posY) * cam.forwardY + (z[k] - cam.posZ) * cam.forwardZ
                order[k] = k
            }
            for (i in 1 until count) {
                val v = order[i]
                val d = depth[v]
                var j = i - 1
                while (j >= 0 && depth[order[j]] < d) {
                    order[j + 1] = order[j]
                    j--
                }
                order[j + 1] = v
            }
        }

        fun order(i: Int): Int = order[i]

        fun draw(color: Int, alpha: Float, keep: KeepVisible?, cam: Camera, bodyX: Double, bodyZ: Double, stack: Double) {
            val tex = sheet()
            for (i in 0 until count) {
                val k = order[i]
                var a = alpha * this.alpha[k]
                if (keep != null) {
                    a = readable(keep, cam, bodyX, bodyZ, x[k], y[k], z[k], size[k].toDouble() * 0.5, a, stack)
                }
                if (a <= 0.004f) {
                    continue
                }
                val u0 = cell[k].toFloat() / CELLS.toFloat()
                val u1 = (cell[k] + 1).toFloat() / CELLS.toFloat()
                val h = size[k].toDouble() * 0.5
                Vfx.sprite(tex, x[k], y[k], z[k], h, h, turn[k], u0, 0f, u1, 1f, alphaOf(color, a))
            }
        }
    }
}
