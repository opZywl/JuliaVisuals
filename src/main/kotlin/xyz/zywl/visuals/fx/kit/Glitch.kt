/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import net.minecraft.client.renderer.texture.TextureUtil
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object Glitch {
    private const val GLYPHS = 99
    private const val CELL = 64
    private const val ATLAS_HEIGHT = 512
    private const val OPAQUE = 0xFF000000.toInt()
    private const val GOLDEN = 0x9E3779B1.toInt()
    private val ADVANCE = FloatArray(GLYPHS)
    private val MOD_FONT_ATLAS = KitTextures.Painted("glitch glyphs") { arrayOf(paintAtlas(true)) }
    private var atlas = 0
    private var atlasModFont = false

    internal fun warmUp() {
        if (Ui.bold != null) {
            MOD_FONT_ATLAS.warm()
        }
    }

    @JvmStatic
    fun reduceFlashing(): Boolean = Core.instance?.isReduceFlashing == true

    @JvmStatic
    fun hash(a: Int, b: Int): Float {
        var h = (a * 0x27D4EB2D) xor ((b + 0x165667B1) * GOLDEN)
        h = h xor (h ushr 15)
        h *= 0x85EBCA6B.toInt()
        h = h xor (h ushr 13)
        h *= 0xC2B2AE35.toInt()
        h = h xor (h ushr 16)
        return (h ushr 8).toFloat() / 16777216f
    }

    @JvmStatic
    fun alphaOf(color: Int, a: Float): Int =
        (Math.round(255f * Easing.clamp01(a) * ((color ushr 24).toFloat() / 255f)) shl 24) or (color and 0xFFFFFF)

    @JvmStatic
    fun scanlines(p: Plane, t: Double, speed: Double, w: Double, h: Double, a: Float, burst: Float, cg: Int, ca: Int, cb: Int) {
        val bandH = 0.32
        for (band in 0 until 2) {
            val q = (t * 0.12 * speed + band.toDouble() * 0.5) % 1.0
            val center = h - q * (2.0 * h + bandH) + bandH * 0.5
            for (i in 0 until 7) {
                val v = center - bandH * 0.5 + i.toDouble() * bandH / 6.0
                if (v < -h || v > h) {
                    continue
                }
                val k = sin(PI * i.toDouble() / 6.0).toFloat()
                val col = when (i % 3) {
                    0 -> ca
                    1 -> cb
                    else -> cg
                }
                p.rect(-w, v - 0.004, w, v + 0.004, alphaOf(col, a * (0.16f + 0.3f * burst) * k))
            }
        }
    }

    @JvmStatic
    fun blocks(p: Plane, seed: Int, burst: Float, w: Double, h: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int, peak: Float) {
        val n = 4 + Math.round(10f * burst)
        for (i in 0 until n) {
            val r0 = hash(seed, i * 5)
            val r1 = hash(seed, i * 5 + 1)
            val r2 = hash(seed, i * 5 + 2)
            val r3 = hash(seed, i * 5 + 3)
            val side = (r0 * 4f).toInt()
            val along = (r1 * 2f - 1f).toDouble()
            val bw = 0.08 + 0.42 * r2.toDouble()
            val bh = 0.025 + 0.1 * r3.toDouble() * r3.toDouble()
            var u: Double
            val v: Double
            if (side < 2) {
                u = along * w
                v = (if (side == 0) 1.0 else -1.0) * h
            } else {
                u = (if (side == 2) 1.0 else -1.0) * w
                v = along * h
            }
            val core = if ((i and 1) == 0) cg else if ((i and 2) == 0) ca else cb
            u += (hash(seed, i * 5 + 4).toDouble() - 0.5) * 0.5 * burst.toDouble()
            p.splitRect(
                u - bw / 2.0, v - bh / 2.0, u + bw / 2.0, v + bh / 2.0, d * 1.5,
                alphaOf(ca, a * 0.75f * burst), alphaOf(cb, a * 0.75f * burst), alphaOf(core, a * peak * burst),
            )
        }
    }

    @JvmStatic
    fun streaks(p: Plane, seed: Int, k: Float, cols: Int, w: Double, top: Double, reach: Double, a: Float, ca: Int, cb: Int, cg: Int) {
        if (k <= 0.02f) {
            return
        }
        val segs = 6
        for (i in 0 until cols) {
            val r0 = hash(seed + 3, i)
            val r1 = hash(seed + 5, i)
            val u = (r0 * 2f - 1f).toDouble() * w * 0.95
            val cw = 0.04 + 0.06 * r1.toDouble()
            val len = (0.25 + 0.75 * hash(seed + 7, i).toDouble()) * k.toDouble() * reach
            for (s in 0 until segs) {
                val v0 = top - len * s.toDouble() / segs.toDouble()
                val v1 = top - len * (s + 1).toDouble() / segs.toDouble()
                val fade = 1f - s.toFloat() / segs.toFloat()
                val col = when (s % 3) {
                    0 -> cg
                    1 -> ca
                    else -> cb
                }
                val shift = (hash(i * 13 + s, seed).toDouble() - 0.5) * cw * 0.8
                p.rect(u + shift - cw / 2.0, v1, u + shift + cw / 2.0, v0, alphaOf(col, a * 0.7f * fade * k))
            }
        }
    }

    @JvmStatic
    fun crtHeight(out: Float): Float = 1f - Easing.inCubic(Easing.clamp01(out / 0.55f))

    @JvmStatic
    fun crtWidth(out: Float): Float = 1f - Easing.inCubic(Easing.clamp01((out - 0.55f) / 0.3f))

    @JvmStatic
    fun crtDot(out: Float): Float = Easing.smoothstep(0.75f, 0.85f, out) * (1f - Easing.clamp01((out - 0.85f) / 0.15f))

    @JvmStatic
    fun textWidth(s: CharSequence): Double {
        var w = 0.0
        for (i in 0 until s.length) {
            w += ADVANCE[index(s[i])].toDouble()
        }
        return w
    }

    private fun index(ch: Char): Int {
        if (ch >= ' ' && ch < '\u007f') {
            return ch - ' '
        }
        return when (ch) {
            '░' -> 95
            '▒' -> 96
            '▓' -> 97
            '█' -> 98
            else -> 31
        }
    }

    @JvmStatic
    fun atlas(): Int {
        val modFont = Ui.bold != null
        if (atlas == 0 || (modFont && !atlasModFont)) {
            val tex: Int
            val advance: FloatArray
            if (modFont) {
                tex = MOD_FONT_ATLAS.texture()
                advance = MOD_FONT_ATLAS.extra(0) as FloatArray
            } else {
                val im = paintAtlas(false)
                tex = im.upload()
                advance = im.extra as FloatArray
            }
            System.arraycopy(advance, 0, ADVANCE, 0, ADVANCE.size)
            if (atlas != 0) {
                TextureUtil.deleteTexture(atlas)
            }
            atlas = tex
            atlasModFont = modFont
        }
        return atlas
    }

    private fun paintAtlas(modFont: Boolean): KitTextures.Image {
        val advance = FloatArray(ADVANCE.size)
        val w = CELL * 16
        val h = ATLAS_HEIGHT
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        g.font = if (modFont) Ui.bold!!.awt(46f) else Font("SansSerif", Font.BOLD, 46)
        g.color = Color.WHITE
        val fm = g.fontMetrics
        for (i in 0 until 95) {
            val ch = (32 + i).toChar()
            val x = i % 16 * CELL
            val y = i / 16 * CELL
            g.drawString(ch.toString(), x + 4, y + 50)
            advance[i] = (fm.charWidth(ch) + 3).toFloat() / CELL.toFloat()
        }
        for (k in 0 until 4) {
            val i = 95 + k
            val x0 = i % 16 * CELL
            val y0 = i / 16 * CELL
            for (by in 0 until 7) {
                for (bx in 0 until 5) {
                    val fill = when (k) {
                        0 -> (bx + by * 2) % 4 == 0
                        1 -> (bx + by) % 2 == 0
                        2 -> (bx + by * 2) % 4 != 0
                        else -> true
                    }
                    if (fill) {
                        g.fillRect(x0 + 4 + bx * 8, y0 + 4 + by * 8, 8, 8)
                    }
                }
            }
            advance[i] = 0.71875f
        }
        g.dispose()
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        for (i in px.indices) {
            px[i] = (px[i] and OPAQUE) or 0xFFFFFF
        }
        return KitTextures.Image.argb(px, w, h, true, false).with(advance)
    }

    class Plane {
        @JvmField
        var ox = 0.0

        @JvmField
        var oy = 0.0

        @JvmField
        var oz = 0.0

        @JvmField
        var rx = 0.0

        @JvmField
        var ry = 0.0

        @JvmField
        var rz = 0.0

        @JvmField
        var ux = 0.0

        @JvmField
        var uy = 0.0

        @JvmField
        var uz = 0.0

        fun set(ox: Double, oy: Double, oz: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double) {
            this.ox = ox
            this.oy = oy
            this.oz = oz
            this.rx = rx
            this.ry = ry
            this.rz = rz
            this.ux = ux
            this.uy = uy
            this.uz = uz
        }

        private fun px(u: Double, v: Double): Double = ox + rx * u + ux * v

        private fun py(u: Double, v: Double): Double = oy + ry * u + uy * v

        private fun pz(u: Double, v: Double): Double = oz + rz * u + uz * v

        fun rect(u0: Double, v0: Double, u1: Double, v1: Double, col: Int) {
            if ((col ushr 24) == 0) {
                return
            }
            Vfx.quadUV(
                Textures.WHITE,
                px(u0, v0), py(u0, v0), pz(u0, v0), 0.5, 0.5, col,
                px(u1, v0), py(u1, v0), pz(u1, v0), 0.5, 0.5, col,
                px(u1, v1), py(u1, v1), pz(u1, v1), 0.5, 0.5, col,
                px(u0, v1), py(u0, v1), pz(u0, v1), 0.5, 0.5, col,
            )
        }

        fun splitRect(u0: Double, v0: Double, u1: Double, v1: Double, d: Double, a: Int, b: Int, core: Int) {
            if (d > 5.0E-4) {
                rect(u0 - d, v0, u1 - d, v1, a)
                rect(u0 + d, v0, u1 + d, v1, b)
            }
            rect(u0, v0, u1, v1, core)
        }

        fun text(tex: Int, s: CharSequence, u: Double, v: Double, gh: Double, col: Int) {
            if ((col ushr 24) == 0) {
                return
            }
            var x = u
            for (i in 0 until s.length) {
                val g = index(s[i])
                val u0 = (g % 16).toFloat() / 16f
                val v0 = (g / 16).toFloat() * 64f / 512f
                val u1 = u0 + 0.0625f
                val v1 = v0 + 0.125f
                val x1 = x + gh
                val y0 = v - gh * 0.22
                val y1 = v + gh * 0.78
                Vfx.quadUV(
                    tex,
                    px(x, y0), py(x, y0), pz(x, y0), u0.toDouble(), v1.toDouble(), col,
                    px(x1, y0), py(x1, y0), pz(x1, y0), u1.toDouble(), v1.toDouble(), col,
                    px(x1, y1), py(x1, y1), pz(x1, y1), u1.toDouble(), v0.toDouble(), col,
                    px(x, y1), py(x, y1), pz(x, y1), u0.toDouble(), v0.toDouble(), col,
                )
                x += ADVANCE[g].toDouble() * gh
            }
        }

        fun splitText(tex: Int, s: CharSequence, u: Double, v: Double, gh: Double, d: Double, a: Int, b: Int, core: Int) {
            if (d > 5.0E-4) {
                text(tex, s, u - d, v, gh, a)
                text(tex, s, u + d, v, gh, b)
            }
            text(tex, s, u, v, gh, core)
        }
    }

    class Bursts {
        @JvmField
        var seed = 0

        @JvmField
        var since = 9.0

        fun at(t: Double, perSecond: Double, seed0: Int, reduce: Boolean): Float {
            val rate = if (reduce) min(2.0, perSecond) else perSecond
            var slot = 1.0 / max(0.1, rate)
            if (reduce) {
                slot = max(slot, 0.52)
            }
            val k = floor(t / slot).toLong()
            var best = 0f
            since = 9.0
            for (j in k - 1L..k) {
                if (j < 1L) {
                    continue
                }
                val start = j.toDouble() * slot + if (reduce) slot * 0.5 else slot * 0.7 * hash(j.toInt(), seed0).toDouble()
                val age = t - start
                if (age < 0.0) {
                    continue
                }
                if (age < since) {
                    since = age
                    seed = j.toInt() * GOLDEN + seed0
                }
                val len = 0.06 + 0.14 * hash(j.toInt(), seed0 + 1).toDouble()
                if (age > len) {
                    continue
                }
                val e = if (reduce) {
                    Easing.smoothstep(0f, 0.04f, age.toFloat()) * (1f - Easing.smoothstep(len.toFloat() - 0.06f, len.toFloat(), age.toFloat()))
                } else {
                    1f
                }
                best = max(best, e)
            }
            return best
        }

        fun countForTest(perSecond: Double, reduce: Boolean): String {
            var starts = 0
            var most = 0
            var was = false
            val recent = ArrayDeque<Double>()
            var t = 0.3
            while (t < 20.3) {
                val on = at(t, perSecond, 1234, reduce) > 0f
                if (on && !was) {
                    starts++
                    recent.addLast(t)
                    while (!recent.isEmpty() && recent.peekFirst() < t - 1.0) {
                        recent.removeFirst()
                    }
                    most = max(most, recent.size)
                }
                was = on
                t += 0.002
            }
            return String.format(Locale.ROOT, "%d bursts in 20 s, at most %d in any second (Reduce Flashing %s)", starts, most, if (reduce) "on" else "off")
        }
    }
}
