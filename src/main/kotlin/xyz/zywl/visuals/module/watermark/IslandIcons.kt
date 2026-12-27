/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.GeneralPath
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.QuadCurve2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.IOException
import java.util.EnumMap
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

object IslandIcons {
    internal const val DISCORD_SVG = "/assets/julia/discord/Discord-Symbol-Blurple.svg"
    internal const val DISCORD_WHITE = -1
    internal const val DISCORD_BLURPLE = -10983950
    internal const val CELL = 128
    internal const val COLS = 8
    internal const val ROWS = 10
    private const val W = 1024
    private const val H = 1280
    private var textureId = 0
    private var failed = false

    @JvmStatic
    fun texture(): Int {
        if (textureId == 0 && !failed) {
            try {
                textureId = build()
            } catch (t: Throwable) {
                failed = true
                Core.LOG.warn("WaterMark icons could not be made", t)
            }
        }
        return textureId
    }

    @JvmStatic
    fun u0(icon: Icon?): Float = (icon!!.ordinal % COLS * CELL).toFloat() / W.toFloat()

    @JvmStatic
    fun v0(icon: Icon?): Float = (icon!!.ordinal / COLS * CELL).toFloat() / H.toFloat()

    @JvmStatic
    fun du(): Float = 0.125f

    @JvmStatic
    fun dv(): Float = 0.1f

    @JvmStatic
    fun draw(icon: Icon?, x: Float, y: Float, size: Float, color: Int) {
        val tex = texture()
        if (tex != 0) {
            Ui.image(tex, x, y, size, size, u0(icon), v0(icon), u0(icon) + du(), v0(icon) + dv(), color)
        }
    }

    @JvmStatic
    fun drawPlay(cx: Float, cy: Float, size: Float, color: Int) {
        val tex = texture()
        if (tex != 0) {
            Ui.image(
                tex, cx - size / 2.0f, cy - size / 2.0f, size, size,
                u0(Icon.PLAY), v0(Icon.PLAY), u0(Icon.PLAY) + du(), v0(Icon.PLAY) + dv(), color
            )
        }
    }

    @JvmStatic
    fun images(): Map<Icon, BufferedImage> {
        val all = paint()
        val out = EnumMap<Icon, BufferedImage>(Icon::class.java)
        for (icon in Icon.entries) out[icon] = all.getSubimage(icon.ordinal % COLS * CELL, icon.ordinal / COLS * CELL, CELL, CELL)
        return out
    }

    @JvmStatic
    @JvmName("paint")
    internal fun paint(): BufferedImage {
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.color = Color.WHITE
        for (icon in Icon.entries) {
            val saved = g.transform
            g.translate(icon.ordinal % COLS * CELL, icon.ordinal / COLS * CELL)
            g.setClip(0, 0, CELL, CELL)
            draw(g, icon)
            g.clip = null
            g.transform = saved
        }
        g.dispose()
        return img
    }

