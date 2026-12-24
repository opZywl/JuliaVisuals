/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Ground
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class JumpCirclesStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.JUMP_CIRCLES,
    1.2f,
    1.6f,
    ColorSetting("circles.color", "Color", "Ring glow (gradient: around each ring).", 0xFFB06BFF.toInt()),
) {
    @JvmField
    val rings: SliderSetting = setting(SliderSetting("circles.rings", "Rings", "How many rings, 80 ms apart.", 1.0, 3.0, 2.0, 1.0))

    @JvmField
    val radius: SliderSetting = setting(SliderSetting("circles.radius", "Radius", "How far the rings reach.", 0.5, 3.0, 1.5, 0.05).unit(" blocks"))

    @JvmField
    val thickness: SliderSetting = setting(SliderSetting("circles.thickness", "Thickness", "Width of the rings.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    @JvmField
    val line: ModeSetting<Line> = setting(ModeSetting("circles.line", "Line", "How the rings are drawn.", Line::class.java, Line.SOLID))

    private var offset = 0

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val fadeAll = 1.0f - Easing.smoothstep(0.5f, 1.0f, p)
        val n = rings.getInt()
        val maxR = radius.get() * fx.size.toDouble()
        val th = thickness.getFloat()
        val stagger = 0.08f / fx.style.baseSeconds()
        RenderState.decal(true)
        offset = 0
        for (k in 0 until n) {
            val q = Easing.clamp01((p - k.toFloat() * stagger) / 0.55f)
            if (q <= 0.0f) {
                continue
            }
            val r = max(0.04, maxR * Easing.outQuint(q).toDouble() * (1.0 - 0.12 * k.toDouble()))
            val a = fx.alpha() * fadeAll * Easing.smoothstep(0.0f, 0.05f, q) * (1.0f - 0.18f * k.toFloat())
            if (a <= 0.003f) {
                continue
            }
            val shift = k.toFloat() * 0.21f
            if (k == 0) {
                RenderState.translucent(false)
                Ground.disc(f, fx.ground, Textures.RADIAL_FILL, fx.x(), fx.z(), r, 0.0, alpha(color.getColor(0.5f), 0.3f * a), 4, 32)
                RenderState.additive()
            }
            val w = 0.115 * th.toDouble() * sqrt(fx.size.toDouble())
            when (line.get()) {
                Line.DASHED -> dashes(fx, f, r, w, a, shift, p)
                Line.DOUBLE -> {
                    ring(fx, f, r, w * 0.8, a, shift)
                    ring(fx, f, r * 0.84, w * 0.6, a * 0.75f, shift + 0.3f)
                }
                else -> ring(fx, f, r, w, a, shift)
            }
        }
        Neon.flush()
        RenderState.decal(false)
    }

    private fun dashes(fx: LandingFx, f: FxFrame, r: Double, w: Double, a: Float, shift: Float, p: Float) {
        for (d in 0 until DASHES) {
            val a0 = TWO_PI * d.toDouble() / DASHES.toDouble() + p.toDouble() * 0.4
            val c = alpha(color.getColor(loop(d.toFloat() / DASHES.toFloat() + shift)), a)
            for (i in 0..4) {
                val ang = a0 + DASH_SPAN * i.toDouble() / 4.0
                Vfx.X[offset + i] = fx.x() + cos(ang) * r
                Vfx.Z[offset + i] = fx.z() + sin(ang) * r
                Vfx.W[offset + i] = w.toFloat()
                Vfx.C[offset + i] = c
            }
            Ground.toRender(f, fx.ground, offset, 5)
            Neon.addFlat(offset, 5)
            offset += 5
        }
    }

    private fun ring(fx: LandingFx, f: FxFrame, r: Double, w: Double, a: Float, shift: Float) {
        val count = Ground.ringPoints(f, fx.ground, offset, fx.x(), fx.z(), r, w, SEGMENTS, color, 0, a, shift)
        Neon.addFlat(offset, count)
        offset += count
    }

    enum class Line(private val label: String, private val details: String) : Displayable {
        SOLID("Solid", "One unbroken ring"),
        DASHED("Dashed", "A ring of dashes"),
        DOUBLE("Double", "Two rings side by side"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val SEGMENTS = 96
        private const val DASHES = 26
        private const val DASH_SPAN = 0.14016336454477538
    }
}
