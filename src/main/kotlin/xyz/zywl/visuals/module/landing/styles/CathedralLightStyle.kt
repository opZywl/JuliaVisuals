/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.kit.Glass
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
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class CathedralLightStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.CATHEDRAL_LIGHT,
    END,
    2.3f,
    ColorSetting("cathedrallight.color", "Light", "The column of light.", ColorSetting.Mode.STATIC, LIGHT, 0xFFFFD98A.toInt(), 1.0),
) {
    init {
        signature(color, LIGHT)
    }

    @JvmField
    val lead: ColorSetting = setting(
        ColorSetting("cathedrallight.lead", "Lead", "The lead lines' shadows across the light.", ColorSetting.Mode.STATIC, LEAD, 0xFF3A3A44.toInt(), 1.0).secondary(),
    ).also { signature(it, LEAD) }

    @JvmField
    val glassColors: ModeSetting<Glass.GlassColors> = setting(
        ModeSetting(
            "cathedrallight.glassColors",
            "Glass Colors",
            "Cathedral: ruby, sapphire, emerald and gold. Tinted: the three glass colors.",
            Glass.GlassColors::class.java,
            Glass.GlassColors.CATHEDRAL,
        ).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val glass1: ColorSetting

    @JvmField
    val glass2: ColorSetting

    @JvmField
    val glass3: ColorSetting

    init {
        val tinted = BooleanSupplier { glassColors.get() == Glass.GlassColors.TINTED }
        glass1 = setting(
            ColorSetting("cathedrallight.glass1", "Glass 1", "The first glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_1, 0xFF6A8CFF.toInt(), 1.0)
                .secondary().visibleWhen(tinted),
        )
        glass2 = setting(
            ColorSetting("cathedrallight.glass2", "Glass 2", "The second glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_2, 0xFFFF6A7F.toInt(), 1.0)
                .secondary().visibleWhen(tinted),
        )
        glass3 = setting(
            ColorSetting("cathedrallight.glass3", "Glass 3", "The third glass color (Tinted).", ColorSetting.Mode.STATIC, GLASS_3, 0xFFFFE6A0.toInt(), 1.0)
                .secondary().visibleWhen(tinted),
        )
        signature(glass1, GLASS_1)
        signature(glass2, GLASS_2)
        signature(glass3, GLASS_3)
    }

    @JvmField
    val pattern: ModeSetting<Pattern> = setting(
        ModeSetting("cathedrallight.pattern", "Pattern", "The window the light falls through.", Pattern::class.java, Pattern.ROSE).style(ModeSetting.Style.CHIPS),
    )

    @JvmField
    val size: SliderSetting = look(setting(SliderSetting("cathedrallight.size", "Size", "How big the pool of light is.", 50.0, 150.0, 100.0, 5.0).unit("%")))

    @JvmField
    val column: BooleanSetting = setting(BooleanSetting("cathedrallight.column", "Light Column", "A soft column of light rises from the pattern.", true))

    @JvmField
    val motes: BooleanSetting = setting(BooleanSetting("cathedrallight.motes", "Motes", "Dust motes drift slowly up in the light.", true))

    @JvmField
    val brightness: SliderSetting =
        look(setting(SliderSetting("cathedrallight.brightness", "Brightness", "How bright the light is.", 0.0, 100.0, 70.0, 5.0).unit("%")))

    private val pane = Glass.Pane()
    private val tu = DoubleArray(MAX_POINTS)
    private val tv = DoubleArray(MAX_POINTS)
    private val palette = IntArray(4)
    private val center = DoubleArray(2)

    override fun passes(fx: LandingFx): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun start(fx: LandingFx) {
        val s = State()
        s.jump = fx.land.jump
        s.radius = RADIUS * size.getFloat() / 100.0 * fx.size * (if (s.jump) 0.6 else 1.0)
        s.height = COLUMN * sqrt(max(0.6f, fx.land.fallScale).toDouble()) * size.getFloat() / 100.0
        s.bright = brightness.getFloat() / 100.0f * (0.85f + 0.15f * fx.land.fallScale)
        s.yaw = Math.toRadians(fx.land.yaw.toDouble())
        fx.data = s
    }

    private fun pane(fx: LandingFx, f: FxFrame, s: State, lift: Double): Glass.Pane {
        val cy = cos(s.yaw)
        val sy = sin(s.yaw)
        pane.ox = f.rx(fx.x())
        pane.oy = f.ry(fx.y())
        pane.oz = f.rz(fx.z())
        pane.rx = cy
        pane.ry = 0.0
        pane.rz = sy
        pane.ux = -sy
        pane.uy = 0.0
        pane.uz = cy
        pane.nx = 0.0
        pane.ny = 1.0
        pane.nz = 0.0
        pane.scale = s.radius
        pane.offX = 0.0
        pane.offY = 0.0
        pane.offZ = 0.0
        pane.onGround(fx.ground, f.viewX, f.viewY, f.viewZ, lift)
        return pane
    }

    override fun renderPass(fx: LandingFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        val a = fx.alpha() * fade(fx)
        if (a <= 0.003f) {
            return
        }
        if (glassColors.get() == Glass.GlassColors.TINTED) {
            Glass.tinted(glass1.getColor(0.5f), glass2.getColor(0.5f), glass3.getColor(0.5f), palette)
        } else {
            Glass.CATHEDRAL_SET.copyInto(palette, 0, 0, 4)
        }
        val c = cells(pattern.get())
        val turn = fx.styleTime() * TURN
        if (pass == FxPass.TRANSLUCENT) {
            shadows(fx, f, s, c, turn, a)
        } else {
            light(fx, f, s, c, turn, a)
            if (column.get() && !s.jump) {
                column(fx, f, s, a)
            }
            if (motes.get() && !s.jump && !fx.lod) {
                motes(fx, f, s)
            }
        }
    }

    private fun cell(c: Glass.Cells, i: Int, turn: Double, scale: Double): Int {
        val spun = c.turns[i]
        val ct = if (spun) cos(turn) else 1.0
        val st = if (spun) sin(turn) else 0.0
        val cu = c.cu[i] * ct - c.cv[i] * st
        val cv = c.cu[i] * st + c.cv[i] * ct
        center[0] = cu
        center[1] = cv
        return Glass.shard(c, i, if (spun) turn else 0.0, scale, cu, cv, tu, tv)
    }

    private fun grounded(fx: LandingFx, s: State, u: Double, v: Double): Boolean {
        val cy = cos(s.yaw)
        val sy = sin(s.yaw)
        val x = fx.x() + (cy * u - sy * v) * s.radius
        val z = fx.z() + (sy * u + cy * v) * s.radius
        Ground.y(fx.ground, x, z)
        return Ground.lastValid()
    }

    private fun shadows(fx: LandingFx, f: FxFrame, s: State, c: Glass.Cells, turn: Double, a: Float) {
        val shade = ColorUtil.shade(lead.getColor(0.5f), max(0.5f, fx.light)) or OPAQUE
        val k = a * 0.55f * (0.6f + 0.4f * s.bright)
        val p = pane(fx, f, s, 0.008)
        RenderState.decal(true)
        RenderState.translucent(false)
        try {
            val ring = Easing.clamp01((fx.styleTime() - LIT) / 0.1f)
            val sub = if (fx.ground.isFlat()) 1 else SUB
            if (c.stone) {
                ringLead(fx, s, p, 0.0, Glass.BAND_IN, alpha(shade, k * 0.7f * ring))
            }
            for (i in 0 until c.n) {
                val l = lit(fx, c, i)
                if (l <= 0.01f) {
                    continue
                }
                val n = cell(c, i, turn, 1.0)
                if (grounded(fx, s, center[0], center[1])) {
                    lead(p, tu, tv, n, Glass.LEAD * 1.6, alpha(shade, k * l), sub)
                }
            }
            ringLead(fx, s, p, Glass.BAND_IN, Glass.BAND_OUT, alpha(shade, k * ring))
            ringLead(fx, s, p, Glass.FRAME_IN, 1.0, alpha(shade, k * 0.8f * ring))
        } finally {
            RenderState.decal(false)
            p.onGround(null, 0.0, 0.0, 0.0, 0.0)
        }
    }

    private fun light(fx: LandingFx, f: FxFrame, s: State, c: Glass.Cells, turn: Double, a: Float) {
        val k = a * s.bright * 0.85f
        if (k <= 0.003f) {
            return
        }
        val p = pane(fx, f, s, 0.012)
        val sub = if (fx.ground.isFlat()) 1 else SUB
        RenderState.decal(true)
        RenderState.additive()
        try {
            for (i in 0 until c.n) {
                val l = lit(fx, c, i)
                if (l <= 0.01f) {
                    continue
                }
                val n = cell(c, i, turn, INSET)
                if (!grounded(fx, s, center[0], center[1])) {
                    continue
                }
                val base = ColorUtil.shade(palette[c.color[i]], 0.9f + 0.2f * hash(i, 13))
                val flash = (1.0f - l) * 0.6f + 0.15f * (1.0f - Easing.clamp01((fx.styleTime() - LIT * (c.rad[i] / Glass.FRAME_IN).toFloat()) / 0.2f))
                val mid = alpha(ColorUtil.lerp(base, WHITE, 0.3f + flash), k * l)
                val edge = alpha(base, k * l * 0.75f)
                fan(p, tu, tv, n, center[0], center[1], mid, edge, sub)
            }
        } finally {
            RenderState.decal(false)
            p.onGround(null, 0.0, 0.0, 0.0, 0.0)
        }
    }

    private fun ringLead(fx: LandingFx, s: State, p: Glass.Pane, r0: Double, r1: Double, col: Int) {
        if ((col ushr 24) == 0) {
            return
        }
        val rm = (r0 + r1) * 0.5
        for (i in 0 until Glass.RING_SEGS) {
            val c0 = Glass.RING_COS[i]
            val c1 = Glass.RING_COS[i + 1]
            val s0 = Glass.RING_SIN[i]
            val s1 = Glass.RING_SIN[i + 1]
            if (!grounded(fx, s, (c0 + c1) * 0.5 * rm, (s0 + s1) * 0.5 * rm)) {
                continue
            }
            Vfx.quadUV(
                Textures.WHITE,
                p.x(c0 * r0, s0 * r0), p.y(c0 * r0, s0 * r0), p.z(c0 * r0, s0 * r0), 0.5, 0.5, col,
                p.x(c1 * r0, s1 * r0), p.y(c1 * r0, s1 * r0), p.z(c1 * r0, s1 * r0), 0.5, 0.5, col,
                p.x(c1 * r1, s1 * r1), p.y(c1 * r1, s1 * r1), p.z(c1 * r1, s1 * r1), 0.5, 0.5, col,
                p.x(c0 * r1, s0 * r1), p.y(c0 * r1, s0 * r1), p.z(c0 * r1, s0 * r1), 0.5, 0.5, col,
            )
        }
    }

    private fun column(fx: LandingFx, f: FxFrame, s: State, a: Float) {
        val on = Easing.smoothstep(0.12f, 0.35f, fx.styleTime())
        val cam = Vfx.camera()
        val x = f.rx(fx.x())
        val z = f.rz(fx.z())
        val y0 = f.ry(fx.y() + 0.02)
        val y1 = f.ry(fx.y() + s.height)
        val dx = cam.posX - x
        val dz = cam.posZ - z
        val near = Easing.smoothstep(0.7f, 1.8f, sqrt(dx * dx + dz * dz).toFloat())
        val k = a * on * near * s.bright
        if (k <= 0.003f) {
            return
        }
        val light = color.getColor(0.5f) or OPAQUE
        RenderState.additive()
        Glass.shaft(cam, x, y0, z, x, y1, z, s.radius * 1.7, s.radius * 2.1, alpha(light, 0.3f * k))
        Glass.shaft(cam, x, y0, z, x, y1, z, s.radius * 0.9, s.radius * 1.1, alpha(light, 0.42f * k))
    }

    private fun motes(fx: LandingFx, f: FxFrame, s: State) {
        if (fx.styleTime() > FADE_FROM || f.dt <= 0.0f) {
            return
        }
        s.moteDebt += f.dt * 22.0f * min(2.0f, fx.density) * (s.radius / RADIUS).toFloat()
        val light = color.getColor(0.5f) or OPAQUE
        val rise = if (column.get()) 0.75 else 0.25
        while (s.moteDebt >= 1.0f) {
            val i = s.motes
            s.moteDebt -= 1.0f
            s.motes++
            val key = i % 400
            val ang = fx.rand(1000 + key) * TWO_PI
            val d = sqrt(fx.rand(1400 + key).toDouble()) * s.radius * 0.8
            val x = fx.x() + cos(ang) * d
            val z = fx.z() + sin(ang) * d
            val y = fx.y() + 0.1 + fx.rand(1800 + key) * s.height * rise
            val col = if (i % 3 == 0) light else palette[i % 4]
            fx.particles.spawn(
                3, x, y, z,
                (fx.rand(2200 + key) - 0.5f) * 0.08f, 0.12f + fx.rand(2600 + key) * 0.18f, (fx.rand(3000 + key) - 0.5f) * 0.08f,
                fx.seconds(0.9f + fx.rand(3400 + key) * 0.6f), 0.035f + fx.rand(3800 + key) * 0.03f,
            ).end(0.01f).drag(0.6f).color(col).alpha(fx.alpha() * s.bright).flags(2).sway(0.06f, fx.rand(4200 + key)).wind(MOTE_WIND)
        }
    }

    override fun stateForTest(fx: LandingFx): String? {
        val s = fx.data as State? ?: return null
        val c = cells(pattern.get())
        val litCells = (0 until c.n).count { lit(fx, c, it) > 0.5f }
        val t = fx.styleTime()
        val phase = when {
            t < 0.32f -> "lighting up ring by ring"
            t < FADE_FROM -> "holding, turning"
            t < END -> "fading"
            else -> "gone"
        }
        return String.format(
            Locale.ROOT,
            "%s; %s, %d of %d cells lit, radius %.2f, column %s (%.2f high), %d motes, brightness %.2f, %s; fall %.1f (x%.2f)%s; %s, light %.2f",
            phase,
            pattern.get().displayName(),
            litCells,
            c.n,
            s.radius,
            if (column.get() && !s.jump) "on" else "off",
            s.height,
            s.motes,
            s.bright,
            glassColors.get().displayName(),
            fx.land.fallHeight,
            fx.land.fallScale,
            if (s.jump) ", a jump" else "",
            if (fx.lod) "far" else "near",
            fx.light,
        )
    }

    enum class Pattern(private val label: String, private val details: String) : Displayable {
        ROSE("Rose", "A rose window's petals and rings"),
        MANDALA("Mandala", "Rings of pointed cells"),
        LANCET("Lancet trio", "Three tall lancets in a circle of stone"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private class State {
        var jump = false
        var radius = 0.0
        var height = 0.0
        var yaw = 0.0
        var bright = 0.0f
        var moteDebt = 0.0f
        var motes = 0
    }

    private companion object {
        private const val LIT = 0.25f
        private const val FADE_FROM = 1.0f
        private const val END = 1.6f
        private const val RADIUS = 1.35
        private const val COLUMN = 3.2
        private const val TURN = 0.3
        private const val INSET = 0.9
        private const val MAX_POINTS = 64
        private const val SUB = 3
        private const val MOTE_WIND = 0.25f
        private const val LIGHT = 0xFFFFF1C9.toInt()
        private const val LEAD = 0xFF1A1A1E.toInt()
        private const val GLASS_1 = 0xFF2B5CD9.toInt()
        private const val GLASS_2 = 0xFFC0263F.toInt()
        private const val GLASS_3 = 0xFFF2C14E.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        private fun cells(p: Pattern): Glass.Cells = when (p) {
            Pattern.MANDALA -> Glass.mandala()
            Pattern.LANCET -> Glass.lancet()
            else -> Glass.rose()
        }

        private fun lit(fx: LandingFx, c: Glass.Cells, i: Int): Float {
            val appear = LIT * min(1.0, c.rad[i] / Glass.FRAME_IN)
            return Easing.clamp01(((fx.styleTime() - appear) / 0.07).toFloat())
        }

        private fun fade(fx: LandingFx): Float = 1.0f - Easing.smoothstep(FADE_FROM, END, fx.styleTime())

        private fun fan(p: Glass.Pane, u: DoubleArray, v: DoubleArray, n: Int, cu: Double, cv: Double, mid: Int, edge: Int, sub: Int) {
            if (sub <= 1) {
                Glass.glass(p, u, v, n, cu, cv, mid, edge)
                return
            }
            val tex = Glass.texture()
            for (k in 0 until n) {
                val next = (k + 1) % n
                val au = u[k] - cu
                val av = v[k] - cv
                val bu = u[next] - u[k]
                val bv = v[next] - v[k]
                for (i in 0 until sub) {
                    for (j in 0..i) {
                        tri(p, tex, cu, cv, au, av, bu, bv, sub, mid, edge, i, j, i + 1, j, i + 1, j + 1)
                        if (j < i) {
                            tri(p, tex, cu, cv, au, av, bu, bv, sub, mid, edge, i, j, i + 1, j + 1, i, j + 1)
                        }
                    }
                }
            }
        }

        private fun tri(
            p: Glass.Pane, tex: Int, cu: Double, cv: Double, au: Double, av: Double, bu: Double, bv: Double, sub: Int, mid: Int, edge: Int,
            i0: Int, j0: Int, i1: Int, j1: Int, i2: Int, j2: Int,
        ) {
            val u0 = cu + (au * i0 + bu * j0) / sub
            val v0 = cv + (av * i0 + bv * j0) / sub
            val u1 = cu + (au * i1 + bu * j1) / sub
            val v1 = cv + (av * i1 + bv * j1) / sub
            val u2 = cu + (au * i2 + bu * j2) / sub
            val v2 = cv + (av * i2 + bv * j2) / sub
            val c0 = ColorUtil.lerp(mid, edge, i0.toFloat() / sub)
            val c1 = ColorUtil.lerp(mid, edge, i1.toFloat() / sub)
            val c2 = ColorUtil.lerp(mid, edge, i2.toFloat() / sub)
            val x2 = p.x(u2, v2)
            val y2 = p.y(u2, v2)
            val z2 = p.z(u2, v2)
            Vfx.quadUV(
                tex,
                p.x(u0, v0), p.y(u0, v0), p.z(u0, v0), u0 * 1.6, v0 * 1.6, c0,
                p.x(u1, v1), p.y(u1, v1), p.z(u1, v1), u1 * 1.6, v1 * 1.6, c1,
                x2, y2, z2, u2 * 1.6, v2 * 1.6, c2,
                x2, y2, z2, u2 * 1.6, v2 * 1.6, c2,
            )
        }

        private fun lead(p: Glass.Pane, u: DoubleArray, v: DoubleArray, n: Int, width: Double, col: Int, sub: Int) {
            if (sub <= 1) {
                Glass.lead(p, u, v, n, width, col)
                return
            }
            val hw = width * 0.5
            for (k in 0 until n) {
                val next = (k + 1) % n
                val du = u[next] - u[k]
                val dv = v[next] - v[k]
                val el = sqrt(du * du + dv * dv)
                if (el < 1.0E-6) {
                    continue
                }
                val eu = du / el
                val ev = dv / el
                val pu = -ev * hw
                val pv = eu * hw
                val su = u[k] - eu * hw
                val sv = v[k] - ev * hw
                val len = el + 2.0 * hw
                val pieces = max(1, ceil(len * p.scale / 0.12).toInt())
                for (q in 0 until pieces) {
                    val a0 = len * q / pieces
                    val a1 = len * (q + 1) / pieces
                    val u0 = su + eu * a0
                    val v0 = sv + ev * a0
                    val u1 = su + eu * a1
                    val v1 = sv + ev * a1
                    Vfx.quadUV(
                        Textures.WHITE,
                        p.x(u0 - pu, v0 - pv), p.y(u0 - pu, v0 - pv), p.z(u0 - pu, v0 - pv), 0.5, 0.5, col,
                        p.x(u1 - pu, v1 - pv), p.y(u1 - pu, v1 - pv), p.z(u1 - pu, v1 - pv), 0.5, 0.5, col,
                        p.x(u1 + pu, v1 + pv), p.y(u1 + pu, v1 + pv), p.z(u1 + pu, v1 + pv), 0.5, 0.5, col,
                        p.x(u0 + pu, v0 + pv), p.y(u0 + pu, v0 + pv), p.z(u0 + pu, v0 + pv), 0.5, 0.5, col,
                    )
                }
            }
        }

        private fun hash(a: Int, b: Int): Float {
            var h = (a * 668265261) xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return (h ushr 8).toFloat() / 1.6777216E7f
        }
    }
}
