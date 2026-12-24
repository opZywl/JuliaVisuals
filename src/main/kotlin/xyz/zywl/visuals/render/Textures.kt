/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.EXTTextureFilterAnisotropic
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.core.Core

object Textures {
    @JvmField
    var WHITE = 0

    @JvmField
    var GLOW = 0

    @JvmField
    var SPARK = 0

    @JvmField
    var FLARE = 0

    @JvmField
    var LINE_GLOW = 0

    @JvmField
    var LINE_CORE = 0

    @JvmField
    var WAVE = 0

    @JvmField
    var GROUND_GLOW = 0

    @JvmField
    var HEART = 0

    @JvmField
    var STAR = 0

    @JvmField
    var RUNES = 0

    @JvmField
    var STREAKS = 0

    @JvmField
    var RAY = 0

    @JvmField
    var STREAK = 0

    @JvmField
    var SMOKE = 0

    @JvmField
    var BROKEN_HEART = 0

    @JvmField
    var SPARKLE = 0

    @JvmField
    var SKULL = 0

    @JvmField
    var FEATHER = 0

    @JvmField
    var PETAL = 0

    @JvmField
    var LEAF = 0

    @JvmField
    var SNOWFLAKE = 0

    @JvmField
    var RADIAL_FILL = 0

    @JvmField
    var HEX_FILL = 0

    @JvmField
    var BUBBLE = 0

    @JvmField
    var SNOW_ATLAS = 0

    const val SNOW_SOFT_CELL = 0
    const val SNOW_CRYSTAL_CELL = 1
    const val SNOW_BLUR_CELL = 2
    const val SNOW_CELLS = 3

    @JvmField
    var FOLIAGE_ATLAS = 0

    const val FOLIAGE_PETAL = 0
    const val FOLIAGE_LEAF = 1
    const val FOLIAGE_MAPLE = 2
    const val FOLIAGE_CELLS = 3

    @JvmField
    var BOKEH_CIRCLE = 0

    @JvmField
    var BOKEH_CIRCLE_SOFT = 0

    @JvmField
    var BOKEH_HEX = 0

    @JvmField
    var BOKEH_HEX_SOFT = 0

    @JvmField
    var MIST_ATLAS = 0

    const val MIST_CELLS = 4

    @JvmField
    var KILL_X = 0

    @JvmField
    var KILL_CROWN = 0

    @JvmField
    var STONE = 0

    @JvmField
    var VIGNETTE = 0

    const val RUNE_COUNT = 8
    const val NEON_COUNT = 5

    @JvmField
    val NEON_BODY = IntArray(NEON_COUNT)

    @JvmField
    val NEON_CORE = IntArray(NEON_COUNT)

    @JvmField
    val NEON_GLOW = IntArray(NEON_COUNT)

    const val NEON_SYMBOL_FRACTION = 0.64f

    @JvmField
    var SHOE_PRINT = 0

    @JvmField
    var BARE_PRINT = 0

    @JvmField
    var PAW_PRINT = 0

    @JvmField
    var NOTE = 0

    @JvmField
    var FLAME = 0

    const val FLAME_FRAMES = 4

    private const val PROFILE = 256
    private const val KILL_STEPS = 4
    private var loaded = false
    private var maxAnisotropy = -1.0f
    private var trailsLoaded = false
    private var killStep = 0
    private var ambienceLoaded = false

    @JvmStatic
    fun ensureLoaded() {
        if (loaded) {
            return
        }
        loaded = true
        val start = System.nanoTime()
        WHITE = upload(filled(4, 4), 4, 4, false, false)
        GLOW = upload(radial(PROFILE) { r ->
            val s = 1.0f - Easing.smoothstep(0.0f, 1.0f, r)
            0.75f * s * s + 0.25f * exp((-r * r / 0.02f).toDouble()).toFloat()
        }, PROFILE, PROFILE, true, false)
        SPARK = upload(radial(PROFILE) { r ->
            val s = 1.0f - Easing.smoothstep(0.0f, 1.0f, r)
            exp((-r * r / 0.012f).toDouble()).toFloat() + 0.35f * s * s * s
        }, PROFILE, PROFILE, true, false)
        FLARE = upload(flare(PROFILE), PROFILE, PROFILE, true, false)
        LINE_GLOW = upload(lineProfile { d ->
            val s = 1.0f - Easing.smoothstep(0.0f, 1.0f, d)
            0.8f * s * s + 0.2f * exp((-d * d / 0.02f).toDouble()).toFloat()
        }, 4, PROFILE, true, false)
        LINE_CORE = upload(lineProfile { d -> 1.0f - Easing.smoothstep(0.55f, 1.0f, d) }, 4, PROFILE, true, false)
        WAVE = upload(waveProfile(), 4, PROFILE, true, false)
        GROUND_GLOW = upload(radial(PROFILE) { r ->
            val fill = 0.3f * (1.0f - Easing.smoothstep(0.0f, 0.92f, r))
            val d = (r - 0.8f) / 0.075f
            val rim = 0.9f * exp((-d * d).toDouble()).toFloat()
            (fill + rim) * (1.0f - Easing.smoothstep(0.9f, 1.0f, r))
        }, PROFILE, PROFILE, true, false)
        HEART = upload(icon(heartShape(), 256), 256, 256, true, false)
        STAR = upload(icon(starShape(0.5f, 0.52f, 0.44f, 0.2f), 256), 256, 256, true, false)
        RUNES = upload(runes(128), 128 * RUNE_COUNT, 128, true, false)
        STREAKS = upload(streaks(256), 256, 256, true, true)
        for (i in 0 until NEON_COUNT) {
            generateNeon(i)
        }
        generateEffectTextures()
        Core.LOG.info("Generated effect textures in {} ms", (System.nanoTime() - start) / 1000000L)
    }

    @JvmStatic
    fun ensureTrailsLoaded() {
        ensureLoaded()
        if (trailsLoaded) {
            return
        }
        trailsLoaded = true
        SHOE_PRINT = upload(icon(shoeShape(), 128), 128, 128, true, false)
        BARE_PRINT = upload(icon(bareFootShape(), 128), 128, 128, true, false)
        PAW_PRINT = upload(icon(pawShape(), 128), 128, 128, true, false)
        NOTE = upload(icon(noteShape(), 128), 128, 128, true, false)
        FLAME = upload(flames(64, 128, FLAME_FRAMES), 64 * FLAME_FRAMES, 128, true, false)
    }

    private fun flames(fw: Int, fh: Int, frames: Int): IntArray {
        val w = fw * frames
        val px = IntArray(w * fh)
        for (f in 0 until frames) {
            val scroll = f.toFloat() / frames.toFloat()
            for (y in 0 until fh) {
                val v = 1.0f - (y.toFloat() + 0.5f) / fh.toFloat()
                for (x in 0 until fw) {
                    val u = (x.toFloat() + 0.5f) / fw.toFloat()
                    val n = 0.6f * valueNoise(u * 3.0f, (v - scroll) * 4.0f, 4, 41) + 0.4f * valueNoise(u * 6.0f, (v - scroll) * 8.0f, 8, 53)
                    val sway = (n - 0.5f) * 0.34f * v
                    val hw = 0.4f * (1.0f - v).toDouble().pow(0.7).toFloat() * Easing.smoothstep(0.0f, 0.24f, v + 0.05f)
                    val d = abs(u - 0.5f + sway)
                    val body = 1.0f - Easing.smoothstep(hw * 0.5f, hw + 0.025f, d)
                    val tip = 1.0f - Easing.smoothstep(0.72f, 1.0f, v + (n - 0.5f) * 0.3f)
                    px[y * w + f * fw + x] = white(Easing.clamp01(body * tip * (0.7f + 0.3f * n)))
                }
            }
        }
        return px
    }

