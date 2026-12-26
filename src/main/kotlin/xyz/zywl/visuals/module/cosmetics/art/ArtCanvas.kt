/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import kotlin.math.max
import kotlin.math.min

internal class ArtCanvas(@JvmField val w: Int, @JvmField val h: Int) {
    private val tintImage = image()
    private val glowImage = image()
    private val glossImage = image()
    private val reliefImage = image()

    @JvmField val tint: Graphics2D = graphics(tintImage)
    @JvmField val glow: Graphics2D = graphics(glowImage)
    @JvmField val gloss: Graphics2D = graphics(glossImage)
    @JvmField val relief: Graphics2D = graphics(reliefImage)
    @JvmField val tall: Double = h.toDouble() / w

    init {
        flood(glowImage, 0xFF000000.toInt())
        flood(glossImage, 0xFF000000.toInt())
        flood(reliefImage, 0xFF808080.toInt())
    }

    private fun image(): BufferedImage = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)

    private fun flood(img: BufferedImage, argb: Int) {
        pixels(img).fill(argb)
    }

    private fun graphics(img: BufferedImage): Graphics2D {
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.scale(w.toDouble(), w.toDouble())
        return g
    }

    fun clip(shape: Shape?) {
        tint.clip = shape
        glow.clip = shape
        gloss.clip = shape
        relief.clip = shape
    }

    fun cut(shape: Shape) {
        val before = tint.composite
        tint.composite = AlphaComposite.Clear
        tint.fill(shape)
        tint.composite = before
    }

    fun stroke(g: Graphics2D, shape: Shape, width: Double, color: Color) {
        g.stroke = round(width)
        g.color = color
        g.draw(shape)
    }

    fun haloFromTint(radius: Double, strength: Float) {
        val src = pixels(tintImage)
        val a = FloatArray(src.size) { (src[it] ushr 24) / 255.0f }
        addGlow(a, radius, strength)
    }

    fun bloomGlow(radius: Double, strength: Float) {
        val src = pixels(glowImage)
        val a = FloatArray(src.size) { ((src[it] shr 16) and 0xFF) / 255.0f }
        addGlow(a, radius, strength)
    }

    private fun addGlow(a: FloatArray, radius: Double, strength: Float) {
        val soft = blurred(a, w, h, max(1, Math.round(radius * w).toInt()))
        val dst = pixels(glowImage)
        for (i in dst.indices) {
            val v = min(255, ((dst[i] shr 16) and 0xFF) + Math.round(soft[i] * strength * 255.0f))
            dst[i] = gray(v)
        }
    }

    fun shadeEdges(radius: Double, strength: Float) {
        val src = pixels(tintImage)
        val a = FloatArray(src.size) { (src[it] ushr 24) / 255.0f }
        val soft = blurred(a, w, h, max(1, Math.round(radius * w).toInt()))
        val dst = pixels(reliefImage)
        for (i in dst.indices) {
            if (a[i] <= 0.0f) continue
            val inside = min(1.0f, max(0.0f, (soft[i] - 0.5f) * 2.0f))
            val v = ((dst[i] shr 16) and 0xFF) * (1.0f - strength * (1.0f - inside))
            dst[i] = gray(Math.round(v))
        }
    }

    fun pack(): Array<IntArray> {
        for (g in arrayOf(tint, glow, gloss, relief)) g.dispose()
        val color = pixels(tintImage)
        bleed(color)
        val glowPx = pixels(glowImage)
        val glossPx = pixels(glossImage)
        val reliefPx = pixels(reliefImage)
        val wide = w * 2
        val out = IntArray(wide * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                out[y * wide + x] = color[i]
                out[y * wide + w + x] = OPAQUE or (glowPx[i] and 0xFF0000) or ((glossPx[i] shr 8) and 0xFF00) or ((reliefPx[i] shr 16) and 0xFF)
            }
        }
        return chain(out, wide, h)
    }

    private fun bleed(px: IntArray) {
        var from = px
        val step = IntArray(px.size)
        repeat(BLEED) {
            System.arraycopy(from, 0, step, 0, px.size)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val i = y * w + x
                    if (from[i] != 0) continue
                    var c = 0
                    if (x > 0) c = from[i - 1]
                    if (c == 0 && x < w - 1) c = from[i + 1]
                    if (c == 0 && y > 0) c = from[i - w]
                    if (c == 0 && y < h - 1) c = from[i + w]
                    if (c != 0) step[i] = (c and 0xFFFFFF) or 0x01000000
                }
            }
            System.arraycopy(step, 0, px, 0, px.size)
            from = px
        }
        for (i in px.indices) {
            if ((px[i] ushr 24) <= 1) px[i] = px[i] and 0xFFFFFF
        }
    }

    companion object {
        const val OPAQUE = 0xFF000000.toInt()
        private const val BLEED = 6

        @JvmField val A = Color(255, 0, 0)
        @JvmField val B = Color(0, 255, 0)
        @JvmField val C = Color(0, 0, 255)
        @JvmField val NONE = Color(0, 0, 0)

        fun mix(p: Color, q: Color, t: Double): Color {
            val k = min(1.0, max(0.0, t))
            return Color(
                Math.round(p.red + (q.red - p.red) * k).toInt(),
                Math.round(p.green + (q.green - p.green) * k).toInt(),
                Math.round(p.blue + (q.blue - p.blue) * k).toInt(),
                Math.round(p.alpha + (q.alpha - p.alpha) * k).toInt(),
            )
        }

        fun fade(c: Color, alpha: Double): Color =
            Color(c.red, c.green, c.blue, Math.round(255.0 * min(1.0, max(0.0, alpha))).toInt())

        fun white(alpha: Double): Color = fade(Color.WHITE, alpha)

        fun black(alpha: Double): Color = fade(Color.BLACK, alpha)

        fun round(width: Double): BasicStroke = BasicStroke(width.toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

        private fun gray(v: Int): Int {
            val g = min(255, max(0, v))
            return OPAQUE or (g shl 16) or (g shl 8) or g
        }

        private fun pixels(img: BufferedImage): IntArray = (img.raster.dataBuffer as DataBufferInt).data

        private fun chain(top: IntArray, w: Int, h: Int): Array<IntArray> {
            val levels = ArrayList<IntArray>()
            levels.add(top)
            var lw = w
            var lh = h
            while (lw > 1 || lh > 1) {
                val nw = max(1, lw / 2)
                val nh = max(1, lh / 2)
                levels.add(half(levels[levels.size - 1], lw, lh, nw, nh))
                lw = nw
                lh = nh
            }
            return levels.toTypedArray()
        }

        private fun half(src: IntArray, w: Int, h: Int, nw: Int, nh: Int): IntArray {
            val out = IntArray(nw * nh)
            val sx = w / nw
            val sy = h / nh
            for (y in 0 until nh) {
                for (x in 0 until nw) {
                    var a = 0
                    var r = 0
                    var g = 0
                    var b = 0
                    var weight = 0
                    for (yy in 0 until sy) {
                        for (xx in 0 until sx) {
                            val c = src[(y * sy + yy) * w + x * sx + xx]
                            val k = (c ushr 24) + 1
                            a += c ushr 24
                            r += ((c shr 16) and 0xFF) * k
                            g += ((c shr 8) and 0xFF) * k
                            b += (c and 0xFF) * k
                            weight += k
                        }
                    }
                    out[y * nw + x] = ((a / (sx * sy)) shl 24) or ((r / weight) shl 16) or ((g / weight) shl 8) or (b / weight)
                }
            }
            return out
        }

        fun blurred(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
            var from = src
            repeat(2) {
                from = box(box(from, w, h, radius, true), w, h, radius, false)
            }
            return from
        }

        private fun box(src: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean): FloatArray {
            val out = FloatArray(src.size)
            val lines = if (horizontal) h else w
            val length = if (horizontal) w else h
            val step = if (horizontal) 1 else w
            val norm = 1.0f / (2 * r + 1)
            for (line in 0 until lines) {
                val base = if (horizontal) line * w else line
                var sum = 0.0f
                for (k in 0..min(r, length - 1)) sum += src[base + k * step]
                for (k in 0 until length) {
                    out[base + k * step] = sum * norm
                    val add = k + r + 1
                    val drop = k - r
                    if (add < length) sum += src[base + add * step]
                    if (drop >= 0) sum -= src[base + drop * step]
                }
            }
            return out
        }
    }
}
