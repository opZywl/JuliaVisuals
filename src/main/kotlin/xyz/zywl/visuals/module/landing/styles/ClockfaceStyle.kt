/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.look.NearCamera
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class ClockfaceStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.CLOCKFACE,
    END,
    1.8f,
    ColorSetting("clockface.color", "Glow", "The numerals' light and the slam's flash.", ColorSetting.Mode.STATIC, WARM, 0xFFFFC25A.toInt(), 1.0),
) {
    init {
        signature(color, WARM)
    }

    @JvmField
    val material: ModeSetting<Material> =
        materialSetting("clockface", Material.BRASS, "What the dial and the gears are made of. Custom takes the Tint, with a finish.")

    @JvmField
    val finish: ModeSetting<Finish> = finishSetting("clockface", Finish.METALLIC, material)

    @JvmField
    val tint: ColorSetting = setting(
        ColorSetting("clockface.tint", "Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, BRASS, 0xFFE8C77A.toInt(), 1.0).secondary(),
    ).also {
        it.visibleWhen<ColorSetting>(BooleanSupplier { material.get() == Material.CUSTOM })
        signature(it, BRASS)
    }

    @JvmField
    val gears: SliderSetting = look(setting(SliderSetting("clockface.gears", "Gears", "How many gears turn round the rim.", 3.0, 8.0, 5.0, 1.0)))

    @JvmField
    val numerals: ModeSetting<Numerals> = setting(
        ModeSetting("clockface.numerals", "Numerals", "What is engraved round the dial.", Numerals::class.java, Numerals.ROMAN).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val handSweep: BooleanSetting = setting(BooleanSetting("clockface.handSweep", "Hand Sweep", "A hand sweeps once round the dial.", true))

    @JvmField
    val size: SliderSetting = look(setting(SliderSetting("clockface.size", "Size", "How big the dial is.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val motion: ModeSetting<Motion> = setting(
        ModeSetting("clockface.motion", "Motion", "Ratchet ticks, or gliding round.", Motion::class.java, Motion.CLOCKWORK).style(ModeSetting.Style.CHIPS),
    )

    override fun passes(fx: LandingFx): Int {
        val solid = if (material.get().translucent(finish.get())) FxPass.TRANSLUCENT.bit() else FxPass.SOLID.bit()
        return solid or FxPass.GLOW.bit()
    }

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.radius = RADIUS * size.getFloat() / 100.0 * fx.size * (if (s.jump) 0.45 else 1.0)
        s.module = s.radius * MODULE
        s.y = fx.y() + 0.02
        s.turn = fx.rand(1) * TWO_PI
        val n = if (s.jump) 0 else gears.getInt() + Math.round(max(0.0f, fx.land.fallScale - 1.0f) * 3.0f)
        s.gears = max(0, min(MAX_GEARS, n))
        s.sweep = 0.6f / max(1.0f, 0.85f + 0.5f * (fx.land.fallScale - 0.85f))
        var angle = s.turn
        var prevR = 0.0
        var prevX = 0.0
        var prevZ = 0.0
        for (k in 0 until s.gears) {
            s.teeth[k] = TEETH[k % TEETH.size]
            s.tip[k] = Clockwork.tipRadius(s.module, s.teeth[k])
            val r = s.radius + s.tip[k] * 0.55
            if (k > 0) {
                val d = Clockwork.meshDistance(s.module, s.teeth[k - 1], s.teeth[k])
                val c = (prevR * prevR + r * r - d * d) / (2.0 * prevR * r)
                angle += acos(max(-1.0, min(1.0, c)))
            }
            s.gx[k] = cos(angle) * r
            s.gz[k] = sin(angle) * r
            if (k > 0) {
                s.towards[k] = Clockwork.angleOf(0.0, 1.0, 0.0, prevX - s.gx[k], 0.0, prevZ - s.gz[k])
            }
            prevR = r
            prevX = s.gx[k]
            prevZ = s.gz[k]
        }
        fx.data = s
    }

    private fun hand(fx: LandingFx, s: State): Double {
        val t = fx.styleTime()
        val smooth = motion.get() == Motion.SMOOTH
        if (s.jump) {
            val k = Easing.clamp01((t - JUMP_SLAM) / (JUMP_TICK - JUMP_SLAM)).toDouble()
            return Clockwork.ratchet(k, 1.0, HOUR, smooth)
        }
        val k = Easing.clamp01((t - SLAM) / s.sweep).toDouble()
        return min(TWO_PI, Clockwork.ratchet(k * 12.0, 1.0, HOUR, smooth))
    }

    private fun driver(fx: LandingFx, s: State): Double {
        val t = max(0.0f, fx.styleTime() - 0.06f)
        if (motion.get() == Motion.SMOOTH) {
            return 5.0 * t - 1.2 * t * t
        }
        return Clockwork.ratchet(t.toDouble(), 0.1, TWO_PI / s.teeth[0] * 1.5, false)
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val cam = Vfx.camera()
        val cx = f.rx(fx.x())
        val cy = f.ry(s.y)
        val cz = f.rz(fx.z())
        val opacity = fx.alpha() * NearCamera.fade(cam, cx, cy + 0.3, cz)
        if (pass == FxPass.GLOW) {
            glow(fx, s, cx, cy, cz, opacity)
            return
        }
        val custom = material.get() == Material.CUSTOM
        val col = if (custom) tint.getColor(0.5f) else WHITE
        val metal = ColorUtil.withAlpha(col, opacity * (if (custom) (col ushr 24) / 255.0f else 1.0f))
        val settle = 1.0 - Easing.outCubic(slam(fx, s))
        val grow = 1.0 + 0.3 * settle
        val drop = settle * 0.5
        val r = s.radius * grow
        MeshBatch.begin(material.get(), finish.get(), fx.light, RIM, WHITE, true, pass == FxPass.SOLID)
        dial(fx, s, cx, cy + drop, cz, r, metal)
        gearsMesh(fx, s, cx, cy + drop, cz, metal, grow)
        MeshBatch.end()
        engraving(fx, s, cx, cy + drop, cz, r, opacity)
        dust(fx, s)
    }

    private fun dial(fx: LandingFx, s: State, cx: Double, cy: Double, cz: Double, r: Double, metal: Int) {
        Clockwork.across(0.0, 1.0, 0.0, E)
        val ex = E[0]
        val ey = E[1]
        val ez = E[2]
        val fx2 = E[3]
        val fy2 = E[4]
        val fz2 = E[5]
        val t = r * 0.07
        val f0 = folded(fx, s, 0)
        val f1 = folded(fx, s, 1)
        val f2 = folded(fx, s, 2)
        if (f0 < 1.0f) {
            ringPart(cx, cy + t * 0.5, cz, r * 0.86, r, t, f0, s.turn, metal, 0.1f, ex, ey, ez, fx2, fy2, fz2)
        }
        if (f1 < 1.0f) {
            ringPart(cx, cy + t * 0.2, cz, r * 0.05, r * 0.88, t * 0.4, f1, s.turn + 2.1, metal, 0.05f, ex, ey, ez, fx2, fy2, fz2)
        }
        if (f2 < 1.0f) {
            ringPart(cx, cy + t * 0.55, cz, r * 0.38, r * 0.46, t * 0.6, f2, s.turn + 4.2, metal, 0.12f, ex, ey, ez, fx2, fy2, fz2)
        }
        if (handSweep.get() && f1 < 0.5f) {
            val a = s.turn + hand(fx, s)
            val sink = f1 * t * 4.0
            Clockwork.hand(cx, cy + t * 0.6 - sink, cz, 0.0, 1.0, 0.0, cos(a), 0.0, sin(a), r * 0.72, r * 0.12, r * 0.03, metal, 0.3f)
        }
    }

    private fun gearsMesh(fx: LandingFx, s: State, cx: Double, cy: Double, cz: Double, metal: Int, grow: Double) {
        if (s.gears == 0) {
            return
        }
        val roll = rolled(fx)
        val col = ColorUtil.mulAlpha(metal, 1.0f - Easing.smoothstep(0.35f, 1.0f, roll))
        if ((col ushr 24) == 0) {
            return
        }
        val out = Easing.inCubic(roll) * 1.2 * s.radius
        var turn = driver(fx, s)
        for (k in 0 until s.gears) {
            if (k > 0) {
                turn = Clockwork.meshed(turn, s.teeth[k - 1], s.teeth[k], s.towards[k])
            }
            val ox = s.gx[k]
            val oz = s.gz[k]
            val ol = sqrt(ox * ox + oz * oz) + 1.0E-9
            val x = cx + ox * grow + ox / ol * out
            val z = cz + oz * grow + oz / ol * out
            val thick = s.tip[k] * 0.22
            Clockwork.gear(
                x, cy + thick * 0.5 + 0.004, z, 0.0, 1.0, 0.0, s.tip[k] * grow, thick, turn - out / s.tip[k],
                s.teeth[k], if (s.teeth[k] >= 12) 4 else 0, col, 0.2f,
            )
        }
    }

    private fun engraving(fx: LandingFx, s: State, cx: Double, cy: Double, cz: Double, r: Double, opacity: Float) {
        if (folded(fx, s, 1) > 0.02f || numerals.get() == Numerals.NONE) {
            return
        }
        val a = 0.8f * opacity * Easing.clamp01(slam(fx, s) * 2.0f)
        if (a <= 0.003f) {
            return
        }
        val dark = ColorUtil.withAlpha(ENGRAVING, a)
        val lift = r * 0.07 * 0.4 + 0.003
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            Clockwork.ticks(cx, cy, cz, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, lift, 0.0, r * 0.72, r * 0.18, s.turn, dark, null)
            if (numerals.get() == Numerals.ROMAN) {
                Clockwork.glyphs(cx, cy, cz, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, lift, 0.0, r * 0.56, r * 0.2, s.turn, HOUR, 1, true, dark, null)
            }
        } finally {
            RenderState.decal(false)
            RenderState.translucent(true)
        }
    }

    private fun dust(fx: LandingFx, s: State) {
        if (s.dusted || fx.lod || slam(fx, s) < 1.0f) {
            return
        }
        s.dusted = true
        val n = fx.count(if (s.jump) 5.0f else 12.0f)
        val r = s.radius * 1.02
        for (i in 0 until n) {
            val ang = TWO_PI * i / n + fx.rand(70 + i) * 0.5
            val v = 0.6f + fx.rand(90 + i) * 0.6f
            fx.particles.spawn(
                8, fx.x() + cos(ang) * r, fx.y() + 0.05, fx.z() + sin(ang) * r,
                cos(ang).toFloat() * v, 0.2f + fx.rand(110 + i) * 0.25f, sin(ang).toFloat() * v, fx.seconds(0.7f), 0.28f * fx.size,
            ).end(0.6f).drag(2.4f).color(ColorUtil.lerp(fx.land.blockColor, DUST, 0.5f)).alpha(0.5f * fx.alpha()).wind(DUST_WIND)
        }
    }

    private fun glow(fx: LandingFx, s: State, cx: Double, cy: Double, cz: Double, opacity: Float) {
        val warm = color.getColor(0.5f)
        val t = fx.styleTime()
        val flash = exp(-abs(t - (if (s.jump) JUMP_SLAM else SLAM)) * 16.0).toFloat() * Easing.clamp01(slam(fx, s) * 3.0f)
        if (flash > 0.01f) {
            Vfx.sprite(Textures.GLOW, cx, cy + 0.1, cz, s.radius * 3.0, 0.0f, alpha(warm, 0.35f * flash * opacity))
        }
        if (folded(fx, s, 1) > 0.02f) {
            return
        }
        val r = s.radius
        val swept = hand(fx, s)
        if (numerals.get() != Numerals.NONE) {
            val done = (swept / TWO_PI).toFloat()
            for (h in 0 until 12) {
                val passed = done * 12.0f - h
                val k = if (passed < 0.0f) 0.0f else exp(-passed * 0.5).toFloat()
                if (k <= 0.02f) {
                    continue
                }
                val ha = s.turn + TWO_PI * h / 12.0
                val x = cx + cos(ha) * r * 0.56
                val z = cz + sin(ha) * r * 0.56
                Vfx.sprite(Textures.GLOW, x, cy + 0.03, z, r * 0.3, 0.0f, alpha(warm, 0.45f * k * opacity))
            }
        }
        if (handSweep.get()) {
            val a = s.turn + swept
            val x = cx + cos(a) * r * 0.7
            val z = cz + sin(a) * r * 0.7
            Vfx.sprite(Textures.GLOW, x, cy + 0.05, z, r * 0.22, 0.0f, alpha(warm, 0.5f * opacity))
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.styleTime()
        val phase = if (s.jump) {
            when {
                t < JUMP_SLAM -> "slamming down"
                t < JUMP_TICK -> "one tick"
                t < JUMP_FOLDED -> "folding away"
                else -> "gone"
            }
        } else {
            when {
                t < SLAM -> "slamming down"
                t < SLAM + s.sweep -> "the hand sweeping"
                t < SWEPT -> "ticking"
                t < FOLDED -> "the rings folding away"
                t < END -> "the gears rolling away"
                else -> "gone"
            }
        }
        return String.format(
            Locale.ROOT,
            "%s; dial %.2f, %d gears, hand at %.0f deg (%s, a turn in %.2f s), %s, %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            s.radius * 2.0,
            s.gears,
            Math.toDegrees(hand(fx, s)),
            motion.get().displayName(),
            s.sweep,
            numerals.get().displayName(),
            material.get().displayName(),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Numerals(private val label: String, private val details: String) : Displayable {
        ROMAN("Roman", "I to XII round the dial"),
        TICKS("Ticks", "Tick marks only"),
        NONE("None", "A plain dial"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class Motion(private val label: String, private val details: String) : Displayable {
        CLOCKWORK("Clockwork", "In ratchet ticks"),
        SMOOTH("Smooth", "Gliding round"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var jump = false
        var dusted = false
        var radius = 0.0
        var module = 0.0
        var y = 0.0
        var turn = 0.0
        var gears = 0
        val gx = DoubleArray(MAX_GEARS)
        val gz = DoubleArray(MAX_GEARS)
        val tip = DoubleArray(MAX_GEARS)
        val towards = DoubleArray(MAX_GEARS)
        val teeth = IntArray(MAX_GEARS)
        var sweep = 0.0f
    }

    private companion object {
        private const val SLAM = 0.12f
        private const val SWEPT = 0.72f
        private const val FOLDED = 1.12f
        private const val END = 1.42f
        private const val JUMP_SLAM = 0.08f
        private const val JUMP_TICK = 0.22f
        private const val JUMP_FOLDED = 0.5f
        private const val MAX_GEARS = 8
        private const val RADIUS = 0.95
        private const val MODULE = 0.034
        private const val HOUR = PI / 6.0
        private const val RIM = 0.16f
        private const val ENGRAVING = 0xFF1A140C.toInt()
        private const val DUST_WIND = 0.3f
        private const val WARM = 0xFFFFE7A3.toInt()
        private const val BRASS = 0xFFC9A34E.toInt()
        private const val DUST = 0xFFB8A888.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val TEETH = intArrayOf(12, 8, 14, 9, 16, 10, 12, 8)
        private val E = DoubleArray(6)

        private fun slam(fx: LandingFx, s: State): Float = Easing.clamp01(fx.styleTime() / (if (s.jump) JUMP_SLAM else SLAM))

        private fun folded(fx: LandingFx, s: State, k: Int): Float {
            val from = (if (s.jump) JUMP_TICK else SWEPT) + k * 0.1f
            val len = if (s.jump) 0.15f else 0.22f
            return Easing.inCubic(Easing.clamp01((fx.styleTime() - from) / len))
        }

        private fun rolled(fx: LandingFx): Float = Easing.clamp01((fx.styleTime() - FOLDED) / (END - FOLDED))

        private fun ringPart(
            cx: Double, cy: Double, cz: Double, inner: Double, outer: Double, t: Double, fold: Float, axis: Double, col: Int, glint: Float,
            ex: Double, ey: Double, ez: Double, fx: Double, fy: Double, fz: Double,
        ) {
            if (fold <= 0.0f) {
                Clockwork.ring(cx, cy, cz, 0.0, 1.0, 0.0, ex, ey, ez, fx, fy, fz, inner, outer, t, 48, col, glint)
                return
            }
            val tip = fold * 0.5
            val sn = sin(tip)
            val ax = -sin(axis) * sn
            val ay = cos(tip)
            val az = cos(axis) * sn
            Clockwork.across(ax, ay, az, E)
            val sink = fold * (outer * 0.6 + t)
            Clockwork.ring(cx, cy - sink, cz, ax, ay, az, E[0], E[1], E[2], E[3], E[4], E[5], inner, outer, t, 48, col, glint)
        }
    }
}
