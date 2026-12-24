/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Ink
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class InkBlotStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.INK_BLOT,
    1.4f,
    2.6f,
    ColorSetting("inkblot.color", "Ink", "The ink.", ColorSetting.Mode.STATIC, INK, 0xFF2B2B3A.toInt(), 1.0),
) {
    init {
        signature(color, INK)
    }

    @JvmField
    val seal: ColorSetting = setting(
        ColorSetting("inkblot.seal", "Seal", "The seal stamped beside the blot.", ColorSetting.Mode.STATIC, SEAL_RED, 0xFFE04A3F.toInt(), 1.0).secondary(),
    ).also { signature(it, SEAL_RED) }

    @JvmField
    val blotSize: SliderSetting = look(setting(SliderSetting("inkblot.blotSize", "Blot Size", "How big the blot is.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val splatter: SliderSetting =
        look(setting(SliderSetting("inkblot.splatter", "Splatter", "How far the rays reach and how many droplets fly.", 0.0, 100.0, 60.0, 5.0).unit("%")))

    @JvmField
    val sealOn: BooleanSetting = setting(BooleanSetting("inkblot.sealOn", "Seal", "A red seal stamps beside the blot.", true))

    @JvmField
    val sealDesign: ModeSetting<Ink.SealDesign> = setting(
        ModeSetting("inkblot.sealDesign", "Seal Design", "The crest cut into the seal.", Ink.SealDesign::class.java, Ink.SealDesign.SUN)
            .style(ModeSetting.Style.CHIPS).visibleWhen(BooleanSupplier { sealOn.get() }),
    )

    @JvmField
    val enso: BooleanSetting = setting(
        BooleanSetting("inkblot.enso", "Enso Ring", "A brush circle painted round the blot.", false).keywords("enso", "ensō", "circle", "brush ring"),
    )

    @JvmField
    val soakSpeed: SliderSetting =
        setting(SliderSetting("inkblot.soakSpeed", "Soak Speed", "How fast the ink soaks into the ground.", 50.0, 200.0, 100.0, 5.0).unit("%"))

    private val brush = Strokes.Style()

    override fun baseSeconds(): Float = SOAK + SOAK_TIME / max(0.5f, soakSpeed.getFloat() / 100.0f)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit() or (if (fx.night > 0.01f) FxPass.GLOW.bit() else 0)

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        val k = splatter.getFloat() / 100.0f
        s.half = BLOT_HALF * blotSize.getFloat().toDouble() / 100.0 * fx.size.toDouble() * (if (s.jump) 0.55 else 1.0)
        s.rot = fx.rand(1).toDouble() * TWO_PI
        s.blotCell = if (fx.rand(2) < 0.5f) 0 else 1
        s.rayCell = 2 + (if (fx.rand(3) < 0.5f) 0 else 1)
        s.soak = max(0.5f, soakSpeed.getFloat() / 100.0f)
        val yaw = Math.toRadians(fx.land.yaw.toDouble())
        val fwdX = -sin(yaw)
        val fwdZ = cos(yaw)
        if (s.jump) {
            val n = min(MAX_DROPS, 3 + Math.round(4.0f * k * fx.density))
            for (i in 0 until n) {
                val back = s.half * (1.3 + 0.9 * i.toDouble() / max(1, n - 1).toDouble()) + 0.1 * fx.rand(40 + i).toDouble()
                val side = fx.srand(60 + i).toDouble() * s.half * 0.35
                s.dx[i] = -fwdX * back - fwdZ * side
                s.dz[i] = -fwdZ * back + fwdX * side
                s.dsize[i] = s.half * (0.32 - 0.16 * i.toDouble() / max(1, n - 1).toDouble()) * (0.8 + 0.4 * fx.rand(80 + i).toDouble())
                s.dturn[i] = atan2(-fwdZ, -fwdX)
                s.tail[i] = true
                s.dat[i] = BLOT + BLOT * i.toFloat() / max(1, n - 1).toFloat()
            }
            s.drops = n
        } else {
            val n = min(MAX_DROPS, Math.round((6.0f + 14.0f * k) * fx.density * (if (fx.lod) 0.5f else 1.0f)))
            for (i in 0 until n) {
                val ang = TWO_PI * (i.toDouble() + 0.6 * fx.rand(100 + i).toDouble()) / max(1, n).toDouble()
                val r = s.half * (1.05 + (0.5 + 0.8 * k.toDouble()) * fx.rand(140 + i).toDouble())
                s.dx[i] = cos(ang) * r
                s.dz[i] = sin(ang) * r
                s.dsize[i] = s.half * (0.07 + 0.11 * fx.rand(180 + i).toDouble()) * (1.25 - 0.4 * (r / s.half - 1.0))
                s.dturn[i] = ang
                s.tail[i] = fx.rand(220 + i) < 0.55f
                s.dat[i] = BLOT + 0.19999999f * ((r / s.half - 1.0) / (0.5 + 0.8 * k.toDouble() + 0.001)).toFloat() * 0.9f
            }
            s.drops = n
            if (fx.land.fallHeight >= 4.0f && !fx.lod) {
                val m = min(MAX_FLUNG, 3 + Math.round(fx.land.fallScale * 3.0f))
                var i2 = 0
                while (i2 < m && s.drops < MAX_DROPS) {
                    val ang = fx.rand(300 + i2).toDouble() * TWO_PI
                    val reach = s.half * (1.8 + 1.4 * fx.rand(320 + i2).toDouble())
                    val up = 2.4f + fx.rand(340 + i2) * 1.4f
                    val flight = up * 2.0f / 14.0f
                    s.fvx[i2] = cos(ang) * reach / flight.toDouble()
                    s.fvz[i2] = sin(ang) * reach / flight.toDouble()
                    s.fvy[i2] = up.toDouble()
                    s.fland[i2] = 0.04f + flight
                    val d = s.drops++
                    s.dx[d] = cos(ang) * reach
                    s.dz[d] = sin(ang) * reach
                    s.dsize[d] = s.half * (0.1 + 0.06 * fx.rand(360 + i2).toDouble())
                    s.dturn[d] = ang
                    s.tail[d] = true
                    s.dat[d] = s.fland[i2]
                    i2++
                }
                s.flung = m
            }
        }
        val rightX = -fwdZ
        val rightZ = fwdX
        val out = s.half * 1.15
        s.sx = rightX * out + fwdX * s.half * 0.25
        s.sz = rightZ * out + fwdZ * s.half * 0.25
        s.shalf = 0.21 * sqrt(fx.size.toDouble())
        s.sturn = yaw + 0.25 * fx.srand(5).toDouble()
        fx.data = s
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        if (pass == FxPass.GLOW) {
            night(fx, f, s)
            return
        }
        val cam = Vfx.camera()
        val t = fx.styleTime()
        val soak = soaked(fx, s)
        val ink = ColorUtil.shade(color.getColor(0.5f), max(0.4f, fx.light)) or OPAQUE
        val cx = f.rx(fx.x())
        val cy = f.ry(fx.y())
        val cz = f.rz(fx.z())
        val opacity = NearCamera.dark(cam, cx, cy, cz, fx.alpha())
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            val spread = 1.0 + 0.08 * soak.toDouble()
            val grow = Easing.outCubic(Easing.clamp01(t / BLOT))
            if (grow > 0.0f) {
                val half = s.half * (0.35 + 0.65 * grow.toDouble()) * spread
                if (!s.jump) {
                    decal(
                        fx, f, Ink.shapes(), s.rayCell, 6, 0.0, 0.0, half * (1.15 + 0.45 * splatter.getFloat().toDouble() / 100.0), s.rot + 1.3,
                        alpha(ink, opacity * left(soak, 0.1f, 0.65f)),
                    )
                }
                decal(fx, f, Ink.shapes(), s.blotCell, 6, 0.0, 0.0, half, s.rot, alpha(ink, opacity * left(soak, 0.25f, 0.85f)))
                decal(
                    fx, f, Ink.shapes(), s.blotCell, 6, 0.0, 0.0, half * 0.62, s.rot,
                    alpha(ink, opacity * 0.85f * left(soak, 0.45f, 1.0f) * (1.0f - left(soak, 0.25f, 0.85f))),
                )
            }
            drops(fx, f, s, t, soak, ink, opacity)
            if (sealOn.get() && !s.jump) {
                sealDecal(fx, f, s, t, soak, opacity)
            }
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
        if (enso.get() && !s.jump) {
            ring(fx, f, s, t, soak, ink, opacity)
        }
        flung(fx, f, s, t, ink, opacity, cam)
    }

    private fun drops(fx: LandingFx, f: FxFrame, s: State, t: Float, soak: Float, ink: Int, opacity: Float) {
        val a = opacity * left(soak, 0.0f, 0.55f)
        if (a <= 0.003f) {
            return
        }
        val tex = Ink.drops()
        for (i in 0 until s.drops) {
            val land = (t - s.dat[i]) / 0.05f
            if (land <= 0.0f) {
                continue
            }
            val pop = 1.0 + 0.35 * (1.0 - Easing.clamp01(land).toDouble())
            val half = s.dsize[i] * pop * (1.0 + 0.06 * soak.toDouble())
            decal(fx, f, tex, if (s.tail[i]) 1 else 0, 2, s.dx[i], s.dz[i], half, s.dturn[i], alpha(ink, a * Easing.clamp01(land)))
        }
    }

    private fun sealDecal(fx: LandingFx, f: FxFrame, s: State, t: Float, soak: Float, opacity: Float) {
        val pressIn = Easing.clamp01((t - SEAL_FROM) / 0.15f)
        if (pressIn <= 0.0f) {
            return
        }
        val press = 1.0 + 0.4 * (1.0 - Easing.outCubic(pressIn).toDouble())
        val red = ColorUtil.shade(seal.getColor(0.5f), max(0.45f, fx.light)) or OPAQUE
        decal(
            fx, f, Ink.seals(), sealDesign.get().ordinal, 4, s.sx, s.sz, s.shalf * press, s.sturn,
            alpha(red, opacity * Easing.clamp01(pressIn * 2.5f) * left(soak, 0.3f, 0.9f)),
        )
    }

    private fun ring(fx: LandingFx, f: FxFrame, s: State, t: Float, soak: Float, ink: Int, opacity: Float) {
        val drawn = Easing.inOutCubic(Easing.clamp01((t - BLOT) / 0.3f))
        if (drawn <= 0.0f) {
            return
        }
        val r = s.half * 1.45 + 0.1 * fx.size.toDouble()
        val start = s.rot + 2.1
        val n = RING_POINTS
        for (i in 0 until n) {
            val a = start + ENSO_SWEEP * i.toDouble() / (n - 1).toDouble()
            val wobble = 1.0 + 0.04 * sin(a * 3.0 + s.rot) + 0.02 * sin(a * 7.0)
            val x = fx.x() + cos(a) * r * wobble
            val z = fx.z() + sin(a) * r * wobble
            Strokes.X[i] = f.rx(x)
            Strokes.Y[i] = f.ry(Ground.y(fx.ground, x, z) + 0.004)
            Strokes.Z[i] = f.rz(z)
        }
        val b = brush.reset()
        b.tool = Strokes.Tool.BRUSH
        b.color = ink
        b.width = 0.16 * sqrt(fx.size.toDouble())
        b.alpha = opacity * 0.92f
        b.progress = drawn
        b.flat = true
        b.normalX = 0.0
        b.normalY = 1.0
        b.normalZ = 0.0
        b.heavyStart = 1.0f
        b.thinEnd = 0.75f
        b.dryness = 0.6f
        b.diffuse = Easing.smoothstep(0.35f, 1.0f, soak)
        b.light = max(0.4f, fx.light)
        Strokes.draw(n, b)
    }

    private fun flung(fx: LandingFx, f: FxFrame, s: State, t: Float, ink: Int, opacity: Float, cam: Camera) {
        if (s.flung == 0) {
            return
        }
        val tex = Ink.drops()
        RenderState.translucent(false)
        for (i in 0 until s.flung) {
            val age = t - 0.04f
            if (age <= 0.0f || t >= s.fland[i]) {
                continue
            }
            val time = age.toDouble()
            val x = fx.x() + s.fvx[i] * time
            val y = fx.y() + 0.15 + s.fvy[i] * time - 7.0 * time * time
            val z = fx.z() + s.fvz[i] * time
            val vx = s.fvx[i]
            val vy = s.fvy[i] - 14.0 * time
            val vz = s.fvz[i]
            val rx = f.rx(x)
            val ry = f.ry(y)
            val rz = f.rz(z)
            val sxv = vx * cam.rightX + vy * cam.rightY + vz * cam.rightZ
            val syv = vx * cam.upX + vy * cam.upY + vz * cam.upZ
            val turn = atan2(syv, sxv).toFloat()
            val size = s.half * 0.16
            Vfx.sprite(tex, rx, ry, rz, size * 1.2, size * 0.6, turn, 0.5f, 0.0f, 1.0f, 1.0f, alpha(ink, NearCamera.dark(cam, rx, ry, rz, opacity)))
        }
        RenderState.translucent(true)
    }

    private fun night(fx: LandingFx, f: FxFrame, s: State) {
        val k = fx.night * fx.alpha() * left(soaked(fx, s), 0.2f, 0.85f) * Easing.clamp01(fx.styleTime() / BLOT)
        if (k <= 0.01f) {
            return
        }
        RenderState.decal(true)
        decal(fx, f, Ink.shapes(), s.blotCell, 6, 0.0, 0.0, s.half * 1.08, s.rot, alpha(NIGHT_RIM, 0.16f * k))
        RenderState.decal(false)
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val soak = soaked(fx, s)
        val phase = when {
            t < BLOT -> "splashing"
            t < SEAL_FROM -> "droplets landing"
            t < SEAL -> "stamping the seal"
            soak < 1.0f -> "soaking in"
            else -> "gone"
        }
        var landed = 0
        for (i in 0 until s.drops) {
            landed += if (t >= s.dat[i]) 1 else 0
        }
        return String.format(
            Locale.ROOT,
            "%s; blot %.2f, %d of %d droplets down (%d flung first)%s; seal %s; enso %s; soak %.2f (x%.2f); fall %.1f (x%.2f); %s, light %.2f, night %.2f",
            phase,
            s.half * 2.0,
            landed,
            s.drops,
            s.flung,
            if (s.jump) ", a jump's trail" else "",
            if (sealOn.get() && !s.jump) sealDesign.get().displayName() else "off",
            if (enso.get()) "on" else "off",
            soak,
            s.soak,
            fx.land.fallHeight,
            fx.land.fallScale,
            if (fx.lod) "far" else "near",
            fx.light,
            fx.night,
        )
    }

    private class State {
        var half = 0.0
        var rot = 0.0
        var blotCell = 0
        var rayCell = 0
        var drops = 0
        val dx = DoubleArray(MAX_DROPS)
        val dz = DoubleArray(MAX_DROPS)
        val dsize = DoubleArray(MAX_DROPS)
        val dturn = DoubleArray(MAX_DROPS)
        val tail = BooleanArray(MAX_DROPS)
        val dat = FloatArray(MAX_DROPS)
        var flung = 0
        val fvx = DoubleArray(MAX_FLUNG)
        val fvy = DoubleArray(MAX_FLUNG)
        val fvz = DoubleArray(MAX_FLUNG)
        val fland = FloatArray(MAX_FLUNG)
        var sx = 0.0
        var sz = 0.0
        var shalf = 0.0
        var sturn = 0.0
        var soak = 0.0f
        var jump = false
    }

    private companion object {
        private const val BLOT = 0.12f
        private const val SEAL_FROM = 0.32f
        private const val SEAL = 0.47f
        private const val SOAK = 0.5f
        private const val SOAK_TIME = 0.9f
        private const val MAX_DROPS = 40
        private const val MAX_FLUNG = 8
        private const val RING_POINTS = 64
        private const val BLOT_HALF = 0.74
        private const val ENSO_SWEEP = 5.843362335677016
        private const val NIGHT_RIM = 0xFFD8E2FF.toInt()
        private const val INK = 0xFF141414.toInt()
        private const val SEAL_RED = 0xFFC8262F.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun soaked(fx: LandingFx, s: State): Float = Easing.clamp01((fx.styleTime() - SOAK) / (SOAK_TIME / s.soak))

        private fun left(soak: Float, from: Float, to: Float): Float = 1.0f - Easing.smoothstep(from, to, soak)

        private fun decal(fx: LandingFx, f: FxFrame, tex: Int, cell: Int, cells: Int, ox: Double, oz: Double, half: Double, turn: Double, col: Int) {
            if (col ushr 24 == 0 || half <= 1.0E-4) {
                return
            }
            val u0 = cell.toFloat() / cells.toFloat()
            val u1 = (cell + 1).toFloat() / cells.toFloat()
            Ground.decal(f, fx.ground, tex, u0, 0.0f, u1, 1.0f, fx.x() + ox, fx.z() + oz, half, turn, col, if (half > 0.4) 6 else 2)
        }
    }
}
