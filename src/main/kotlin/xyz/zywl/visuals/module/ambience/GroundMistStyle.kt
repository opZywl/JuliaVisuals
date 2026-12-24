/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class GroundMistStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.GROUND_MIST, spec()) {
    private val flow = FloatArray(3)
    @JvmField val softness = setting(SliderSetting("mist.softness", "Softness", "Softer mist is bigger and fainter.", 0.0, 100.0, 55.0, 5.0).unit("%"))
    @JvmField val skipWater = setting(BooleanSetting("mist.skipWater", "Skip Water", "No mist over water.", true))

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false
        val p = pool
        val ground = p.ground!![i]
        if (ground.isNaN() || ground < 2.0) return false
        if (skipWater.get() && env.liquidAt(p.x!![i], ground - 0.5, p.z!![i])) return false
        p.d!![i] = rng.nextInt(4).toFloat()
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.signed() * 0.08f
        p.c!![i] = rng.next() * 6.283f
        p.e!![i] = (p.y!![i] - ground).toFloat()
        p.size!![i] = rng.range(0.75f, 1.3f)
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        val sp = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val nx = p.x!![i] + (flow[0] * 0.55f * sp * dt).toDouble()
        val nz = p.z!![i] + (flow[2] * 0.55f * sp * dt).toDouble()
        var ny = p.y!![i]
        val ground = if (env.outdoorsOnly) env.groundAt(nx, nz) else p.ground!![i]
        if (ground.isNaN() || ground < 2.0 ||
            skipWater.get() && env.outdoorsOnly && (env.tickCount + i.toLong()) % 10L == 0L && env.liquidAt(nx, ground - 0.5, nz)
        ) return false
        ny += (ground + p.e!![i].toDouble() - ny) * Math.min(1.0, dt.toDouble() * 1.5)
        p.ground!![i] = ground
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        p.a!![i] += p.b!![i] * sp * dt
        return true
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val soft = softness.getFloat() / 100.0f
        val s0 = (3.2f + 2.6f * soft) * size.getFloat()
        val cell = 0.25f
        val order = backToFront(env)
        RenderState.translucent(false)
        for (k in 0 until pool.count) {
            val i = order[k]
            val s = s0 * pool.size!![i]
            if (!place(env, i, s * 0.6f)) continue
            val near = Easing.smoothstep(1.2f, 4.8f, dist)
            val breathe = 0.85f + 0.15f * Math.sin(env.time * 0.35 + pool.c!![i].toDouble()).toFloat()
            val alpha = fade(env, i, r) * near * breathe * (1.0f - 0.35f * soft)
            if (alpha <= 0.003f || fogK >= 1.0f) continue
            val t = Easing.clamp01((pool.e!![i] - lowest()) / Math.max(0.5f, highest() - lowest()))
            val c = fogColor(env, lit(env, color.getColor(t)))
            val u0 = pool.d!![i].toInt().toFloat() * cell
            val angle = pool.a!![i] + pool.b!![i] * speed.getFloat() * 0.05f * (env.partialTicks - 1.0f)
            val scale = s * (0.95f + 0.05f * breathe)
            Vfx.sprite(Textures.MIST_ATLAS, rx, ry, rz, scale.toDouble() * 0.5, scale.toDouble() * 0.38, angle,
                u0, 0.0f, u0 + cell, 1.0f, ColorUtil.mulAlpha(c, alpha))
        }
        Vfx.flush()
    }

    private companion object {
        fun spec() = AmbientStyleBase.Spec().apply {
            baseDensity = 0.02f
            opacity = 30.0f
            glow = false
            followWind = 60.0f
            heightMin = 0.5f
            heightMax = 3.0f
            heightLimit = 10.0f
            cap = 300
            light = true
            color = ColorSetting("mist.color", "Color", "The mist's color; a gradient runs from the ground up.", -2299660)
            densityHelp = "How thick the mist is."
        }
    }
}
