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
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class SpiritSpiralEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.SPIRIT_SPIRAL, "spiral",
    ColorSetting("spiral.color", "Color", "Trail color (gradient: head to tail).", ColorSetting.Mode.GRADIENT, -41781, -6591489, 1.0)
) {
    @JvmField val trails: SliderSetting = setting(SliderSetting("spiral.trails", "Trails", "Number of comet trails.", 1.0, 3.0, 2.0, 1.0))
    @JvmField val trailLength: SliderSetting = setting(SliderSetting(
        "spiral.length", "Trail Length", "Length of each tail, in seconds of travel.", 0.2, 1.5, 0.8, 0.05
    ).unit("s"))
    @JvmField val groundCircle: BooleanSetting = setting(BooleanSetting("spiral.ground", "Ground Circle", "Soft glowing circle under the target.", true))
    @JvmField val particles: ModeSetting<Particles> = setting(ModeSetting(
        "spiral.particles", "Particles", "Icons that float upward and fade.", Particles::class.java, Particles.HEARTS
    ))
    @JvmField val particleRate: SliderSetting = setting(SliderSetting(
        "spiral.particleRate", "Particle Rate", "Icons per second.", 1.0, 20.0, 5.0, 1.0
    ).unit("/s"))

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val n = trails.getInt()
        val grow = Easing.outCubic(c.intro)
        val tail = Math.min(trailLength.get(), c.time * 1.4 + 0.02)
        val radiusScale = sz.toDouble() * (0.35 + 0.65 * grow.toDouble())
        for (j in 0 until n) {
            for (k in 0 until SAMPLES) {
                path(c, j, n, c.time - tail * k.toDouble() / (SAMPLES - 1).toDouble(), radiusScale, spd, j * SAMPLES + k)
            }
        }
        if (groundCircle.get()) {
            drawGround(c, sz, inten, grow)
        }
        for (j in 0 until n) {
            for (k in 0 until SAMPLES) {
                val f = k.toFloat() / (SAMPLES - 1).toFloat()
                val remain = 1.0f - f
                Vfx.W[j * SAMPLES + k] = 0.18f * sz * Math.pow(remain.toDouble(), 0.7).toFloat()
                Vfx.C[j * SAMPLES + k] = ColorUtil.mulAlpha(color(c, f), inten * 0.55f * Math.pow(remain.toDouble(), 1.5).toFloat())
            }
            Vfx.ribbon(Textures.LINE_GLOW, j * SAMPLES, SAMPLES, false)
        }
        for (j in 0 until n) {
            for (k in 0 until SAMPLES) {
                val f = k.toFloat() / (SAMPLES - 1).toFloat()
                val remain = 1.0f - f
                Vfx.W[j * SAMPLES + k] = 0.05f * sz * Math.pow(remain.toDouble(), 0.9).toFloat()
                Vfx.C[j * SAMPLES + k] = ColorUtil.mulAlpha(ColorUtil.core(color(c, f)), inten * remain * remain)
            }
            Vfx.ribbon(Textures.LINE_CORE, j * SAMPLES, SAMPLES, false)
        }
        for (j in 0 until n) {
            val i = j * SAMPLES
            Vfx.sprite(
                Textures.GLOW, Vfx.X[i], Vfx.Y[i], Vfx.Z[i], (0.6f * sz).toDouble(), 0.0f,
                ColorUtil.mulAlpha(color(c, 0.0f), 0.65f * inten)
            )
        }
        for (j in 0 until n) {
            val i = j * SAMPLES
            Vfx.sprite(
                Textures.SPARK, Vfx.X[i], Vfx.Y[i], Vfx.Z[i], (0.22f * sz).toDouble(), 0.0f,
                ColorUtil.mulAlpha(ColorUtil.core(color(c, 0.0f)), inten)
            )
        }
        emitParticles(c, sz)
    }

    private fun drawGround(c: EffectContext, sz: Float, inten: Float, grow: Float) {
        val a = inten * c.groundAlpha
        if (a <= 0.003f) return
        val pulse = 0.85f + 0.15f * Math.sin(c.time * 2.2).toFloat()
        val y = c.groundY + 0.02
        RenderState.decal(true)
        Vfx.flatSprite(
            Textures.GROUND_GLOW, c.x, y, c.z, 0.85 * sz.toDouble() * grow.toDouble(), c.time * 0.4,
            ColorUtil.mulAlpha(color(c, 0.5f), 0.55f * a * pulse)
        )
        Vfx.flatRing(
            Textures.LINE_GLOW, c.x, y, c.z, 0.7 * sz.toDouble() * grow.toDouble(), 0.16 * sz.toDouble(), 96,
            ColorUtil.mulAlpha(color(c, 0.3f), 0.35f * a)
        )
        Vfx.flatRing(
            Textures.LINE_CORE, c.x, y, c.z, 0.7 * sz.toDouble() * grow.toDouble(), 0.03 * sz.toDouble(), 96,
            ColorUtil.mulAlpha(ColorUtil.core(color(c, 0.3f)), 0.8f * a * pulse)
        )
        RenderState.decal(false)
    }

    private fun emitParticles(c: EffectContext, sz: Float) {
        val kind = particles.get()
        if (kind == Particles.NONE || !c.spawnParticles) return
        val s = c.state!!
        s.emitAccumulator += c.dt * particleRate.getFloat()
        val r = s.random
        while (s.emitAccumulator >= 1.0f) {
            s.emitAccumulator -= 1.0f
            val angle = r.nextDouble() * (Math.PI * 2)
            val radius = (0.3 + 0.35 * r.nextDouble()) * sz.toDouble()
            val size = (0.14f + 0.07f * r.nextFloat()) * sz
            c.particles!!.spawn(
                if (kind == Particles.HEARTS) 2 else 3,
                c.worldX + Math.cos(angle) * radius, c.worldY + 0.3 + r.nextDouble() * 1.4, c.worldZ + Math.sin(angle) * radius,
                Math.cos(angle).toFloat() * 0.06f, 0.32f + 0.25f * r.nextFloat(), Math.sin(angle).toFloat() * 0.06f,
                1.4f + 0.7f * r.nextFloat(), size, size * 0.75f, color(c, r.nextFloat()), 0.0f, 0.35f, 0.07f, r.nextFloat()
            )
        }
    }

    enum class Particles(private val displayName: String) : Displayable {
        NONE("None"),
        HEARTS("Hearts"),
        STARS("Stars");

        override fun displayName(): String = displayName

        override fun description(): String = ""
    }

    private companion object {
        const val SAMPLES = 56

        fun path(c: EffectContext, j: Int, n: Int, tau: Double, radiusScale: Double, spd: Float, idx: Int) {
            val phase = j.toDouble() * (Math.PI * 2) / n.toDouble()
            val angle = tau * (Math.PI * 2) * 0.85 * spd.toDouble() + phase
            val vertical = 0.5 - 0.5 * Math.cos(tau * (Math.PI * 2) * 0.22 * spd.toDouble() + phase)
            val r = (0.55 + 0.05 * Math.sin(tau * 3.1 + j.toDouble() * 1.7)) * radiusScale
            Vfx.X[idx] = c.x + Math.cos(angle) * r
            Vfx.Y[idx] = c.y + 0.1 + vertical * (c.height.toDouble() - 0.05)
            Vfx.Z[idx] = c.z + Math.sin(angle) * r
        }
    }
}
