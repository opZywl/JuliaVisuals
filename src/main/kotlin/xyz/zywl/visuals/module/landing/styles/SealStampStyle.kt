/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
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
import xyz.zywl.visuals.setting.SliderSetting

class SealStampStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.SEAL_STAMP,
    1.2f,
    2.6f,
    ColorSetting("seal.color", "Color", "Seal glow (gradient: around the rings).", 0xFFFFC857.toInt()),
) {
    @JvmField
    val spin: SliderSetting = setting(SliderSetting("seal.spin", "Spin", "How fast the seal turns.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    override fun render(fx: LandingFx, f: FxFrame) {
        val p = fx.progress()
        val a = fx.alpha()
        val slam = Easing.outCubic(Easing.clamp01(p / 0.1f))
        val scale = (1.4 - 0.4 * slam.toDouble()) * fx.size.toDouble()
        val appear = Easing.smoothstep(0.0f, 0.05f, p)
        val rot = fx.styleTime().toDouble() * 0.9 * spin.get() + Math.toRadians(fx.land.yaw.toDouble())
        val r = 1.15 * scale
        val w = 0.075 * sqrt(fx.size.toDouble())
        RenderState.decal(true)
        val flash = Easing.smoothstep(0.06f, 0.1f, p) * (1.0f - Easing.smoothstep(0.1f, 0.35f, p))
        if (flash > 0.003f) {
            RenderState.translucent(false)
            Ground.disc(f, fx.ground, Textures.GLOW, fx.x(), fx.z(), r * 1.4, 0.0, alpha(color.getColor(0.5f), 0.35f * flash * a), 3, 24)
            RenderState.additive()
            Ground.disc(f, fx.ground, Textures.GLOW, fx.x(), fx.z(), r * 1.7, 0.0, alpha(color.getColor(0.5f), 0.45f * flash * a), 3, 24)
            val shock = r * (1.0 + 0.8 * Easing.outCubic(Easing.clamp01((p - 0.1f) / 0.25f)).toDouble())
            Ground.ring(f, fx.ground, Textures.WAVE, fx.x(), fx.z(), shock, 0.35 * fx.size.toDouble(), SEGMENTS, color, 0, 0.6f * flash * a, 0.0f)
        }
        val inner = a * appear * (1.0f - Easing.smoothstep(0.62f, 0.95f, p))
        if (inner > 0.003f) {
            RenderState.translucent(false)
            Ground.disc(f, fx.ground, Textures.RADIAL_FILL, fx.x(), fx.z(), r * 0.84, rot, alpha(color.getColor(0.5f), 0.22f * inner), 3, 32)
            RenderState.additive()
        }
        var offset = 0
        val radii = doubleArrayOf(r, r * 0.8, r * 0.52)
        val detachAt = floatArrayOf(0.46f, 0.56f, 0.66f)
        for (k in 0 until 3) {
            val d = Easing.clamp01((p - detachAt[k]) / 0.3f)
            val rr = radii[k] * (1.0 + 0.9 * Easing.outCubic(d).toDouble())
            val ra = a * appear * (1.0f - d)
            if (ra <= 0.003f) {
                continue
            }
            val tShift = (rot / TWO_PI).toFloat() * (if (k % 2 == 0) 1.0f else -1.0f)
            val count = Ground.ringPoints(f, fx.ground, offset, fx.x(), fx.z(), rr, w * (if (k == 0) 1.0 else 0.8), SEGMENTS, color, 0, ra, tShift)
            Neon.addFlat(offset, count)
            offset += count
        }
        if (inner > 0.003f) {
            for (i in 0 until TICKS) {
                val ang = rot + TWO_PI * i.toDouble() / TICKS.toDouble()
                val len = (if (i % 3 == 0) 0.15 else 0.08) * scale
                val r0 = r * 0.84
                val r1 = r0 + len
                val c = alpha(color.getColor(loop(i.toFloat() / TICKS.toFloat())), inner)
                val count = Ground.linePoints(
                    f, fx.ground, offset,
                    fx.x() + cos(ang) * r0, fx.z() + sin(ang) * r0,
                    fx.x() + cos(ang) * r1, fx.z() + sin(ang) * r1,
                    w * 0.6, c, c, 1,
                )
                Neon.addFlat(offset, count)
                offset += count
            }
            val sr = r * 0.52
            for (tri in 0 until 2) {
                for (k in 0 until 3) {
                    val a0 = -rot * 0.6 + tri.toDouble() * Math.PI / 3.0 + k.toDouble() * TWO_PI / 3.0
                    val a1 = a0 + TWO_PI / 3.0
                    val c0 = alpha(color.getColor(loop(k.toFloat() / 3.0f + tri.toFloat() * 0.5f)), inner)
                    val c1 = alpha(color.getColor(loop((k + 1).toFloat() / 3.0f + tri.toFloat() * 0.5f)), inner)
                    val count = Ground.linePoints(
                        f, fx.ground, offset,
                        fx.x() + cos(a0) * sr, fx.z() + sin(a0) * sr,
                        fx.x() + cos(a1) * sr, fx.z() + sin(a1) * sr,
                        w * 0.7, c0, c1, 6,
                    )
                    Neon.addFlat(offset, count)
                    offset += count
                }
            }
            val count = Ground.ringPoints(f, fx.ground, offset, fx.x(), fx.z(), r * 0.2, w * 0.6, 40, color, 0, inner, 0.0f)
            Neon.addFlat(offset, count)
        }
        Neon.flush()
        RenderState.decal(false)
        if (flash > 0.003f) {
            Vfx.sprite(Textures.FLARE, f.rx(fx.x()), f.ry(fx.y() + 0.25), f.rz(fx.z()), 1.4 * fx.size.toDouble(), 0.2f, alpha(Neon.tint(color.getColor(0.5f)), flash * a))
        }
    }

    private companion object {
        private const val SEGMENTS = 96
        private const val TICKS = 36
    }
}
