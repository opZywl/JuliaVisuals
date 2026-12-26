/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.LinearGradientPaint
import java.awt.Paint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import xyz.zywl.visuals.module.watermark.SvgPath
import xyz.zywl.visuals.render.ColorUtil

internal object JuliaIconArt {
    const val LOWER = "M102.6 21c-7.9 11.4-9 27.7-12.2 41c-2.7 11-6.8 21.7-13.1 31.2c-3.9 6-8.9 11.8-14.9 15.8c-5.9 3.9-13 5.9-20 5.6" +
        "c-13.9-.4-26.3-9.3-27.8-23.7c-.5-4.8 .4-9.8 2.6-14.1c2.2-4.2 5.6-7.7 9.8-9.8c5.5-2.8 12.2-3 17.6 0c3.2 1.8 5.7 4.5 7.1 7.8" +
        "c5.6 13.2-8.5 26-19.6 15.1L35.9 86.1c1.9 1.8 4.1 2.9 6.7 2c7.9-2.7 5.1-16.2-5.4-17.3c-2.7-.2-5.5 .4-7.9 1.7c-2.2 1.2-4.1 3-5.5 5" +
        "c-9.3 13.3 3.9 32.3 21.6 25.3c15.3-6.1 21.4-23.9 27.4-37.8c3.3-7.4 6.6-14.8 10.1-22.1c3-6 5.9-12.1 9.8-17.6c2-2.6 4.2-5 6.7-7.3z"
    const val UPPER = "M72.7 45.5c-12.6 3.7-24.9-5.9-19.8-19.3c3.9-10.4 16.7-15 27-13.9c3.5 .4 6.7 1.7 10.1 2.6c2.2 .6 4.4 1.1 6.7 1.1" +
        "c5.2 .1 11.5-1.8 16.1-4.2L113.2 12.2c-2.4 2.8-4.6 5.6-7.6 7.7c-5.2 3.7-12 4.5-18.2 3.6c-2.1-.3-4.1-.9-6.2-1.2" +
        "c-5.9-.8-13.1-1-18.4 2.1c-9.9 5.6-4.6 19.4 8.5 16.1z"
    const val FRAMES = 16
    const val TILE = 32
    const val LETTER = 33
    const val PLAIN = 34
    const val RIM = 35
    const val COLUMNS = 8
    const val ROWS = 5
    const val EDGE = 2
    const val FINE = 2
    private const val MEDIUM_LOWER = "M103.6 21.8c-5.4 8-7.1 17.9-8.9 27.1c-4.1 21.5-9.7 42.8-26.8 58.1c-4.6 4.1-10.2 7.2-16.3 8.6c-17.5 3.9-37-5.6-38.8-24.7" +
        "c-.6-5.6 .6-11.2 3.4-16c3.3-5.5 8.6-9.7 14.8-11.1c7.6-1.8 15.3 .8 20.1 6.9L43.8 76.1c-2.7-3.4-7.2-4.4-11.3-3.1c-3.6 1.1-6.5 3.7-8.2 7" +
        "c-1.6 3.2-2.1 6.9-1.3 10.4c.9 4.1 3.4 8 7.1 10.1c12.3 7.1 24.9-4.7 31-14.5c3.8-6.2 6.4-13 9.3-19.6c5.3-12.4 13.2-30.9 21-41.5c2-2.9 4.4-5.4 7-7.7z"
    private const val MEDIUM_UPPER = "M73.1 46.9c-18.5 5.3-30.7-14.7-16.8-28.3c6.7-6.6 17.2-9 26.4-7.2c3 .6 5.8 1.8 8.8 2.5c6.7 1.7 14.7 .3 20.9-2.7" +
        "L113.6 12.8c-2.1 2.8-4.2 5.6-7 7.8c-13.7 10.8-28.7-2.1-42.4 4.6c-9.9 4.8-4.4 16.8 6.7 13.9z"
    private const val SMALL_LOWER = "M102.1 24.1c-2.6 8.6-4.8 17.4-6.8 26.1c-4.4 18.5-8.5 37.5-21.6 52.1c-3.9 4.4-8.4 8.3-13.9 10.7c-6.7 3.1-14.3 4.3-21.7 3.1" +
        "c-29.8-5-33.9-43.8-6.7-46.1L32.6 80c-14.2 2.5-6.8 22.4 11.1 19.2c3.6-.6 7.2-2 10-4.4c9.6-8.5 20.2-36.9 25.8-49.4c3.9-8.7 8-17.1 12.4-25.5z"
    private const val SMALL_UPPER = "M45.5 35.9c-.2-5.9 1.6-11.6 5.6-16c6.8-7.4 17.5-9.5 27.1-8.5c3.3 .3 6.4 1.2 9.6 1.5c7.3 .6 18.8-.1 25.3-3.1" +
        "L114.9 12.2c-4.7 5.2-9.4 10.5-16.3 12.8c-3.6 1.2-7.5 1.2-11.3 .8c-4.3-.4-8.3-1.8-12.5-2.2c-8.8-.8-19.5 2.1-20.3 12.5z"
    private const val BOX = 128.0
    private const val CORNER = 0.24
    private const val SMALL_BELOW = 20
    private const val MEDIUM_BELOW = 36
    private const val SHADOW = 0.44f
    private const val INK_MIDDLE = 0xFFFFF4FA.toInt()
    private const val INK_LOW = 0xFFFFD3EA.toInt()
    private const val INK_SHADOW = 0xFF5B0A63.toInt()

