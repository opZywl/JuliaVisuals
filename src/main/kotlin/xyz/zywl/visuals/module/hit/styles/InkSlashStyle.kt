/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.ArrayDeque
import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Ink
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class InkSlashStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.INK_SLASH,
    0.45f,
    ColorSetting("inkslash.color", "Ink", "The brush's ink.", ColorSetting.Mode.STATIC, INK, 0xFF2A2440.toInt(), 1.0),
) {
    init {
        signature(color, INK)
    }

    @JvmField
    val sealColor: ColorSetting = setting(
        ColorSetting("inkslash.seal", "Seal", "The seal stamp's red (critical hits).", ColorSetting.Mode.STATIC, SEAL_RED, 0xFFE0563A.toInt(), 1.0).secondary(),
    ).also { signature(it, SEAL_RED) }

    @JvmField
    val stroke: ModeSetting<Shape> =
        setting(ModeSetting("inkslash.stroke", "Stroke", "The stroke's shape.", Shape::class.java, Shape.STRAIGHT).style(ModeSetting.Style.CHIPS))

    @JvmField
    val brushWidth: SliderSetting = look(
        setting(SliderSetting("inkslash.width", "Brush Width", "How wide the brush is at its heaviest.", 0.05, 0.4, 0.16, 0.01).unit(" blocks")),
    )

    @JvmField
    val dryness: SliderSetting =
        setting(SliderSetting("inkslash.dryness", "Dryness", "How soon the brush runs dry into bristle streaks.", 0.0, 100.0, 50.0, 5.0).unit("%"))

    @JvmField
    val splatter: SliderSetting = look(
        setting(SliderSetting("inkslash.splatter", "Splatter", "Ink droplets flung off the stroke's end, and splatters.", 0.0, 100.0, 50.0, 5.0).unit("%")),
    )

    @JvmField
    val seal: BooleanSetting = setting(BooleanSetting("inkslash.sealOn", "Seal on Crits", "A red seal stamps where a critical hit's strokes cross.", true))

    @JvmField
    val sealDesign: ModeSetting<Ink.SealDesign> = setting(
        ModeSetting("inkslash.sealDesign", "Seal Design", "The seal's design.", Ink.SealDesign::class.java, Ink.SealDesign.SUN)
            .style(ModeSetting.Style.CHIPS).visibleWhen(BooleanSupplier { seal.get() }),
    )

    private val style = Strokes.Style()
    private val plane = Basis()
    private val point = DoubleArray(3)
    private val pool = ArrayDeque<State>()

    override fun finish(fx: HitFx) {
        val s = fx.data
        if (s is State && pool.size < POOL) {
            pool.push(s)
        }
        fx.data = null
    }

    override fun start(fx: HitFx) {
        val s = pool.poll() ?: State()
        s.thrown.fill(false)
        val amount = splatter.getFloat() / 100.0f
        s.drops = if (fx.lod) 0 else min(MAX_DROPS, Math.round(amount * 12.0f * fx.density * (if (fx.crit) 1.5f else 1.0f)))
        s.splats = if (fx.lod) 0 else min(MAX_SPLATS, Math.round(amount * 4.0f))
        for (i in 0 until s.drops) {
            val late = fx.crit && i % 2 == 1
            s.at[i] = PAINT * (0.85f + 0.25f * hash(fx.seed + i, 3)) + (if (late) SECOND else 0.0f)
            s.size[i] = 0.018f + 0.032f * hash(fx.seed + i, 5) * hash(fx.seed + i, 7) * 1.6f
        }
        fx.data = s
    }

    override fun passes(fx: HitFx): Int = if (fx.night > 0.01f) FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit() else FxPass.TRANSLUCENT.bit()

    private fun frame(fx: HitFx, k: Int) {
        val b = fx.basis
        var ux = fx.hit.swipeX
        var uy = fx.hit.swipeY
        var uz = fx.hit.swipeZ
        if (k == 1) {
            val c = cos(CROSS)
            val s = sin(CROSS)
            val vx = b.fy * uz - b.fz * uy
            val vy = b.fz * ux - b.fx * uz
            val vz = b.fx * uy - b.fy * ux
            ux = ux * c + vx * s
            uy = uy * c + vy * s
            uz = uz * c + vz * s
        }
        plane.rx = ux
        plane.ry = uy
        plane.rz = uz
        var cx = uy * b.fz - uz * b.fy
        var cy = uz * b.fx - ux * b.fz
        var cz = ux * b.fy - uy * b.fx
        var cl = sqrt(cx * cx + cy * cy + cz * cz)
        if (cl < 1.0E-9) {
            cx = b.ux
            cy = b.uy
            cz = b.uz
            cl = 1.0
        }
        plane.ux = cx / cl
        plane.uy = cy / cl
        plane.uz = cz / cl
        plane.fx = b.fx
        plane.fy = b.fy
        plane.fz = b.fz
    }

    private fun length(fx: HitFx, k: Int): Double = 1.7 * scale(fx) * (if (k == 1) 0.85 else 1.0)

    private fun path(fx: HitFx, k: Int, s: Double) {
        val len = length(fx, k)
        val ox = fx.ix() - fx.basis.fx * 0.12
        val oy = fx.iy() - fx.basis.fy * 0.12
        val oz = fx.iz() - fx.basis.fz * 0.12
        val along: Double
        val across: Double
        when (stroke.get()) {
            Shape.CURVED -> {
                along = (s - 0.5) * len
                across = (0.16 * sin(PI * s) - 0.06) * len
            }
            Shape.HOOKED -> {
                val straight = 0.74 * len
                val rho = (len - straight) / (TWO_PI / 3)
                val at = s * len
                val start = -0.6 * straight
                if (at <= straight) {
                    along = start + at
                    across = 0.02 * len * sin(PI * at / straight)
                } else {
                    val th = (at - straight) / rho
                    along = start + straight + rho * sin(th)
                    across = -rho + rho * cos(th)
                }
            }
            else -> {
                along = (s - 0.5) * len
                across = 0.035 * len * sin(PI * s)
            }
        }
        point[0] = ox + plane.rx * along + plane.ux * across
        point[1] = oy + plane.ry * along + plane.uy * across
        point[2] = oz + plane.rz * along + plane.uz * across
    }

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State?
        val p = fx.progress()
        val opacity = fx.alpha()
        if (s == null || opacity <= 0.003f) {
            return
        }
        val strokes = if (fx.crit) 2 else 1
        if (pass == FxPass.GLOW) {
            nightLight(fx, f, p, opacity, strokes)
            return
        }
        val cam = Vfx.camera()
        val ink = ColorUtil.shade(color.getColor(0.5f), fx.light)
        val d = diffused(p)
        for (k in 0 until strokes) {
            val painted = painted(p, k)
            if (painted <= 0.0f) {
                continue
            }
            frame(fx, k)
            brush(fx, f, cam, k, opacity, painted, d)
            splats(fx, f, cam, s, k, opacity, painted, d, ink)
        }
        if (fx.crit && seal.get()) {
            stamp(fx, f, p, opacity, d)
        }
        drops(fx, f, cam, s, p, opacity, d, ink)
    }

    private fun brush(fx: HitFx, f: FxFrame, cam: Camera, k: Int, opacity: Float, painted: Float, d: Float) {
        for (i in 0 until POINTS) {
            path(fx, k, i / (POINTS - 1.0))
            Strokes.X[i] = f.rx(point[0])
            Strokes.Y[i] = f.ry(point[1])
            Strokes.Z[i] = f.rz(point[2])
        }
        Strokes.wobble(POINTS, 0.012 * length(fx, k), fx.seed + k * 31, plane.fx, plane.fy, plane.fz)
        for (i in 0 until POINTS) {
            val x = Strokes.X[i]
            val y = Strokes.Y[i]
            val z = Strokes.Z[i]
            Strokes.A[i] = fx.keep.cover(x, y, z) * NearCamera.dark(cam, x, y, z, 1.0f)
        }
        style.reset()
        style.tool = Strokes.Tool.BRUSH
        style.color = color.getColor(0.5f)
        style.width = brushWidth.getFloat() * scale(fx) * (if (fx.crit) 1.1 else 1.0) * (if (k == 1) 0.85 else 1.0)
        style.alpha = opacity
        style.progress = painted
        style.heavyStart = 0.5f
        style.dryness = dryness.getFloat() / 100.0f
        style.thinEnd = 0.45f + 0.3f * style.dryness
        style.diffuse = d
        style.light = fx.light
        style.flat = true
        style.normalX = plane.fx
        style.normalY = plane.fy
        style.normalZ = plane.fz
        style.pointAlpha = true
        Strokes.draw(POINTS, style)
    }

    private fun splats(fx: HitFx, f: FxFrame, cam: Camera, s: State, k: Int, opacity: Float, painted: Float, d: Float, ink: Int) {
        if (s.splats == 0 || k == 1) {
            return
        }
        val tex = Ink.splats()
        val w = brushWidth.getFloat() * scale(fx)
        val fade = 1.0f - Easing.smoothstep(0.0f, 0.8f, d)
        for (i in 0 until s.splats) {
            val at = if (i == 0) 0.03 else 0.12 + 0.5 * hash(fx.seed + i, 9)
            val show = Easing.smoothstep(0.0f, 0.08f, (painted - at).toFloat())
            if (show <= 0.0f) {
                continue
            }
            path(fx, k, at)
            val side = (if (hash(fx.seed + i, 11) < 0.5) -1.0 else 1.0) * w * (0.7 + 0.8 * hash(fx.seed + i, 13))
            val x = f.rx(point[0] + plane.ux * side)
            val y = f.ry(point[1] + plane.uy * side)
            val z = f.rz(point[2] + plane.uz * side)
            val size = scale(fx) * (0.06 + 0.07 * hash(fx.seed + i, 15)) * (0.6 + 0.4 * show)
            val a = NearCamera.dark(cam, x, y, z, opacity * fade * 0.9f * show * fx.keep.cover(x, y, z))
            Ink.quad(
                tex, i % 4, 4, x, y, z, plane.rx, plane.ry, plane.rz, plane.ux, plane.uy, plane.uz, size, size,
                (hash(fx.seed + i, 17) * PI * 2.0).toFloat(), alpha(ink, a),
            )
        }
    }

    private fun stamp(fx: HitFx, f: FxFrame, p: Float, opacity: Float, d: Float) {
        val t = (p - SEAL) / SQUASH
        if (t <= 0.0f) {
            return
        }
        frame(fx, 0)
        val e = Easing.outBack(Easing.clamp01(t), 2.0f)
        val sx = 1.0 + 0.25 * (1.0 - e)
        val sy = 1.0 - 0.2 * (1.0 - e)
        val size = 0.3 * scale(fx)
        val x = f.rx(fx.ix() - fx.basis.fx * 0.14)
        val y = f.ry(fx.iy() - fx.basis.fy * 0.14)
        val z = f.rz(fx.iz() - fx.basis.fz * 0.14)
        val a = opacity * Easing.clamp01(t * 3.0f) * (1.0f - Easing.smoothstep(0.0f, 0.8f, d))
        val col = alpha(ColorUtil.shade(sealColor.getColor(0.5f), fx.light), a)
        val b = fx.basis
        Ink.quad(Ink.seals(), sealDesign.get().ordinal, 4, x, y, z, b.rx, b.ry, b.rz, b.ux, b.uy, b.uz, size * sx, size * sy, 0.06f, col)
    }

    private fun drops(fx: HitFx, f: FxFrame, cam: Camera, s: State, p: Float, opacity: Float, d: Float, ink: Int) {
        if (s.drops == 0) {
            return
        }
        val tex = Ink.drops()
        val fade = 1.0f - Easing.smoothstep(0.1f, 0.9f, d)
        for (i in 0 until s.drops) {
            if (p < s.at[i]) {
                continue
            }
            if (!s.thrown[i]) {
                throwDrop(fx, s, i)
            }
            val t = ((p - s.at[i]) * fx.life).toDouble()
            val x = f.rx(s.x[i] + s.vx[i] * t)
            val y = f.ry(s.y[i] + s.vy[i] * t - 0.5 * GRAVITY * t * t)
            val z = f.rz(s.z[i] + s.vz[i] * t)
            val vx = s.vx[i]
            val vy = s.vy[i] - GRAVITY * t
            val vz = s.vz[i]
            val sx = vx * cam.rightX + vy * cam.rightY + vz * cam.rightZ
            val sy = vx * cam.upX + vy * cam.upY + vz * cam.upZ
            val speed = sqrt(sx * sx + sy * sy)
            val r = s.size[i] * scale(fx)
            val a = NearCamera.dark(cam, x, y, z, opacity * fade * fx.keep.cover(x, y, z))
            Vfx.sprite(tex, x, y, z, r * (1.0 + min(1.6, speed * 0.25)), r * 0.62, atan2(sy, sx).toFloat(), 0.5f, 0.0f, 1.0f, 1.0f, alpha(ink, a))
        }
    }

    private fun throwDrop(fx: HitFx, s: State, i: Int) {
        s.thrown[i] = true
        val k = if (fx.crit && i % 2 == 1) 1 else 0
        frame(fx, k)
        path(fx, k, 0.97)
        val ex = point[0]
        val ey = point[1]
        val ez = point[2]
        path(fx, k, 1.0)
        var tx = point[0] - ex
        var ty = point[1] - ey
        var tz = point[2] - ez
        val tl = sqrt(tx * tx + ty * ty + tz * tz) + 1.0E-9
        tx /= tl
        ty /= tl
        tz /= tl
        val speed = 2.0 + 2.2 * hash(fx.seed + i, 19)
        val spread = (hash(fx.seed + i, 23) - 0.5) * 1.6
        val away = 1.0 + 1.2 * hash(fx.seed + i, 29)
        val b = fx.basis
        s.x[i] = point[0]
        s.y[i] = point[1]
        s.z[i] = point[2]
        s.vx[i] = tx * speed + plane.ux * spread + b.fx * away
        s.vy[i] = ty * speed + plane.uy * spread + b.fy * away + 0.6
        s.vz[i] = tz * speed + plane.uz * spread + b.fz * away
    }

    private fun nightLight(fx: HitFx, f: FxFrame, p: Float, opacity: Float, strokes: Int) {
        val a = opacity * fx.night * 0.12f * (1.0f - diffused(p))
        if (a <= 0.003f) {
            return
        }
        val size = (brushWidth.getFloat() * scale(fx) * 3.2).toFloat().toDouble()
        for (k in 0 until strokes) {
            val painted = painted(p, k)
            if (painted <= 0.0f) {
                continue
            }
            frame(fx, k)
            for (i in 0 until GLOWS) {
                path(fx, k, (painted * i).toDouble() / (GLOWS - 1.0))
                Vfx.sprite(Textures.GLOW, f.rx(point[0]), f.ry(point[1]), f.rz(point[2]), size, 0.0f, alpha(NIGHT, a))
            }
        }
    }

    override fun stateForTest(fx: HitFx): String? {
        val s = fx.data as State?
        val p = fx.progress()
        val flying = if (s == null) 0 else (0 until s.drops).count { p >= s.at[it] }
        return String.format(
            Locale.ROOT,
            "%s, painted %.2f%s, diffused %.2f, droplets %d of %d, splats %d, light %.2f, night %.2f",
            stroke.get().displayName(),
            painted(p, 0),
            if (fx.crit) String.format(Locale.ROOT, " and %.2f", painted(p, 1)) else "",
            diffused(p),
            flying,
            s?.drops ?: 0,
            s?.splats ?: 0,
            fx.light,
            fx.night,
        )
    }

    enum class Shape(private val label: String, private val details: String) : Displayable {
        STRAIGHT("Straight", "One straight cut"),
        CURVED("Curved", "A sweeping arc"),
        HOOKED("Hooked", "A cut that hooks back at its end"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var drops = 0
        val at = FloatArray(MAX_DROPS)
        val size = FloatArray(MAX_DROPS)
        val x = DoubleArray(MAX_DROPS)
        val y = DoubleArray(MAX_DROPS)
        val z = DoubleArray(MAX_DROPS)
        val vx = DoubleArray(MAX_DROPS)
        val vy = DoubleArray(MAX_DROPS)
        val vz = DoubleArray(MAX_DROPS)
        val thrown = BooleanArray(MAX_DROPS)
        var splats = 0
    }

    private companion object {
        private const val POINTS = 40
        private const val GLOWS = 14
        private const val NIGHT = 0xFFC9D4FF.toInt()
        private const val PAINT = 0.17777778f
        private const val HOLD = 0.44444448f
        private const val SECOND = 0.11111112f
        private const val SEAL = 0.2888889f
        private const val SQUASH = 0.15555556f
        private const val MAX_DROPS = 24
        private const val MAX_SPLATS = 4
        private const val POOL = 8
        private const val GRAVITY = 12.0
        private const val INK = 0xFF141414.toInt()
        private const val SEAL_RED = 0xFFC8262F.toInt()
        private val CROSS = Math.toRadians(70.0)

        private fun painted(p: Float, k: Int): Float = Easing.inOutCubic(Easing.clamp01((p - k * SECOND) / PAINT))

        private fun diffused(p: Float): Float = Easing.clamp01((p - HOLD) / (1.0f - HOLD))

        private fun hash(a: Int, b: Int): Float {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toFloat() / 1.6777216E7f
        }
    }
}
