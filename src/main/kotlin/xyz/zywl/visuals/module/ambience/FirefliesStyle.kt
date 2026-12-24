/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Noise3
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class FirefliesStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.FIREFLIES, spec()) {
    @JvmField val blinkRate = setting(SliderSetting("fireflies.blink", "Blink Rate", "How often they light up.",
        0.2, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val wander = setting(SliderSetting("fireflies.wander", "Wander Speed", "How fast they wander about.",
        0.1, 3.0, 1.0, 0.05).unit("×"))
    private val curl = FloatArray(3)
    private val flow = FloatArray(3)

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false

        val p = pool
        p.a!![i] = rng.next() * 10.0f
        p.b!![i] = rng.range(2.2f, 5.5f)
        p.c!![i] = rng.range(0.35f, 0.6f)
        p.d!![i] = rng.next() * 500.0f
        p.size!![i] = rng.range(0.7f, 1.3f)
        p.e!![i] = if (p.ground!![i].isNaN()) 1.5f else (p.y!![i] - p.ground!![i]).toFloat()
        p.life!![i] = 1.0E9f
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        val sp = speed.getFloat() * wander.getFloat()
        Noise3.curl((p.x!![i] * 0.22).toFloat(), (p.y!![i] * 0.3).toFloat(),
            (p.z!![i] * 0.22 + env.time * 0.08 + p.d!![i].toDouble()).toFloat(), 777, curl)
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val nx = p.x!![i] + ((curl[0] * 0.9f * sp + flow[0] * 0.5f) * dt).toDouble()
        val nz = p.z!![i] + ((curl[2] * 0.9f * sp + flow[2] * 0.5f) * dt).toDouble()
        var ny = p.y!![i] + (curl[1] * 0.35f * sp * dt).toDouble()
        val ground = if (env.outdoorsOnly) env.groundAt(nx, nz) else p.ground!![i]
        if (!ground.isNaN()) {
            val want = ground + p.e!![i].toDouble()
            ny += (want - ny) * Math.min(1.0, dt.toDouble() * 1.2)
            p.ground!![i] = ground
        }
        if (env.solidAt(nx, ny, nz)) return true
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        return true
    }

    private fun blink(env: AmbientEnv, i: Int): Float {
        val p = pool
        val t = env.time * blinkRate.getFloat().toDouble() + p.a!![i].toDouble()
        val period = p.b!![i].toDouble()
        val ph = t % period / period
        val on = p.c!![i]
        val k = if (ph < on.toDouble()) {
            val x = (ph / on.toDouble()).toFloat()
            val sin = Math.sin(x.toDouble() * Math.PI).toFloat()
            sin * sin
        } else {
            0.0f
        }
        return 0.22f + 0.78f * k
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val s0 = 0.075f * size.getFloat()
        val glowK = glowK()
        RenderState.additive()
        if (glowK > 0.0f) {
            for (i in 0 until pool.count) {
                if (!place(env, i, s0 * 8.0f)) continue
                val b = blink(env, i)
                val a = fogged(fade(env, i, r)) * b
                if (!(a > 0.004f)) continue
                val c = color.getColor(hash(i, 5))
                Vfx.sprite(Textures.GLOW, rx, ry, rz, (s0 * pool.size!![i] * (9.0f + 5.0f * b)).toDouble(),
                    0.0f, ColorUtil.mulAlpha(c, a * 0.5f * glowK))
            }
            Vfx.flush()
        }
        for (i in 0 until pool.count) {
            if (!place(env, i, s0 * 2.0f)) continue
            val a = fogged(fade(env, i, r)) * blink(env, i)
            if (!(a > 0.004f)) continue
            val c = color.getColor(hash(i, 5))
            Vfx.sprite(Textures.SPARK, rx, ry, rz, (s0 * pool.size!![i] * 2.0f).toDouble(),
                0.0f, ColorUtil.mulAlpha(Neon.tint(c), Math.min(1.0f, a * 1.2f)))
        }
        Vfx.flush()
    }

    private companion object {
        fun spec(): AmbientStyleBase.Spec = AmbientStyleBase.Spec().apply {
            baseDensity = 0.014f
            nearBias = 1.5f
            opacity = 100.0f
            followWind = 15.0f
            heightMin = 0.3f
            heightMax = 3.0f
            heightLimit = 20.0f
            time = AmbientStyleBase.TimeRule.NIGHT
            cap = 600
            light = true
            color = ColorSetting("fireflies.color", "Color",
                "The fireflies' light; with a gradient each one takes its own shade of it.", -2556054)
            densityHelp = "How many fireflies there are."
        }
    }
}