    fun cell(px: Int): Int = px * FINE + EDGE * 2

    fun paint(px: Int): IntArray {
        val out = IntArray(cell(px) * COLUMNS * cell(px) * ROWS)
        val tile = coverage(px) { it.fill(RoundRectangle2D.Double(0.0, 0.0, BOX, BOX, BOX * CORNER * 2.0, BOX * CORNER * 2.0)) }
        val frames = Array(FRAMES) { backdrop(px, it.toDouble() / FRAMES) }
        var low = 1.0f
        var high = 0.0f
        for (f in frames) for (c in f) {
            val l = ColorUtil.luminance(c)
            low = minOf(low, l)
            high = maxOf(high, l)
        }
        for (f in 0 until FRAMES) {
            put(px, out, f) { i -> (tile[i] shl 24) or (frames[f][i] and 0xFFFFFF) }
            put(px, out, f + FRAMES) { i ->
                val g = Math.round(255.0f * (0.58f + 0.42f * (ColorUtil.luminance(frames[f][i]) - low) / maxOf(0.01f, high - low)))
                (tile[i] shl 24) or (g shl 16) or (g shl 8) or g
            }
        }
        put(px, out, TILE) { i -> (tile[i] shl 24) or 0xFFFFFF }
        val letter = coverage(px) { letter(it, px) }
        val shadow = coverage(px) {
            it.translate(1.8, 4.4)
            letter(it, px)
        }
        put(px, out, LETTER) { i ->
            val a = letter[i] / 255.0f
            val b = shadow[i] / 255.0f * SHADOW * (1.0f - a)
            val row = ((i / cell(px) - EDGE).toFloat() / (px * FINE)).coerceIn(0.0f, 1.0f)
            val ink = if (row < 0.55f) ColorUtil.lerp(-1, INK_MIDDLE, row / 0.55f) else ColorUtil.lerp(INK_MIDDLE, INK_LOW, (row - 0.55f) / 0.45f)
            val sum = a + b
            ColorUtil.withAlpha(if (sum <= 0.0f) INK_SHADOW else ColorUtil.lerp(INK_SHADOW, ink, a / sum), sum)
        }
        put(px, out, PLAIN) { i -> (letter[i] shl 24) or 0xFFFFFF }
        val rim = coverage(px) {
            it.stroke = BasicStroke(7.0f)
            it.draw(RoundRectangle2D.Double(3.5, 3.5, BOX - 7.0, BOX - 7.0, BOX * CORNER * 2.0 - 7.0, BOX * CORNER * 2.0 - 7.0))
        }
        put(px, out, RIM) { i -> (rim[i] shl 24) or 0xFFFFFF }
        return out
    }

    private inline fun put(px: Int, out: IntArray, index: Int, color: (Int) -> Int) {
        val n = cell(px)
        val x0 = index % COLUMNS * n
        val y0 = index / COLUMNS * n
        for (y in 0 until n) for (x in 0 until n) out[(y0 + y) * n * COLUMNS + x0 + x] = color(y * n + x)
    }

    private fun canvas(px: Int, type: Int, draw: (Graphics2D) -> Unit): IntArray {
        val image = BufferedImage(cell(px), cell(px), type)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.translate(EDGE, EDGE)
        g.scale(px * FINE / BOX, px * FINE / BOX)
        draw(g)
        g.dispose()
        return image.getRGB(0, 0, cell(px), cell(px), null, 0, cell(px))
    }

    private fun coverage(px: Int, draw: (Graphics2D) -> Unit): IntArray {
        val out = canvas(px, BufferedImage.TYPE_INT_ARGB) {
            it.color = Color.WHITE
            draw(it)
        }
        for (i in out.indices) out[i] = out[i] ushr 24
        return out
    }