    private fun shoeShape(): Shape {
        val a = Area(Ellipse2D.Float(0.22f, 0.0f, 0.56f, 0.56f))
        a.add(Area(RoundRectangle2D.Float(0.3f, 0.3f, 0.4f, 0.34f, 0.18f, 0.18f)))
        a.add(Area(Ellipse2D.Float(0.28f, 0.6f, 0.44f, 0.4f)))
        return a
    }

    private fun bareFootShape(): Shape {
        val a = Area(Ellipse2D.Float(0.27f, 0.22f, 0.46f, 0.5f))
        a.add(Area(Ellipse2D.Float(0.31f, 0.58f, 0.36f, 0.42f)))
        val toes = arrayOf(
            floatArrayOf(0.25f, 0.08f, 0.17f),
            floatArrayOf(0.42f, 0.02f, 0.13f),
            floatArrayOf(0.55f, 0.03f, 0.11f),
            floatArrayOf(0.66f, 0.08f, 0.1f),
            floatArrayOf(0.74f, 0.16f, 0.09f),
        )
        for (t in toes) {
            a.add(Area(Ellipse2D.Float(t[0], t[1], t[2], t[2] * 1.15f)))
        }
        return a
    }

    private fun pawShape(): Shape {
        val pad = Path2D.Float()
        pad.moveTo(0.5f, 0.42f)
        pad.curveTo(0.72f, 0.42f, 0.86f, 0.62f, 0.82f, 0.8f)
        pad.curveTo(0.78f, 0.98f, 0.6f, 0.92f, 0.5f, 0.9f)
        pad.curveTo(0.4f, 0.92f, 0.22f, 0.98f, 0.18f, 0.8f)
        pad.curveTo(0.14f, 0.62f, 0.28f, 0.42f, 0.5f, 0.42f)
        pad.closePath()
        val a = Area(pad)
        val beans = arrayOf(floatArrayOf(0.08f, 0.32f), floatArrayOf(0.28f, 0.1f), floatArrayOf(0.52f, 0.1f), floatArrayOf(0.72f, 0.32f))
        for (b in beans) {
            a.add(Area(Ellipse2D.Float(b[0], b[1], 0.2f, 0.24f)))
        }
        return a
    }

    private fun noteShape(): Shape {
        val a = Area(Ellipse2D.Float(0.12f, 0.66f, 0.42f, 0.3f))
        a.transform(AffineTransform.getRotateInstance(-0.35, 0.33, 0.81))
        a.add(Area(Rectangle2D.Float(0.45f, 0.06f, 0.09f, 0.78f)))
        val flag = Path2D.Float()
        flag.moveTo(0.54f, 0.06f)
        flag.curveTo(0.66f, 0.18f, 0.9f, 0.24f, 0.84f, 0.5f)
        flag.curveTo(0.8f, 0.36f, 0.66f, 0.3f, 0.54f, 0.28f)
        flag.closePath()
        a.add(Area(flag))
        return a
    }

    @JvmStatic
    fun ensureKillLoaded() {
        while (!warmKill()) {
            continue
        }
    }

    @JvmStatic
    fun warmKill(): Boolean {
        ensureLoaded()
        when (killStep) {
            0 -> KILL_X = upload(icon(crossShape(), 256), 256, 256, true, false)
            1 -> KILL_CROWN = upload(icon(crownShape(), 256), 256, 256, true, false)
            2 -> STONE = upload(stone(128), 128, 128, true, true)
            3 -> VIGNETTE = upload(vignette(256), 256, 256, false, false)
            else -> return true
        }
        return ++killStep >= KILL_STEPS
    }

