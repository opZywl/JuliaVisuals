/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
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

class ArmillaryEffect(module: TargetAuraModule) : AuraEffect(
    module,
    EffectType.ARMILLARY, "armillary",
    ColorSetting("armillary.color", "Metal Tint", "The metal's color with the Custom material.", ColorSetting.Mode.STATIC, -3562674, -6237, 1.0), true,
) {
    @JvmField val rings: SliderSetting
    @JvmField val position: ModeSetting<Position>
    @JvmField val motion: ModeSetting<Motion>
    @JvmField val glyphs: ModeSetting<Glyphs>
    @JvmField val star: BooleanSetting
    @JvmField val glyphGlow: BooleanSetting
    @JvmField val starColor: ColorSetting
    @JvmField val glyphColor: ColorSetting
    @JvmField val material: ModeSetting<Material>
    @JvmField val finish: ModeSetting<Finish>
    private val ux = DoubleArray(MAX_RINGS)
    private val uy = DoubleArray(MAX_RINGS)
    private val uz = DoubleArray(MAX_RINGS)
    private val vx = DoubleArray(MAX_RINGS)
    private val vy = DoubleArray(MAX_RINGS)
    private val vz = DoubleArray(MAX_RINGS)
    private val nx = DoubleArray(MAX_RINGS)
    private val ny = DoubleArray(MAX_RINGS)
    private val nz = DoubleArray(MAX_RINGS)
    private val radius = DoubleArray(MAX_RINGS)
    private val spin = DoubleArray(MAX_RINGS)
    private val face = IntArray(MAX_RINGS)
    private var cx = 0.0
    private var cy = 0.0
    private var cz = 0.0
    private var axisTop = 0.0
    private var axisBottom = 0.0
    private var ringWidth = 0.0
    private var ringThick = 0.0
    private var unfold = 0.0
    private var ringCount = 0
    private val sectionColors = IntArray(SEGMENTS)

    init {
        material = materialSetting("armillary", Material.BRASS, "What the sphere is made of. Custom takes the Metal Tint, with a finish.")
        finish = finishSetting("armillary", Finish.METALLIC, material)
        color.visibleWhen<ColorSetting>(customMaterial())
        starColor = setting(ColorSetting("armillary.star", "Star", "The star glowing at the top of the axis.", ColorSetting.Mode.STATIC, -6237, -1, 1.0))
        glyphGlow = setting(BooleanSetting("armillary.glyphGlow", "Glyph Glow", "The engraved numerals and stars glow softly instead of being cut into the metal.", false))
        glyphColor = setting(ColorSetting("armillary.glyph", "Glyph Glow Color", "The glow of the engraved glyphs.", ColorSetting.Mode.STATIC, -2858, -1, 1.0).secondary().visibleWhen<ColorSetting> { glyphGlow.get() })
        signature(starColor, -6237)
        signature(glyphColor, -2858)
        rings = look(setting(SliderSetting("armillary.rings", "Rings", "How many rings turn inside each other.", 3.0, 5.0, 4.0, 1.0)))
        position = setting(ModeSetting("armillary.position", "Position", "Round the torso, or smaller above the head.", Position::class.java, Position.BODY))
        motion = setting(ModeSetting("armillary.motion", "Motion", "Clockwork: the rings step forward in small ticks with a tiny overshoot. Smooth: they turn evenly.", Motion::class.java, Motion.CLOCKWORK))
        glyphs = setting(ModeSetting("armillary.glyphs", "Glyphs", "What is engraved on the rings.", Glyphs::class.java, Glyphs.TICKS).style(ModeSetting.Style.CHIPS))
        star = setting(BooleanSetting("armillary.starOn", "Star", "A small star glowing at the top of the axis.", true))
    }

    private fun customMaterial(): BooleanSupplier = BooleanSupplier { material.get() == Material.CUSTOM }

    override fun render(c: EffectContext, pass: FxPass?) {
        if (pass == FxPass.SOLID || pass == FxPass.TRANSLUCENT && material.get().translucent(finish.get())) {
            val glass = material.get().translucent(finish.get())
            if ((pass == FxPass.SOLID) != glass) {
                layout(c)
                solid(c, pass == FxPass.SOLID)
                engraving(c, false)
            }
        } else if (pass == FxPass.GLOW) {
            layout(c)
            if (glyphGlow.get()) {
                engraving(c, true)
            }
            starGlow(c)
        }
    }

    private fun layout(c: EffectContext) {
        val sz = size(c).toDouble()
        val head = position.get() == Position.HEAD
        val big = (if (head) 0.3 else 0.64) * sz
        cx = c.x
        cz = c.z
        cy = if (head) c.y + c.nameTop.toDouble() + 0.06 + big * 1.12 else c.y + c.height.toDouble() * 0.56
        ringCount = rings.getInt()
        ringWidth = (if (head) 0.026 else 0.046) * sz
        ringThick = (if (head) 0.01 else 0.016) * sz
        val intro = Easing.outCubic(Easing.clamp01(c.intro / 0.75f))
        val out = c.outro
        unfold = Math.max(0.0, Math.min(1.0, intro.toDouble() * (1.0 - Easing.inOutCubic(Easing.clamp01(out / 0.7f)).toDouble())))
        val cam = c.cam ?: Vfx.camera()
        val ex = cam.posX - cx
        val ey = cam.posY - cy
        val ez = cam.posZ - cz
        val t = c.time * speed().toDouble()
        var fx = 1.0
        var fy = 0.0
        var fz = 0.0
        var gx = 0.0
        var gy = 1.0
        var gz = 0.0
        var hx = 0.0
        var hy = 0.0
        var hz = 1.0
        for (k in 0 until ringCount) {
            val angle = turn(t, k) + LEAN[k]
            val fold = Easing.smoothstep(k.toFloat() * 0.12f, k.toFloat() * 0.12f + 0.72f, unfold.toFloat())
            val a = angle * fold
            val ca = Math.cos(a)
            val sa = Math.sin(a)
            if (k == 0) {
                fx = ca
                fy = 0.0
                fz = sa
                gx = 0.0
                gy = 1.0
                gz = 0.0
                hx = -sa
                hy = 0.0
                hz = ca
            } else {
                val ngx = gx * ca + hx * sa
                val ngy = gy * ca + hy * sa
                val ngz = gz * ca + hz * sa
                val nhx = hx * ca - gx * sa
                val nhy = hy * ca - gy * sa
                val nhz = hz * ca - gz * sa
                val ofx = fx
                val ofy = fy
                val ofz = fz
                fx = ngx
                fy = ngy
                fz = ngz
                gx = ofx
                gy = ofy
                gz = ofz
                hx = nhx
                hy = nhy
                hz = nhz
            }
            ux[k] = fx
            uy[k] = fy
            uz[k] = fz
            vx[k] = gx
            vy[k] = gy
            vz[k] = gz
            nx[k] = hx
            ny[k] = hy
            nz[k] = hz
            face[k] = if (ex * hx + ey * hy + ez * hz >= 0.0) 1 else -1
            radius[k] = big * (1.0 - 0.13 * k.toDouble()) * (0.45 + 0.55 * unfold)
            spin[k] = turn(t * 0.35, (k + 2) % MAX_RINGS) * 0.5
        }
        val r0 = big * (0.45 + 0.55 * unfold)
        val top = if (head) {
            cy + r0 * 1.25
        } else {
            val room = (c.nameBottom - c.headTop).toDouble()
            val lift = if (room > 0.0) Math.min(0.1, room * 0.5) else 0.1
            Math.max(c.y + c.headTop.toDouble() + lift, cy + r0 * 1.06)
        }
        val axisFade = if (out > 0.7f) 1.0 - Easing.clamp01((out - 0.7f) / 0.3f).toDouble() else 1.0
        axisBottom = cy - r0 * 1.12 * axisFade
        axisTop = cy + (top - cy) * axisFade
    }

    fun turnForTest(t: Double, k: Int): Double {
        return Math.toDegrees(turn(t, k))
    }

    fun starHeightForTest(c: EffectContext): Double {
        layout(c)
        return axisTop - c.y
    }

    fun bottomForTest(c: EffectContext): Double {
        layout(c)
        return axisBottom - c.y
    }

    private fun turn(t: Double, k: Int): Double {
        return Clockwork.ratchet(t, PERIOD[k], STEP[k], motion.get() == Motion.SMOOTH)
    }

    private fun solid(c: EffectContext, depthWrite: Boolean) {
        val alpha = intensity(c) * Math.min(1.0, 0.15 + unfold * 1.2).toFloat()
        if (alpha <= 0.003f) {
            return
        }
        val m = material.get()
        val custom = m == Material.CUSTOM
        MeshBatch.begin(m, finish.get(), c.light, RIM, -1, true, depthWrite)
        for (k in 0 until ringCount) {
            ring(c, k, alpha, custom)
        }
        val gr = ringWidth * 0.75
        val t = c.time * speed().toDouble()
        for (k in 0 until ringCount) {
            if (k == 0) {
                val spin0 = turn(t, 0) * 3.0
                for (s in -1..1 step 2) {
                    gear(c, cx, cy + s.toDouble() * radius[0], cz, 0.0, 1.0, 0.0, gr, ringThick * 1.6, spin0, alpha, custom)
                }
                continue
            }
            val ax = ux[k]
            val ay = uy[k]
            val az = uz[k]
            val r = radius[k] + (radius[k - 1] - radius[k]) * 0.5
            val spinK = turn(t, k) * 2.5
            for (s in -1..1 step 2) {
                gear(c, cx + ax * r * s.toDouble(), cy + ay * r * s.toDouble(), cz + az * r * s.toDouble(), ax, ay, az, gr * 0.85, ringThick * 1.4, spinK * s.toDouble(), alpha, custom)
            }
        }
        axis(c, alpha, custom)
        MeshBatch.end()
    }

    private fun ring(c: EffectContext, k: Int, alpha: Float, custom: Boolean) {
        val r = radius[k]
        val ax = ux[k]
        val ay = uy[k]
        val az = uz[k]
        val bx = vx[k]
        val by = vy[k]
        val bz = vz[k]
        for (i in 0 until SEGMENTS) {
            val rx = ax * COS[i] + bx * SIN[i]
            val ry = ay * COS[i] + by * SIN[i]
            val rz = az * COS[i] + bz * SIN[i]
            val px = cx + rx * r
            val py = cy + ry * r
            val pz = cz + rz * r
            sectionColors[i] = colorAt(c, custom, i.toFloat() / SEGMENTS, alpha * c.keep.solid(px, py, pz), 1.0f)
        }
        Clockwork.band(cx, cy, cz, ax, ay, az, bx, by, bz, nx[k], ny[k], nz[k], r, ringWidth, ringThick, sectionColors, face[k])
    }

    private fun gear(c: EffectContext, px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, r: Double, t: Double, turn: Double, alpha: Float, custom: Boolean) {
        val col = colorAt(c, custom, 0.5f, alpha * c.keep.solid(px, py, pz), 0.92f)
        Clockwork.kiteGear(px, py, pz, ax, ay, az, r, t, turn, col)
    }

    private fun axis(c: EffectContext, alpha: Float, custom: Boolean) {
        if (axisTop - axisBottom < 0.001) {
            return
        }
        val sides = 8
        val r = ringThick * 0.55
        val col = colorAt(c, custom, 0.5f, alpha * c.keep.solid(cx, (axisTop + axisBottom) * 0.5, cz), 0.95f)
        val base = MeshBatch.stage(sides * 2)
        for (i in 0 until sides) {
            val dx = COS[i * 6]
            val dz = SIN[i * 6]
            MeshBatch.vertex(base + i, cx + dx * r, axisBottom, cz + dz * r, dx, 0.0, dz, col, 0.0f)
            MeshBatch.vertex(base + sides + i, cx + dx * r, axisTop, cz + dz * r, dx, 0.0, dz, col, 0.0f)
        }
        for (i in 0 until sides) {
            val j = (i + 1) % sides
            MeshBatch.quad(base + i, base + j, base + sides + j, base + sides + i)
        }
    }

    private fun colorAt(c: EffectContext, custom: Boolean, along: Float, alpha: Float, shade: Float): Int {
        var rgb = if (custom) color(c, along) else -1
        if (shade < 1.0f) {
            rgb = ColorUtil.lerp(-16777216, rgb or -0x1000000, shade)
        }
        return (Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, alpha))) shl 24) or (rgb and 0xFFFFFF)
    }

    private fun engraving(c: EffectContext, glow: Boolean) {
        val g = glyphs.get()
        if (g == Glyphs.NONE || unfold < 0.05) {
            return
        }
        val alpha = intensity(c) * Math.min(1.0, unfold * 1.3).toFloat()
        RenderState.decal(true)
        if (!glow) {
            val dark = ColorUtil.withAlpha(-15068148, 0.78f * alpha)
            for (k in 0 until ringCount) {
                ticks(c, k, dark)
            }
        }
        if (g != Glyphs.TICKS) {
            val color = if (glow) alphaOf(glyphColor.getColor(0.5f), alpha * 0.9f) else ColorUtil.withAlpha(-15068148, 0.78f * alpha)
            for (k in 0 until ringCount) {
                glyphs(c, k, g == Glyphs.ROMAN, color)
            }
        }
        RenderState.decal(false)
    }

    private fun ticks(c: EffectContext, k: Int, dark: Int) {
        val ht = (ringThick * 0.5 + 8e-4) * face[k].toDouble()
        Clockwork.ticks(cx, cy, cz, ux[k], uy[k], uz[k], vx[k], vy[k], vz[k], nx[k] * ht, ny[k] * ht, nz[k] * ht, radius[k], ringWidth, spin[k], dark, c.keep)
    }

    private fun glyphs(c: EffectContext, k: Int, roman: Boolean, color: Int) {
        val ht = (ringThick * 0.5 + 0.0012) * face[k].toDouble()
        Clockwork.glyphs(cx, cy, cz, ux[k], uy[k], uz[k], vx[k], vy[k], vz[k], nx[k] * ht, ny[k] * ht, nz[k] * ht, radius[k], ringWidth, spin[k], 0.06544984694978735, face[k], roman, color, c.keep)
    }

    private fun starGlow(c: EffectContext) {
        if (!star.get() || unfold < 0.02) {
            return
        }
        val a = intensity(c) * Math.min(1.0, unfold * 1.5).toFloat() * (1.0f - Easing.clamp01(c.outro * 1.4f))
        if (a <= 0.003f) {
            return
        }
        val s = Math.min(1.2f, size(c)) * (if (position.get() == Position.HEAD) 0.75f else 1.0f)
        val col = starColor.getColor(0.5f)
        val twinkle = 0.85f + 0.15f * Math.sin(c.time * 3.1).toFloat()
        val y = axisTop + 0.012 * s.toDouble()
        Vfx.sprite(Textures.GLOW, cx, y, cz, (0.36f * s).toDouble(), 0.0f, alpha(col, 0.55f * a * twinkle))
        Vfx.sprite(Textures.FLARE, cx, y, cz, (0.26f * s * twinkle).toDouble(), (c.time * 0.4).toFloat(), core(col, 0.95f * a))
        Vfx.sprite(Textures.SPARK, cx, y, cz, (0.08f * s).toDouble(), 0.0f, core(col, a))
    }

    enum class Position(private val label: String, private val help: String) : Displayable {
        BODY("Around body", "Round the torso"),
        HEAD("Above head", "Smaller, above the head");


        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Motion(private val label: String, private val help: String) : Displayable {
        CLOCKWORK("Clockwork", "Steps forward in small ticks"),
        SMOOTH("Smooth", "Turns evenly");


        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Glyphs(private val label: String, private val help: String) : Displayable {
        TICKS("Ticks", "Tick marks"),
        ROMAN("Roman numerals", "Tick marks and numerals"),
        STARS("Stars", "Tick marks and small stars"),
        NONE("None", "Plain rings");


        override fun displayName(): String = label

        override fun description(): String = help
    }

    private companion object {
        val COS = Clockwork.COS
        val SIN = Clockwork.SIN
        const val SEGMENTS = 48
        const val MAX_RINGS = 5
        const val RIM = 0.16f
        val PERIOD = doubleArrayOf(1.6, 1.0, 1.35, 0.8, 1.15)
        val STEP = doubleArrayOf(Math.toRadians(9.0), Math.toRadians(-14.0), Math.toRadians(11.0), Math.toRadians(-7.0), Math.toRadians(16.0))
        val LEAN = doubleArrayOf(0.0, Math.toRadians(25.0), Math.toRadians(-38.0), Math.toRadians(52.0), Math.toRadians(-20.0))

        private fun alphaOf(color: Int, a: Float): Int {
            return ColorUtil.withAlpha(color, (color ushr 24).toFloat() / 255.0f * Math.max(0.0f, Math.min(1.0f, a)))
        }
    }
}
