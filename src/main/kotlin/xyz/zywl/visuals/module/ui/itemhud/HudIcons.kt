/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.texture.DynamicTexture
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import xyz.zywl.visuals.core.Core

internal object HudIcons {
    const val GLOW = 1.6f
    private val COLUMNS = Icon.entries.size
    private val ROWS = Layer.entries.size
    private var texture: DynamicTexture? = null
    private var builtPx = -1
    private var builtPad = 0
    private var wantedPx = -1
    @Volatile private var pending: IntArray? = null
    @Volatile private var pendingPx = -1
    @Volatile private var pendingW = 0
    @Volatile private var pendingH = 0
    private var atlasW = 0
    private var atlasH = 0
    private var worker: ExecutorService? = null

    @JvmStatic
    fun pad(px: Int): Int = 2 + Math.ceil((px * GLOW / 9.0f).toDouble()).toInt()

    @JvmStatic
    fun ready(px: Int): Boolean {
        val size = Math.max(9, Math.min(160, px))
        val made = pending
        if (made != null && pendingPx == size) {
            upload(made, pendingW, pendingH, size)
            pending = null
        }
        if (texture != null && builtPx == size) return true
        if (wantedPx != size) {
            wantedPx = size
            worker().execute { build(size) }
        }
        return texture != null
    }

    private fun worker(): ExecutorService =
        worker ?: Executors.newSingleThreadExecutor { r ->
            Thread(r, "Julia HUD icons").apply { isDaemon = true }
        }.also { worker = it }

    @JvmStatic
    fun texture(): Int = texture!!.glTextureId

    @JvmStatic
    fun hasDetail(icon: Icon): Boolean = icon == Icon.FOOD_DRUMSTICK || icon == Icon.ARMOR_CHEST

    @JvmStatic
    fun quad(wr: WorldRenderer, icon: Icon, layer: Layer, x: Float, y: Float, size: Float, from: Float, to: Float, top: Int, bottom: Int) {
        val cell = builtPx + builtPad * 2
        val m = if (layer == Layer.GLOW) GLOW else 0.0f
        val l = if (from <= 0.0f) -m else 9.0f * from
        val r = if (to >= 1.0f) 9.0f + m else 9.0f * to
        val pu = builtPx / 9.0f
        val sc = size / 9.0f
        val ox = (icon.ordinal * cell + builtPad).toFloat()
        val oy = (layer.ordinal * cell + builtPad).toFloat()
        val u0 = (ox + l * pu) / atlasW
        val u1 = (ox + r * pu) / atlasW
        val v0 = (oy - m * pu) / atlasH
        val v1 = (oy + (9.0f + m) * pu) / atlasH
        val x0 = x + l * sc
        val x1 = x + r * sc
        val y0 = y - m * sc
        val y1 = y + (9.0f + m) * sc
        val tr = (top shr 16) and 0xFF
        val tg = (top shr 8) and 0xFF
        val tb = top and 0xFF
        val ta = top ushr 24
        val br = (bottom shr 16) and 0xFF
        val bg = (bottom shr 8) and 0xFF
        val bb = bottom and 0xFF
        val ba = bottom ushr 24
        wr.pos(x0.toDouble(), y1.toDouble(), 0.0).tex(u0.toDouble(), v1.toDouble()).color(br, bg, bb, ba).endVertex()
        wr.pos(x1.toDouble(), y1.toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).color(br, bg, bb, ba).endVertex()
        wr.pos(x1.toDouble(), y0.toDouble(), 0.0).tex(u1.toDouble(), v0.toDouble()).color(tr, tg, tb, ta).endVertex()
        wr.pos(x0.toDouble(), y0.toDouble(), 0.0).tex(u0.toDouble(), v0.toDouble()).color(tr, tg, tb, ta).endVertex()
    }

    @JvmStatic
    fun quad(wr: WorldRenderer, icon: Icon, layer: Layer, x: Float, y: Float, size: Float, from: Float, to: Float, color: Int) {
        quad(wr, icon, layer, x, y, size, from, to, color, color)
    }

