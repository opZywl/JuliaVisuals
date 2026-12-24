/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.font.FontRenderContext
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.util.Random
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Comic {
    const val SPIKY = 0
    const val CLOUD = 1
    const val ROUND = 2
    const val VARIANTS = 4
    const val PUFFS = 4
    private const val CELL = 256
    private const val STROKE = 0.035f
    private val BALLOONS = KitTextures.Painted("comic balloons") { paintBalloons() }
    private val PUFF_SHEET = KitTextures.Painted("comic puffs") { paintPuffs() }
    private val UV = FloatArray(4)

    @JvmField
    val BUILT_IN = arrayOf("POW!", "BAM!", "WHAM!", "SMACK!", "BONK!", "KAPOW!", "KRAK!", "K.O.!", "THUD!", "WHUMP!", "BOOM!", "HOP!")

    private val WORDS = HashMap<String, Word>()
    private var executor: ExecutorService? = null
    private var uploadFrame = -1L

    @JvmStatic
    fun balloonFill(): Int = BALLOONS.texture(0)

    @JvmStatic
    fun balloonShade(): Int = BALLOONS.texture(1)

    @JvmStatic
    fun balloonOutline(): Int = BALLOONS.texture(2)

    internal fun warmUpTextures() {
        BALLOONS.warm()
        PUFF_SHEET.warm()
    }

    @JvmStatic
    fun balloonCell(shape: Int, variant: Int, out: FloatArray): FloatArray {
        val v = Math.floorMod(variant, VARIANTS)
        out[0] = v.toFloat() / VARIANTS.toFloat()
        out[2] = (v + 1).toFloat() / VARIANTS.toFloat()
        out[1] = shape.toFloat() / 3f
        out[3] = (shape + 1).toFloat() / 3f
        return out
    }

    @JvmStatic
    fun balloon(
        shape: Int,
        variant: Int,
        x: Double,
        y: Double,
        z: Double,
        rx: Double,
        ry: Double,
        rz: Double,
        ux: Double,
        uy: Double,
        uz: Double,
        w: Double,
        h: Double,
        turn: Double,
        fill: Int,
        dots: Int,
        halftone: Boolean,
        outline: Int,
        outlineWidth: Float,
    ) {
        balloonCell(shape, variant, UV)
        fill(halftone, balloonShade(), balloonFill(), UV[0], UV[1], UV[2], UV[3], x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, fill, dots)
        outline(balloonOutline(), UV[0], UV[1], UV[2], UV[3], x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, outline, outlineWidth)
    }

    private fun fill(
        halftone: Boolean,
        shadeTex: Int,
        printedTex: Int,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
        x: Double,
        y: Double,
        z: Double,
        rx: Double,
        ry: Double,
        rz: Double,
        ux: Double,
        uy: Double,
        uz: Double,
        w: Double,
        h: Double,
        turn: Double,
        fill: Int,
        dots: Int,
    ) {
        if (Halftone.usable()) {
            Vfx.flush()
            val period = max(3f, Minecraft.getMinecraft().displayHeight.toFloat() / 180f)
            Halftone.begin(period, if (halftone) dots else 0, 1f)
            try {
                quad(shadeTex, u0, v0, u1, v1, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, fill)
                Vfx.flush()
            } finally {
                Halftone.end()
            }
        } else {
            quad(if (halftone) printedTex else shadeTex, u0, v0, u1, v1, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, fill)
        }
    }

    private fun outline(
        tex: Int,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
        x: Double,
        y: Double,
        z: Double,
        rx: Double,
        ry: Double,
        rz: Double,
        ux: Double,
        uy: Double,
        uz: Double,
        w: Double,
        h: Double,
        turn: Double,
        color: Int,
        requested: Float,
    ) {
        val width = max(0.5f, min(2f, requested))
        if (width < 1f) {
            val a = Math.round((color ushr 24).toFloat() * (0.55f + 0.45f * (width - 0.5f) / 0.5f))
            quad(tex, u0, v0, u1, v1, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, (a shl 24) or (color and 0xFFFFFF))
            return
        }
        quad(tex, u0, v0, u1, v1, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, color)
        if (width > 1.05f) {
            val extra = ((width - 1f) * STROKE).toDouble() * 0.5 * max(w, h)
            for (k in 0 until 8) {
                val a = PI * 2 * k.toDouble() / 8.0
                val ox = (rx * cos(a) + ux * sin(a)) * extra
                val oy = (ry * cos(a) + uy * sin(a)) * extra
                val oz = (rz * cos(a) + uz * sin(a)) * extra
                quad(tex, u0, v0, u1, v1, x + ox, y + oy, z + oz, rx, ry, rz, ux, uy, uz, w, h, turn, color)
            }
        }
    }

    private fun paintBalloons(): Array<KitTextures.Image> {
        val w = 1024
        val h = 768
        val fill = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val line = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val gf = fill.createGraphics()
        val gl = line.createGraphics()
        smooth(gf)
        smooth(gl)
        gf.color = Color.WHITE
        gl.color = Color.WHITE
        gl.stroke = BasicStroke(8.96f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (shape in 0 until 3) {
            for (v in 0 until VARIANTS) {
                val s = balloonShape(shape, v, (v * CELL).toDouble() + 128.0, (shape * CELL).toDouble() + 128.0, 102.4)
                gf.fill(s)
                gl.draw(s)
            }
        }
        gf.dispose()
        gl.dispose()
        val f = fill.getRGB(0, 0, w, h, null, 0, w)
        val printed = ByteArray(w * h * 2)
        val shade = ByteArray(w * h * 2)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val a = f[i] ushr 24
                val lx = (x % CELL).toDouble() / CELL.toDouble() - 0.5
                val ly = (y % CELL).toDouble() / CELL.toDouble() - 0.5
                val s = max(0.0, min(1.0, (lx + ly) * 1.4 + 0.15))
                val dot = halftone(x, y, 9.0, s * 0.75)
                printed[i * 2] = Math.round(255.0 - dot * 95.0).toByte()
                printed[i * 2 + 1] = a.toByte()
                shade[i * 2] = Math.round(255.0 - s * 0.75 * 255.0).toByte()
                shade[i * 2 + 1] = a.toByte()
            }
        }
        return arrayOf(
            KitTextures.Image.la(printed, w, h, false),
            KitTextures.Image.la(shade, w, h, false),
            KitTextures.Image.la(mask(line, w, h), w, h, false),
        )
    }

    private fun halftone(x: Int, y: Int, period: Double, amount: Double): Double {
        val u = (x + y).toDouble() / sqrt(2.0) / period
        val v = (x - y).toDouble() / sqrt(2.0) / period
        val du = u - floor(u) - 0.5
        val dv = v - floor(v) - 0.5
        val d = sqrt(du * du + dv * dv)
        val r = sqrt(max(0.0, amount)) * 0.62
        return max(0.0, min(1.0, (r - d) * period + 0.5))
    }

    private fun balloonShape(shape: Int, seed: Int, cx: Double, cy: Double, r: Double): Shape {
        val rnd = Random((2827 + seed * 131 + shape * 7).toLong())
        if (shape == ROUND) {
            val p = Path2D.Double()
            val n = 48
            val sq = 0.85 + 0.1 * rnd.nextDouble()
            for (i in 0..n) {
                val a = PI * 2 * i.toDouble() / n.toDouble()
                val rr = r * (1.0 + 0.03 * sin(a * 3.0 + seed.toDouble()))
                val x = cx + cos(a) * rr
                val y = cy + sin(a) * rr * sq
                if (i == 0) {
                    p.moveTo(x, y)
                } else {
                    p.lineTo(x, y)
                }
            }
            p.closePath()
            return p
        }
        if (shape == CLOUD) {
            val a = Area()
            val bumps = 8 + rnd.nextInt(3)
            for (i in 0 until bumps) {
                val ang = PI * 2 * i.toDouble() / bumps.toDouble() + rnd.nextDouble() * 0.2
                val br = r * (0.36 + 0.1 * rnd.nextDouble())
                val d = r - br * 0.8
                a.add(Area(Ellipse2D.Double(cx + cos(ang) * d - br, cy + sin(ang) * d * 0.85 - br, br * 2.0, br * 2.0)))
            }
            a.add(Area(Ellipse2D.Double(cx - r * 0.72, cy - r * 0.62, r * 1.44, r * 1.24)))
            return a
        }
        val p = Path2D.Double()
        val spikes = 12 + rnd.nextInt(5)
        for (i in 0 until spikes * 2) {
            val ang = PI * i.toDouble() / spikes.toDouble() + (rnd.nextDouble() - 0.5) * 0.12
            val rr = if ((i and 1) == 0) r * (0.86 + 0.18 * rnd.nextDouble()) else r * (0.55 + 0.1 * rnd.nextDouble())
            val x = cx + cos(ang) * rr
            val y = cy + sin(ang) * rr
            if (i == 0) {
                p.moveTo(x, y)
            } else {
                p.lineTo(x, y)
            }
        }
        p.closePath()
        return p
    }

    @JvmStatic
    fun puffFill(): Int = PUFF_SHEET.texture(0)

    @JvmStatic
    fun puffOutline(): Int = PUFF_SHEET.texture(1)

    @JvmStatic
    fun puff(k: Int, x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, w: Double, h: Double, turn: Double, fill: Int, outline: Int, outlineWidth: Float) {
        val c = Math.floorMod(k, PUFFS)
        val u0 = c.toFloat() / PUFFS.toFloat()
        val u1 = (c + 1).toFloat() / PUFFS.toFloat()
        quad(puffFill(), u0, 0f, u1, 1f, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, fill)
        outline(puffOutline(), u0, 0f, u1, 1f, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, outline, outlineWidth)
    }

    private fun paintPuffs(): Array<KitTextures.Image> {
        val w = 1024
        val h = 256
        val fill = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val line = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val gf = fill.createGraphics()
        val gl = line.createGraphics()
        smooth(gf)
        smooth(gl)
        gf.color = Color.WHITE
        gl.color = Color.WHITE
        gl.stroke = BasicStroke(10.304f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val bounds = arrayOfNulls<Rectangle2D>(PUFFS)
        for (k in 0 until PUFFS) {
            val rnd = Random((159 + k * 17).toLong())
            val a = Area()
            val cx = (k * CELL).toDouble() + 128.0
            val cy = 140.8
            val n = 3 + rnd.nextInt(3)
            for (i in 0 until n) {
                val ang = PI * (0.9 + 1.2 * i.toDouble() / max(1, n - 1).toDouble())
                val br = 256.0 * (0.17 + 0.07 * rnd.nextDouble())
                val d = 33.28
                a.add(Area(Ellipse2D.Double(cx + cos(ang) * d - br, cy + sin(ang) * d - br, br * 2.0, br * 2.0)))
            }
            a.add(Area(Ellipse2D.Double(cx - 76.8, cy - 30.72, 153.6, 76.8)))
            bounds[k] = a.bounds2D
            gf.fill(a)
            gl.draw(a)
        }
        gf.dispose()
        gl.dispose()
        val f = fill.getRGB(0, 0, w, h, null, 0, w)
        val la = ByteArray(w * h * 2)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val k = x / CELL
                val box = bounds[k]!!
                val t = (y.toDouble() - box.minY) / max(1.0, box.height)
                val wave = 0.04 * sin((x % CELL).toDouble() / CELL.toDouble() * 9.0 + k.toDouble())
                la[i * 2] = (if (t > 0.68 + wave) 200 else 255).toByte()
                la[i * 2 + 1] = (f[i] ushr 24).toByte()
            }
        }
        return arrayOf(KitTextures.Image.la(la, w, h, false), KitTextures.Image.la(mask(line, w, h), w, h, false))
    }

    @JvmStatic
    fun warmUp() {
        Ui.ensureFonts()
        for (w in BUILT_IN) {
            word(w)
        }
    }

    @JvmStatic
    fun word(text: String?): Word {
        val key = text?.trim { it <= ' ' } ?: ""
        val w = WORDS[key]
        if (w == null) {
            Ui.ensureFonts()
            val made = Word(key)
            val font = Ui.bold!!.awt(220f)
            WORDS[key] = made
            executor().execute { paintSafely(made, font) }
            return made
        }
        val fill = w.fillChain
        val line = w.lineChain
        if (w.fillTexture == 0 && fill != null && line != null) {
            val frame = FxFrame.currentFrame()
            if (frame != uploadFrame) {
                uploadFrame = frame
                w.fillTexture = Textures.uploadLAChain(fill, w.width, w.height, false)
                w.lineTexture = Textures.uploadLAChain(line, w.width, w.height, false)
                w.fillChain = null
                w.lineChain = null
            }
        }
        return w
    }

    private fun paintSafely(made: Word, font: Font) {
        try {
            paint(made, font)
        } catch (e: LinkageError) {
            paintFailed(made, e)
        } catch (e: RuntimeException) {
            paintFailed(made, e)
        }
    }

    private fun paintFailed(made: Word, e: Throwable) {
        made.failed = true
        Core.LOG.warn("A comic word could not be drawn ({})", made.text, e)
    }

    @JvmStatic
    fun lettering(w: Word?, x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, height: Double, turn: Double, fill: Int, outline: Int, outlineWidth: Float) {
        if (w == null || !w.ready()) {
            return
        }
        val width = height * w.aspect.toDouble()
        outline(w.lineTexture, 0f, 0f, 1f, 1f, x, y, z, rx, ry, rz, ux, uy, uz, width, height, turn, outline, outlineWidth)
        quad(w.fillTexture, 0f, 0f, 1f, 1f, x, y, z, rx, ry, rz, ux, uy, uz, width, height, turn, fill)
    }

    private fun paint(w: Word, font: Font) {
        val frc = FontRenderContext(null, true, true)
        val gv = font.createGlyphVector(frc, if (w.text.isEmpty()) " " else w.text)
        val glyphs = gv.outline
        val b = glyphs.bounds2D
        val stroke = 34.0
        val shadow = 22.0
        val pad = stroke + shadow + 12.0
        var width = max(1024, ceil(b.width + pad * 2.0).toInt())
        var height = ceil(b.height + pad * 2.0).toInt()
        var scale = 1.0
        if (width > 2048) {
            scale = 2048.0 / width.toDouble()
            width = 2048
            height = ceil(height.toDouble() * scale).toInt()
        }
        val at = AffineTransform()
        at.scale(scale, scale)
        at.translate((width.toDouble() / scale - b.width) / 2.0 - b.x, (height.toDouble() / scale - b.height) / 2.0 - b.y)
        val placed = at.createTransformedShape(glyphs)
        val fill = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val line = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val gf = fill.createGraphics()
        val gl = line.createGraphics()
        smooth(gf)
        smooth(gl)
        gl.color = Color.WHITE
        val heavy = BasicStroke((stroke * scale).toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val shadowShape = AffineTransform.getTranslateInstance(shadow * scale, shadow * scale).createTransformedShape(placed)
        gl.fill(heavy.createStrokedShape(shadowShape))
        gl.fill(shadowShape)
        gl.fill(heavy.createStrokedShape(placed))
        gl.fill(placed)
        gf.color = Color.WHITE
        gf.fill(placed)
        gf.dispose()
        gl.dispose()
        w.width = width
        w.height = height
        w.aspect = width.toFloat() / height.toFloat()
        w.lineChain = Textures.laMipChain(mask(line, width, height), width, height)
        w.fillChain = Textures.laMipChain(mask(fill, width, height), width, height)
    }

    private fun executor(): ExecutorService = executor ?: Executors.newSingleThreadExecutor { r ->
        Thread(r, "Julia comic words").apply {
            isDaemon = true
            priority = 2
        }
    }.also { executor = it }

    @JvmStatic
    fun stateForTest(): String {
        var painted = 0
        var uploaded = 0
        var failed = 0
        for (w in WORDS.values) {
            if (w.ready()) {
                uploaded++
            } else if (w.fillChain != null) {
                painted++
            }
            if (w.failed) {
                failed++
            }
        }
        return "${WORDS.size} words: $uploaded uploaded, $painted painted and waiting, $failed failed"
    }

    @JvmStatic
    fun quad(tex: Int, u0: Float, v0: Float, u1: Float, v1: Float, x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, w: Double, h: Double, turn: Double, color: Int) {
        if ((color ushr 24) == 0) {
            return
        }
        val ct = cos(turn)
        val st = sin(turn)
        val ax = (rx * ct + ux * st) * w * 0.5
        val ay = (ry * ct + uy * st) * w * 0.5
        val az = (rz * ct + uz * st) * w * 0.5
        val bx = (ux * ct - rx * st) * h * 0.5
        val by = (uy * ct - ry * st) * h * 0.5
        val bz = (uz * ct - rz * st) * h * 0.5
        Vfx.quadUV(
            tex,
            x - ax - bx, y - ay - by, z - az - bz, u0.toDouble(), v1.toDouble(), color,
            x + ax - bx, y + ay - by, z + az - bz, u1.toDouble(), v1.toDouble(), color,
            x + ax + bx, y + ay + by, z + az + bz, u1.toDouble(), v0.toDouble(), color,
            x - ax + bx, y - ay + by, z - az + bz, u0.toDouble(), v0.toDouble(), color,
        )
    }

    @JvmStatic
    fun actionLines(x: Double, y: Double, z: Double, rx: Double, ry: Double, rz: Double, ux: Double, uy: Double, uz: Double, inner: Double, outer: Double, count: Int, seed: Int, width: Double, color: Int) {
        if ((color ushr 24) == 0) {
            return
        }
        for (i in 0 until count) {
            val a = PI * 2 * (i.toDouble() + 0.5 * hash(seed, i).toDouble()) / count.toDouble()
            val ca = cos(a)
            val sa = sin(a)
            val r0 = inner * (0.9 + 0.25 * hash(seed, i + 50).toDouble())
            val r1 = outer * (0.75 + 0.3 * hash(seed, i + 90).toDouble())
            val dx = rx * ca + ux * sa
            val dy = ry * ca + uy * sa
            val dz = rz * ca + uz * sa
            val w = width * (0.6 + 0.6 * hash(seed, i + 130).toDouble())
            for (k in 0 until 3) {
                val r = r0 + (r1 - r0) * k.toDouble() / 2.0
                Vfx.X[k] = x + dx * r
                Vfx.Y[k] = y + dy * r
                Vfx.Z[k] = z + dz * r
                Vfx.W[k] = (w * when (k) {
                    0 -> 0.05
                    1 -> 0.6
                    else -> 1.0
                }).toFloat()
                Vfx.C[k] = color
            }
            Vfx.ribbon(Textures.LINE_CORE, 3, false)
        }
    }

    private fun hash(a: Int, b: Int): Float {
        var h = (a * 0x27D4EB2D) xor ((b + 0x165667B1) * 0x9E3779B1.toInt())
        h = h xor (h ushr 15)
        h *= 0x85EBCA6B.toInt()
        h = h xor (h ushr 13)
        return (h ushr 8).toFloat() / 16777216f
    }

    private fun mask(img: BufferedImage, w: Int, h: Int): ByteArray {
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        val la = ByteArray(w * h * 2)
        for (i in px.indices) {
            la[i * 2] = -1
            la[i * 2 + 1] = (px[i] ushr 24).toByte()
        }
        return la
    }

    private fun smooth(g: Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    }

    class Word internal constructor(internal val text: String) {
        @Volatile
        internal var fillChain: Array<ByteArray>? = null

        @Volatile
        internal var lineChain: Array<ByteArray>? = null

        @Volatile
        internal var failed = false

        internal var width = 0
        internal var height = 0
        internal var fillTexture = 0
        internal var lineTexture = 0

        @JvmField
        @Volatile
        var aspect = 3f

        fun ready(): Boolean = fillTexture != 0

        fun failed(): Boolean = failed
    }
}
