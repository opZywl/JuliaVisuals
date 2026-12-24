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
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class PulseWaveEffect(module: TargetAuraModule) : AuraEffect(
    module,
    EffectType.PULSE_WAVE,
    "pulse",
    ColorSetting("pulse.color", "Color", "Wave color (gradient: young to old wave).", -13176371),
) {
    @JvmField val interval = setting(SliderSetting("pulse.interval", "Interval", "Time between waves.", 0.3, 3.0, 1.0, 0.05).unit("s"))
    @JvmField val thickness = setting(SliderSetting("pulse.thickness", "Thickness", "Width of each wave.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    override fun render(c: EffectContext) {
        val sz = size(c)
        val a = intensity(c) * c.groundAlpha
        if (a <= 0.003f) {
            return
        }
        val spd = speed()
        val thick = thickness.getFloat()
        val every = interval.get()
        val duration = 1.35 / spd.toDouble()
        val maxRadius = 2.3 * sz.toDouble()
        val x = c.x
        val y = c.groundY + 0.015
        val z = c.z

        RenderState.decal(true)
        val newest = Math.floor(c.time / every).toInt()
        for (k in newest downTo 0) {
            val age = c.time - k.toDouble() * every
            if (age >= duration) break
            val p = (age / duration).toFloat()
            val radius = Math.max(0.05, maxRadius * Easing.outCubic(p).toDouble())
            val width = (0.14 + 0.45 * p.toDouble()) * thick.toDouble() * sz.toDouble()
            val fade = Math.pow((1.0f - p).toDouble(), 1.3).toFloat()
            val col = color(c, p)
            Vfx.flatBand(Textures.WAVE, x, y, z, Math.max(0.0, radius - width), radius, 0.0, Math.PI * 2, 128, alpha(col, 0.85f * fade * a))
        }
        for (k in newest downTo 0) {
            val age = c.time - k.toDouble() * every
            if (age >= duration) break
            val p = (age / duration).toFloat()
            val radius = Math.max(0.05, maxRadius * Easing.outCubic(p).toDouble())
            val fade = Math.pow((1.0f - p).toDouble(), 1.3).toFloat()
            Vfx.flatRing(Textures.LINE_CORE, x, y, z, radius, 0.032 * sz.toDouble() * thick.toDouble(), 128, core(color(c, p), 0.85f * fade * a))
        }

        val flash = Math.exp(-(c.time - newest.toDouble() * every) * 5.0).toFloat()
        Vfx.flatSprite(
            Textures.GLOW, x, y, z, 0.6 * sz.toDouble() * (1.0 + 0.35 * flash.toDouble()), 0.0,
            alpha(color(c, 0.0f), (0.25f + 0.5f * flash) * a),
        )
        Vfx.flatRing(Textures.LINE_GLOW, x, y, z, 0.42 * sz.toDouble(), 0.16 * sz.toDouble(), 96, alpha(color(c, 0.0f), (0.2f + 0.3f * flash) * a))
        Vfx.flatRing(Textures.LINE_CORE, x, y, z, 0.42 * sz.toDouble(), 0.025 * sz.toDouble(), 96, core(color(c, 0.0f), (0.35f + 0.45f * flash) * a))
        RenderState.decal(false)
    }
}
