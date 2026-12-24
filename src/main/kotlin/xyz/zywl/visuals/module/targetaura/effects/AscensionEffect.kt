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
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class AscensionEffect(module: TargetAuraModule) : AuraEffect(
    module,
    EffectType.ASCENSION,
    "ascension",
    ColorSetting("ascension.color", "Color", "Light color (gradient: bottom to top).", -11413),
) {
    @JvmField val height = setting(SliderSetting("ascension.height", "Height", "Height of the light column.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    @JvmField val embers = setting(SliderSetting("ascension.embers", "Embers", "Embers per second.", 0.0, 60.0, 24.0, 1.0).unit("/s"))

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val grow = Easing.outCubic(Easing.clamp01(c.intro / 0.8f))
        val radius = (c.width.toDouble() * 0.5 + 0.28) * sz.toDouble()
        val columnHeight = c.height.toDouble() * 1.35 * height.get() * sz.toDouble() * grow.toDouble()
        val base = c.groundY + 0.01
        val ga = c.groundAlpha
        if (columnHeight > 0.01) {
            shell(c, radius, columnHeight * 0.999, base, inten * ga, c.time * 0.45 * spd.toDouble(), 0.0f, 1.0f)
            shell(c, radius * 0.72, columnHeight * 0.8, base, inten * ga * 0.5f, c.time * 0.65 * spd.toDouble(), 0.37f, 0.8f)
        }
        val a = inten * ga
        if (a > 0.003f) {
            RenderState.decal(true)
            Vfx.flatSprite(Textures.GROUND_GLOW, c.x, base + 0.005, c.z, radius * 1.6 * (0.5 + 0.5 * grow.toDouble()), 0.0, alpha(color(c, 0.0f), 0.5f * a))
            Vfx.flatRing(Textures.LINE_GLOW, c.x, base + 0.005, c.z, radius, 0.3 * sz.toDouble(), 96, alpha(color(c, 0.0f), 0.55f * a))
            Vfx.flatRing(Textures.LINE_CORE, c.x, base + 0.005, c.z, radius, 0.03 * sz.toDouble(), 96, core(color(c, 0.0f), 0.9f * a))
            RenderState.decal(false)
        }
        emitEmbers(c, sz, radius, spd)
    }

    private fun shell(c: EffectContext, radius: Double, h: Double, base: Double, alpha: Float, scroll: Double, uOffset: Float, streakScale: Float) {
        if (alpha <= 0.003f) return
        val cam = c.cam!!
        for (s in 0 until SEGMENTS) {
            val a0 = Math.PI * 2 * s.toDouble() / SEGMENTS
            val a1 = Math.PI * 2 * (s + 1).toDouble() / SEGMENTS
            val c0 = Math.cos(a0)
            val s0 = Math.sin(a0)
            val c1 = Math.cos(a1)
            val s1 = Math.sin(a1)
            val x0 = c.x + c0 * radius
            val z0 = c.z + s0 * radius
            val x1 = c.x + c1 * radius
            val z1 = c.z + s1 * radius
            val edge0 = edge(cam, x0, z0, c0, s0)
            val edge1 = edge(cam, x1, z1, c1, s1)
            val u0 = s.toFloat() / SEGMENTS * 3.0f + uOffset
            val u1 = (s + 1).toFloat() / SEGMENTS * 3.0f + uOffset
            for (l in 0 until LEVELS) {
                val f0 = l.toFloat() / LEVELS
                val f1 = (l + 1).toFloat() / LEVELS
                val y0 = base + h * f0.toDouble()
                val y1 = base + h * f1.toDouble()
                val fade0 = Math.pow((1.0f - f0).toDouble(), 1.7).toFloat()
                val fade1 = Math.pow((1.0f - f1).toDouble(), 1.7).toFloat()
                val col0 = color(c, f0)
                val col1 = color(c, f1)
                val v0 = (f0.toDouble() * 1.2 * streakScale.toDouble() - scroll).toFloat()
                val v1 = (f1.toDouble() * 1.2 * streakScale.toDouble() - scroll).toFloat()
                Vfx.quadUV(
                    Textures.STREAKS,
                    x0, y0, z0, u0.toDouble(), v0.toDouble(), alpha(col0, alpha * fade0 * edge0),
                    x1, y0, z1, u1.toDouble(), v0.toDouble(), alpha(col0, alpha * fade0 * edge1),
                    x1, y1, z1, u1.toDouble(), v1.toDouble(), alpha(col1, alpha * fade1 * edge1),
                    x0, y1, z0, u0.toDouble(), v1.toDouble(), alpha(col1, alpha * fade1 * edge0),
                )
            }
        }
    }

    private fun emitEmbers(c: EffectContext, sz: Float, radius: Double, spd: Float) {
        val rate = embers.getFloat()
        if (rate <= 0.0f || !c.spawnParticles) return
        val s = c.state!!
        s.emitAccumulator += c.dt * rate
        val r = s.random
        while (s.emitAccumulator >= 1.0f) {
            s.emitAccumulator -= 1.0f
            val angle = r.nextDouble() * (Math.PI * 2)
            val dist = Math.sqrt(r.nextDouble()) * radius * 0.9
            val size = (0.045f + 0.03f * r.nextFloat()) * sz
            val tangential = (r.nextFloat() - 0.5f) * 0.3f
            c.particles!!.spawn(
                1, c.worldX + Math.cos(angle) * dist, c.worldGroundY + 0.05 + r.nextDouble() * 0.3, c.worldZ + Math.sin(angle) * dist,
                (-Math.sin(angle)).toFloat() * tangential, (0.7f + 0.6f * r.nextFloat()) * spd, Math.cos(angle).toFloat() * tangential,
                1.1f + 0.7f * r.nextFloat(), size, size * 0.3f, color(c, r.nextFloat() * 0.6f), -0.1f, 0.25f, 0.05f, r.nextFloat(),
            )
        }
    }

    private companion object {
        const val SEGMENTS = 48
        const val LEVELS = 6

        fun edge(cam: Camera, x: Double, z: Double, nx: Double, nz: Double): Float {
            val vx = cam.posX - x
            val vz = cam.posZ - z
            val len = Math.sqrt(vx * vx + vz * vz)
            if (len < 1.0e-9) return 1.0f
            val facing = Math.abs((nx * vx + nz * vz) / len).toFloat()
            return 0.3f + 0.7f * Math.pow((1.0f - facing).toDouble(), 1.2).toFloat()
        }
    }
}