    private fun build(): Int {
        val img = paint()
        val levels = 5
        val data = arrayOfNulls<IntArray>(levels)
        var alpha = IntArray(W * H)
        val argb = img.getRGB(0, 0, W, H, null, 0, W)
        for (i in argb.indices) alpha[i] = argb[i] ushr 24
        var w = W
        var h = H
        for (l in 0 until levels) {
            val level = IntArray(w * h)
            for (i in level.indices) level[i] = (alpha[i] shl 24) or 0xFFFFFF
            data[l] = level
            if (l + 1 >= levels) continue
            val nw = w / 2
            val nh = h / 2
            val next = IntArray(nw * nh)
            for (y in 0 until nh) {
                for (x in 0 until nw) {
                    val i = y * 2 * w + x * 2
                    next[y * nw + x] = (alpha[i] + alpha[i + 1] + alpha[i + w] + alpha[i + w + 1] + 2) / 4
                }
            }
            alpha = next
            w = nw
            h = nh
        }
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 33085, levels - 1)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
        w = W
        h = H
        for (l in 0 until levels) {
            val buffer = BufferUtils.createIntBuffer(w * h)
            buffer.put(data[l]!!).flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, w, h, 0, 32993, 33639, buffer)
            w /= 2
            h /= 2
        }
        return id
    }

    private fun stroke(width: Float): BasicStroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

    private fun draw(g: Graphics2D, icon: Icon) {
        when (icon) {
            Icon.GLOBE -> {
                g.setStroke(stroke(11.0f))
                g.draw(Ellipse2D.Float(18.0f, 18.0f, 92.0f, 92.0f))
                g.draw(Ellipse2D.Float(44.0f, 18.0f, 40.0f, 92.0f))
                g.draw(Line2D.Float(20.0f, 64.0f, 108.0f, 64.0f))
            }
            Icon.MONITOR -> {
                g.setStroke(stroke(11.0f))
                g.draw(RoundRectangle2D.Float(16.0f, 22.0f, 96.0f, 66.0f, 22.0f, 22.0f))
                g.draw(Line2D.Float(64.0f, 90.0f, 64.0f, 104.0f))
                g.draw(Line2D.Float(42.0f, 106.0f, 86.0f, 106.0f))
            }
            Icon.CLOCK -> {
                g.setStroke(stroke(11.0f))
                g.draw(Ellipse2D.Float(16.0f, 16.0f, 96.0f, 96.0f))
                g.draw(Line2D.Float(64.0f, 64.0f, 64.0f, 34.0f))
                g.draw(Line2D.Float(64.0f, 64.0f, 86.0f, 76.0f))
            }
            Icon.SPEED -> {
                g.setStroke(stroke(11.0f))
                g.draw(Arc2D.Float(18.0f, 26.0f, 92.0f, 92.0f, -25.0f, 230.0f, 0))
                g.draw(Line2D.Float(64.0f, 72.0f, 90.0f, 46.0f))
                g.fill(Ellipse2D.Float(55.0f, 63.0f, 18.0f, 18.0f))
            }
            Icon.CHIP -> {
                g.setStroke(stroke(10.0f))
                g.draw(RoundRectangle2D.Float(32.0f, 32.0f, 64.0f, 64.0f, 18.0f, 18.0f))
                g.fill(RoundRectangle2D.Float(50.0f, 50.0f, 28.0f, 28.0f, 8.0f, 8.0f))
                for (i in 0 until 3) {
                    val p = (46 + i * 18).toFloat()
                    g.draw(Line2D.Float(p, 16.0f, p, 28.0f))
                    g.draw(Line2D.Float(p, 100.0f, p, 112.0f))
                    g.draw(Line2D.Float(16.0f, p, 28.0f, p))
                    g.draw(Line2D.Float(100.0f, p, 112.0f, p))
                }
            }
            Icon.SUN -> {
                g.fill(Ellipse2D.Float(40.0f, 40.0f, 48.0f, 48.0f))
                g.setStroke(stroke(9.0f))
                for (i in 0 until 8) {
                    val a = i.toDouble() * Math.PI / 4.0
                    g.draw(Line2D.Double(64.0 + Math.cos(a) * 36.0, 64.0 + Math.sin(a) * 36.0, 64.0 + Math.cos(a) * 50.0, 64.0 + Math.sin(a) * 50.0))
                }
            }
            Icon.MOON -> {
                val moon = Area(Ellipse2D.Float(18.0f, 18.0f, 90.0f, 90.0f))
                moon.subtract(Area(Ellipse2D.Float(44.0f, 8.0f, 82.0f, 82.0f)))
                g.fill(moon)
            }
            Icon.CLOUD -> {
                g.fill(cloud(0.0f, 0.0f, 1.0f))
            }
            Icon.RAIN -> {
                g.fill(cloud(0.0f, -16.0f, 0.9f))
                g.setStroke(stroke(8.0f))
                for (i in 0 until 3) {
                    val x = (40 + i * 22).toFloat()
                    g.draw(Line2D.Float(x + 6.0f, 90.0f, x - 2.0f, 110.0f))
                }
            }
            Icon.SNOW -> {
                g.fill(cloud(0.0f, -16.0f, 0.9f))
                for (i in 0 until 3) {
                    val x = (38 + i * 24).toFloat()
                    g.fill(Ellipse2D.Float(x - 6.0f, (92 + i % 2 * 8).toFloat(), 12.0f, 12.0f))
                }
            }
            Icon.STORM -> {
                val a = Area(cloud(0.0f, -18.0f, 0.9f))
                val bolt = Path2D.Float()
                bolt.moveTo(66.0, 56.0)
                bolt.lineTo(46.0, 90.0)
                bolt.lineTo(62.0, 90.0)
                bolt.lineTo(54.0, 116.0)
                bolt.lineTo(84.0, 78.0)
                bolt.lineTo(68.0, 78.0)
                bolt.lineTo(78.0, 56.0)
                bolt.closePath()
                val gap = Area(BasicStroke(10.0f, 1, 1).createStrokedShape(bolt))
                a.subtract(gap)
                g.fill(a)
                g.fill(bolt)
            }
            Icon.NOTE -> {
                val at = AffineTransform.getRotateInstance(Math.toRadians(-20.0), 46.0, 92.0)
                g.fill(at.createTransformedShape(Ellipse2D.Float(26.0f, 78.0f, 40.0f, 28.0f)))
                g.setStroke(stroke(10.0f))
                g.draw(Line2D.Float(63.0f, 88.0f, 63.0f, 20.0f))
                g.draw(QuadCurve2D.Float(63.0f, 20.0f, 100.0f, 30.0f, 92.0f, 64.0f))
            }
            Icon.PLAY -> {
                val p = Path2D.Float()
                p.moveTo(40.0, 26.0)
                p.lineTo(102.0, 64.0)
                p.lineTo(40.0, 102.0)
                p.closePath()
                g.setStroke(stroke(10.0f))
                g.draw(p)
                g.fill(p)
            }
            Icon.PAUSE -> {
                g.fill(RoundRectangle2D.Float(32.0f, 24.0f, 22.0f, 80.0f, 12.0f, 12.0f))
                g.fill(RoundRectangle2D.Float(74.0f, 24.0f, 22.0f, 80.0f, 12.0f, 12.0f))
            }
            Icon.PREV, Icon.NEXT -> {
                val p = Path2D.Float()
                p.moveTo(100.0, 30.0)
                p.lineTo(46.0, 64.0)
                p.lineTo(100.0, 98.0)
                p.closePath()
                val a = Area(p)
                a.add(Area(RoundRectangle2D.Float(26.0f, 28.0f, 16.0f, 72.0f, 10.0f, 10.0f)))

                val s = if (icon == Icon.NEXT) AffineTransform(-1.0f, 0.0f, 0.0f, 1.0f, 128.0f, 0.0f).createTransformedShape(a) else a
                g.setStroke(stroke(6.0f))
                g.draw(s)
                g.fill(s)
            }
            Icon.APP -> {
                g.setStroke(stroke(11.0f))
                g.draw(RoundRectangle2D.Float(18.0f, 24.0f, 92.0f, 80.0f, 22.0f, 22.0f))
                g.draw(Line2D.Float(20.0f, 48.0f, 108.0f, 48.0f))
                g.fill(Ellipse2D.Float(30.0f, 32.0f, 8.0f, 8.0f))
                g.fill(Ellipse2D.Float(42.0f, 32.0f, 8.0f, 8.0f))
            }
            Icon.AURA -> {
                g.setStroke(stroke(8.0f))
                g.draw(Ellipse2D.Float(22.0f, 22.0f, 84.0f, 84.0f))
                g.fill(Ellipse2D.Float(50.0f, 50.0f, 28.0f, 28.0f))
                g.draw(Line2D.Float(64.0f, 10.0f, 64.0f, 22.0f))
                g.draw(Line2D.Float(64.0f, 106.0f, 64.0f, 118.0f))
                g.draw(Line2D.Float(10.0f, 64.0f, 22.0f, 64.0f))
                g.draw(Line2D.Float(106.0f, 64.0f, 118.0f, 64.0f))
            }
            Icon.HIT -> {
                val p = GeneralPath()
                for (i in 0 until 16) {
                    val a = i.toDouble() * Math.PI / 8.0 - 1.5707963267948966
                    val r = if (i % 2 == 0) 52.0 else 24.0
                    val x = 64.0 + Math.cos(a) * r
                    val y = 64.0 + Math.sin(a) * r
                    if (i == 0) {
                        p.moveTo(x, y)
                        continue
                    }
                    p.lineTo(x, y)
                }
                p.closePath()
                g.fill(p)
            }
            Icon.LANDING -> {
                g.setStroke(stroke(9.0f))
                g.draw(Line2D.Float(64.0f, 16.0f, 64.0f, 70.0f))
                val head = Path2D.Float()
                head.moveTo(44.0, 54.0)
                head.lineTo(64.0, 76.0)
                head.lineTo(84.0, 54.0)
                g.draw(head)
                g.draw(Arc2D.Float(18.0f, 80.0f, 92.0f, 34.0f, 0.0f, -180.0f, 0))
                g.draw(Line2D.Float(26.0f, 88.0f, 16.0f, 80.0f))
                g.draw(Line2D.Float(102.0f, 88.0f, 112.0f, 80.0f))
            }
            Icon.GLOW -> {
                g.fill(sparkle(58.0f, 66.0f, 46.0f, 12.0f))
                g.fill(sparkle(96.0f, 30.0f, 18.0f, 5.0f))
            }
            Icon.PARTICLES -> {
                g.fill(Ellipse2D.Float(24.0f, 60.0f, 26.0f, 26.0f))
                g.fill(Ellipse2D.Float(60.0f, 28.0f, 20.0f, 20.0f))
                g.fill(Ellipse2D.Float(78.0f, 70.0f, 30.0f, 30.0f))
                g.fill(Ellipse2D.Float(40.0f, 96.0f, 14.0f, 14.0f))
                g.fill(Ellipse2D.Float(92.0f, 34.0f, 12.0f, 12.0f))
            }
            Icon.SKY -> {
                val moon = Area(Ellipse2D.Float(18.0f, 34.0f, 70.0f, 70.0f))
                moon.subtract(Area(Ellipse2D.Float(40.0f, 26.0f, 64.0f, 64.0f)))
                g.fill(moon)
                g.fill(sparkle(92.0f, 36.0f, 20.0f, 5.0f))
                g.fill(sparkle(104.0f, 80.0f, 13.0f, 3.5f))
            }
            Icon.GEAR -> {
                val gear = Area(Ellipse2D.Float(28.0f, 28.0f, 72.0f, 72.0f))
                for (i in 0 until 8) {
                    val at = AffineTransform.getRotateInstance(i.toDouble() * Math.PI / 4.0, 64.0, 64.0)
                    gear.add(Area(at.createTransformedShape(RoundRectangle2D.Float(55.0f, 12.0f, 18.0f, 30.0f, 8.0f, 8.0f))))
                }
                gear.subtract(Area(Ellipse2D.Float(47.0f, 47.0f, 34.0f, 34.0f)))
                g.fill(gear)
            }
            Icon.LAYERS -> {
                g.fill(RoundRectangle2D.Float(22.0f, 22.0f, 84.0f, 22.0f, 20.0f, 20.0f))
                g.setStroke(stroke(8.0f))
                g.draw(RoundRectangle2D.Float(26.0f, 58.0f, 76.0f, 16.0f, 16.0f, 16.0f))
                g.draw(RoundRectangle2D.Float(32.0f, 90.0f, 64.0f, 14.0f, 14.0f, 14.0f))
            }
            Icon.COMPASS -> {
                g.setStroke(stroke(10.0f))
                g.draw(Ellipse2D.Float(18.0f, 18.0f, 92.0f, 92.0f))
                val n = Path2D.Float()
                n.moveTo(64.0, 30.0)
                n.lineTo(78.0, 64.0)
                n.lineTo(50.0, 64.0)
                n.closePath()
                g.fill(n)
                val s = Path2D.Float()
                s.moveTo(64.0, 98.0)
                s.lineTo(78.0, 64.0)
                s.lineTo(50.0, 64.0)
                s.closePath()
                g.draw(s)
            }
            Icon.SIGNAL -> {
                for (i in 0 until 4) {
                    val h = (26 + i * 22).toFloat()
                    g.fill(RoundRectangle2D.Float((20 + i * 26).toFloat(), 110.0f - h, 18.0f, h, 8.0f, 8.0f))
                }
            }
            Icon.WIFI -> {
                g.fill(Ellipse2D.Float(54.0f, 90.0f, 20.0f, 20.0f))
                g.setStroke(stroke(11.0f))
                for (i in 0 until 3) {
                    val r = (30 + i * 24).toFloat()
                    g.draw(Arc2D.Float(64.0f - r, 100.0f - r, 2.0f * r, 2.0f * r, 45.0f, 90.0f, 0))
                }
            }
            Icon.CHART -> {
                g.fill(RoundRectangle2D.Float(20.0f, 66.0f, 24.0f, 44.0f, 9.0f, 9.0f))
                g.fill(RoundRectangle2D.Float(52.0f, 42.0f, 24.0f, 68.0f, 9.0f, 9.0f))
                g.fill(RoundRectangle2D.Float(84.0f, 18.0f, 24.0f, 92.0f, 9.0f, 9.0f))
            }
            Icon.BOLT -> {
                val b = Path2D.Float()
                b.moveTo(72.0, 10.0)
                b.lineTo(32.0, 70.0)
                b.lineTo(60.0, 70.0)
                b.lineTo(50.0, 118.0)
                b.lineTo(96.0, 54.0)
                b.lineTo(68.0, 54.0)
                b.lineTo(84.0, 10.0)
                b.closePath()
                g.setStroke(stroke(5.0f))
                g.draw(b)
                g.fill(b)
            }
            Icon.SERVER -> {
                g.setStroke(stroke(10.0f))
                g.draw(RoundRectangle2D.Float(20.0f, 20.0f, 88.0f, 38.0f, 16.0f, 16.0f))
                g.draw(RoundRectangle2D.Float(20.0f, 70.0f, 88.0f, 38.0f, 16.0f, 16.0f))
                g.fill(Ellipse2D.Float(32.0f, 33.0f, 13.0f, 13.0f))
                g.fill(Ellipse2D.Float(32.0f, 83.0f, 13.0f, 13.0f))
                g.draw(Line2D.Float(60.0f, 39.0f, 92.0f, 39.0f))
                g.draw(Line2D.Float(60.0f, 89.0f, 92.0f, 89.0f))
            }
            Icon.HOURGLASS -> {
                g.setStroke(stroke(10.0f))
                g.draw(Line2D.Float(28.0f, 16.0f, 100.0f, 16.0f))
                g.draw(Line2D.Float(28.0f, 112.0f, 100.0f, 112.0f))
                val glass = Path2D.Float()
                glass.moveTo(38.0, 18.0)
                glass.lineTo(90.0, 18.0)
                glass.lineTo(69.0, 64.0)
                glass.lineTo(90.0, 110.0)
                glass.lineTo(38.0, 110.0)
                glass.lineTo(59.0, 64.0)
                glass.closePath()
                g.setStroke(stroke(8.0f))
                g.draw(glass)
                val sand = Path2D.Float()
                sand.moveTo(47.0, 104.0)
                sand.lineTo(81.0, 104.0)
                sand.lineTo(64.0, 80.0)
                sand.closePath()
                g.fill(sand)
            }
            Icon.THERMO -> {
                val t = Area(RoundRectangle2D.Float(50.0f, 12.0f, 28.0f, 72.0f, 28.0f, 28.0f))
                t.add(Area(Ellipse2D.Float(40.0f, 66.0f, 48.0f, 48.0f)))
                g.setStroke(stroke(9.0f))
                g.draw(t)
                g.fill(Ellipse2D.Float(52.0f, 78.0f, 24.0f, 24.0f))
                g.fill(RoundRectangle2D.Float(60.0f, 36.0f, 8.0f, 50.0f, 8.0f, 8.0f))
            }
            Icon.PIN -> {
                val pin = Area(Ellipse2D.Float(28.0f, 12.0f, 72.0f, 72.0f))
                val tip = Path2D.Float()
                tip.moveTo(32.0, 60.0)
                tip.lineTo(64.0, 118.0)
                tip.lineTo(96.0, 60.0)
                tip.closePath()
                pin.add(Area(tip))
                pin.subtract(Area(Ellipse2D.Float(49.0f, 33.0f, 30.0f, 30.0f)))
                g.fill(pin)
            }
            Icon.HEART -> {
                val h = Path2D.Float()
                h.moveTo(64.0, 112.0)
                h.curveTo(22.0, 82.0, 10.0, 56.0, 24.0, 34.0)
                h.curveTo(38.0, 14.0, 58.0, 18.0, 64.0, 38.0)
                h.curveTo(70.0, 18.0, 90.0, 14.0, 104.0, 34.0)
                h.curveTo(118.0, 56.0, 106.0, 82.0, 64.0, 112.0)
                h.closePath()
                g.fill(h)
            }
            Icon.STAR -> {
                val p = GeneralPath()
                for (i in 0 until 10) {
                    val a = -1.5707963267948966 + i.toDouble() * Math.PI / 5.0
                    val r = if (i % 2 == 0) 56.0 else 23.0
                    val x = 64.0 + Math.cos(a) * r
                    val y = 68.0 + Math.sin(a) * r
                    if (i == 0) {
                        p.moveTo(x, y)
                        continue
                    }
                    p.lineTo(x, y)
                }
                p.closePath()
                g.setStroke(stroke(6.0f))
                g.draw(p)
                g.fill(p)
            }
            Icon.CROWN -> {
                val c = Path2D.Float()
                c.moveTo(20.0, 94.0)
                c.lineTo(22.0, 40.0)
                c.lineTo(45.0, 66.0)
                c.lineTo(64.0, 30.0)
                c.lineTo(83.0, 66.0)
                c.lineTo(106.0, 40.0)
                c.lineTo(108.0, 94.0)
                c.closePath()
                g.setStroke(stroke(6.0f))
                g.draw(c)
                g.fill(c)
                g.fill(RoundRectangle2D.Float(20.0f, 102.0f, 88.0f, 12.0f, 6.0f, 6.0f))
                g.fill(Ellipse2D.Float(15.0f, 31.0f, 14.0f, 14.0f))
                g.fill(Ellipse2D.Float(57.0f, 20.0f, 14.0f, 14.0f))
                g.fill(Ellipse2D.Float(99.0f, 31.0f, 14.0f, 14.0f))
            }
            Icon.FLAME -> {
                val f = Path2D.Float()
                f.moveTo(64.0, 10.0)
                f.curveTo(100.0, 44.0, 108.0, 68.0, 101.0, 88.0)
                f.curveTo(95.0, 108.0, 80.0, 118.0, 64.0, 118.0)
                f.curveTo(46.0, 118.0, 32.0, 106.0, 27.0, 88.0)
                f.curveTo(22.0, 70.0, 34.0, 56.0, 45.0, 40.0)
                f.curveTo(47.0, 56.0, 53.0, 62.0, 59.0, 64.0)
                f.curveTo(57.0, 44.0, 58.0, 24.0, 64.0, 10.0)
                f.closePath()
                val flame = Area(f)
                val core = Path2D.Float()
                core.moveTo(64.0, 72.0)
                core.curveTo(80.0, 88.0, 82.0, 98.0, 76.0, 106.0)
                core.curveTo(71.0, 112.0, 57.0, 112.0, 52.0, 106.0)
                core.curveTo(46.0, 98.0, 50.0, 86.0, 64.0, 72.0)
                core.closePath()
                flame.subtract(Area(core))
                g.fill(flame)
            }
            Icon.SWORD -> {
                val s = Area()
                val blade = Path2D.Float()
                blade.moveTo(64.0, 8.0)
                blade.lineTo(73.0, 20.0)
                blade.lineTo(73.0, 80.0)
                blade.lineTo(55.0, 80.0)
                blade.lineTo(55.0, 20.0)
                blade.closePath()
                s.add(Area(blade))
                s.add(Area(RoundRectangle2D.Float(38.0f, 80.0f, 52.0f, 11.0f, 6.0f, 6.0f)))
                s.add(Area(RoundRectangle2D.Float(58.0f, 90.0f, 12.0f, 18.0f, 4.0f, 4.0f)))
                s.add(Area(Ellipse2D.Float(56.0f, 104.0f, 16.0f, 16.0f)))
                g.fill(AffineTransform.getRotateInstance(Math.toRadians(45.0), 64.0, 64.0).createTransformedShape(s))
            }
            Icon.GEM -> {
                val d = Path2D.Float()
                d.moveTo(36.0, 22.0)
                d.lineTo(92.0, 22.0)
                d.lineTo(114.0, 48.0)
                d.lineTo(64.0, 112.0)
                d.lineTo(14.0, 48.0)
                d.closePath()
                val gem = Area(d)
                val facets = Path2D.Float()
                facets.moveTo(14.0, 48.0)
                facets.lineTo(114.0, 48.0)
                facets.moveTo(48.0, 24.0)
                facets.lineTo(40.0, 48.0)
                facets.lineTo(64.0, 110.0)
                facets.moveTo(80.0, 24.0)
                facets.lineTo(88.0, 48.0)
                facets.lineTo(64.0, 110.0)
                gem.subtract(Area(BasicStroke(5.0f, 0, 1).createStrokedShape(facets)))
                g.fill(gem)
            }
            Icon.ARROWS -> {
                g.setStroke(stroke(14.0f))
                val a = Path2D.Float()
                a.moveTo(24.0, 30.0)
                a.lineTo(56.0, 64.0)
                a.lineTo(24.0, 98.0)
                a.moveTo(66.0, 30.0)
                a.lineTo(98.0, 64.0)
                a.lineTo(66.0, 98.0)
                g.draw(a)
            }
            Icon.PARTLY -> {
                val cloud = cloud(12.0f, 18.0f, 0.8f)
                val sun = Area(Ellipse2D.Float(16.0f, 16.0f, 52.0f, 52.0f))
                sun.subtract(Area(BasicStroke(12.0f, 1, 1).createStrokedShape(cloud)))
                sun.subtract(Area(cloud))
                g.fill(sun)
                g.fill(cloud)
            }
            Icon.WIND -> {
                g.setStroke(stroke(10.0f))
                val top = Path2D.Float()
                top.moveTo(18.0, 50.0)
                top.lineTo(78.0, 50.0)
                top.curveTo(96.0, 50.0, 102.0, 28.0, 86.0, 22.0)
                top.curveTo(76.0, 18.0, 68.0, 26.0, 72.0, 34.0)
                g.draw(top)
                val middle = Path2D.Float()
                middle.moveTo(18.0, 72.0)
                middle.lineTo(94.0, 72.0)
                middle.curveTo(110.0, 72.0, 114.0, 94.0, 100.0, 100.0)
                middle.curveTo(90.0, 104.0, 82.0, 96.0, 86.0, 88.0)
                g.draw(middle)
                g.draw(Line2D.Float(30.0f, 94.0f, 64.0f, 94.0f))
            }
            Icon.SKULL -> {
                val skull = Area(Ellipse2D.Float(20.0f, 14.0f, 88.0f, 80.0f))
                skull.add(Area(RoundRectangle2D.Float(38.0f, 70.0f, 52.0f, 40.0f, 18.0f, 18.0f)))
                skull.subtract(Area(Ellipse2D.Float(34.0f, 44.0f, 24.0f, 26.0f)))
                skull.subtract(Area(Ellipse2D.Float(70.0f, 44.0f, 24.0f, 26.0f)))
                val nose = Path2D.Float()
                nose.moveTo(64.0, 70.0)
                nose.lineTo(56.0, 84.0)
                nose.lineTo(72.0, 84.0)
                nose.closePath()
                skull.subtract(Area(nose))
                for (i in 0 until 2) {
                    val x = (54 + i * 14).toFloat()
                    skull.subtract(Area(RoundRectangle2D.Float(x, 94.0f, 6.0f, 18.0f, 4.0f, 4.0f)))
                }
                g.fill(skull)
            }
            Icon.DISCORD -> {
                g.fill(discordLogo())
            }
            Icon.MIC -> {
                g.fill(mic())
            }
            Icon.MIC_OFF -> {
                g.fill(slashed(mic()))
            }
            Icon.HEADSET -> {
                g.fill(headset())
            }
            Icon.HEADSET_OFF -> {
                g.fill(slashed(headset()))
            }
            Icon.HANGUP -> {
                val h = Area(stroke(20.0f).createStrokedShape(Arc2D.Float(18.0f, 38.0f, 92.0f, 64.0f, 28.0f, 124.0f, 0)))
                h.add(Area(AffineTransform.getRotateInstance(Math.toRadians(-28.0), 28.0, 76.0).createTransformedShape(RoundRectangle2D.Float(12.0f, 64.0f, 32.0f, 26.0f, 12.0f, 12.0f))))
                h.add(Area(AffineTransform.getRotateInstance(Math.toRadians(28.0), 100.0, 76.0).createTransformedShape(RoundRectangle2D.Float(84.0f, 64.0f, 32.0f, 26.0f, 12.0f, 12.0f))))
                g.fill(h)
            }
            Icon.CHAT -> {
                val b = Area(RoundRectangle2D.Float(14.0f, 18.0f, 100.0f, 74.0f, 40.0f, 40.0f))
                val tail = Path2D.Float()
                tail.moveTo(30.0, 80.0)
                tail.lineTo(22.0, 114.0)
                tail.lineTo(60.0, 88.0)
                tail.closePath()
                b.add(Area(tail))
                for (i in 0 until 3) {
                    b.subtract(Area(Ellipse2D.Float((35 + i * 23).toFloat(), 46.0f, 14.0f, 14.0f)))
                }
                g.fill(b)
            }
            Icon.AT -> {
                val a = Area(stroke(11.0f).createStrokedShape(Arc2D.Float(16.0f, 16.0f, 96.0f, 96.0f, -38.0f, 318.0f, 0)))
                a.add(Area(stroke(11.0f).createStrokedShape(Ellipse2D.Float(44.0f, 42.0f, 40.0f, 44.0f))))
                a.add(Area(stroke(11.0f).createStrokedShape(Line2D.Float(84.0f, 46.0f, 84.0f, 76.0f))))
                a.add(Area(stroke(11.0f).createStrokedShape(Arc2D.Float(84.0f, 58.0f, 24.0f, 36.0f, 180.0f, 150.0f, 0))))
                g.fill(a)
            }
            Icon.SPEAKER -> {
                g.fill(speaker(true))
            }
            Icon.SPEAKER_OFF -> {
                g.fill(slashed(Area(AffineTransform.getTranslateInstance(20.0, 0.0).createTransformedShape(speaker(false)))))
            }
            Icon.UI -> {
                val a = Area(stroke(10.0f).createStrokedShape(RoundRectangle2D.Float(16.0f, 22.0f, 96.0f, 84.0f, 24.0f, 24.0f)))
                a.add(Area(RoundRectangle2D.Float(32.0f, 84.0f, 64.0f, 10.0f, 10.0f, 10.0f)))
                a.add(Area(RoundRectangle2D.Float(72.0f, 36.0f, 26.0f, 30.0f, 10.0f, 10.0f)))
                g.fill(a)
            }
            Icon.CROSSHAIR -> {
                g.setStroke(stroke(12.0f))
                g.draw(Line2D.Float(64.0f, 16.0f, 64.0f, 44.0f))
                g.draw(Line2D.Float(64.0f, 84.0f, 64.0f, 112.0f))
                g.draw(Line2D.Float(16.0f, 64.0f, 44.0f, 64.0f))
                g.draw(Line2D.Float(84.0f, 64.0f, 112.0f, 64.0f))
                g.fill(Ellipse2D.Float(56.0f, 56.0f, 16.0f, 16.0f))
            }
            Icon.SCOREBOARD -> {
                val a = Area(stroke(9.0f).createStrokedShape(RoundRectangle2D.Float(22.0f, 16.0f, 84.0f, 96.0f, 20.0f, 20.0f)))
                a.add(Area(RoundRectangle2D.Float(22.0f, 16.0f, 84.0f, 24.0f, 20.0f, 20.0f)))
                for (i in 0 until 3) {
                    val y = (54 + i * 18).toFloat()
                    a.add(Area(RoundRectangle2D.Float(36.0f, y, 40.0f, 9.0f, 9.0f, 9.0f)))
                    a.add(Area(RoundRectangle2D.Float(82.0f, y, 12.0f, 9.0f, 9.0f, 9.0f)))
                }
                g.fill(a)
            }
            Icon.TABLIST -> {
                val back = Area(Ellipse2D.Float(70.0f, 28.0f, 30.0f, 30.0f))
                back.add(Area(Arc2D.Float(58.0f, 64.0f, 54.0f, 56.0f, 0.0f, 180.0f, 2)))
                val front = Area(Ellipse2D.Float(26.0f, 22.0f, 36.0f, 36.0f))
                front.add(Area(Arc2D.Float(14.0f, 64.0f, 60.0f, 64.0f, 0.0f, 180.0f, 2)))
                back.subtract(Area(stroke(12.0f).createStrokedShape(front)))
                back.add(front)
                g.fill(back)
            }
            Icon.NAMETAG -> {
                val tag = Path2D.Float()
                tag.moveTo(18.0, 40.0)
                tag.lineTo(78.0, 40.0)
                tag.lineTo(112.0, 64.0)
                tag.lineTo(78.0, 88.0)
                tag.lineTo(18.0, 88.0)
                tag.closePath()
                val a = Area(stroke(10.0f).createStrokedShape(tag))
                a.add(Area(tag))
                a.subtract(Area(Ellipse2D.Float(76.0f, 56.0f, 16.0f, 16.0f)))
                a.subtract(Area(RoundRectangle2D.Float(30.0f, 58.0f, 34.0f, 12.0f, 12.0f, 12.0f)))
                g.fill(a)
            }
            Icon.HOTBAR -> {
                val a = Area()
                for (i in 0 until 4) {
                    val x = (14 + i * 26).toFloat()
                    if (i == 1) {
                        a.add(Area(RoundRectangle2D.Float(x - 3.0f, 61.0f, 30.0f, 44.0f, 12.0f, 12.0f)))
                        continue
                    }
                    a.add(Area(stroke(7.0f).createStrokedShape(RoundRectangle2D.Float(x, 64.0f, 24.0f, 38.0f, 10.0f, 10.0f))))
                }
                for (i in 0 until 3) {
                    a.add(Area(heart((30 + i * 34).toFloat(), 34.0f, 14.0f)))
                }
                g.fill(a)
            }
            Icon.BACK, Icon.FORWARD -> {
                val p = Path2D.Float()
                p.moveTo(80.0, 26.0)
                p.lineTo(42.0, 64.0)
                p.lineTo(80.0, 102.0)
                val s = if (icon == Icon.FORWARD) AffineTransform(-1.0f, 0.0f, 0.0f, 1.0f, 128.0f, 0.0f).createTransformedShape(p) as Path2D else p
                g.setStroke(stroke(14.0f))
                g.draw(s)
            }
            Icon.ARMOR -> {
                val p = Path2D.Float()
                p.moveTo(32.0, 20.0)
                p.lineTo(48.0, 20.0)
                p.curveTo(50.0, 34.0, 78.0, 34.0, 80.0, 20.0)
                p.lineTo(96.0, 20.0)
                p.lineTo(116.0, 44.0)
                p.lineTo(98.0, 58.0)
                p.lineTo(94.0, 52.0)
                p.lineTo(94.0, 104.0)
                p.quadTo(94.0, 110.0, 88.0, 110.0)
                p.lineTo(40.0, 110.0)
                p.quadTo(34.0, 110.0, 34.0, 104.0)
                p.lineTo(34.0, 52.0)
                p.lineTo(30.0, 58.0)
                p.lineTo(12.0, 44.0)
                p.closePath()
                val a = Area(p)
                a.subtract(Area(RoundRectangle2D.Float(60.0f, 46.0f, 8.0f, 52.0f, 8.0f, 8.0f)))
                g.fill(a)
            }
            Icon.SHAKE -> {
                val a = Area(stroke(9.0f).createStrokedShape(RoundRectangle2D.Float(32.0f, 40.0f, 64.0f, 52.0f, 16.0f, 16.0f)))
                a.add(Area(stroke(9.0f).createStrokedShape(Ellipse2D.Float(53.0f, 55.0f, 22.0f, 22.0f))))
                a.add(Area(RoundRectangle2D.Float(44.0f, 30.0f, 20.0f, 14.0f, 6.0f, 6.0f)))
                a.add(Area(stroke(8.0f).createStrokedShape(Arc2D.Float(6.0f, 42.0f, 26.0f, 48.0f, 120.0f, 120.0f, 0))))
                a.add(Area(stroke(8.0f).createStrokedShape(Arc2D.Float(96.0f, 42.0f, 26.0f, 48.0f, -60.0f, 120.0f, 0))))
                g.fill(a)
            }
            Icon.SKIN -> {
                val a = Area(RoundRectangle2D.Float(42.0f, 12.0f, 44.0f, 44.0f, 10.0f, 10.0f))
                a.subtract(Area(RoundRectangle2D.Float(50.0f, 30.0f, 9.0f, 9.0f, 2.0f, 2.0f)))
                a.subtract(Area(RoundRectangle2D.Float(69.0f, 30.0f, 9.0f, 9.0f, 2.0f, 2.0f)))
                a.add(Area(RoundRectangle2D.Float(22.0f, 62.0f, 84.0f, 50.0f, 24.0f, 24.0f)))
                g.fill(a)
            }
            Icon.PALETTE -> {
                val drop = Path2D.Float()
                drop.moveTo(64.0, 12.0)
                drop.curveTo(64.0, 12.0, 100.0, 52.0, 100.0, 78.0)
                drop.curveTo(100.0, 98.0, 84.0, 114.0, 64.0, 114.0)
                drop.curveTo(44.0, 114.0, 28.0, 98.0, 28.0, 78.0)
                drop.curveTo(28.0, 52.0, 64.0, 12.0, 64.0, 12.0)
                drop.closePath()
                val a = Area(stroke(9.0f).createStrokedShape(drop))
                val half = Area(drop)
                half.intersect(Area(RoundRectangle2D.Float(0.0f, 0.0f, 64.0f, 128.0f, 0.0f, 0.0f)))
                a.add(half)
                g.fill(a)
            }
            Icon.LIST -> {
                g.setStroke(stroke(12.0f))
                for (i in 0 until 3) {
                    val y = (34 + i * 30).toFloat()
                    g.fill(Ellipse2D.Float(16.0f, y - 9.0f, 18.0f, 18.0f))
                    g.draw(Line2D.Float(50.0f, y, 110.0f, y))
                }
            }
            Icon.MOTION -> {
                g.fill(Ellipse2D.Float(66.0f, 38.0f, 50.0f, 50.0f))
                g.setStroke(stroke(10.0f))
                g.draw(Line2D.Float(14.0f, 46.0f, 50.0f, 46.0f))
                g.draw(Line2D.Float(26.0f, 63.0f, 56.0f, 63.0f))
                g.draw(Line2D.Float(14.0f, 80.0f, 50.0f, 80.0f))
            }
            Icon.TRAIL -> {
                val band = Path2D.Float()
                band.moveTo(12.0, 112.0)
                band.curveTo(40.0, 108.0, 66.0, 86.0, 84.0, 50.0)
                band.lineTo(96.0, 58.0)
                band.curveTo(76.0, 96.0, 46.0, 114.0, 12.0, 112.0)
                band.closePath()
                val a = Area(band)
                a.add(Area(Ellipse2D.Float(78.0f, 18.0f, 34.0f, 34.0f)))
                a.add(Area(stroke(7.0f).createStrokedShape(QuadCurve2D.Float(18.0f, 88.0f, 44.0f, 80.0f, 62.0f, 54.0f))))
                g.fill(a)
            }
            Icon.WINGS -> {
                val wing = Path2D.Float()
                wing.moveTo(69.0, 98.0)
                wing.curveTo(66.0, 58.0, 82.0, 32.0, 121.0, 20.0)
                wing.curveTo(123.0, 40.0, 118.0, 52.0, 106.0, 57.0)
                wing.curveTo(108.0, 72.0, 102.0, 80.0, 90.0, 82.0)
                wing.curveTo(89.0, 93.0, 82.0, 100.0, 69.0, 98.0)
                wing.closePath()
                val feathers = Path2D.Float()
                feathers.moveTo(106.0, 57.0)
                feathers.curveTo(98.0, 58.0, 92.0, 60.0, 86.0, 66.0)
                feathers.moveTo(90.0, 82.0)
                feathers.curveTo(86.0, 82.0, 82.0, 83.0, 79.0, 86.0)
                val a = Area(wing)
                a.subtract(Area(stroke(6.0f).createStrokedShape(feathers)))
                g.fill(a)
                g.fill(AffineTransform(-1.0f, 0.0f, 0.0f, 1.0f, 128.0f, 0.0f).createTransformedShape(a))
            }
            Icon.GLASSES -> {
                val a = Area(RoundRectangle2D.Float(8.0f, 40.0f, 112.0f, 14.0f, 10.0f, 10.0f))
                for (x in floatArrayOf(14.0f, 70.0f)) {
                    a.add(Area(RoundRectangle2D.Float(x, 40.0f, 44.0f, 48.0f, 34.0f, 34.0f)))
                    a.add(Area(Rectangle2D.Float(x, 44.0f, 44.0f, 20.0f)))
                }
                for (x in floatArrayOf(14.0f, 70.0f)) {
                    a.subtract(Area(stroke(5.0f).createStrokedShape(Line2D.Float(x + 13.0f, 74.0f, x + 25.0f, 56.0f))))
                    a.subtract(Area(stroke(5.0f).createStrokedShape(Line2D.Float(x + 24.0f, 74.0f, x + 32.0f, 62.0f))))
                }
                g.fill(a)
            }
            Icon.HALO -> {
                g.setStroke(stroke(11.0f))
                g.draw(Ellipse2D.Float(20.0f, 18.0f, 88.0f, 32.0f))
                g.fill(Ellipse2D.Float(40.0f, 62.0f, 48.0f, 48.0f))
            }
            Icon.BLOCK -> {
                val cube = Path2D.Float()
                cube.moveTo(64.0, 14.0)
                cube.lineTo(108.0, 39.0)
                cube.lineTo(108.0, 89.0)
                cube.lineTo(64.0, 114.0)
                cube.lineTo(20.0, 89.0)
                cube.lineTo(20.0, 39.0)
                cube.closePath()
                cube.moveTo(20.0, 39.0)
                cube.lineTo(64.0, 64.0)
                cube.lineTo(108.0, 39.0)
                cube.moveTo(64.0, 64.0)
                cube.lineTo(64.0, 114.0)
                g.fill(stroke(10.0f).createStrokedShape(cube))
            }
            Icon.CAPE -> {
                val cape = Path2D.Float()
                cape.moveTo(44.0, 30.0)
                cape.quadTo(64.0, 42.0, 84.0, 30.0)
                cape.curveTo(92.0, 58.0, 102.0, 82.0, 116.0, 106.0)
                cape.quadTo(102.0, 98.0, 90.0, 110.0)
                cape.quadTo(76.0, 98.0, 64.0, 110.0)
                cape.quadTo(52.0, 98.0, 38.0, 110.0)
                cape.quadTo(26.0, 98.0, 12.0, 106.0)
                cape.curveTo(26.0, 82.0, 36.0, 58.0, 44.0, 30.0)
                cape.closePath()
                val folds = Path2D.Float()
                folds.moveTo(56.0, 54.0)
                folds.quadTo(52.0, 76.0, 44.0, 92.0)
                folds.moveTo(72.0, 54.0)
                folds.quadTo(76.0, 76.0, 84.0, 92.0)
                val a = Area(cape)
                a.subtract(Area(stroke(5.0f).createStrokedShape(folds)))
                a.add(Area(Ellipse2D.Float(35.0f, 16.0f, 19.0f, 19.0f)))
                a.add(Area(Ellipse2D.Float(74.0f, 16.0f, 19.0f, 19.0f)))
                g.fill(a)
            }
        }
    }

    private fun heart(cx: Float, cy: Float, r: Float): Shape {
        val p = Path2D.Float()
        p.moveTo(cx.toDouble(), (cy + r).toDouble())
        p.curveTo((cx - r * 1.6f).toDouble(), (cy - r * 0.1f).toDouble(), (cx - r * 0.9f).toDouble(), (cy - r * 1.3f).toDouble(), cx.toDouble(), (cy - r * 0.45f).toDouble())
        p.curveTo((cx + r * 0.9f).toDouble(), (cy - r * 1.3f).toDouble(), (cx + r * 1.6f).toDouble(), (cy - r * 0.1f).toDouble(), cx.toDouble(), (cy + r).toDouble())
        p.closePath()
        return p
    }

    private fun discordLogo(): Shape {
        try {
            val svg = SvgPath.resource(DISCORD_SVG)
            val box = svg.viewBox
            val scale = Math.min(100.0 / box[2], 100.0 / box[3])
            val at = AffineTransform()
            at.translate(64.0 - box[2] * scale / 2.0, 64.0 - box[3] * scale / 2.0)
            at.scale(scale, scale)
            at.translate(-box[0], -box[1])
            return at.createTransformedShape(svg.path)
        } catch (e: IOException) {
            Core.LOG.warn("WaterMark: Discord's logo could not be read", e)
            return RoundRectangle2D.Float(24.0f, 34.0f, 80.0f, 60.0f, 24.0f, 24.0f)
        }
    }

    private fun mic(): Area {
        val a = Area(RoundRectangle2D.Float(45.0f, 12.0f, 38.0f, 68.0f, 38.0f, 38.0f))
        a.add(Area(stroke(10.0f).createStrokedShape(Arc2D.Float(29.0f, 30.0f, 70.0f, 68.0f, 180.0f, 180.0f, 0))))
        a.add(Area(stroke(10.0f).createStrokedShape(Line2D.Float(64.0f, 98.0f, 64.0f, 112.0f))))
        a.add(Area(stroke(10.0f).createStrokedShape(Line2D.Float(46.0f, 114.0f, 82.0f, 114.0f))))
        return a
    }

    private fun headset(): Area {
        val a = Area(stroke(11.0f).createStrokedShape(Arc2D.Float(20.0f, 20.0f, 88.0f, 88.0f, 0.0f, 180.0f, 0)))
        a.add(Area(RoundRectangle2D.Float(14.0f, 62.0f, 28.0f, 46.0f, 14.0f, 14.0f)))
        a.add(Area(RoundRectangle2D.Float(86.0f, 62.0f, 28.0f, 46.0f, 14.0f, 14.0f)))
        return a
    }

    private fun speaker(waves: Boolean): Area {
        val cone = Path2D.Float()
        cone.moveTo(18.0, 48.0)
        cone.lineTo(40.0, 48.0)
        cone.lineTo(66.0, 22.0)
        cone.lineTo(66.0, 106.0)
        cone.lineTo(40.0, 80.0)
        cone.lineTo(18.0, 80.0)
        cone.closePath()
        val a = Area(stroke(6.0f).createStrokedShape(cone))
        a.add(Area(cone))
        if (waves) {
            a.add(Area(stroke(9.0f).createStrokedShape(Arc2D.Float(58.0f, 42.0f, 32.0f, 44.0f, -55.0f, 110.0f, 0))))
            a.add(Area(stroke(9.0f).createStrokedShape(Arc2D.Float(56.0f, 24.0f, 58.0f, 80.0f, -55.0f, 110.0f, 0))))
        }
        return a
    }

    private fun slashed(icon: Area): Area {
        val line = Line2D.Float(22.0f, 16.0f, 106.0f, 112.0f)
        val a = Area(icon)
        a.subtract(Area(stroke(26.0f).createStrokedShape(line)))
        a.add(Area(stroke(11.0f).createStrokedShape(line)))
        return a
    }

    private fun cloud(dx: Float, dy: Float, s: Float): Shape {
        val a = Area(Ellipse2D.Float(20.0f, 58.0f, 40.0f, 40.0f))
        a.add(Area(Ellipse2D.Float(38.0f, 34.0f, 54.0f, 54.0f)))
        a.add(Area(Ellipse2D.Float(70.0f, 52.0f, 40.0f, 40.0f)))
        a.add(Area(RoundRectangle2D.Float(24.0f, 66.0f, 82.0f, 32.0f, 30.0f, 30.0f)))
        val at = AffineTransform()
        at.translate((64.0f + dx).toDouble(), (66.0f + dy).toDouble())
        at.scale(s.toDouble(), s.toDouble())
        at.translate(-64.0, -66.0)
        return at.createTransformedShape(a)
    }

    private fun sparkle(cx: Float, cy: Float, outer: Float, inner: Float): Shape {
        val p = GeneralPath()
        for (i in 0 until 8) {
            val a = i.toDouble() * Math.PI / 4.0 - 1.5707963267948966
            val r = if (i % 2 == 0) outer.toDouble() else inner.toDouble()
            val x = cx.toDouble() + Math.cos(a) * r
            val y = cy.toDouble() + Math.sin(a) * r
            if (i == 0) {
                p.moveTo(x, y)
                continue
            }
            p.lineTo(x, y)
        }
        p.closePath()
        return p
    }

    enum class Icon {
        GLOBE,
        MONITOR,
        CLOCK,
        SPEED,
        CHIP,
        SUN,
        MOON,
        CLOUD,
        RAIN,
        SNOW,
        STORM,
        NOTE,
        PLAY,
        PAUSE,
        PREV,
        NEXT,
        APP,
        AURA,
        HIT,
        LANDING,
        GLOW,
        PARTICLES,
        SKY,
        GEAR,
        LAYERS,
        COMPASS,
        SIGNAL,
        WIFI,
        CHART,
        BOLT,
        SERVER,
        HOURGLASS,
        THERMO,
        PIN,
        HEART,
        STAR,
        CROWN,
        FLAME,
        SWORD,
        GEM,
        ARROWS,
        PARTLY,
        WIND,
        SKULL,
        DISCORD,
        MIC,
        MIC_OFF,
        HEADSET,
        HEADSET_OFF,
        HANGUP,
        CHAT,
        AT,
        SPEAKER,
        SPEAKER_OFF,
        UI,
        CROSSHAIR,
        SCOREBOARD,
        TABLIST,
        NAMETAG,
        HOTBAR,
        BACK,
        FORWARD,
        ARMOR,
        SHAKE,
        SKIN,
        PALETTE,
        LIST,
        MOTION,
        TRAIL,
        WINGS,
        GLASSES,
        HALO,
        CAPE,
        BLOCK
    }
}
