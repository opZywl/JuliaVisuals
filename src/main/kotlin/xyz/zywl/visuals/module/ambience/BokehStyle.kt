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
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class BokehStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.BOKEH, spec()) {
    @JvmField val shape = setting(ModeSetting("bokeh.shape", "Shape", "Round or hexagonal (a hexagon aperture).",
        Shape::class.java, Shape.CIRCLE))
    @JvmField val orbSize = setting(SliderSetting("bokeh.orbSize", "Orb Size", "How big the orbs are.",
        0.5, 5.0, 1.8, 0.1).unit(" blocks"))
    @JvmField val softness = setting(SliderSetting("bokeh.softness", "Softness",
        "From a crisp disc with a bright rim to a very soft glow.", 0.0, 100.0, 60.0, 5.0).unit("%"))
    private val flow = FloatArray(3)

    override fun volume(r: Float): Double {
        val far = Math.min(FAR, r)
        val near = Math.min(NEAR, far * 0.5f)
        val band = Math.max(0.5f, highest() - lowest())
        return Math.PI * (far * far - near * near).toDouble() * Math.min(band, 2.0f * far).toDouble()
    }

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        val far = Math.min(FAR, r)
        if (!randomPlace(env, i, far, Math.min(NEAR, far * 0.5f))) return false

        val p = pool
        p.size!![i] = rng.range(0.6f, 1.5f)
        val angle = rng.next().toDouble() * 6.283
        p.a!![i] = Math.cos(angle).toFloat() * rng.range(0.1f, 0.3f)
        p.b!![i] = Math.sin(angle).toFloat() * rng.range(0.1f, 0.3f)
        p.c!![i] = rng.next() * 6.283f
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        val sp = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        p.x!![i] += ((p.a!![i] + flow[0] * 0.3f) * sp * dt).toDouble()
        p.z!![i] += ((p.b!![i] + flow[2] * 0.3f) * sp * dt).toDouble()
        p.y!![i] += (0.08f * Math.sin((p.age!![i] * 0.4f + p.c!![i]).toDouble()).toFloat() * sp * dt).toDouble()
        return true
    }

    protected override fun wrap(env: AmbientEnv, i: Int, r: Float): Boolean = super.wrap(env, i, Math.min(FAR, r))

    override fun draw(env: AmbientEnv) {
        val r = Math.min(FAR, radius(env))
        val soft = softness.getFloat() / 100.0f
        val hex = shape.get() == Shape.HEXAGON
        RenderState.additive()
        if (soft < 1.0f) layer(env, r, if (hex) Textures.BOKEH_HEX else Textures.BOKEH_CIRCLE, 1.0f - soft)
        if (soft > 0.0f) layer(env, r, if (hex) Textures.BOKEH_HEX_SOFT else Textures.BOKEH_CIRCLE_SOFT, soft)
    }

    private fun layer(env: AmbientEnv, r: Float, texture: Int, weight: Float) {
        val s0 = orbSize.getFloat() * size.getFloat()
        val glowK = glowK()
        for (i in 0 until pool.count) {
            val s = s0 * pool.size!![i]
            if (!place(env, i, s)) continue
            val near = Easing.smoothstep(3.0f, 6.0f, dist)
            val shimmer = 0.85f + 0.15f * Math.sin(env.time * 0.7 + pool.c!![i].toDouble()).toFloat()
            val a = fogged(fade(env, i, r)) * near * shimmer * weight * (1.0f + 0.5f * glowK)
            if (!(a > 0.003f)) continue
            Vfx.sprite(texture, rx, ry, rz, s.toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(hash(i, 7)), a))
        }
        Vfx.flush()
    }

    enum class Shape(private val label: String, private val help: String) : Displayable {
        CIRCLE("Circle", "Round discs"),
        HEXAGON("Hexagon", "Six-sided, like a camera's aperture");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private companion object {
        const val NEAR = 5.0f
        const val FAR = 30.0f

        fun spec(): AmbientStyleBase.Spec = AmbientStyleBase.Spec().apply {
            baseDensity = 0.0012f
            opacity = 28.0f
            followWind = 20.0f
            heightMin = 1.0f
            heightMax = 14.0f
            heightLimit = 40.0f
            distance = 40
            cap = 250
            glow = false
            densityHelp = "How many orbs there are."
        }
    }
}