    private fun upload(argb: IntArray, w: Int, h: Int, px: Int) {
        texture?.deleteGlTexture()
        val t = DynamicTexture(w, h)
        System.arraycopy(argb, 0, t.textureData, 0, argb.size)
        t.updateDynamicTexture()
        GlStateManager.bindTexture(t.glTextureId)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        texture = t
        builtPx = px
        builtPad = pad(px)
        atlasW = w
        atlasH = h
    }

    private fun round(width: Float): BasicStroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

    private fun rounded(sharp: Shape, r: Float): Shape {
        val a = Area(sharp)
        a.add(Area(round(r * 2.0f).createStrokedShape(sharp)))
        return a
    }

    private fun polygon(vararg xy: Double): Path2D {
        val p = Path2D.Double()
        p.moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) p.lineTo(xy[i], xy[i + 1])
        p.closePath()
        return p
    }

    private fun scaled(s: Shape, k: Double, cx: Double, cy: Double): Shape {
        val t = AffineTransform()
        t.translate(cx, cy)
        t.scale(k, k)
        t.translate(-cx, -cy)
        return t.createTransformedShape(s)
    }

    private fun meat(): Shape =
        AffineTransform.getRotateInstance(0.7853981633974483, 3.5, 3.5).createTransformedShape(Ellipse2D.Double(0.45, 1.15, 6.1, 4.7))

    private fun bone(): Shape {
        val a = Area(BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(Line2D.Double(5.0, 5.0, 6.85, 6.85)))
        a.add(Area(Ellipse2D.Double(6.5, 5.45, 1.7, 1.7)))
        a.add(Area(Ellipse2D.Double(5.45, 6.5, 1.7, 1.7)))
        return a
    }

    @JvmStatic
    fun shape(icon: Icon): Shape = when (icon) {
        Icon.HEART -> {
            val p = Path2D.Double()
            p.moveTo(4.5, 8.25)
            p.curveTo(3.2, 7.2, 0.55, 5.4, 0.55, 3.15)
            p.curveTo(0.55, 1.65, 1.65, 0.75, 2.85, 0.75)
            p.curveTo(3.65, 0.75, 4.2, 1.2, 4.5, 1.85)
            p.curveTo(4.8, 1.2, 5.35, 0.75, 6.15, 0.75)
            p.curveTo(7.35, 0.75, 8.45, 1.65, 8.45, 3.15)
            p.curveTo(8.45, 5.4, 5.8, 7.2, 4.5, 8.25)
            p.closePath()
            scaled(p, 0.9, 4.5, 4.5)
        }
        Icon.HEART_SQUARE -> RoundRectangle2D.Double(1.1, 1.1, 6.8, 6.8, 3.2, 3.2)
        Icon.HEART_HEX -> {
            val p = Path2D.Double()
            for (i in 0 until 6) {
                val a = Math.toRadians((90 + 60 * i).toDouble())
                val x = 4.5 + Math.cos(a) * 3.4
                val y = 4.5 - Math.sin(a) * 3.4
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.closePath()
            rounded(p, 0.45f)
        }
        Icon.HEART_CIRCLE -> Ellipse2D.Double(1.0, 1.0, 7.0, 7.0)
        Icon.FOOD_DRUMSTICK -> Area(meat()).apply { add(Area(bone())) }
        Icon.FOOD_BOLT -> rounded(polygon(5.55, 0.85, 1.95, 5.0, 4.25, 5.0, 3.45, 8.15, 7.05, 3.85, 4.75, 3.85), 0.3f)
        Icon.FOOD_CIRCLE -> Ellipse2D.Double(1.0, 1.0, 7.0, 7.0)
        Icon.ARMOR_SHIELD -> {
            val p = Path2D.Double()
            p.moveTo(4.5, 0.8)
            p.curveTo(5.55, 1.4, 6.75, 1.7, 7.9, 1.75)
            p.curveTo(7.9, 5.2, 6.5, 7.3, 4.5, 8.3)
            p.curveTo(2.5, 7.3, 1.1, 5.2, 1.1, 1.75)
            p.curveTo(2.25, 1.7, 3.45, 1.4, 4.5, 0.8)
            p.closePath()
            p
        }
        Icon.ARMOR_CHEST -> {
            val p = Path2D.Double()
            p.moveTo(3.15, 0.95)
            p.curveTo(3.45, 2.25, 5.55, 2.25, 5.85, 0.95)
            p.lineTo(7.3, 1.45)
            p.curveTo(8.2, 1.75, 8.35, 2.85, 7.7, 3.45)
            p.curveTo(6.95, 4.15, 6.75, 5.2, 6.8, 6.55)
            p.lineTo(6.75, 7.5)
            p.curveTo(5.6, 8.3, 3.4, 8.3, 2.25, 7.5)
            p.lineTo(2.2, 6.55)
            p.curveTo(2.25, 5.2, 2.05, 4.15, 1.3, 3.45)
            p.curveTo(0.65, 2.85, 0.8, 1.75, 1.7, 1.45)
            p.closePath()
            p
        }
        Icon.BUBBLE -> Ellipse2D.Double(1.3, 1.3, 6.4, 6.4)
        Icon.BUBBLE_POP -> {
            val a = Area()
            for (i in 0 until 4) {
                val arc = Arc2D.Double(1.1, 1.1, 6.8, 6.8, (20 + 90 * i).toDouble(), 50.0, Arc2D.OPEN)
                a.add(Area(round(1.1f).createStrokedShape(arc)))
            }
            a
        }
    }

    private fun spot(icon: Icon, s: Shape): Shape = when (icon) {
        Icon.HEART -> AffineTransform.getRotateInstance(Math.toRadians(-38.0), 2.75, 2.85).createTransformedShape(Ellipse2D.Double(1.8, 2.3, 1.9, 1.1))
        Icon.FOOD_DRUMSTICK -> AffineTransform.getRotateInstance(Math.toRadians(-45.0), 2.6, 2.6).createTransformedShape(Ellipse2D.Double(1.5, 2.05, 2.2, 1.1))
        else -> {
            val b = s.bounds2D
            val w = b.width * 0.34
            val h = b.height * 0.17
            val cx = b.x + b.width * 0.34
            val cy = b.y + b.height * 0.24
            Ellipse2D.Double(cx - w / 2.0, cy - h / 2.0, w, h)
        }
    }

    private fun build(px: Int) {
        try {
            val pad = pad(px)
            val cell = px + pad * 2
            val w = cell * COLUMNS
            val h = cell * ROWS
            val argb = IntArray(w * h)
            for (icon in Icon.entries) {
                for (layer in Layer.entries) {
                    val m = mask(icon, layer, px)
                    val ox = icon.ordinal * cell
                    val oy = layer.ordinal * cell
                    for (y in 0 until cell) {
                        for (x in 0 until cell) {
                            val a = Math.round(Math.max(0.0f, Math.min(1.0f, m[y * cell + x])) * 255.0f)
                            argb[(oy + y) * w + ox + x] = (a shl 24) or 0xFFFFFF
                        }
                    }
                }
            }
            pendingW = w
            pendingH = h
            pendingPx = px
            pending = argb
        } catch (t: Throwable) {
            Core.LOG.warn("UI: the HUD icons could not be drawn", t)
        }
    }

    @JvmStatic
    fun mask(icon: Icon, layer: Layer, px: Int): FloatArray {
        val pad = pad(px)
        val n = px + pad * 2
        val img = BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.translate(pad, pad)
            g.scale(px / 9.0, px / 9.0)
            draw(g, icon, shape(icon), layer)
        } finally {
            g.dispose()
        }
        val a = FloatArray(n * n)
        val row = img.getRGB(0, 0, n, n, null, 0, n)
        for (i in a.indices) a[i] = (row[i] ushr 24) / 255.0f
        if (layer == Layer.GLOW && icon != Icon.BUBBLE_POP) {
            val blur = blur(a, n, 0.8f * px / 9.0f)
            for (i in a.indices) a[i] = Math.min(1.0f, blur[i] * GLOW) * (1.0f - a[i])
        }
        return a
    }

    private fun draw(g: Graphics2D, icon: Icon, s: Shape, layer: Layer) {
        val bubble = icon == Icon.BUBBLE
        val pop = icon == Icon.BUBBLE_POP
        when (layer) {
            Layer.FILL -> {
                if (bubble) {
                    g.color = Color(255, 255, 255, 80)
                    g.fill(s)
                    g.stroke = round(0.9f)
                    g.color = Color.WHITE
                    g.draw(s)
                    return
                }
                g.color = Color.WHITE
                g.fill(s)
            }
            Layer.GLOSS -> {
                if (pop) return
                if (bubble) {
                    g.color = Color(255, 255, 255, 240)
                    g.fill(Ellipse2D.Double(2.55, 2.45, 1.9, 1.3))
                    return
                }
                val b = s.bounds2D
                val inset = Area(s)
                inset.subtract(Area(round(1.3f).createStrokedShape(s)))
                g.clip(inset)
                g.paint = GradientPaint(0.0f, b.y.toFloat(), Color(255, 255, 255, 150), 0.0f, (b.y + b.height * 0.55).toFloat(), Color(255, 255, 255, 0))
                g.fill(b)
                g.clip = null
                val spot = Area(spot(icon, s))
                spot.intersect(Area(s))
                g.color = Color.WHITE
                g.fill(spot)
            }
            Layer.RIM -> {
                if (bubble || pop) return
                val b = s.bounds2D
                g.clip(s)
                g.stroke = round(1.0f)
                g.paint = GradientPaint(0.0f, b.y.toFloat(), Color(255, 255, 255, 255), 0.0f, (b.y + b.height).toFloat(), Color(255, 255, 255, 70))
                g.draw(s)
            }
            Layer.DETAIL -> {
                val detail = detailShape(icon) ?: return
                g.color = Color.WHITE
                g.fill(detail)
            }
            Layer.GLOW -> {
                if (pop) return
                g.color = Color.WHITE
                g.fill(s)
            }
        }
    }

    private fun blur(a: FloatArray, n: Int, sigma: Float): FloatArray {
        val r = Math.ceil((sigma * 3.0f).toDouble()).toInt()
        val k = FloatArray(r * 2 + 1)
        var sum = 0.0f
        for (i in -r..r) {
            k[i + r] = Math.exp(((-i * i).toFloat() / (2.0f * sigma * sigma)).toDouble()).toFloat()
            sum += k[i + r]
        }
        for (i in k.indices) k[i] /= sum
        val t = FloatArray(n * n)
        val o = FloatArray(n * n)
        for (y in 0 until n) {
            for (x in 0 until n) {
                var v = 0.0f
                for (i in -r..r) {
                    val xx = x + i
                    if (xx < 0 || xx >= n) continue
                    v += a[y * n + xx] * k[i + r]
                }
                t[y * n + x] = v
            }
        }
        for (y in 0 until n) {
            for (x in 0 until n) {
                var v = 0.0f
                for (i in -r..r) {
                    val yy = y + i
                    if (yy < 0 || yy >= n) continue
                    v += t[yy * n + x] * k[i + r]
                }
                o[y * n + x] = v
            }
        }
        return o
    }

    @JvmStatic
    fun detailShape(icon: Icon): Shape? {
        if (icon == Icon.FOOD_DRUMSTICK) {
            val bone = Area(bone())
            bone.subtract(Area(meat()))
            return bone
        }
        if (icon == Icon.ARMOR_CHEST) {
            val ridge = Area(round(0.5f).createStrokedShape(Line2D.Double(4.5, 2.6, 4.5, 7.7)))
            ridge.intersect(Area(shape(icon)))
            return ridge
        }
        return null
    }

    @JvmStatic
    fun spotShape(icon: Icon): Shape {
        val s = shape(icon)
        val spot = Area(spot(icon, s))
        spot.intersect(Area(s))
        return spot
    }

    enum class Icon {
        HEART,
        HEART_SQUARE,
        HEART_HEX,
        HEART_CIRCLE,
        FOOD_DRUMSTICK,
        FOOD_BOLT,
        FOOD_CIRCLE,
        ARMOR_SHIELD,
        ARMOR_CHEST,
        BUBBLE,
        BUBBLE_POP,
    }

    enum class Layer {
        FILL,
        GLOSS,
        RIM,
        GLOW,
        DETAIL,
    }
}