    private fun letter(g: Graphics2D, px: Int) {
        when {
            px < SMALL_BELOW -> strokes(g, SMALL_LOWER, SMALL_UPPER, 32.0, 75.0, 10.5, 50.0, 36.0, 8.5)
            px < MEDIUM_BELOW -> strokes(g, MEDIUM_LOWER, MEDIUM_UPPER, 47.5, 73.4, 7.5, 72.0, 43.0, 7.5)
            else -> strokes(g, LOWER, UPPER, 34.0, 88.0, 6.0, 72.0, 43.0, 5.4)
        }
    }

    private fun strokes(g: Graphics2D, lower: String, upper: String, ax: Double, ay: Double, a: Double, bx: Double, by: Double, b: Double) {
        g.translate(0.0, 1.5)
        g.fill(SvgPath.parse(lower))
        g.fill(SvgPath.parse(upper))
        g.fill(Ellipse2D.Double(ax - a, ay - a, a * 2.0, a * 2.0))
        g.fill(Ellipse2D.Double(bx - b, by - b, b * 2.0, b * 2.0))
    }

    private fun backdrop(px: Int, t: Double): IntArray = canvas(px, BufferedImage.TYPE_INT_RGB) { g ->
        val all = Rectangle2D.Double(-BOX, -BOX, BOX * 3.0, BOX * 3.0)
        g.paint = LinearGradientPaint(0.0f, 0.0f, 128.0f, 128.0f, floatArrayOf(0.0f, 0.45f, 1.0f), arrayOf(Color(0xFF9AB8), Color(0xF24A9C), Color(0x7440F2)))
        g.fill(all)
        val slow = drift(t, 0.35, 22.0, 12.0, 0.70, -4.0, 24.0)
        val quick = drift(t, 0.40, -26.0, 10.0, 0.75, -8.0, -14.0)
        blob(g, 30.0 + quick[0], 112.0 + quick[1], 58.0, 0xFF2F86)
        blob(g, 10.0 + slow[0], 6.0 + slow[1], 66.0, 0xFFCFA3)
        blob(g, 122.0 + quick[0], 24.0 + quick[1], 56.0, 0xD79BFF)
        g.rotate(Math.toRadians(-24.0), 64.0, 64.0)
        wave(g, 40.0 - BOX * (1.0 - t), -22.0, 0.34f)
        wave(g, 64.0 - BOX * t, 0.0, 0.42f)
        wave(g, 80.0 - BOX * (1.0 - t), 24.0, 0.42f)
    }

    private fun drift(t: Double, at: Double, x: Double, y: Double, then: Double, x2: Double, y2: Double): DoubleArray = when {
        t < at -> ease(t / at).let { doubleArrayOf(x * it, y * it) }
        t < then -> ease((t - at) / (then - at)).let { doubleArrayOf(x + (x2 - x) * it, y + (y2 - y) * it) }
        else -> ease((t - then) / (1.0 - then)).let { doubleArrayOf(x2 * (1.0 - it), y2 * (1.0 - it)) }
    }

    private fun ease(t: Double): Double = t * t * (3.0 - 2.0 * t)

    private fun blob(g: Graphics2D, x: Double, y: Double, r: Double, rgb: Int) {
        g.paint = RadialGradientPaint(x.toFloat(), y.toFloat(), r.toFloat(), floatArrayOf(0.0f, 1.0f), arrayOf(Color(rgb), Color(rgb and 0xFFFFFF, true)))
        g.fill(Ellipse2D.Double(x - r, y - r, r * 2.0, r * 2.0))
    }

    private fun wave(g: Graphics2D, dx: Double, dy: Double, alpha: Float) {
        val old: AffineTransform = g.transform
        val before: Paint = g.paint
        g.translate(dx, dy)
        g.paint = LinearGradientPaint(0.0f, 72.0f, 0.0f, 118.0f, floatArrayOf(0.0f, 1.0f), arrayOf(Color(1.0f, 1.0f, 1.0f, alpha), Color(1.0f, 1.0f, 1.0f, 0.0f)))
        g.fill(SILK)
        g.paint = before
        g.transform = old
    }

    private val SILK: Path2D.Double = Path2D.Double().apply {
        moveTo(-192.0, 88.0)
        for (i in 0 until 10) {
            val x = -192.0 + i * 64.0
            val dip = if (i % 2 == 0) -15.0 else 15.0
            curveTo(x + 21.0, 88.0 + dip, x + 43.0, 88.0 + dip, x + 64.0, 88.0)
        }
        lineTo(448.0, 220.0)
        lineTo(-192.0, 220.0)
        closePath()
    }
}
