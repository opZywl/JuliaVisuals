/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ScribbleStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.SCRIBBLE,
    0.5f,
    ColorSetting("scribble.color", "Lines", "The scribble's lines.", ColorSetting.Mode.STATIC, GRAPHITE, 0xFF2F6FED.toInt(), 1.0),
) {
    init {
        signature(color, GRAPHITE)
    }

    @JvmField
    val highlights: ColorSetting = setting(
        ColorSetting("scribble.highlights", "Highlights", "The little doodles that fly off.", ColorSetting.Mode.STATIC, HIGHLIGHT, 0xFFFF6B9E.toInt(), 1.0).secondary(),
    ).also { signature(it, HIGHLIGHT) }

    @JvmField
    val tool: ModeSetting<Sketch.Tool> = setting(
        ModeSetting(
            "scribble.tool",
            "Tool",
            "Pencil, marker or chalk. With Lines Static and still the tool's color, switching the tool switches the color too.",
            Sketch.Tool::class.java,
            Sketch.Tool.PENCIL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val doodles: ModeSetting<Doodles> = setting(
        ModeSetting("scribble.doodles", "Doodles", "What flies off the scribble.", Doodles::class.java, Doodles.MIXED).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val lineWidth: SliderSetting =
        look(setting(SliderSetting("scribble.lineWidth", "Line Width", "How thick the lines are.", 50.0, 200.0, 100.0, 5.0).unit("%")))

    @JvmField
    val wobble: SliderSetting = setting(SliderSetting("scribble.wobble", "Wobble", "How shaky the hand is.", 0.0, 100.0, 50.0, 5.0).unit("%"))

    @JvmField
    val boil: SliderSetting =
        setting(SliderSetting("scribble.boil", "Boiling", "How many times a second the lines are redrawn with a new wobble.", 0.0, 12.0, 10.0, 1.0).unit("/s"))

    private val style = Strokes.Style()
    private val plane = Sketch.Plane()
    private val doodle = Sketch.Plane()
    private var lastTool: Sketch.Tool = tool.get()
    private var cx = 0.0
    private var cy = 0.0
    private var cz = 0.0
    private var sc = 0.0
    private val normal = DoubleArray(3)

    init {
        tool.addListener(Runnable {
            val now = tool.get()
            val before = lastTool
            lastTool = now
            Sketch.followTool(color, before, now)
        })
    }

    override fun passes(fx: HitFx): Int {
        val night = fx.night > 0.01f && tool.get() == Sketch.Tool.PENCIL
        return if (night) FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit() else FxPass.TRANSLUCENT.bit()
    }

    private fun setUp(fx: HitFx, f: FxFrame) {
        val b = fx.basis
        sc = scale(fx) * (if (fx.crit) 1.35 else 1.0)
        cx = f.rx(fx.ix()) - b.fx * 0.1
        cy = f.ry(fx.iy()) - b.fy * 0.1
        cz = f.rz(fx.iz()) - b.fz * 0.1
        val d2 = fx.hit.swipeX * b.fx + fx.hit.swipeY * b.fy + fx.hit.swipeZ * b.fz
        var sx = fx.hit.swipeX - b.fx * d2
        var sy = fx.hit.swipeY - b.fy * d2
        var sz = fx.hit.swipeZ - b.fz * d2
        val l = sqrt(sx * sx + sy * sy + sz * sz)
        if (l < 1.0E-6) {
            sx = b.rx
            sy = b.ry
            sz = b.rz
        } else {
            sx /= l
            sy /= l
            sz /= l
        }
        plane.ox = cx
        plane.oy = cy
        plane.oz = cz
        plane.rx = sx
        plane.ry = sy
        plane.rz = sz
        plane.ux = b.fy * sz - b.fz * sy
        plane.uy = b.fz * sx - b.fx * sz
        plane.uz = b.fx * sy - b.fy * sx
        normal[0] = b.fx
        normal[1] = b.fy
        normal[2] = b.fz
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val p = fx.progress()
        val opacity = fx.alpha()
        if (opacity <= 0.003f || p >= GONE) {
            return
        }
        setUp(fx, f)
        val erase = erased(p)
        if (pass == FxPass.GLOW) {
            nightLight(fx, p, opacity, erase)
            return
        }
        val tl = tool.get()
        val cam = Vfx.camera()
        val lines = color.getColor(0.5f)
        val high = highlights.getColor(0.5f)
        val width = tl.width() * lineWidth.getFloat() / 100.0 * sc * 1.15
        val seed = if (boil.getInt() <= 0) 0 else floor((fx.age * boil.getFloat()).toDouble()).toInt()
        val amount = wobble.getFloat() / 100.0 * 0.03 * sc
        val dark = tl == Sketch.Tool.PENCIL
        val n = scribble(fx)
        line(fx, cam, n, tl, lines, width, opacity, Easing.outCubic(Easing.clamp01(p / DRAWN)), erase, seed, amount, 0, dark)
        if (doodles.get() != Doodles.NONE) {
            val count = if (fx.crit) 4 else 3
            for (k in 0 until count) {
                flyingDoodle(fx, cam, k, count, p, tl, high, width, opacity, erase, seed, amount, dark)
            }
        }
        if (fx.crit) {
            bang(fx, f, cam, p, tl, lines, width, opacity, erase, seed, amount, dark)
        }
        if (erase > 0.0f && erase < 1.0f) {
            val len = 0.45 * sc
            val m = Sketch.smear(plane, (-1.35 + 2.7 * erase) * len, 0.3 * sc, 0.06 * sc)
            style.reset()
            style.tool = Strokes.Tool.CHALK
            style.color = Sketch.smearColor(lines)
            style.width = width * 3.2
            style.alpha = opacity * 0.32f * (1.0f - erase)
            style.light = fx.light
            Strokes.draw(m, style)
        }
    }

    private fun scribble(fx: HitFx): Int {
        val len = 0.42 * sc
        val wid = 0.2 * sc
        val ph1 = hash(fx.seed, 1) * TWO_PI
        val ph2 = hash(fx.seed, 2) * TWO_PI
        val ph3 = hash(fx.seed, 3) * TWO_PI
        for (i in 0 until POINTS) {
            val t = i / (POINTS - 1.0)
            val open = 0.25 + 0.75 * Easing.smoothstep(0.0f, 0.3f, t.toFloat())
            val u = (0.62 * sin(PI * 3 * t + ph1) + 0.38 * sin(PI * 14 * t + ph2)) * len * open
            val v = (0.85 * sin(PI * 16.6 * t + ph3) + 0.15 * sin(PI * 4.2 * t)) * wid * open
            plane.at(i, u, v)
        }
        return POINTS
    }

    private fun line(
        fx: HitFx, cam: Camera, n: Int, tl: Sketch.Tool, col: Int, width: Double, opacity: Float, progress: Float, erase: Float, seed: Int,
        amount: Double, index: Int, dark: Boolean,
    ) {
        if (progress <= 0.0f || opacity <= 0.003f) {
            return
        }
        Strokes.wobble(n, amount, seed * 31 + index * 7 + 1, normal[0], normal[1], normal[2])
        for (i in 0 until n) {
            val x = Strokes.X[i]
            val y = Strokes.Y[i]
            val z = Strokes.Z[i]
            val k = fx.keep.cover(x, y, z)
            Strokes.A[i] = if (dark) k * NearCamera.dark(cam, x, y, z, 1.0f) else k
        }
        style.reset()
        style.tool = tl.stroke()
        style.color = col
        style.width = width
        style.alpha = opacity
        style.progress = progress
        style.erase = erase
        style.eraseX = plane.rx
        style.eraseY = plane.ry
        style.eraseZ = plane.rz
        style.tile = 0.5
        style.light = fx.light
        style.pointAlpha = true
        Strokes.draw(n, style)
    }

    private fun flyingDoodle(
        fx: HitFx, cam: Camera, k: Int, count: Int, p: Float, tl: Sketch.Tool, col: Int, width: Double, opacity: Float, erase: Float, seed: Int,
        amount: Double, dark: Boolean,
    ) {
        val id = fx.seed + k * 61
        val start = DRAWN * (0.35f + 0.25f * k)
        if (p < start) {
            return
        }
        val b = fx.basis
        val t = (p - start) * 0.5
        val a = Math.toRadians(-40.0 + 260.0 * (k + 0.5 + 0.3 * (hash(id, 1) - 0.5)) / count)
        val dr = cos(a)
        val du = sin(a)
        val travel = (1.0 - exp(-3.0 * t)) / 3.0
        val out = 0.2 * sc + 2.6 * sc * travel
        val along = 0.8 * sc * travel
        val drop = 0.6 * t * t * sc
        val spin = (hash(id, 2) - 0.5) * 3.0 * t
        val cs = cos(spin)
        val sn = sin(spin)
        doodle.ox = cx + (b.rx * dr + b.ux * du) * out + b.fx * along
        doodle.oy = cy + (b.ry * dr + b.uy * du) * out + b.fy * along - drop
        doodle.oz = cz + (b.rz * dr + b.uz * du) * out + b.fz * along
        doodle.rx = b.rx * cs + b.ux * sn
        doodle.ry = b.ry * cs + b.uy * sn
        doodle.rz = b.rz * cs + b.uz * sn
        doodle.ux = b.ux * cs - b.rx * sn
        doodle.uy = b.uy * cs - b.ry * sn
        doodle.uz = b.uz * cs - b.rz * sn
        val r = 0.075 * sc * (0.9 + 0.3 * hash(id, 3))
        val n = when (kind(k)) {
            SWIRL -> Sketch.swirl(doodle, 0.0, 0.0, r, 1.6, if (hash(id, 4) < 0.5) 1 else -1, hash(id, 5) * TWO_PI)
            HEART -> Sketch.heart(doodle, 0.0, 0.0, r)
            else -> Sketch.star(doodle, 0.0, 0.0, r)
        }
        val drawn = Easing.outCubic(Easing.clamp01((p - start) / 0.12f))
        line(fx, cam, n, tl, col, width * 0.85, opacity * (1.0f - Easing.smoothstep(0.0f, 0.7f, erase)), drawn, 0.0f, seed, amount * 0.35, 2 + k, dark)
    }

    private fun kind(k: Int): Int = when (doodles.get()) {
        Doodles.STARS -> STAR
        Doodles.SWIRLS -> SWIRL
        Doodles.HEARTS -> HEART
        else -> when (k % 3) {
            0 -> STAR
            1 -> SWIRL
            else -> HEART
        }
    }

    private fun bang(
        fx: HitFx, f: FxFrame, cam: Camera, p: Float, tl: Sketch.Tool, col: Int, width: Double, opacity: Float, erase: Float, seed: Int, amount: Double,
        dark: Boolean,
    ) {
        val start = DRAWN * 0.6f
        if (p < start) {
            return
        }
        val b = fx.basis
        val s0 = scale(fx)
        val h = 0.32 * s0 * Easing.outBack(Easing.clamp01((p - start) / 0.1f), 2.0f)
        if (h <= 0.001) {
            return
        }
        val top = fx.anchor.feetY() + fx.hit.height - 0.12 * s0
        val side = 0.45 * s0
        doodle.ox = f.rx(fx.cx()) + b.rx * side - b.fx * 0.1
        doodle.oy = f.ry(top) + b.ry * side - b.fy * 0.1
        doodle.oz = f.rz(fx.cz()) + b.rz * side - b.fz * 0.1
        val cs = cos(LEAN)
        val sn = sin(LEAN)
        doodle.rx = b.rx * cs + b.ux * sn
        doodle.ry = b.ry * cs + b.uy * sn
        doodle.rz = b.rz * cs + b.uz * sn
        doodle.ux = b.ux * cs - b.rx * sn
        doodle.uy = b.uy * cs - b.ry * sn
        doodle.uz = b.uz * cs - b.rz * sn
        val a = opacity * (1.0f - Easing.smoothstep(0.0f, 0.7f, erase))
        val drawn = Easing.outCubic(Easing.clamp01((p - start) / 0.08f))
        var n = Sketch.bangBar(doodle, 0.0, 0.0, h)
        line(fx, cam, n, tl, col, width * 1.4, a, drawn, 0.0f, seed, amount * 0.3, 8, dark)
        n = Sketch.bangDot(doodle, 0.0, 0.0, h)
        line(fx, cam, n, tl, col, width * 1.6, a, Easing.outCubic(Easing.clamp01((p - start - 0.05f) / 0.05f)), 0.0f, seed, amount * 0.2, 9, dark)
    }

    private fun nightLight(fx: HitFx, p: Float, opacity: Float, erase: Float) {
        val a = opacity * fx.night * 0.12f * (1.0f - erase) * Easing.clamp01(p / DRAWN)
        if (a <= 0.003f) {
            return
        }
        val n = scribble(fx)
        for (i in 0 until n step 14) {
            Vfx.sprite(Textures.GLOW, Strokes.X[i], Strokes.Y[i], Strokes.Z[i], 0.22 * sc, 0.0f, alpha(NIGHT, a))
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val p = fx.progress()
        return String.format(
            Locale.ROOT,
            "%s, lines #%06X, drawn %.2f, erased %.2f, doodles %s%s; light %.2f, night %.2f",
            tool.get().displayName(),
            color.colorA and 0xFFFFFF,
            Easing.clamp01(p / DRAWN),
            erased(p),
            doodles.get().displayName(),
            if (fx.crit) ", crit !" else "",
            fx.light,
            fx.night,
        )
    }

    enum class Doodles(private val label: String, private val details: String) : Displayable {
        MIXED("Mixed", "Stars, swirls and hearts"),
        STARS("Stars", "Little stars"),
        SWIRLS("Swirls", "Little swirls"),
        HEARTS("Hearts", "Little hearts"),
        NONE("None", "Just the scribble"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val DRAWN = 0.18f
        private const val ERASE_FROM = 0.58f
        private const val GONE = 0.97f
        private const val POINTS = 170
        private const val NIGHT = 0xFFC9D4FF.toInt()
        private const val STAR = 0
        private const val SWIRL = 1
        private const val HEART = 2
        private const val LEAN = -0.15
        private const val GRAPHITE = 0xFF3A3A3A.toInt()
        private const val HIGHLIGHT = 0xFFFFC93C.toInt()

        private fun erased(p: Float): Float = Easing.clamp01((p - ERASE_FROM) / (GONE - ERASE_FROM))

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
