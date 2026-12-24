/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class SketchRingsStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.SKETCH_RINGS,
    END,
    1.9f,
    ColorSetting("sketchrings.color", "Lines", "The rings' lines.", ColorSetting.Mode.STATIC, GRAPHITE, 0xFF2F6FED.toInt(), 1.0),
) {
    init {
        signature(color, GRAPHITE)
    }

    @JvmField
    val highlights: ColorSetting = setting(
        ColorSetting("sketchrings.highlights", "Highlights", "The doodles that hop out.", ColorSetting.Mode.STATIC, HIGHLIGHT, 0xFFFF6B9E.toInt(), 1.0).secondary(),
    ).also { signature(it, HIGHLIGHT) }

    @JvmField
    val tool: ModeSetting<Sketch.Tool> = setting(
        ModeSetting(
            "sketchrings.tool",
            "Tool",
            "Pencil, marker or chalk. With Lines Static and still the tool's color, switching the tool switches the color too.",
            Sketch.Tool::class.java,
            Sketch.Tool.PENCIL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val rings: SliderSetting = look(setting(SliderSetting("sketchrings.rings", "Rings", "How many rings are drawn.", 1.0, 3.0, 2.0, 1.0)))

    @JvmField
    val doodles: ModeSetting<Doodles> = setting(
        ModeSetting("sketchrings.doodles", "Doodles", "What hops out of the rings.", Doodles::class.java, Doodles.STARS).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val crack: BooleanSetting = setting(BooleanSetting("sketchrings.crack", "Crack On Big Drops", "From 4 blocks of fall a scribbled crack under the feet.", true))

    @JvmField
    val boil: SliderSetting =
        setting(SliderSetting("sketchrings.boil", "Boil", "How many times a second the lines are redrawn with a new wobble.", 0.0, 12.0, 10.0, 1.0).unit("/s"))

    @JvmField
    val lineWidth: SliderSetting =
        look(setting(SliderSetting("sketchrings.lineWidth", "Line Width", "How thick the lines are.", 50.0, 200.0, 100.0, 5.0).unit("%")))

    private val style = Strokes.Style()
    private val plane = Sketch.Plane()
    private var lastTool: Sketch.Tool = tool.get()
    private var ex = 0.0
    private var ez = 0.0
    private var ax = 0.0
    private var az = 0.0

    init {
        tool.addListener(Runnable {
            val now = tool.get()
            val before = lastTool
            lastTool = now
            Sketch.followTool(color, before, now)
        })
    }

    override fun passes(fx: LandingFx): Int {
        val night = fx.night > 0.01f && tool.get() == Sketch.Tool.PENCIL
        return if (night) FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit() else FxPass.TRANSLUCENT.bit()
    }

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.scale = fx.size.toDouble()
        s.rings = if (s.jump) 1 else rings.getInt()
        for (k in 0 until MAX_RINGS) {
            s.start[k] = fx.rand(10 + k) * TWO_PI
            s.ph1[k] = fx.rand(20 + k) * TWO_PI
            s.ph2[k] = fx.rand(30 + k) * TWO_PI
        }
        val k = fx.land.fallScale
        s.doodles = if (s.jump || doodles.get() == Doodles.NONE) 0 else min(MAX_DOODLES, 3 + (if (k > 1.2f) 1 else 0) + (if (k > 1.45f) 2 else 0))
        for (i in 0 until s.doodles) {
            s.dAngle[i] = TWO_PI * (i + 0.3 + 0.4 * fx.rand(40 + i)) / s.doodles
            s.dHop[i] = 0.28 + 0.18 * fx.rand(50 + i)
            s.dSpin[i] = (fx.rand(60 + i) - 0.5) * 2.0
            s.dAt[i] = 0.05f + 0.1f * fx.rand(70 + i)
        }
        s.cracked = !s.jump && crack.get() && fx.land.fallHeight >= 4.0f
        for (i in 0 until CRACKS) {
            s.cAngle[i] = TWO_PI * (i + 0.5 * fx.rand(80 + i)) / CRACKS
            s.cLen[i] = (0.35 + 0.3 * fx.rand(90 + i)) * sqrt(s.scale)
        }
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val t = fx.styleTime()
        val opacity = fx.alpha()
        val erase = erased(fx)
        if (opacity <= 0.003f || erase >= 1.0f) {
            return
        }
        val cam = Vfx.camera()
        val rl = sqrt(cam.rightX * cam.rightX + cam.rightZ * cam.rightZ)
        ex = if (rl < 1.0E-4) 1.0 else cam.rightX / rl
        ez = if (rl < 1.0E-4) 0.0 else cam.rightZ / rl
        ax = -ez
        az = ex
        if (ax * cam.forwardX + az * cam.forwardZ < 0.0) {
            ax = -ax
            az = -az
        }
        if (pass == FxPass.GLOW) {
            nightLight(fx, f, s, t, opacity, erase)
            return
        }
        val tl = tool.get()
        val lines = color.getColor(0.5f)
        val high = highlights.getColor(0.5f)
        val width = tl.width() * GROUND_WEIGHT * lineWidth.getFloat() / 100.0 * sqrt(s.scale)
        val seed = if (boil.getInt() <= 0) 0 else floor((fx.age * boil.getFloat()).toDouble()).toInt()
        val amount = 0.035 * sqrt(s.scale)
        val mine = fx.land.self && f.firstPerson && tl == Sketch.Tool.PENCIL
        for (k in 0 until s.rings) {
            val drawn = Easing.outCubic(Easing.clamp01((t - NEXT * k) / DRAW))
            val n = ring(fx, f, s, k)
            line(fx, cam, n, tl, lines, width, opacity, drawn, erase, seed * 31 + k * 7 + 1, amount, mine)
        }
        if (s.cracked) {
            for (c in 0 until CRACKS) {
                val n = crack(fx, f, s, c, seed)
                line(fx, cam, n, tl, lines, width * 0.8, opacity, Easing.outCubic(Easing.clamp01(t / 0.12f)), erase, seed * 17 + c, amount * 0.4, mine)
            }
        }
        if (!s.jump && !fx.lod) {
            for (d in -1..1 step 2) {
                whoosh(fx, f, cam, s, d, t, tl, lines, width, opacity, erase, seed, amount, mine)
            }
            for (i in 0 until s.doodles) {
                doodle(fx, f, cam, s, i, t, tl, high, width, opacity, erase, seed)
            }
        }
        smear(fx, f, s, lines, width, opacity, erase)
    }

    private fun ring(fx: LandingFx, f: FxFrame, s: State, k: Int): Int {
        val r = radius(s, k)
        for (i in 0 until RING_POINTS) {
            val u = i / (RING_POINTS - 1.0)
            val a = s.start[k] + TWO_PI * 1.08 * u
            val rr = r * (1.0 + 0.05 * sin(2.0 * a + s.ph1[k]) + 0.03 * sin(5.0 * a + s.ph2[k])) * (1.0 + 0.05 * u)
            point(fx, f, i, fx.x() + cos(a) * rr, fx.z() + sin(a) * rr)
        }
        return RING_POINTS
    }

    private fun crack(fx: LandingFx, f: FxFrame, s: State, c: Int, seed: Int): Int {
        val ca = cos(s.cAngle[c])
        val sa = sin(s.cAngle[c])
        for (i in 0 until CRACK_POINTS) {
            val along = s.cLen[c] * (i / (CRACK_POINTS - 1.0))
            val zag = if (i == 0) 0.0 else (if (i % 2 == 0) 1.0 else -1.0) * (0.05 + 0.04 * hash(c * 11 + i, seed and 3))
            val side = zag * sqrt(s.scale)
            point(fx, f, i, fx.x() + ca * along - sa * side, fx.z() + sa * along + ca * side)
        }
        return CRACK_POINTS
    }

    private fun whoosh(
        fx: LandingFx, f: FxFrame, cam: Camera, s: State, d: Int, t: Float, tl: Sketch.Tool, lines: Int, width: Double,
        opacity: Float, erase: Float, seed: Int, amount: Double, mine: Boolean,
    ) {
        val drawn = Easing.outCubic(Easing.clamp01((t - 0.06f) / 0.12f))
        if (drawn <= 0.0f) {
            return
        }
        val side = atan2(ez * d, ex * d)
        val out = radius(s, s.rings - 1) + (0.2 + 0.3 * Easing.outCubic(Easing.clamp01((t - 0.06f) / 0.3f))) * sqrt(s.scale)
        for (arc in 0 until 2) {
            val r = out + arc * 0.13 * sqrt(s.scale)
            val span = 0.32 - 0.08 * arc
            for (i in 0 until ARC_POINTS) {
                val a = side - span + 2.0 * span * i / (ARC_POINTS - 1.0)
                point(fx, f, i, fx.x() + cos(a) * r, fx.z() + sin(a) * r)
            }
            line(fx, cam, ARC_POINTS, tl, lines, width * 0.85, opacity, drawn, erase, seed * 13 + d * 3 + arc, amount * 0.5, mine)
        }
    }

    private fun doodle(
        fx: LandingFx, f: FxFrame, cam: Camera, s: State, i: Int, t: Float, tl: Sketch.Tool, high: Int, width: Double,
        opacity: Float, erase: Float, seed: Int,
    ) {
        val since = t - s.dAt[i]
        if (since <= 0.0f) {
            return
        }
        val rise = Easing.clamp01(since / 0.45f)
        val hop = rise.toDouble()
        val out = radius(s, s.rings - 1) + 0.45 * sqrt(s.scale) * Easing.outCubic(rise)
        val x = fx.x() + cos(s.dAngle[i]) * out
        val z = fx.z() + sin(s.dAngle[i]) * out
        val gy = Ground.y(fx.ground, x, z)
        if (!Ground.lastValid()) {
            return
        }
        val size = 0.08 * sqrt(s.scale)
        val y = gy + size * 1.1 + 4.0 * s.dHop[i] * sqrt(s.scale) * hop * (1.0 - hop)
        val spin = s.dSpin[i] * hop
        val cs = cos(spin)
        val sn = sin(spin)
        plane.ox = f.rx(x)
        plane.oy = f.ry(y)
        plane.oz = f.rz(z)
        plane.rx = cam.rightX * cs + cam.upX * sn
        plane.ry = cam.rightY * cs + cam.upY * sn
        plane.rz = cam.rightZ * cs + cam.upZ * sn
        plane.ux = cam.upX * cs - cam.rightX * sn
        plane.uy = cam.upY * cs - cam.rightY * sn
        plane.uz = cam.upZ * cs - cam.rightZ * sn
        val n = when (doodles.get()) {
            Doodles.SPIRALS -> Sketch.swirl(plane, 0.0, 0.0, size, 1.6, if (i % 2 == 0) 1 else -1, s.dSpin[i] * 3.0)
            Doodles.HEARTS -> Sketch.heart(plane, 0.0, 0.0, size)
            else -> Sketch.star(plane, 0.0, 0.0, size)
        }
        for (k in 0 until n) {
            Strokes.A[k] = NearCamera.fade(cam, Strokes.X[k], Strokes.Y[k], Strokes.Z[k])
        }
        Strokes.wobble(n, 0.01 * sqrt(s.scale), seed * 7 + i, -cam.forwardX, -cam.forwardY, -cam.forwardZ)
        style.reset()
        style.tool = tl.stroke()
        style.color = high
        style.width = width / GROUND_WEIGHT * 0.9
        style.alpha = opacity * (1.0f - Easing.smoothstep(0.0f, 0.6f, erase))
        style.progress = Easing.outCubic(Easing.clamp01(since / 0.12f))
        style.tile = 0.5
        style.light = fx.light
        style.pointAlpha = true
        Strokes.draw(n, style)
    }

    private fun line(
        fx: LandingFx, cam: Camera, n: Int, tl: Sketch.Tool, col: Int, width: Double, opacity: Float, progress: Float, erase: Float,
        seed: Int, amount: Double, mine: Boolean,
    ) {
        if (progress <= 0.0f || opacity <= 0.003f) {
            return
        }
        Strokes.wobble(n, amount, seed, 0.0, 1.0, 0.0)
        if (mine) {
            for (i in 0 until n) {
                Strokes.A[i] *= NearCamera.dark(cam, Strokes.X[i], Strokes.Y[i], Strokes.Z[i], 1.0f)
            }
        }
        style.reset()
        style.tool = tl.stroke()
        style.color = col
        style.width = width
        style.alpha = opacity
        style.progress = progress
        style.erase = erase
        style.eraseX = ex
        style.eraseY = 0.0
        style.eraseZ = ez
        style.flat = true
        style.normalX = 0.0
        style.normalY = 1.0
        style.normalZ = 0.0
        style.tile = 0.5
        style.light = fx.light
        style.pointAlpha = true
        Strokes.draw(n, style)
    }

    private fun smear(fx: LandingFx, f: FxFrame, s: State, lines: Int, width: Double, opacity: Float, erase: Float) {
        if (erase <= 0.0f || erase >= 1.0f) {
            return
        }
        val reach = radius(s, s.rings - 1) + 0.3 * sqrt(s.scale)
        val gy = Ground.y(fx.ground, fx.x(), fx.z())
        plane.ox = f.rx(fx.x())
        plane.oy = f.ry(gy + 0.01)
        plane.oz = f.rz(fx.z())
        plane.rx = ex
        plane.ry = 0.0
        plane.rz = ez
        plane.ux = ax
        plane.uy = 0.0
        plane.uz = az
        val m = Sketch.smear(plane, (-1.2 + 2.4 * erase) * reach, reach * 0.9, 0.12 * sqrt(s.scale))
        style.reset()
        style.tool = Strokes.Tool.CHALK
        style.color = Sketch.smearColor(lines)
        style.width = width * 3.4
        style.alpha = opacity * 0.3f * (1.0f - erase)
        style.flat = true
        style.normalX = 0.0
        style.normalY = 1.0
        style.normalZ = 0.0
        style.light = fx.light
        Strokes.draw(m, style)
    }

    private fun nightLight(fx: LandingFx, f: FxFrame, s: State, t: Float, opacity: Float, erase: Float) {
        val a = opacity * fx.night * 0.14f * (1.0f - erase) * Easing.clamp01(t / DRAW)
        if (a <= 0.003f) {
            return
        }
        RenderState.additive()
        for (k in 0 until s.rings) {
            val r = radius(s, k)
            for (i in 0 until 12) {
                val ang = TWO_PI * i / 12.0
                val x = fx.x() + cos(ang) * r
                val z = fx.z() + sin(ang) * r
                val gy = Ground.y(fx.ground, x, z)
                if (!Ground.lastValid()) {
                    continue
                }
                Vfx.sprite(Textures.GLOW, f.rx(x), f.ry(gy + 0.05), f.rz(z), 0.32 * sqrt(s.scale), 0.0f, alpha(NIGHT, a))
            }
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val erase = erased(fx)
        val phase = when {
            t < DRAW + NEXT * (s.rings - 1) -> "drawing the rings"
            erase <= 0.0f -> "boiling"
            erase < 1.0f -> "erasing"
            else -> "gone"
        }
        return String.format(
            Locale.ROOT,
            "%s; %s, %d ring(s) (outer %.2f), %d %s, crack %s, boil %d/s, lines #%06X, erased %.2f; fall %.1f (x%.2f)%s; %s, light %.2f, night %.2f",
            phase,
            tool.get().displayName(),
            s.rings,
            radius(s, s.rings - 1),
            s.doodles,
            doodles.get().displayName(),
            if (s.cracked) "on" else "off",
            boil.getInt(),
            color.colorA and 0xFFFFFF,
            erase,
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
            fx.night,
        )
    }

    enum class Doodles(private val label: String, private val details: String) : Displayable {
        STARS("Stars", "Doodled stars"),
        SPIRALS("Spirals", "Little swirls"),
        HEARTS("Hearts", "Little hearts"),
        NONE("None", "Just the rings"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var jump = false
        var cracked = false
        var rings = 0
        var doodles = 0
        var scale = 0.0
        val start = DoubleArray(MAX_RINGS)
        val ph1 = DoubleArray(MAX_RINGS)
        val ph2 = DoubleArray(MAX_RINGS)
        val dAngle = DoubleArray(MAX_DOODLES)
        val dHop = DoubleArray(MAX_DOODLES)
        val dSpin = DoubleArray(MAX_DOODLES)
        val dAt = FloatArray(MAX_DOODLES)
        val cAngle = DoubleArray(CRACKS)
        val cLen = DoubleArray(CRACKS)
    }

    private companion object {
        private const val DRAW = 0.15f
        private const val NEXT = 0.06f
        private const val ERASE_FROM = 0.7f
        private const val END = 1.0f
        private const val RING_POINTS = 80
        private const val ARC_POINTS = 14
        private const val MAX_RINGS = 3
        private const val MAX_DOODLES = 6
        private const val CRACKS = 4
        private const val CRACK_POINTS = 6
        private const val NIGHT = 0xFFC9D4FF.toInt()
        private const val GRAPHITE = 0xFF3A3A3A.toInt()
        private const val HIGHLIGHT = 0xFFFFC93C.toInt()
        private const val RING = 0.6
        private const val GAP = 0.32
        private const val GROUND_WEIGHT = 1.8

        private fun radius(s: State, k: Int): Double = (if (s.jump) 0.42 else RING + GAP * k) * s.scale

        private fun erased(fx: LandingFx): Float = Easing.clamp01((fx.styleTime() - ERASE_FROM) / (END - ERASE_FROM))

        private fun point(fx: LandingFx, f: FxFrame, i: Int, x: Double, z: Double) {
            val y = Ground.y(fx.ground, x, z)
            val on = Ground.lastValid()
            Strokes.X[i] = f.rx(x)
            Strokes.Y[i] = f.ry((if (on) y else fx.y()) + 0.006)
            Strokes.Z[i] = f.rz(z)
            Strokes.A[i] = if (on) 1.0f else 0.0f
        }

        private fun hash(a: Int, b: Int): Double {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toDouble() / 1.6777216E7
        }
    }
}
