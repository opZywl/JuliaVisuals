/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.util.MathHelper
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class EmbersStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.EMBERS, spec()) {
    @JvmField val rise = setting(SliderSetting("embers.rise", "Rise Speed", "How fast they rise.",
        0.1, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val flicker = setting(SliderSetting("embers.flicker", "Flicker", "How much they flicker.",
        0.0, 100.0, 60.0, 5.0).unit("%"))
    @JvmField val lifetime = setting(SliderSetting("embers.lifetime", "Lifetime", "How long an ember glows.",
        1.0, 12.0, 4.5, 0.5).unit(" s"))
    private val flow = FloatArray(3)

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false

        val p = pool
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.next() * 6.283f
        p.vx!![i] = MathHelper.cos(p.b!![i])
        p.vz!![i] = MathHelper.sin(p.b!![i])
        p.c!![i] = rng.next() * 50.0f
        p.size!![i] = rng.range(0.6f, 1.4f)
        p.life!![i] = lifetime.getFloat() * rng.range(0.7f, 1.3f)
        p.d!![i] = rng.range(0.7f, 1.3f)
        p.age!![i] = if (fresh) rng.next() * p.life!![i] else 0.0f
        if (!fresh && !p.ground!![i].isNaN()) {
            val y = p.ground!![i] + lowest().toDouble() +
                (rng.next() * Math.max(0.5f, (highest() - lowest()) * 0.3f)).toDouble()
            if (!env.solidAt(p.x!![i], y, p.z!![i])) p.teleport(i, p.x!![i], y, p.z!![i])
        }
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.age!![i] >= p.life!![i]) return false

        val sp = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val zig = 0.6f * MathHelper.sin(p.age!![i] * 3.1f * sp + p.a!![i])
        val nx = p.x!![i] + ((flow[0] + p.vx!![i] * zig) * sp * dt).toDouble()
        val nz = p.z!![i] + ((flow[2] + p.vz!![i] * zig) * sp * dt).toDouble()
        val ny = p.y!![i] + ((0.75f * rise.getFloat() * p.d!![i] + flow[1] * 0.3f) * sp * dt).toDouble()
        if (env.solidAt(nx, ny, nz)) return false

        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        return true
    }

    private fun emberColor(i: Int): Int {
        val t = Easing.clamp01(pool.age!![i] / pool.life!![i])
        val c = color.getColor(t)
        return if (t < 0.12f) ColorUtil.lerp(ColorUtil.core(c), c, t / 0.12f)
        else ColorUtil.shade(c, 1.0f - 0.45f * Easing.smoothstep(0.5f, 1.0f, t))
    }

    private fun alpha(env: AmbientEnv, i: Int, r: Float): Float {
        val p = pool
        val t = Easing.clamp01(p.age!![i] / p.life!![i])
        val life = Easing.smoothstep(0.0f, 0.08f, t) * (1.0f - Easing.smoothstep(0.7f, 1.0f, t))
        val fl = flicker.getFloat() / 100.0f
        val ph = env.time * 11.0 + p.c!![i].toDouble()
        val f = 1.0f - fl * 0.55f * (0.5 + 0.5 * Math.sin(ph) * Math.sin(ph * 1.73 + 1.1)).toFloat()
        return fogged(fade(env, i, r)) * life * f
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val s0 = 0.05f * size.getFloat()
        val glowK = glowK()
        RenderState.additive()
        if (glowK > 0.0f) {
            for (i in 0 until pool.count) {
                if (!place(env, i, s0 * 6.0f)) continue
                val a = alpha(env, i, r)
                if (!(a > 0.004f)) continue
                Vfx.sprite(Textures.GLOW, rx, ry, rz, (s0 * pool.size!![i] * 8.0f).toDouble(), 0.0f,
                    ColorUtil.mulAlpha(emberColor(i), a * 0.55f * glowK))
            }
            Vfx.flush()
        }
        for (i in 0 until pool.count) {
            if (!place(env, i, s0 * 2.0f)) continue
            val a = alpha(env, i, r)
            if (!(a > 0.004f)) continue
            Vfx.sprite(Textures.SPARK, rx, ry, rz, (s0 * pool.size!![i] * 2.0f).toDouble(), 0.0f,
                ColorUtil.mulAlpha(emberColor(i), a))
        }
        Vfx.flush()
    }

    private companion object {
        fun spec(): AmbientStyleBase.Spec = AmbientStyleBase.Spec().apply {
            baseDensity = 0.009f
            nearBias = 1.6f
            opacity = 100.0f
            followWind = 50.0f
            heightMin = 0.0f
            heightMax = 9.0f
            heightLimit = 40.0f
            cap = 800
            color = ColorSetting("embers.color", "Color",
                "The embers' color; a gradient runs from hot (new) to cool (old).", -34253)
            densityHelp = "How many embers there are."
        }
    }
}