    private fun vignette(size: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = abs((x.toFloat() + 0.5f - half) / half)
                val dy = abs((y.toFloat() + 0.5f - half) / half)
                val r = (dx.toDouble().pow(4.0) + dy.toDouble().pow(4.0)).pow(0.25).toFloat()
                val a = Easing.smoothstep(0.55f, 1.02f, r)
                px[y * size + x] = white(a * a)
            }
        }
        return px
    }

    private fun crossShape(): Shape {
        val bar = RoundRectangle2D.Float(0.06f, 0.4f, 0.88f, 0.2f, 0.2f, 0.2f)
        val a = Area(AffineTransform.getRotateInstance(PI / 4, 0.5, 0.5).createTransformedShape(bar))
        a.add(Area(AffineTransform.getRotateInstance(-PI / 4, 0.5, 0.5).createTransformedShape(bar)))
        return a
    }

    private fun crownShape(): Shape {
        val p = Path2D.Float()
        p.moveTo(0.1f, 0.78f)
        p.lineTo(0.1f, 0.3f)
        p.lineTo(0.3f, 0.52f)
        p.lineTo(0.5f, 0.2f)
        p.lineTo(0.7f, 0.52f)
        p.lineTo(0.9f, 0.3f)
        p.lineTo(0.9f, 0.78f)
        p.closePath()
        val a = Area(p)
        a.add(Area(RoundRectangle2D.Float(0.08f, 0.76f, 0.84f, 0.12f, 0.06f, 0.06f)))
        for (c in arrayOf(floatArrayOf(0.1f, 0.26f), floatArrayOf(0.5f, 0.15f), floatArrayOf(0.9f, 0.26f))) {
            a.add(Area(Ellipse2D.Float(c[0] - 0.065f, c[1] - 0.065f, 0.13f, 0.13f)))
        }
        return a
    }

    private fun stone(size: Int): IntArray {
        val px = IntArray(size * size)
        val rnd = Random(4711L)
        val grid = FloatArray(256)
        for (i in grid.indices) {
            grid[i] = rnd.nextFloat()
        }
        for (y in 0 until size) {
            for (x in 0 until size) {
                var v = 0.0f
                var amp = 0.5f
                var total = 0.0f
                for (o in 0 until 3) {
                    val cells = 4 shl o
                    val fx = x.toFloat() / size.toFloat() * cells.toFloat()
                    val fy = y.toFloat() / size.toFloat() * cells.toFloat()
                    val ix = fx.toInt()
                    val iy = fy.toInt()
                    var tx = fx - ix.toFloat()
                    var ty = fy - iy.toFloat()
                    tx = tx * tx * (3.0f - 2.0f * tx)
                    ty = ty * ty * (3.0f - 2.0f * ty)
                    val a = grid[(iy % cells * 16 + ix % cells) % grid.size]
                    val b = grid[(iy % cells * 16 + (ix + 1) % cells) % grid.size]
                    val c = grid[((iy + 1) % cells * 16 + ix % cells) % grid.size]
                    val d = grid[((iy + 1) % cells * 16 + (ix + 1) % cells) % grid.size]
                    v += amp * (a + (b - a) * tx + (c - a) * ty + (a - b - c + d) * tx * ty)
                    total += amp
                    amp *= 0.5f
                }
                val speck = rnd.nextFloat()
                v /= total
                val g = 0.58f + (v - 0.5f) * 0.35f + (if (speck > 0.97f) 0.12f else if (speck < 0.03f) -0.12f else 0.0f)
                val gi = max(0, min(255, Math.round(g * 255.0f)))
                px[y * size + x] = 0xFF000000.toInt() or (gi shl 16) or (gi shl 8) or gi
            }
        }
        return px
    }

    @JvmStatic
    fun ensureAmbienceLoaded() {
        ensureLoaded()
        if (ambienceLoaded) {
            return
        }
        ambienceLoaded = true
        val start = System.nanoTime()
        val soft = radial(PROFILE) { r ->
            0.95f * (1.0f - Easing.smoothstep(0.35f, 0.62f, r)) + 0.05f * (1.0f - Easing.smoothstep(0.0f, 0.5f, r))
        }
        val blur = radial(PROFILE) { r ->
            0.8f * exp((-r * r / 0.22f).toDouble()).toFloat() * (1.0f - Easing.smoothstep(0.85f, 1.0f, r))
        }
        SNOW_ATLAS = upload(row(256, soft, snowCrystal(256), blur), 256 * SNOW_CELLS, 256, true, false)
        FOLIAGE_ATLAS = upload(row(256, petal(256), leaf(256), maple(256)), 256 * FOLIAGE_CELLS, 256, true, false)
        BOKEH_CIRCLE = upload(bokeh(256, false, false), 256, 256, true, false)
        BOKEH_CIRCLE_SOFT = upload(bokeh(256, false, true), 256, 256, true, false)
        BOKEH_HEX = upload(bokeh(256, true, false), 256, 256, true, false)
        BOKEH_HEX_SOFT = upload(bokeh(256, true, true), 256, 256, true, false)
        MIST_ATLAS = upload(row(256, mist(256, 101), mist(256, 138), mist(256, 175), mist(256, 212)), 256 * MIST_CELLS, 256, true, false)
        Core.LOG.info("Generated ambience textures in {} ms", (System.nanoTime() - start) / 1000000L)
    }

    private fun row(size: Int, vararg cells: IntArray): IntArray {
        val w = size * cells.size
        val px = IntArray(w * size)
        for (c in cells.indices) {
            for (y in 0 until size) {
                System.arraycopy(cells[c], y * size, px, y * w + c * size, size)
            }
        }
        return px
    }

    private fun snowCrystal(size: Int): IntArray = painted(size, 0.025f, 0.35f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        g.color = Color.WHITE
        val arm = BasicStroke(0.018f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val twig = BasicStroke(0.012f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val branches = arrayOf(floatArrayOf(0.16f, 0.1f), floatArrayOf(0.26f, 0.12f), floatArrayOf(0.35f, 0.075f))
        for (i in 0 until 6) {
            val a = i.toDouble() * PI / 3.0 - 1.5707963267948966
            val cx = cos(a).toFloat()
            val cy = sin(a).toFloat()
            g.stroke = arm
            g.draw(Line2D.Float(0.5f + cx * 0.06f, 0.5f + cy * 0.06f, 0.5f + cx * 0.44f, 0.5f + cy * 0.44f))
            g.stroke = twig
            for (b in branches) {
                val bx = 0.5f + cx * b[0]
                val by = 0.5f + cy * b[0]
                var side = -1
                while (side <= 1) {
                    val t = a + side.toDouble() * PI / 3.0
                    val ex = bx + cos(t).toFloat() * b[1]
                    val ey = by + sin(t).toFloat() * b[1]
                    g.draw(Line2D.Float(bx, by, ex, ey))
                    if (b[1] >= 0.1f) {
                        val mx = (bx + ex) / 2.0f
                        val my = (by + ey) / 2.0f
                        g.draw(Line2D.Float(mx, my, mx + cos(a).toFloat() * 0.035f, my + sin(a).toFloat() * 0.035f))
                    }
                    side += 2
                }
            }
            val tip = Path2D.Float()
            val tx = 0.5f + cx * 0.44f
            val ty = 0.5f + cy * 0.44f
            val px = -cy * 0.018f
            val py = cx * 0.018f
            tip.moveTo(tx + cx * 0.03f, ty + cy * 0.03f)
            tip.lineTo(tx + px, ty + py)
            tip.lineTo(tx - cx * 0.03f, ty - cy * 0.03f)
            tip.lineTo(tx - px, ty - py)
            tip.closePath()
            g.fill(tip)
        }
        val hex = Path2D.Float()
        for (i in 0 until 6) {
            val a = i.toDouble() * PI / 3.0 - 1.5707963267948966 + 0.5235987755982988
            val px = 0.5f + cos(a).toFloat() * 0.07f
            val py = 0.5f + sin(a).toFloat() * 0.07f
            if (i == 0) {
                hex.moveTo(px, py)
            } else {
                hex.lineTo(px, py)
            }
        }
        hex.closePath()
        g.stroke = BasicStroke(0.014f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(hex)
        g.color = Color(1.0f, 1.0f, 1.0f, 0.45f)
        g.fill(hex)
    }

    private fun bokeh(size: Int, hex: Boolean, soft: Boolean): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val d = if (hex) hexNorm(dx, dy) * 0.94f else sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                val a = if (soft) {
                    exp((-d * d / 0.3f).toDouble()).toFloat() * (1.0f - Easing.smoothstep(0.8f, 1.0f, d))
                } else {
                    val body = 0.62f + 0.16f * d * d
                    val rim = 0.3f * exp((-((d - 0.88f) / 0.05f) * ((d - 0.88f) / 0.05f)).toDouble()).toFloat()
                    (body + rim) * (1.0f - Easing.smoothstep(0.9f, 0.95f, d))
                }
                px[y * size + x] = white(a)
            }
        }
        return px
    }

    private fun mist(size: Int, seed: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val r = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                val u = (x.toFloat() + 0.5f) / size.toFloat()
                val v = (y.toFloat() + 0.5f) / size.toFloat()
                val n = 0.5f * valueNoise(u * 3.0f, v * 3.0f, 3, seed) +
                    0.3f * valueNoise(u * 6.0f, v * 6.0f, 6, seed + 13) +
                    0.2f * valueNoise(u * 12.0f, v * 12.0f, 12, seed + 29)
                val edge = r + (n - 0.5f) * 0.55f
                var a = (1.0f - Easing.smoothstep(0.05f, 0.95f, edge)) * (0.45f + 0.55f * n)
                a *= a * 0.9f + 0.1f
                val shade = Math.round((0.8f + 0.2f * Easing.clamp01(n * 1.3f)) * 255.0f)
                val alpha = Math.round(Easing.clamp01(a) * 255.0f)
                px[y * size + x] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
            }
        }
        return px
    }

    private fun maple(size: Int): IntArray = painted(size, 0.02f, 0.3f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        val leaf = Area()
        val angles = doubleArrayOf(-90.0, -40.0, -140.0, 10.0, 190.0)
        val lengths = doubleArrayOf(0.42, 0.34, 0.34, 0.24, 0.24)
        for (i in angles.indices) {
            val a = Math.toRadians(angles[i])
            val l = lengths[i]
            val cx = 0.5
            val cy = 0.56
            val tx = cx + cos(a) * l
            val ty = cy + sin(a) * l
            val nx = -sin(a)
            val ny = cos(a)
            val lobe = Path2D.Double()
            lobe.moveTo(cx, cy)
            lobe.lineTo(cx + cos(a) * l * 0.45 + nx * l * 0.28, cy + sin(a) * l * 0.45 + ny * l * 0.28)
            lobe.lineTo(cx + cos(a) * l * 0.62 + nx * l * 0.16, cy + sin(a) * l * 0.62 + ny * l * 0.16)
            lobe.lineTo(tx, ty)
            lobe.lineTo(cx + cos(a) * l * 0.62 - nx * l * 0.16, cy + sin(a) * l * 0.62 - ny * l * 0.16)
            lobe.lineTo(cx + cos(a) * l * 0.45 - nx * l * 0.28, cy + sin(a) * l * 0.45 - ny * l * 0.28)
            lobe.closePath()
            leaf.add(Area(lobe))
        }
        g.color = Color(1.0f, 1.0f, 1.0f, 0.9f)
        g.fill(leaf)
        g.clip = leaf
        g.composite = AlphaComposite.getInstance(AlphaComposite.DST_OUT, 0.4f)
        g.stroke = BasicStroke(0.012f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (i in angles.indices) {
            val a = Math.toRadians(angles[i])
            g.draw(Line2D.Double(0.5, 0.56, 0.5 + cos(a) * lengths[i] * 0.9, 0.56 + sin(a) * lengths[i] * 0.9))
        }
        g.composite = AlphaComposite.SrcOver
        g.clip = null
        g.color = Color.WHITE
        g.stroke = BasicStroke(0.02f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(0.5f, 0.56f, 0.52f, 0.95f))
    }

    private fun generateEffectTextures() {
        RAY = upload(ray(64, 256), 64, 256, true, false)
        STREAK = upload(streak(256, 64), 256, 64, true, false)
        SMOKE = upload(smoke(128), 128, 128, true, false)
        BROKEN_HEART = upload(icon(brokenHeartShape(), 256), 256, 256, true, false)
        SPARKLE = upload(icon(sparkleShape(), 256), 256, 256, true, false)
        SKULL = upload(icon(skullShape(), 256), 256, 256, true, false)
        FEATHER = upload(feather(256), 256, 256, true, false)
        PETAL = upload(petal(256), 256, 256, true, false)
        LEAF = upload(leaf(256), 256, 256, true, false)
        SNOWFLAKE = upload(snowflake(256), 256, 256, true, false)
        RADIAL_FILL = upload(radial(PROFILE) { r ->
            r.toDouble().pow(1.8).toFloat() * (1.0f - Easing.smoothstep(0.88f, 1.0f, r))
        }, PROFILE, PROFILE, true, false)
        HEX_FILL = upload(hexFill(256), 256, 256, true, false)
        BUBBLE = upload(bubble(128), 128, 128, true, false)
    }

    private fun ray(w: Int, h: Int): IntArray {
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val along = (1.0f - v).toDouble().pow(1.7).toFloat() * Easing.smoothstep(0.0f, 0.05f, v)
            for (x in 0 until w) {
                val d = abs((x.toFloat() + 0.5f) / w.toFloat() * 2.0f - 1.0f)
                val across = 1.0f - Easing.smoothstep(0.0f, 1.0f, d)
                px[y * w + x] = white(along * across * across)
            }
        }
        return px
    }

    private fun streak(w: Int, h: Int): IntArray {
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val dy = (y.toFloat() + 0.5f) / h.toFloat() * 2.0f - 1.0f
            val across = (exp((-dy * dy).toDouble() / 0.006) + 0.25 * exp((-dy * dy).toDouble() / 0.08)).toFloat()
            for (x in 0 until w) {
                val dx = abs((x.toFloat() + 0.5f) / w.toFloat() * 2.0f - 1.0f)
                val along = (1.0f - dx).toDouble().pow(2.6).toFloat()
                px[y * w + x] = white(across * along * (1.0f - Easing.smoothstep(0.7f, 1.0f, abs(dy))))
            }
        }
        return px
    }

    private fun valueNoise(x: Float, y: Float, cells: Int, seed: Int): Float {
        val x0 = floor(x.toDouble()).toInt()
        val y0 = floor(y.toDouble()).toInt()
        val fx = x - x0.toFloat()
        val fy = y - y0.toFloat()
        val sx = fx * fx * (3.0f - 2.0f * fx)
        val sy = fy * fy * (3.0f - 2.0f * fy)
        val a = lattice(x0, y0, cells, seed)
        val b = lattice(x0 + 1, y0, cells, seed)
        val c = lattice(x0, y0 + 1, cells, seed)
        val d = lattice(x0 + 1, y0 + 1, cells, seed)
        return a + (b - a) * sx + (c + (d - c) * sx - (a + (b - a) * sx)) * sy
    }

    private fun lattice(x: Int, y: Int, cells: Int, seed: Int): Float {
        var h = Math.floorMod(x, cells) * 374761393 + Math.floorMod(y, cells) * 668265263 + seed * 144665
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF).toFloat() / 65535.0f
    }

    private fun smoke(size: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val r = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                val u = (x.toFloat() + 0.5f) / size.toFloat()
                val v = (y.toFloat() + 0.5f) / size.toFloat()
                val n = 0.5f * valueNoise(u * 4.0f, v * 4.0f, 4, 11) +
                    0.3f * valueNoise(u * 8.0f, v * 8.0f, 8, 23) +
                    0.2f * valueNoise(u * 16.0f, v * 16.0f, 16, 37)
                val edge = r + (n - 0.5f) * 0.45f
                val a = (1.0f - Easing.smoothstep(0.2f, 0.95f, edge)) * (0.55f + 0.45f * n)
                val shade = Math.round((0.72f + 0.28f * Easing.clamp01(n * 1.2f)) * 255.0f)
                val alpha = Math.round(Easing.clamp01(a) * 255.0f)
                px[y * size + x] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
            }
        }
        return px
    }

    private fun brokenHeartShape(): Shape {
        val zig = Path2D.Float()
        zig.moveTo(0.5f, -0.1f)
        zig.lineTo(0.5f, 0.18f)
        zig.lineTo(0.43f, 0.34f)
        zig.lineTo(0.56f, 0.5f)
        zig.lineTo(0.45f, 0.66f)
        zig.lineTo(0.52f, 1.1f)
        val leftRegion = Path2D.Float(zig)
        leftRegion.lineTo(-0.2f, 1.1f)
        leftRegion.lineTo(-0.2f, -0.1f)
        leftRegion.closePath()
        val heart = Area(heartShape())
        val left = Area(heart)
        left.intersect(Area(leftRegion))
        val right = Area(heart)
        right.subtract(Area(leftRegion))
        val tl = AffineTransform()
        tl.translate((-0.05f).toDouble(), 0.015f.toDouble())
        tl.rotate(-0.12, 0.5, 0.8)
        val tr = AffineTransform()
        tr.translate(0.05f.toDouble(), 0.015f.toDouble())
        tr.rotate(0.12, 0.5, 0.8)
        val out = left.createTransformedArea(tl)
        out.add(right.createTransformedArea(tr))
        val fit = AffineTransform()
        fit.translate(0.06, 0.03)
        fit.scale(0.88, 0.88)
        return out.createTransformedArea(fit)
    }

    private fun sparkleShape(): Shape {
        val p = Path2D.Float()
        p.moveTo(0.5f, 0.0f)
        p.quadTo(0.53f, 0.47f, 1.0f, 0.5f)
        p.quadTo(0.53f, 0.53f, 0.5f, 1.0f)
        p.quadTo(0.47f, 0.53f, 0.0f, 0.5f)
        p.quadTo(0.47f, 0.47f, 0.5f, 0.0f)
        p.closePath()
        return p
    }

    private fun skullShape(): Shape {
        val skull = Area(Ellipse2D.Float(0.12f, 0.04f, 0.76f, 0.7f))
        skull.add(Area(RoundRectangle2D.Float(0.27f, 0.5f, 0.46f, 0.42f, 0.12f, 0.12f)))
        skull.subtract(Area(Ellipse2D.Float(0.24f, 0.33f, 0.2f, 0.22f)))
        skull.subtract(Area(Ellipse2D.Float(0.56f, 0.33f, 0.2f, 0.22f)))
        val nose = Path2D.Float()
        nose.moveTo(0.5f, 0.57f)
        nose.lineTo(0.44f, 0.69f)
        nose.lineTo(0.56f, 0.69f)
        nose.closePath()
        skull.subtract(Area(nose))
        for (tx in floatArrayOf(0.39f, 0.47f, 0.55f)) {
            skull.subtract(Area(Rectangle2D.Float(tx, 0.79f, 0.035f, 0.14f)))
        }
        return skull
    }

    private fun painted(size: Int, glowRadius: Float, glowStrength: Float, painter: Painter): IntArray {
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = graphics(img)
        painter.paint(g, size.toFloat())
        g.dispose()
        val shape = alphaOf(img)
        val glow = if (glowRadius > 0.0f) blur(shape, size, size, Math.round(size.toFloat() * glowRadius)) else null
        val px = IntArray(size * size)
        for (i in px.indices) {
            px[i] = white(if (glow == null) shape[i] else max(shape[i], glow[i] * glowStrength))
        }
        return px
    }

    private fun feather(size: Int): IntArray = painted(size, 0.02f, 0.35f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        val vane = Path2D.Float()
        vane.moveTo(0.52f, 0.06f)
        vane.curveTo(0.72f, 0.2f, 0.74f, 0.52f, 0.56f, 0.84f)
        vane.lineTo(0.5f, 0.84f)
        vane.curveTo(0.28f, 0.6f, 0.3f, 0.26f, 0.52f, 0.06f)
        vane.closePath()
        val area = Area(vane)
        val cuts = arrayOf(
            floatArrayOf(0.66f, 0.36f, 0.56f, 0.44f),
            floatArrayOf(0.36f, 0.5f, 0.47f, 0.56f),
            floatArrayOf(0.65f, 0.6f, 0.55f, 0.66f),
        )
        for (cut in cuts) {
            val slit = Path2D.Float()
            slit.moveTo(cut[0], cut[1] - 0.012f)
            slit.lineTo(cut[2], cut[3])
            slit.lineTo(cut[0], cut[1] + 0.012f)
            slit.closePath()
            area.subtract(Area(slit))
        }
        g.color = Color(1.0f, 1.0f, 1.0f, 0.78f)
        g.fill(area)
        g.clip = area
        g.color = Color(1.0f, 1.0f, 1.0f, 0.28f)
        g.stroke = BasicStroke(0.006f)
        for (i in 0 until 26) {
            val y0 = 0.1f + i.toFloat() * 0.03f
            g.draw(Line2D.Float(0.52f, y0, 0.78f, y0 - 0.1f))
            g.draw(Line2D.Float(0.52f, y0, 0.26f, y0 - 0.1f))
        }
        g.clip = null
        g.color = Color.WHITE
        g.stroke = BasicStroke(0.018f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val shaft = Path2D.Float()
        shaft.moveTo(0.52f, 0.08f)
        shaft.curveTo(0.56f, 0.4f, 0.54f, 0.7f, 0.5f, 0.96f)
        g.draw(shaft)
    }

    private fun petal(size: Int): IntArray = painted(size, 0.03f, 0.3f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        val p = Path2D.Float()
        p.moveTo(0.5f, 0.94f)
        p.curveTo(0.2f, 0.78f, 0.1f, 0.4f, 0.26f, 0.14f)
        p.curveTo(0.34f, 0.04f, 0.46f, 0.08f, 0.5f, 0.18f)
        p.curveTo(0.54f, 0.08f, 0.66f, 0.04f, 0.74f, 0.14f)
        p.curveTo(0.9f, 0.4f, 0.8f, 0.78f, 0.5f, 0.94f)
        p.closePath()
        g.color = Color(1.0f, 1.0f, 1.0f, 0.86f)
        g.fill(p)
        g.clip = p
        g.color = Color(1.0f, 1.0f, 1.0f, 0.35f)
        g.stroke = BasicStroke(0.012f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(0.5f, 0.9f, 0.5f, 0.3f))
        g.draw(Line2D.Float(0.5f, 0.8f, 0.36f, 0.36f))
        g.draw(Line2D.Float(0.5f, 0.8f, 0.64f, 0.36f))
        g.clip = null
    }

    private fun leaf(size: Int): IntArray = painted(size, 0.02f, 0.3f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        val p = Path2D.Float()
        p.moveTo(0.5f, 0.82f)
        p.curveTo(0.16f, 0.68f, 0.18f, 0.28f, 0.5f, 0.04f)
        p.curveTo(0.82f, 0.28f, 0.84f, 0.68f, 0.5f, 0.82f)
        p.closePath()
        val area = Area(p)
        g.color = Color(1.0f, 1.0f, 1.0f, 0.9f)
        g.fill(area)
        g.clip = area
        g.composite = AlphaComposite.getInstance(AlphaComposite.DST_OUT, 0.45f)
        g.stroke = BasicStroke(0.014f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(0.5f, 0.8f, 0.5f, 0.1f))
        for (i in 0 until 5) {
            val y0 = 0.7f - i.toFloat() * 0.12f
            g.draw(Line2D.Float(0.5f, y0, 0.3f, y0 - 0.12f))
            g.draw(Line2D.Float(0.5f, y0, 0.7f, y0 - 0.12f))
        }
        g.composite = AlphaComposite.SrcOver
        g.clip = null
        g.color = Color.WHITE
        g.stroke = BasicStroke(0.02f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(0.5f, 0.8f, 0.52f, 0.96f))
    }

    private fun snowflake(size: Int): IntArray = painted(size, 0.035f, 0.45f) { g, s ->
        g.scale(s.toDouble(), s.toDouble())
        g.color = Color.WHITE
        g.stroke = BasicStroke(0.034f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (i in 0 until 6) {
            val a = i.toDouble() * PI / 3.0
            val cx = cos(a).toFloat()
            val cy = sin(a).toFloat()
            g.draw(Line2D.Float(0.5f, 0.5f, 0.5f + cx * 0.4f, 0.5f + cy * 0.4f))
            for (d in floatArrayOf(0.2f, 0.3f)) {
                val bx = 0.5f + cx * d
                val by = 0.5f + cy * d
                val len = if (d == 0.2f) 0.1f else 0.07f
                var side = -1
                while (side <= 1) {
                    val b = a + side.toDouble() * PI / 3.0
                    g.draw(Line2D.Float(bx, by, bx + cos(b).toFloat() * len, by + sin(b).toFloat() * len))
                    side += 2
                }
            }
        }
        val hex = Path2D.Float()
        for (i in 0 until 6) {
            val a = i.toDouble() * PI / 3.0 + 0.5235987755982988
            val px = 0.5f + cos(a).toFloat() * 0.07f
            val py = 0.5f + sin(a).toFloat() * 0.07f
            if (i == 0) {
                hex.moveTo(px, py)
            } else {
                hex.lineTo(px, py)
            }
        }
        hex.closePath()
        g.fill(hex)
    }

    @JvmStatic
    fun hexNorm(x: Float, y: Float): Float {
        val ax = abs(x)
        val ay = abs(y)
        return max(ay, 0.8660254f * ax + 0.5f * ay) / 0.8660254f
    }

    private fun hexFill(size: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val d = hexNorm(dx, dy)
                if (d >= 1.0f) {
                    continue
                }
                val fill = 0.15f + 0.55f * d * d
                val rim = exp((-((d - 0.93f) / 0.035f) * ((d - 0.93f) / 0.035f)).toDouble()).toFloat()
                px[y * size + x] = white((fill + rim) * (1.0f - Easing.smoothstep(0.96f, 1.0f, d)))
            }
        }
        return px
    }

    private fun bubble(size: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val r = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (r >= 1.0f) {
                    continue
                }
                val rim = exp((-((r - 0.72f) / 0.12f) * ((r - 0.72f) / 0.12f)).toDouble()).toFloat()
                val body = 0.22f * (1.0f - Easing.smoothstep(0.6f, 0.85f, r))
                val hx = dx + 0.3f
                val hy = dy + 0.3f
                val highlight = exp((-(hx * hx + hy * hy) / 0.018f).toDouble()).toFloat()
                val a = (rim * 0.9f + body + highlight) * (1.0f - Easing.smoothstep(0.86f, 1.0f, r))
                px[y * size + x] = white(a)
            }
        }
        return px
    }

    private fun filled(w: Int, h: Int): IntArray = IntArray(w * h) { -1 }

    private fun radial(size: Int, profile: Profile): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val r = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                val a = if (r >= 1.0f) 0.0f else profile.at(r)
                px[y * size + x] = white(a)
            }
        }
        return px
    }

    private fun lineProfile(profile: Profile): IntArray {
        val w = 4
        val h = PROFILE
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val d = abs((y.toFloat() + 0.5f) / h.toFloat() * 2.0f - 1.0f)
            val c = white(profile.at(d))
            for (x in 0 until w) {
                px[y * w + x] = c
            }
        }
        return px
    }

    private fun waveProfile(): IntArray {
        val w = 4
        val h = PROFILE
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val v = (y.toFloat() + 0.5f) / h.toFloat()
            val body = v.toDouble().pow(2.4).toFloat()
            val front = 1.0f - Easing.smoothstep(0.88f, 1.0f, v)
            val inner = Easing.smoothstep(0.0f, 0.08f, v)
            val c = white(body * front * inner * 1.15f)
            for (x in 0 until w) {
                px[y * w + x] = c
            }
        }
        return px
    }

    private fun flare(size: Int): IntArray {
        val px = IntArray(size * size)
        val half = size.toFloat() / 2.0f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = (x.toFloat() + 0.5f - half) / half
                val dy = (y.toFloat() + 0.5f - half) / half
                val r2 = dx * dx + dy * dy
                if (r2 >= 1.0f) {
                    continue
                }
                val window = (1.0f - r2) * (1.0f - r2)
                val h = exp((-dy * dy / 9.0E-4f).toDouble()).toFloat() * (1.0f - abs(dx))
                val v = exp((-dx * dx / 9.0E-4f).toDouble()).toFloat() * (1.0f - abs(dy))
                val d1 = (dx - dy) * 0.7071f
                val d2 = (dx + dy) * 0.7071f
                val diag = 0.35f * (exp((-d1 * d1 / 6.0E-4f).toDouble()).toFloat() + exp((-d2 * d2 / 6.0E-4f).toDouble()).toFloat()) *
                    (1.0f - sqrt(r2.toDouble()).toFloat())
                val centre = exp((-r2 / 0.012f).toDouble()).toFloat()
                px[y * size + x] = white((h * h + v * v + diag + centre) * window)
            }
        }
        return px
    }

    private fun streaks(size: Int): IntArray {
        val px = IntArray(size * size)
        for (x in 0 until size) {
            val u = x.toDouble() / size.toDouble() * PI * 2.0
            var col = 0.5 + 0.22 * sin(u * 3.0 + 0.7) + 0.16 * sin(u * 7.0 + 2.1) + 0.12 * sin(u * 13.0 + 4.4)
            col = max(0.0, min(1.0, col))
            col = col * col * 1.3
            val phase = sin(u * 5.0 + 1.3) * 2.0
            for (y in 0 until size) {
                val v = y.toDouble() / size.toDouble() * PI * 2.0
                val along = 0.55 + 0.45 * sin(v * 2.0 + phase) * sin(v + phase * 0.5 + u)
                px[y * size + x] = white((col * along).toFloat())
            }
        }
        return px
    }

    private fun heartShape(): Shape {
        val p = Path2D.Float()
        val n = 200
        for (i in 0..n) {
            val t = i.toDouble() / n.toDouble() * PI * 2.0
            val x = 16.0 * sin(t).pow(3.0)
            val y = 13.0 * cos(t) - 5.0 * cos(2.0 * t) - 2.0 * cos(3.0 * t) - cos(4.0 * t)
            val px = (0.5 + x / 36.0).toFloat()
            val py = (0.46 - y / 36.0).toFloat()
            if (i == 0) {
                p.moveTo(px, py)
            } else {
                p.lineTo(px, py)
            }
        }
        p.closePath()
        return p
    }

    private fun starShape(cx: Float, cy: Float, outer: Float, inner: Float): Shape {
        val p = Path2D.Float()
        for (i in 0 until 10) {
            val a = -1.5707963267948966 + i.toDouble() * PI / 5.0
            val r = if (i % 2 == 0) outer else inner
            val x = cx + cos(a).toFloat() * r
            val y = cy + sin(a).toFloat() * r
            if (i == 0) {
                p.moveTo(x, y)
            } else {
                p.lineTo(x, y)
            }
        }
        p.closePath()
        return p
    }

    private fun icon(unitShape: Shape, size: Int): IntArray {
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = graphics(img)
        val inset = size.toFloat() * 0.16f
        val tx = AffineTransform()
        tx.translate(inset.toDouble(), inset.toDouble())
        tx.scale((size.toFloat() - inset * 2.0f).toDouble(), (size.toFloat() - inset * 2.0f).toDouble())
        val s = tx.createTransformedShape(unitShape)
        g.color = Color.WHITE
        g.fill(s)
        g.stroke = BasicStroke(size.toFloat() * 0.02f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(s)
        g.dispose()
        val shape = alphaOf(img)
        val glow = blur(shape, size, size, Math.round(size.toFloat() * 0.05f))
        val px = IntArray(size * size)
        for (i in px.indices) {
            px[i] = white(max(shape[i], glow[i] * 0.55f))
        }
        return px
    }

    private fun runes(cell: Int): IntArray {
        val glyphs = arrayOf(
            arrayOf(floatArrayOf(0.35f, 0.1f, 0.35f, 0.9f), floatArrayOf(0.35f, 0.28f, 0.7f, 0.1f), floatArrayOf(0.35f, 0.5f, 0.7f, 0.32f)),
            arrayOf(floatArrayOf(0.3f, 0.9f, 0.3f, 0.12f, 0.7f, 0.34f, 0.7f, 0.9f)),
            arrayOf(floatArrayOf(0.35f, 0.1f, 0.35f, 0.9f), floatArrayOf(0.35f, 0.3f, 0.68f, 0.5f, 0.35f, 0.7f)),
            arrayOf(floatArrayOf(0.35f, 0.1f, 0.35f, 0.9f), floatArrayOf(0.35f, 0.12f, 0.7f, 0.32f), floatArrayOf(0.35f, 0.38f, 0.7f, 0.58f)),
            arrayOf(floatArrayOf(0.35f, 0.9f, 0.35f, 0.1f, 0.68f, 0.3f, 0.35f, 0.5f, 0.7f, 0.9f)),
            arrayOf(floatArrayOf(0.68f, 0.18f, 0.32f, 0.5f, 0.68f, 0.82f)),
            arrayOf(floatArrayOf(0.25f, 0.15f, 0.75f, 0.85f), floatArrayOf(0.75f, 0.15f, 0.25f, 0.85f)),
            arrayOf(floatArrayOf(0.5f, 0.1f, 0.5f, 0.9f), floatArrayOf(0.5f, 0.45f, 0.24f, 0.14f), floatArrayOf(0.5f, 0.45f, 0.76f, 0.14f)),
        )
        val w = cell * RUNE_COUNT
        val img = BufferedImage(w, cell, BufferedImage.TYPE_INT_ARGB)
        val g = graphics(img)
        g.color = Color.WHITE
        g.stroke = BasicStroke(cell.toFloat() * 0.075f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val size = cell.toFloat()
        for (i in 0 until RUNE_COUNT) {
            val ox = (i * cell).toFloat()
            for (line in glyphs[i]) {
                val p = Path2D.Float()
                p.moveTo(ox + line[0] * size, line[1] * size)
                for (k in 2 until line.size step 2) {
                    p.lineTo(ox + line[k] * size, line[k + 1] * size)
                }
                g.draw(p)
            }
        }
        g.dispose()
        val shape = alphaOf(img)
        val glow = blur(shape, w, cell, Math.round(cell.toFloat() * 0.06f))
        val px = IntArray(w * cell)
        for (i in px.indices) {
            px[i] = white(max(shape[i], glow[i] * 0.6f))
        }
        return px
    }

    private fun generateNeon(index: Int) {
        val size = 256
        val box = size.toFloat() * NEON_SYMBOL_FRACTION
        val offset = (size.toFloat() - box) / 2.0f
        val tx = AffineTransform()
        tx.translate(offset.toDouble(), offset.toDouble())
        tx.scale(box.toDouble(), box.toDouble())
        val strokes = neonShapes(index)
        val bodyWidth = box * 0.075f
        val body = strokeImage(strokes, tx, size, bodyWidth, index == 3)
        val core = strokeImage(strokes, tx, size, bodyWidth * 0.38f, index == 3)
        val small = size / 2
        val a = FloatArray(small * small)
        for (y in 0 until small) {
            for (x in 0 until small) {
                var sum = 0.0f
                for (yy in 0 until 2) {
                    for (xx in 0 until 2) {
                        sum += (body[(y * 2 + yy) * size + x * 2 + xx] ushr 24).toFloat() / 255.0f
                    }
                }
                a[y * small + x] = sum / 4.0f
            }
        }
        val blurred = blur(a, small, small, 8)
        var most = 1.0E-4f
        for (v in blurred) {
            most = max(most, v)
        }
        val glow = IntArray(small * small)
        for (i in glow.indices) {
            glow[i] = white(min(1.0f, blurred[i] / most * 1.1f))
        }
        NEON_BODY[index] = upload(body, size, size, true, false)
        NEON_CORE[index] = upload(core, size, size, true, false)
        NEON_GLOW[index] = upload(glow, small, small, true, false)
    }

    private fun strokeImage(shapes: Array<Shape>, tx: AffineTransform, size: Int, width: Float, fillLastAsDot: Boolean): IntArray {
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = graphics(img)
        g.color = Color.WHITE
        g.stroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (i in shapes.indices) {
            val s = tx.createTransformedShape(shapes[i])
            if (fillLastAsDot && i == shapes.size - 1) {
                g.fill(s)
            } else {
                g.draw(s)
            }
        }
        g.dispose()
        return img.getRGB(0, 0, size, size, null, 0, size)
    }

    private fun neonShapes(index: Int): Array<Shape> = when (index) {
        0 -> {
            val s = Path2D.Float()
            s.moveTo(0.73f, 0.27f)
            s.curveTo(0.67f, 0.16f, 0.58f, 0.13f, 0.49f, 0.13f)
            s.curveTo(0.35f, 0.13f, 0.27f, 0.21f, 0.27f, 0.31f)
            s.curveTo(0.27f, 0.43f, 0.38f, 0.47f, 0.5f, 0.5f)
            s.curveTo(0.63f, 0.53f, 0.74f, 0.58f, 0.74f, 0.7f)
            s.curveTo(0.74f, 0.81f, 0.65f, 0.88f, 0.51f, 0.88f)
            s.curveTo(0.41f, 0.88f, 0.31f, 0.84f, 0.26f, 0.73f)
            arrayOf(s, Line2D.Float(0.5f, 0.02f, 0.5f, 0.98f))
        }
        1 -> arrayOf(heartShape())
        2 -> {
            val head = Path2D.Float()
            head.moveTo(0.29f, 0.67f)
            head.curveTo(0.14f, 0.57f, 0.12f, 0.4f, 0.18f, 0.27f)
            head.curveTo(0.26f, 0.12f, 0.4f, 0.06f, 0.5f, 0.06f)
            head.curveTo(0.6f, 0.06f, 0.74f, 0.12f, 0.82f, 0.27f)
            head.curveTo(0.88f, 0.4f, 0.86f, 0.57f, 0.71f, 0.67f)
            head.lineTo(0.7f, 0.86f)
            head.lineTo(0.3f, 0.86f)
            head.closePath()
            val nose = Path2D.Float()
            nose.moveTo(0.5f, 0.55f)
            nose.lineTo(0.455f, 0.635f)
            nose.lineTo(0.545f, 0.635f)
            nose.closePath()
            arrayOf(
                head,
                Ellipse2D.Float(0.27f, 0.34f, 0.17f, 0.17f),
                Ellipse2D.Float(0.56f, 0.34f, 0.17f, 0.17f),
                nose,
                Line2D.Float(0.4f, 0.74f, 0.4f, 0.86f),
                Line2D.Float(0.5f, 0.74f, 0.5f, 0.86f),
                Line2D.Float(0.6f, 0.74f, 0.6f, 0.86f),
            )
        }
        3 -> arrayOf(
            Ellipse2D.Float(0.17f, 0.17f, 0.66f, 0.66f),
            Line2D.Float(0.5f, 0.02f, 0.5f, 0.33f),
            Line2D.Float(0.5f, 0.67f, 0.5f, 0.98f),
            Line2D.Float(0.02f, 0.5f, 0.33f, 0.5f),
            Line2D.Float(0.67f, 0.5f, 0.98f, 0.5f),
            Ellipse2D.Float(0.47f, 0.47f, 0.06f, 0.06f),
        )
        else -> arrayOf(starShape(0.5f, 0.53f, 0.47f, 0.2f))
    }

    private fun graphics(img: BufferedImage): Graphics2D {
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        return g
    }

    private fun alphaOf(img: BufferedImage): FloatArray {
        val w = img.width
        val h = img.height
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        val a = FloatArray(px.size)
        for (i in px.indices) {
            a[i] = (px[i] ushr 24).toFloat() / 255.0f
        }
        return a
    }

    private fun blur(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val a = src.clone()
        val tmp = FloatArray(a.size)
        repeat(3) {
            boxBlur(a, tmp, w, h, radius, true)
            boxBlur(tmp, a, w, h, radius, false)
        }
        return a
    }

    private fun boxBlur(src: FloatArray, out: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val norm = 1.0f / (2 * r + 1).toFloat()
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        for (line in 0 until lines) {
            var sum = 0.0f
            for (i in -r..r) {
                sum += sample(src, w, horizontal, line, i, len)
            }
            for (i in 0 until len) {
                val idx = if (horizontal) line * w + i else i * w + line
                out[idx] = sum * norm
                sum += sample(src, w, horizontal, line, i + r + 1, len) - sample(src, w, horizontal, line, i - r, len)
            }
        }
    }

    private fun sample(a: FloatArray, w: Int, horizontal: Boolean, line: Int, i: Int, len: Int): Float {
        if (i < 0 || i >= len) {
            return 0.0f
        }
        return if (horizontal) a[line * w + i] else a[i * w + line]
    }

    private fun white(alpha: Float): Int {
        val a = Math.round(max(0.0f, min(1.0f, alpha)) * 255.0f)
        return (a shl 24) or 0xFFFFFF
    }

    @JvmStatic
    fun uploadImage(argb: IntArray, w: Int, h: Int, mipmap: Boolean, repeat: Boolean): Int = upload(argb, w, h, mipmap, repeat)

    @JvmStatic
    fun mipChain(argb: IntArray, w: Int, h: Int): Array<IntArray> {
        var levels = 0
        var m = max(w, h)
        while (m > 1) {
            m = m shr 1
            levels++
        }
        val chain = arrayOfNulls<IntArray>(levels + 1)
        chain[0] = argb
        var lw = w
        var lh = h
        for (l in 1..levels) {
            val nw = max(1, lw / 2)
            val nh = max(1, lh / 2)
            chain[l] = downsample(chain[l - 1]!!, lw, lh, nw, nh)
            lw = nw
            lh = nh
        }
        return chain.requireNoNulls()
    }

    @JvmStatic
    fun uploadChain(chain: Array<IntArray>, w: Int, h: Int, repeat: Boolean): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        val levels = chain.size - 1
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, if (levels > 0) GL11.GL_LINEAR_MIPMAP_LINEAR else GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        val wrap = if (repeat) GL11.GL_REPEAT else GL12.GL_CLAMP_TO_EDGE
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap)
        if (levels > 0 && anisotropy() > 1.0f) {
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, anisotropy())
        }
        var lw = w
        var lh = h
        for (l in 0..levels) {
            val buffer = BufferUtils.createIntBuffer(lw * lh)
            buffer.put(chain[l], 0, lw * lh)
            buffer.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, lw, lh, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer)
            lw = max(1, lw / 2)
            lh = max(1, lh / 2)
        }
        Vfx.resetTextureBinding()
        return id
    }

    private fun upload(argb: IntArray, w: Int, h: Int, mipmap: Boolean, repeat: Boolean): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        var levels = 0
        if (mipmap) {
            var m = max(w, h)
            while (m > 1) {
                m = m shr 1
                levels++
            }
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, if (mipmap) GL11.GL_LINEAR_MIPMAP_LINEAR else GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        val wrap = if (repeat) GL11.GL_REPEAT else GL12.GL_CLAMP_TO_EDGE
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap)
        if (mipmap && anisotropy() > 1.0f) {
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, anisotropy())
        }
        var level = argb
        var lw = w
        var lh = h
        for (l in 0..levels) {
            val buffer = BufferUtils.createIntBuffer(lw * lh)
            buffer.put(level, 0, lw * lh)
            buffer.flip()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, lw, lh, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer)
            if (l < levels) {
                val nw = max(1, lw / 2)
                val nh = max(1, lh / 2)
                level = downsample(level, lw, lh, nw, nh)
                lw = nw
                lh = nh
            }
        }
        return id
    }

    @JvmStatic
    fun laMipChain(la: ByteArray, w: Int, h: Int): Array<ByteArray> {
        var levels = 0
        var m = max(w, h)
        while (m > 1) {
            levels++
            m = m shr 1
        }
        val chain = arrayOfNulls<ByteArray>(levels + 1)
        chain[0] = la
        var lw = w
        var lh = h
        for (l in 1..levels) {
            val nw = max(1, lw / 2)
            val nh = max(1, lh / 2)
            val src = chain[l - 1]!!
            val dst = ByteArray(nw * nh * 2)
            val fx = lw / nw
            val fy = lh / nh
            for (y in 0 until nh) {
                for (x in 0 until nw) {
                    var a = 0
                    var lum = 0
                    var n = 0
                    for (yy in 0 until fy) {
                        for (xx in 0 until fx) {
                            val i = ((y * fy + yy) * lw + x * fx + xx) * 2
                            val ca = src[i + 1].toInt() and 0xFF
                            a += ca
                            lum += (src[i].toInt() and 0xFF) * ca
                            n++
                        }
                    }
                    val o = (y * nw + x) * 2
                    dst[o] = (if (a > 0) lum / a else 255).toByte()
                    dst[o + 1] = (a / n).toByte()
                }
            }
            chain[l] = dst
            lw = nw
            lh = nh
        }
        return chain.requireNoNulls()
    }

    @JvmStatic
    fun uploadLAChain(chain: Array<ByteArray>, w: Int, h: Int, repeat: Boolean): Int {
        val id = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(id)
        val levels = chain.size - 1
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, if (levels > 0) GL11.GL_LINEAR_MIPMAP_LINEAR else GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        val wrap = if (repeat) GL11.GL_REPEAT else GL12.GL_CLAMP_TO_EDGE
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap)
        if (levels > 0 && anisotropy() > 1.0f) {
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, anisotropy())
        }
        val alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT)
        if (alignment > 2) {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 2)
        }
        try {
            var lw = w
            var lh = h
            for (l in 0..levels) {
                val buffer = BufferUtils.createByteBuffer(lw * lh * 2)
                buffer.put(chain[l], 0, lw * lh * 2)
                buffer.flip()
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_LUMINANCE8_ALPHA8, lw, lh, 0, GL11.GL_LUMINANCE_ALPHA, GL11.GL_UNSIGNED_BYTE, buffer)
                lw = max(1, lw / 2)
                lh = max(1, lh / 2)
            }
        } finally {
            if (alignment > 2) {
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment)
            }
        }
        Vfx.resetTextureBinding()
        return id
    }

    private fun downsample(src: IntArray, w: Int, h: Int, nw: Int, nh: Int): IntArray {
        val dst = IntArray(nw * nh)
        val fx = w / nw
        val fy = h / nh
        for (y in 0 until nh) {
            for (x in 0 until nw) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var n = 0
                for (yy in 0 until fy) {
                    for (xx in 0 until fx) {
                        val c = src[(y * fy + yy) * w + x * fx + xx]
                        val ca = c ushr 24
                        a += ca
                        r += ((c shr 16) and 0xFF) * ca
                        g += ((c shr 8) and 0xFF) * ca
                        b += (c and 0xFF) * ca
                        n++
                    }
                }
                val outA = a / n
                dst[y * nw + x] = if (a > 0) (outA shl 24) or ((r / a) shl 16) or ((g / a) shl 8) or (b / a) else 0xFFFFFF
            }
        }
        return dst
    }

    private fun anisotropy(): Float {
        if (maxAnisotropy < 0.0f) {
            maxAnisotropy = 1.0f
            try {
                if (GLContext.getCapabilities().GL_EXT_texture_filter_anisotropic) {
                    maxAnisotropy = min(8.0f, GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT))
                }
            } catch (ignored: RuntimeException) {
                maxAnisotropy = 1.0f
            }
        }
        return maxAnisotropy
    }

    @JvmStatic
    fun isLoaded(): Boolean = loaded

    private fun interface Profile {
        fun at(r: Float): Float
    }

    private fun interface Painter {
        fun paint(g: Graphics2D, s: Float)
    }
}
