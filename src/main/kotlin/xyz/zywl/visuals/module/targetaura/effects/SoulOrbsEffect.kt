/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SoulOrbsEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.SOUL_ORBS, "orbs",
    ColorSetting("orbs.color", "Color", "Orb color (gradient: spread across the orbs).", -6005505)
) {
    @JvmField val orbs: SliderSetting = setting(SliderSetting("orbs.count", "Orbs", "Number of orbs.", 3.0, 6.0, 4.0, 1.0))
    @JvmField val trailLength: SliderSetting = setting(SliderSetting(
        "orbs.trail", "Trail Length", "Length of the trails, in seconds of travel.", 0.0, 0.8, 0.35, 0.05
    ).unit("s"))

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val n = orbs.getInt()
        val radiusScale = (sz * Math.max(0.0f, Easing.outBack(Easing.clamp01(c.intro / 0.8f), 1.2f))).toDouble()
        val tail = Math.min(trailLength.get(), c.time)
        val samples = if (tail > 0.01) SAMPLES else 1
        for (i in 0 until n) {
            for (k in 0 until samples) {
                orb(c, i, n, c.time - tail * k.toDouble() / Math.max(1, samples - 1).toDouble(), radiusScale, spd, sz, i * SAMPLES + k)
            }
        }
        if (samples > 1) {
            for (i in 0 until n) {
                val col = color(c, if (n > 1) i.toFloat() / (n - 1).toFloat() else 0.0f)
                for (k in 0 until samples) {
                    val remain = 1.0f - k.toFloat() / (samples - 1).toFloat()
                    Vfx.W[i * SAMPLES + k] = 0.15f * sz * Math.pow(remain.toDouble(), 0.8).toFloat()
                    Vfx.C[i * SAMPLES + k] = ColorUtil.mulAlpha(col, 0.5f * inten * Math.pow(remain.toDouble(), 1.6).toFloat())
                }
                Vfx.ribbon(Textures.LINE_GLOW, i * SAMPLES, samples, false)
            }
        }
        for (pass in 0 until 3) {
            for (i in 0 until n) {
                val idx = i * SAMPLES
                val col = color(c, if (n > 1) i.toFloat() / (n - 1).toFloat() else 0.0f)
                val pulse = 0.85f + 0.15f * Math.sin(c.time * 4.0 + i.toDouble() * 1.7).toFloat()
                when (pass) {
                    0 -> Vfx.sprite(
                        Textures.GLOW, Vfx.X[idx], Vfx.Y[idx], Vfx.Z[idx], (0.95f * sz * pulse).toDouble(),
                        0.0f, ColorUtil.mulAlpha(col, 0.5f * inten)
                    )
                    1 -> Vfx.sprite(
                        Textures.GLOW, Vfx.X[idx], Vfx.Y[idx], Vfx.Z[idx], (0.38f * sz).toDouble(),
                        0.0f, ColorUtil.mulAlpha(ColorUtil.core(col), 0.55f * inten)
                    )
                    else -> Vfx.sprite(
                        Textures.SPARK, Vfx.X[idx], Vfx.Y[idx], Vfx.Z[idx], (0.26f * sz).toDouble(),
                        0.0f, ColorUtil.mulAlpha(ColorUtil.core(col), inten)
                    )
                }
            }
        }
    }

    private companion object {
        const val SAMPLES = 24

        fun orb(c: EffectContext, i: Int, n: Int, tau: Double, radiusScale: Double, spd: Float, sz: Float, idx: Int) {
            val phase = i.toDouble() * (Math.PI * 2) / n.toDouble()
            val angle = tau * (Math.PI * 2) * 0.42 * spd.toDouble() + phase
            val r = (0.72 + 0.05 * Math.sin(1.7 * tau + i.toDouble() * 1.3)) * radiusScale
            Vfx.X[idx] = c.x + Math.cos(angle) * r
            Vfx.Y[idx] = c.y + c.height.toDouble() * 0.6 + 0.14 * sz.toDouble() * Math.sin(tau * (Math.PI * 2) * 0.5 * spd.toDouble() + phase * 1.5)
            Vfx.Z[idx] = c.z + Math.sin(angle) * r
        }
    }
}
