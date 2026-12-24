/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import xyz.zywl.visuals.core.Core
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.GeneralPath
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.util.Random
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object CardArt {
    const val W = 1024
    const val H = 1536
    const val CELL = 512
    private const val ATLAS_W = 1536
    private const val ATLAS_H = 1024
    const val SUN = 0
    const val MOON = 1
    const val STAR = 2
    const val EYE = 3
    const val TOWER = 4
    const val WHEEL = 5
    const val CELESTIAL = 0
    const val FLORAL = 1
    const val MINIMAL = 2
    const val PICTURE_Y = 0.0517578125
    const val PICTURE_H = 0.99609375
    const val PICTURE_W = 0.6640625
    const val TITLE_Y = -0.5234375
    const val TITLE_W = 0.5859375
    const val TITLE_H = 0.1328125
    private const val DESIGNS = 3
    private const val SYMBOLS_SLOT = 6
    private const val PORTRAIT_SLOT = 7
    private const val SLOTS = 10
    private const val PICTURE_TOP = 205.0
    private const val TITLE_TOP = 1236.0
    private const val TITLE_BOTTOM = 1372.0
    private const val OPAQUE = 0xFF000000.toInt()
    private const val UPLOAD_GAP_NANOS = 4_000_000L
    private val TEXTURES = IntArray(SLOTS)
    private val REQUESTED = BooleanArray(SLOTS)
    private val PAINTED = arrayOfNulls<Array<IntArray>>(SLOTS)
    private val PAINTER = Executors.newSingleThreadExecutor { r ->
        Thread(r, "Julia card art").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }
    private var uploadedThisFrame = false
    private var frameMark = 0L

    @JvmStatic
    fun face(d: Int): Int = get(d * 2)

    @JvmStatic
    fun back(d: Int): Int = get(d * 2 + 1)

    @JvmStatic
    fun symbols(): Int = get(SYMBOLS_SLOT)

    @JvmStatic
    fun portraitFace(d: Int): Int = get(PORTRAIT_SLOT + d)

    @JvmStatic
    fun cell(symbol: Int, out: FloatArray) {
        val cx = symbol % 3
        val cy = symbol / 3
        out[0] = cx.toFloat() / 3f
        out[1] = cy.toFloat() / 2f
        out[2] = (cx + 1).toFloat() / 3f
        out[3] = (cy + 1).toFloat() / 2f
    }

    private fun get(slot: Int): Int {
        if (TEXTURES[slot] != 0) {
            return TEXTURES[slot]
        }
        if (!REQUESTED[slot]) {
            request(slot)
            return 0
        }
        val now = System.nanoTime()
        if (now - frameMark > UPLOAD_GAP_NANOS) {
            frameMark = now
            uploadedThisFrame = false
        }
        if (uploadedThisFrame) {
            return 0
        }
        synchronized(PAINTED) {
            val levels = PAINTED[slot]
            PAINTED[slot] = null
            if (levels == null) {
                return 0
            }
            TEXTURES[slot] = upload(levels, if (slot == SYMBOLS_SLOT) ATLAS_W else W, if (slot == SYMBOLS_SLOT) ATLAS_H else H)
            uploadedThisFrame = true
            return TEXTURES[slot]
        }
    }

    private fun paintSlot(slot: Int): IntArray = when {
        slot == SYMBOLS_SLOT -> symbolAtlas()
        slot >= PORTRAIT_SLOT -> faceFrame(slot - PORTRAIT_SLOT, true)
        (slot and 1) == 0 -> faceFrame(slot / 2, false)
        else -> cardBack(slot / 2)
    }

    private fun request(slot: Int) {
        REQUESTED[slot] = true
        PAINTER.execute {
            try {
                val start = System.nanoTime()
                val px = paintSlot(slot)
                val w = if (slot == SYMBOLS_SLOT) ATLAS_W else W
                val h = if (slot == SYMBOLS_SLOT) ATLAS_H else H
                val levels = mipmaps(px, w, h)
                synchronized(PAINTED) {
                    PAINTED[slot] = levels
                }
                Core.LOG.debug("Card art {} painted in {} ms", slot, (System.nanoTime() - start) / 1_000_000L)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Painting the card art failed; the cards show without it", e)
            }
        }
    }

    @JvmStatic
    fun paintAllForTest() {
        for (s in 0 until SLOTS) {
            if (TEXTURES[s] != 0) {
                continue
            }
            REQUESTED[s] = true
            val w = if (s == SYMBOLS_SLOT) ATLAS_W else W
            val h = if (s == SYMBOLS_SLOT) ATLAS_H else H
            TEXTURES[s] = upload(mipmaps(paintSlot(s), w, h), w, h)
        }
    }

    @JvmStatic
    fun stateForTest(): String = "${TEXTURES.count { it != 0 }} of $SLOTS"

    private fun pen(img: BufferedImage): Graphics2D {
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.color = Color.WHITE
        return g
    }

    private fun width(g: Graphics2D, w: Double) {
        g.stroke = BasicStroke(w.toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    }

    private fun pixels(img: BufferedImage): IntArray {
        val w = img.width
        val h = img.height
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        for (i in px.indices) {
            px[i] = (px[i] and OPAQUE) or 0xFFFFFF
        }
        return px
    }

    internal fun faceFrame(design: Int, portrait: Boolean): IntArray {
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        val g = pen(img)
        val sx = 512.0
        val sy = 600.0
        when (design) {
            CELESTIAL -> {
                width(g, 7.0)
                g.draw(RoundRectangle2D.Double(64.0, 64.0, 896.0, 1408.0, 96.0, 96.0))
                width(g, 2.5)
                g.draw(RoundRectangle2D.Double(90.0, 90.0, 844.0, 1356.0, 70.0, 70.0))
                for (c in arrayOf(doubleArrayOf(150.0, 150.0), doubleArrayOf(874.0, 150.0), doubleArrayOf(150.0, 1386.0), doubleArrayOf(874.0, 1386.0))) {
                    width(g, 4.0)
                    star(g, c[0], c[1], 4, 40.0, 10.0, 0.0)
                    width(g, 2.5)
                    g.draw(Ellipse2D.Double(c[0] - 16.0, c[1] - 16.0, 32.0, 32.0))
                }
                var x = 230.0
                while (x <= 794.0) {
                    dot(g, x, 120.0, 4.0)
                    dot(g, x, 1416.0, 4.0)
                    x += 56.0
                }
                if (!portrait) {
                    width(g, 3.0)
                    g.draw(Ellipse2D.Double(sx - 330.0, sy - 330.0, 660.0, 660.0))
                    width(g, 1.8)
                    g.draw(Ellipse2D.Double(sx - 350.0, sy - 350.0, 700.0, 700.0))
                    for (i in 0 until 48) {
                        val a = i.toDouble() * PI * 2.0 / 48.0
                        val inner = if (i % 4 == 0) 300.0 else 316.0
                        g.draw(Line2D.Double(sx + cos(a) * inner, sy + sin(a) * inner, sx + cos(a) * 330.0, sy + sin(a) * 330.0))
                    }
                }
                width(g, 4.0)
                crescent(g, sx, PICTURE_TOP, 44.0, 0.55)
                width(g, 3.0)
                star(g, sx - 120.0, 215.0, 4, 16.0, 5.0, 0.0)
                star(g, sx + 120.0, 215.0, 4, 16.0, 5.0, 0.0)
                plate(g, 1, portrait)
            }
            FLORAL -> {
                width(g, 6.0)
                g.draw(RoundRectangle2D.Double(64.0, 64.0, 896.0, 1408.0, 120.0, 120.0))
                width(g, 3.0)
                vine(g, 120.0, 260.0, 120.0, 1276.0, 1)
                vine(g, 904.0, 260.0, 904.0, 1276.0, -1)
                for (c in arrayOf(doubleArrayOf(150.0, 150.0), doubleArrayOf(874.0, 150.0), doubleArrayOf(150.0, 1386.0), doubleArrayOf(874.0, 1386.0))) {
                    rosette(g, c[0], c[1], 44.0, 6)
                }
                if (!portrait) {
                    width(g, 3.0)
                    for (i in 0 until 22) {
                        val a = i.toDouble() * PI * 2.0 / 22.0
                        leaf(g, sx + cos(a) * 330.0, sy + sin(a) * 330.0, a + PI / 2, 46.0, 18.0)
                    }
                    width(g, 2.0)
                    g.draw(Ellipse2D.Double(sx - 300.0, sy - 300.0, 600.0, 600.0))
                }
                plate(g, 2, portrait)
            }
            else -> {
                width(g, 4.0)
                g.draw(RoundRectangle2D.Double(72.0, 72.0, 880.0, 1392.0, 64.0, 64.0))
                width(g, 3.0)
                val corners = arrayOf(doubleArrayOf(120.0, 120.0, 1.0, 1.0), doubleArrayOf(904.0, 120.0, -1.0, 1.0), doubleArrayOf(120.0, 1416.0, 1.0, -1.0), doubleArrayOf(904.0, 1416.0, -1.0, -1.0))
                for (c in corners) {
                    g.draw(Line2D.Double(c[0], c[1], c[0] + 60.0 * c[2], c[1]))
                    g.draw(Line2D.Double(c[0], c[1], c[0], c[1] + 60.0 * c[3]))
                }
                if (!portrait) {
                    width(g, 2.5)
                    g.draw(Ellipse2D.Double(sx - 320.0, sy - 320.0, 640.0, 640.0))
                }
                plate(g, 0, portrait)
            }
        }
        g.dispose()
        return pixels(img)
    }

    private fun plate(g: Graphics2D, style: Int, portrait: Boolean) {
        val y = TITLE_TOP
        width(g, 3.0)
        g.draw(Line2D.Double(180.0, y, 452.0, y))
        g.draw(Line2D.Double(572.0, y, 844.0, y))
        when (style) {
            0 -> dot(g, 512.0, y, 7.0)
            1 -> {
                width(g, 3.5)
                diamond(g, 512.0, y, 34.0, 18.0)
                dot(g, 512.0, y, 5.0)
            }
            else -> rosette(g, 512.0, y, 28.0, 5)
        }
        width(g, 2.0)
        if (!portrait) {
            g.draw(Line2D.Double(240.0, y + 46.0, 784.0, y + 46.0))
            return
        }
        g.draw(Line2D.Double(250.0, TITLE_BOTTOM, 774.0, TITLE_BOTTOM))
        width(g, 2.5)
        diamond(g, 236.0, TITLE_BOTTOM, 12.0, 8.0)
        diamond(g, 788.0, TITLE_BOTTOM, 12.0, 8.0)
    }

    internal fun cardBack(design: Int): IntArray {
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        val g = pen(img)
        val cx = 512.0
        val cy = 768.0
        width(g, 7.0)
        g.draw(RoundRectangle2D.Double(64.0, 64.0, 896.0, 1408.0, 96.0, 96.0))
        width(g, 2.5)
        g.draw(RoundRectangle2D.Double(92.0, 92.0, 840.0, 1352.0, 70.0, 70.0))
        when (design) {
            CELESTIAL -> {
                val r = Random(500231L)
                for (i in 0 until 140) {
                    val x = 130.0 + r.nextDouble() * 764.0
                    val y = 130.0 + r.nextDouble() * 1276.0
                    val dx = x - cx
                    val dy = y - cy
                    if (dx * dx + dy * dy < 90000.0) {
                        continue
                    }
                    val s = r.nextDouble()
                    if (s < 0.75) {
                        dot(g, x, y, 2.0 + s * 4.0)
                        continue
                    }
                    width(g, 2.5)
                    star(g, x, y, 4, 10.0 + s * 14.0, 3.0, r.nextDouble())
                }
                width(g, 5.0)
                star(g, cx, cy, 8, 200.0, 70.0, 0.0)
                width(g, 3.0)
                g.draw(Ellipse2D.Double(cx - 240.0, cy - 240.0, 480.0, 480.0))
                g.draw(Ellipse2D.Double(cx - 260.0, cy - 260.0, 520.0, 520.0))
                width(g, 4.0)
                for (i in 0 until 4) {
                    val a = i.toDouble() * PI / 2.0 + PI / 4
                    crescent(g, cx + cos(a) * 330.0, cy + sin(a) * 330.0, 30.0, 0.55)
                }
            }
            FLORAL -> {
                width(g, 3.5)
                petals(g, cx, cy, 12, 90.0, 250.0, 60.0)
                petals(g, cx, cy, 8, 50.0, 150.0, 44.0)
                petals(g, cx, cy, 6, 18.0, 80.0, 30.0)
                g.draw(Ellipse2D.Double(cx - 280.0, cy - 280.0, 560.0, 560.0))
                dot(g, cx, cy, 12.0)
                val corners = arrayOf(
                    doubleArrayOf(170.0, 170.0, PI / 4),
                    doubleArrayOf(854.0, 170.0, PI * 3 / 4),
                    doubleArrayOf(170.0, 1366.0, -PI / 4),
                    doubleArrayOf(854.0, 1366.0, -(PI * 3 / 4)),
                )
                for (c in corners) {
                    for (k in -1..1) {
                        leaf(g, c[0], c[1], c[2] + k.toDouble() * 0.5, 70.0, 24.0)
                    }
                }
                width(g, 3.0)
                vine(g, cx - 300.0, 200.0, cx + 300.0, 200.0, 1)
                vine(g, cx - 300.0, 1336.0, cx + 300.0, 1336.0, -1)
            }
            else -> {
                width(g, 2.0)
                var y = 170.0
                while (y <= 1366.0) {
                    var x = (170 + ((y - 170.0) / 80.0).toInt() % 2 * 40).toDouble()
                    while (x <= 854.0) {
                        val dx = x - cx
                        val dy = y - cy
                        if (dx * dx + dy * dy >= 48400.0) {
                            diamond(g, x, y, 12.0, 12.0)
                        }
                        x += 80.0
                    }
                    y += 80.0
                }
                width(g, 4.0)
                g.draw(Ellipse2D.Double(cx - 170.0, cy - 170.0, 340.0, 340.0))
                width(g, 3.0)
                diamond(g, cx, cy, 70.0, 70.0)
                dot(g, cx, cy, 10.0)
            }
        }
        g.dispose()
        return pixels(img)
    }

    internal fun symbolAtlas(): IntArray {
        val img = BufferedImage(ATLAS_W, ATLAS_H, BufferedImage.TYPE_INT_ARGB)
        val g = pen(img)
        for (s in 0 until 6) {
            val cx = (s % 3 * CELL).toDouble() + 256.0
            val cy = (s / 3 * CELL).toDouble() + 256.0
            when (s) {
                SUN -> {
                    width(g, 12.0)
                    g.draw(Ellipse2D.Double(cx - 110.0, cy - 110.0, 220.0, 220.0))
                    width(g, 5.0)
                    g.draw(Ellipse2D.Double(cx - 72.0, cy - 72.0, 144.0, 144.0))
                    for (i in 0 until 16) {
                        val a = i.toDouble() * PI * 2.0 / 16.0
                        val ca = cos(a)
                        val sa = sin(a)
                        if (i % 2 == 0) {
                            width(g, 10.0)
                            g.draw(Line2D.Double(cx + ca * 138.0, cy + sa * 138.0, cx + ca * 222.0, cy + sa * 222.0))
                            continue
                        }
                        width(g, 7.0)
                        val p = Path2D.Double()
                        val px = -sa
                        val py = ca
                        p.moveTo(cx + ca * 138.0, cy + sa * 138.0)
                        p.curveTo(cx + ca * 160.0 + px * 14.0, cy + sa * 160.0 + py * 14.0, cx + ca * 175.0 - px * 14.0, cy + sa * 175.0 - py * 14.0, cx + ca * 196.0, cy + sa * 196.0)
                        g.draw(p)
                    }
                    dot(g, cx, cy, 14.0)
                }
                MOON -> {
                    width(g, 12.0)
                    crescent(g, cx - 20.0, cy, 150.0, 0.62)
                    width(g, 6.0)
                    star(g, cx + 120.0, cy - 120.0, 4, 34.0, 9.0, 0.0)
                    star(g, cx + 150.0, cy + 40.0, 4, 22.0, 6.0, 0.0)
                    star(g, cx + 70.0, cy + 150.0, 4, 16.0, 5.0, 0.0)
                }
                STAR -> {
                    width(g, 11.0)
                    star(g, cx, cy, 8, 200.0, 80.0, 0.0)
                    width(g, 6.0)
                    g.draw(Ellipse2D.Double(cx - 56.0, cy - 56.0, 112.0, 112.0))
                    dot(g, cx, cy, 16.0)
                    width(g, 5.0)
                    star(g, cx - 175.0, cy - 175.0, 4, 26.0, 6.0, 0.0)
                    star(g, cx + 175.0, cy + 175.0, 4, 26.0, 6.0, 0.0)
                }
                EYE -> {
                    width(g, 11.0)
                    val p = Path2D.Double()
                    p.moveTo(cx - 200.0, cy + 20.0)
                    p.quadTo(cx, cy - 170.0, cx + 200.0, cy + 20.0)
                    p.quadTo(cx, cy + 190.0, cx - 200.0, cy + 20.0)
                    p.closePath()
                    g.draw(p)
                    width(g, 8.0)
                    g.draw(Ellipse2D.Double(cx - 66.0, cy - 46.0, 132.0, 132.0))
                    dot(g, cx, cy + 20.0, 30.0)
                    width(g, 7.0)
                    for (i in 0 until 9) {
                        val a = PI + PI * (i + 1).toDouble() / 10.0
                        g.draw(Line2D.Double(cx + cos(a) * 140.0, cy - 30.0 + sin(a) * 110.0, cx + cos(a) * 205.0, cy - 30.0 + sin(a) * 170.0))
                    }
                }
                TOWER -> {
                    width(g, 10.0)
                    val l = cx - 72.0
                    val r = cx + 72.0
                    val top = cy - 120.0
                    val bottom = cy + 190.0
                    val p = Path2D.Double()
                    p.moveTo(l - 12.0, bottom)
                    p.lineTo(l, top)
                    val step = (r - l) / 5.0
                    p.lineTo(l, top - 40.0)
                    for (i in 0 until 5) {
                        val x0 = l + i.toDouble() * step
                        p.lineTo(x0 + step, if (i % 2 == 0) top - 40.0 else top)
                        if (i < 4) {
                            p.lineTo(x0 + step, if (i % 2 == 0) top else top - 40.0)
                        }
                    }
                    p.lineTo(r, top)
                    p.lineTo(r + 12.0, bottom)
                    g.draw(p)
                    g.draw(Line2D.Double(l - 40.0, bottom, r + 40.0, bottom))
                    width(g, 7.0)
                    g.draw(Arc2D.Double(cx - 28.0, bottom - 100.0, 56.0, 70.0, 0.0, 180.0, Arc2D.OPEN))
                    g.draw(Line2D.Double(cx - 28.0, bottom - 65.0, cx - 28.0, bottom))
                    g.draw(Line2D.Double(cx + 28.0, bottom - 65.0, cx + 28.0, bottom))
                    g.draw(Line2D.Double(cx - 30.0, cy - 50.0, cx - 30.0, cy - 10.0))
                    g.draw(Line2D.Double(cx + 30.0, cy - 50.0, cx + 30.0, cy - 10.0))
                    width(g, 9.0)
                    val bolt = Path2D.Double()
                    bolt.moveTo(cx - 210.0, cy - 220.0)
                    bolt.lineTo(cx - 120.0, cy - 150.0)
                    bolt.lineTo(cx - 150.0, cy - 140.0)
                    bolt.lineTo(cx - 60.0, cy - 170.0)
                    g.draw(bolt)
                }
                else -> {
                    width(g, 12.0)
                    g.draw(Ellipse2D.Double(cx - 195.0, cy - 195.0, 390.0, 390.0))
                    width(g, 5.0)
                    g.draw(Ellipse2D.Double(cx - 152.0, cy - 152.0, 304.0, 304.0))
                    width(g, 9.0)
                    g.draw(Ellipse2D.Double(cx - 36.0, cy - 36.0, 72.0, 72.0))
                    for (i in 0 until 8) {
                        val a = i.toDouble() * PI / 4.0
                        width(g, 8.0)
                        g.draw(Line2D.Double(cx + cos(a) * 36.0, cy + sin(a) * 36.0, cx + cos(a) * 152.0, cy + sin(a) * 152.0))
                        width(g, 5.0)
                        val b = a + PI / 8
                        diamond(g, cx + cos(b) * 174.0, cy + sin(b) * 174.0, 12.0, 12.0)
                    }
                }
            }
        }
        g.dispose()
        return pixels(img)
    }

    private fun dot(g: Graphics2D, x: Double, y: Double, r: Double) {
        g.fill(Ellipse2D.Double(x - r, y - r, r * 2.0, r * 2.0))
    }

    private fun star(g: Graphics2D, cx: Double, cy: Double, points: Int, outer: Double, inner: Double, turn: Double) {
        val p = GeneralPath()
        for (i in 0 until points * 2) {
            val a = -(PI / 2) + (i.toDouble() + turn * 2.0) * PI / points.toDouble()
            val r = if ((i and 1) == 0) outer else inner
            val x = cx + cos(a) * r
            val y = cy + sin(a) * r
            if (i == 0) {
                p.moveTo(x, y)
            } else {
                p.lineTo(x, y)
            }
        }
        p.closePath()
        g.draw(p)
    }

    private fun crescent(g: Graphics2D, cx: Double, cy: Double, r: Double, bite: Double) {
        val moon = Area(Ellipse2D.Double(cx - r, cy - r, r * 2.0, r * 2.0))
        val off = r * bite
        moon.subtract(Area(Ellipse2D.Double(cx - r + off, cy - r - off * 0.4, r * 2.0, r * 2.0)))
        g.draw(moon)
    }

    private fun diamond(g: Graphics2D, cx: Double, cy: Double, rx: Double, ry: Double) {
        val p = GeneralPath()
        p.moveTo(cx, cy - ry)
        p.lineTo(cx + rx, cy)
        p.lineTo(cx, cy + ry)
        p.lineTo(cx - rx, cy)
        p.closePath()
        g.draw(p)
    }

    private fun leaf(g: Graphics2D, x: Double, y: Double, a: Double, len: Double, wid: Double) {
        val ca = cos(a)
        val sa = sin(a)
        val nx = -sa
        val ny = ca
        val tx = x + ca * len
        val ty = y + sa * len
        val p = Path2D.Double()
        p.moveTo(x, y)
        p.quadTo(x + ca * len * 0.5 + nx * wid, y + sa * len * 0.5 + ny * wid, tx, ty)
        p.quadTo(x + ca * len * 0.5 - nx * wid, y + sa * len * 0.5 - ny * wid, x, y)
        g.draw(p)
        g.draw(Line2D.Double(x, y, x + ca * len * 0.8, y + sa * len * 0.8))
    }

    private fun rosette(g: Graphics2D, cx: Double, cy: Double, r: Double, n: Int) {
        width(g, 3.0)
        for (i in 0 until n) {
            val a = -(PI / 2) + i.toDouble() * PI * 2.0 / n.toDouble()
            leaf(g, cx, cy, a, r, r * 0.42)
        }
        dot(g, cx, cy, r * 0.16)
    }

    private fun petals(g: Graphics2D, cx: Double, cy: Double, n: Int, from: Double, to: Double, wid: Double) {
        for (i in 0 until n) {
            val a = i.toDouble() * PI * 2.0 / n.toDouble()
            leaf(g, cx + cos(a) * from, cy + sin(a) * from, a, to - from, wid)
        }
    }

    private fun vine(g: Graphics2D, x0: Double, y0: Double, x1: Double, y1: Double, side: Int) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = sqrt(dx * dx + dy * dy)
        val ux = dx / len
        val uy = dy / len
        val nx = -uy * side.toDouble()
        val ny = ux * side.toDouble()
        val waves = max(2L, Math.round(len / 160.0)).toInt()
        val p = Path2D.Double()
        p.moveTo(x0, y0)
        val steps = waves * 16
        for (i in 1..steps) {
            val t = i.toDouble() / steps.toDouble()
            val w = sin(t * PI * 2.0 * waves.toDouble()) * 14.0
            p.lineTo(x0 + dx * t + nx * w, y0 + dy * t + ny * w)
        }
        g.draw(p)
        for (i in 0 until waves * 2) {
            val t = (i.toDouble() + 0.5) / (waves.toDouble() * 2.0)
            val w = sin(t * PI * 2.0 * waves.toDouble()) * 14.0
            val bx = x0 + dx * t + nx * w
            val by = y0 + dy * t + ny * w
            val s = if ((i and 1) == 0) 1.0 else -1.0
            leaf(g, bx, by, atan2(uy + ny * s * 1.4, ux + nx * s * 1.4), 34.0, 12.0)
        }
    }

    internal fun mipmaps(px: IntArray, w: Int, h: Int): Array<IntArray> {
        var levels = 1
        var m = max(w, h)
        while (m > 1) {
            levels++
            m = m shr 1
        }
        val out = arrayOfNulls<IntArray>(levels)
        out[0] = px
        var lw = w
        var lh = h
        for (l in 1 until levels) {
            val nw = max(1, lw / 2)
            val nh = max(1, lh / 2)
            val src = out[l - 1]!!
            val dst = IntArray(nw * nh)
            for (y in 0 until nh) {
                for (x in 0 until nw) {
                    var a = 0L
                    var r = 0L
                    var gg = 0L
                    var b = 0L
                    var n = 0
                    for (k in 0 until 4) {
                        val sx = min(lw - 1, x * 2 + (k and 1))
                        val sy = min(lh - 1, y * 2 + (k shr 1))
                        val c = src[sy * lw + sx]
                        val ca = c ushr 24
                        a += ca.toLong()
                        r += (((c shr 16) and 0xFF) * ca).toLong()
                        gg += (((c shr 8) and 0xFF) * ca).toLong()
                        b += ((c and 0xFF) * ca).toLong()
                        n++
                    }
                    val aa = ((a + (n / 2).toLong()) / n.toLong()).toInt()
                    val rr = if (a == 0L) 255 else (r / a).toInt()
                    val g2 = if (a == 0L) 255 else (gg / a).toInt()
                    val bb = if (a == 0L) 255 else (b / a).toInt()
                    dst[y * nw + x] = (aa shl 24) or (rr shl 16) or (g2 shl 8) or bb
                }
            }
            out[l] = dst
            lw = nw
            lh = nh
        }
        return Array(levels) { out[it]!! }
    }

    private fun upload(levels: Array<IntArray>, w: Int, h: Int): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels.size - 1)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        var lw = w
        var lh = h
        for (l in levels.indices) {
            val buffer = BufferUtils.createIntBuffer(lw * lh)
            buffer.put(levels[l], 0, lw * lh)
            buffer.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, lw, lh, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer)
            lw = max(1, lw / 2)
            lh = max(1, lh / 2)
        }
        return id
    }
}
