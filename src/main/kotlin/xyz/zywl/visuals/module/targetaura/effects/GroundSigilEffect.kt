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
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class GroundSigilEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.GROUND_SIGIL, "sigil",
    ColorSetting("sigil.color", "Color", "Sigil color (gradient: center to edge).", ColorSetting.Mode.GRADIENT, -6591489, -12201729, 1.0)
) {
    @JvmField val runes = setting(BooleanSetting("sigil.runes", "Runes", "Band of runes around the outer ring.", true))
    @JvmField val pulse = setting(SliderSetting("sigil.pulse", "Pulse", "How much the brightness breathes.", 0.0, 1.0, 0.5, 0.05))

    override fun render(c: EffectContext) {
        val sz = size(c).toDouble()
        val a = intensity(c) * c.groundAlpha
        if (a <= 0.003f) {
            return
        }
        val spd = speed().toDouble()
        val grow = Easing.outBack(Easing.clamp01(c.intro / 0.9f), 1.1f)
        val radius = 1.05 * sz * grow.toDouble()
        if (radius <= 0.001) {
            return
        }
        val x = c.x
        val y = c.groundY + 0.015
        val z = c.z
        val breathe = 1.0f - pulse.getFloat() * 0.35f * (0.5f + 0.5f * Math.sin(c.time * (Math.PI * 2) * 0.5).toFloat())
        val b = a * breathe
        val spinUp = (1.0f - Easing.outCubic(c.intro)).toDouble() * 2.5
        val outer = c.time * 0.35 * spd + spinUp
        val inner = -c.time * 0.5 * spd - spinUp
        RenderState.decal(true)
        Vfx.flatSprite(Textures.GROUND_GLOW, x, y, z, radius * 1.12, outer, alpha(color(c, 0.6f), 0.28f * b))
        Vfx.flatSprite(Textures.GLOW, x, y, z, radius * 0.45, 0.0, alpha(color(c, 0.0f), 0.45f * b))
        ring(c, Textures.LINE_GLOW, x, y, z, radius * 0.985, 0.12 * sz, 0.35f * b, 1.0f, false)
        ring(c, Textures.LINE_GLOW, x, y, z, radius * 0.72, 0.1 * sz, 0.3f * b, 0.7f, false)
        ring(c, Textures.LINE_CORE, x, y, z, radius, 0.022 * sz, 0.9f * b, 1.0f, true)
        ring(c, Textures.LINE_CORE, x, y, z, radius * 0.9, 0.013 * sz, 0.7f * b, 0.95f, true)
        ring(c, Textures.LINE_CORE, x, y, z, radius * 0.72, 0.016 * sz, 0.85f * b, 0.7f, true)
        ring(c, Textures.LINE_CORE, x, y, z, radius * 0.34, 0.013 * sz, 0.8f * b, 0.35f, true)
        ring(c, Textures.LINE_CORE, x, y, z, radius * 0.12, 0.01 * sz, 0.7f * b, 0.1f, true)
        if (runes.get()) {
            val rr = radius * 0.945
            val half = radius * 0.035
            for (k in 0 until RUNES) {
                val ang = outer + k.toDouble() * (Math.PI * 2) / RUNES.toDouble()
                val cos = Math.cos(ang)
                val sin = Math.sin(ang)
                val u0 = (k % 8).toFloat() / 8.0f
                val u1 = u0 + 0.125f
                Vfx.flatQuad(Textures.RUNES, x + cos * rr, y, z + sin * rr, -sin * half, cos * half, -cos * half, -sin * half, u0, 0.0f, u1, 1.0f, alpha(color(c, 0.95f), 0.9f * b))
            }
        } else {
            for (k in 0 until 24) {
                val ang = outer + k.toDouble() * (Math.PI * 2) / 24.0
                val cos = Math.cos(ang)
                val sin = Math.sin(ang)
                Vfx.flatSprite(Textures.SPARK, x + cos * radius * 0.945, y, z + sin * radius * 0.945, radius * 0.03, 0.0, core(color(c, 0.95f), 0.8f * b))
            }
        }
        val tickColor = core(color(c, 0.78f), 0.75f * b)
        for (k in 0 until TICKS) {
            val ang = inner + k.toDouble() * (Math.PI * 2) / TICKS.toDouble()
            val cos = Math.cos(ang)
            val sin = Math.sin(ang)
            val r1 = radius * (if (k % 4 == 0) 0.74 else 0.77)
            val r2 = radius * 0.85
            Vfx.flatLine(Textures.LINE_CORE, x + cos * r1, z + sin * r1, x + cos * r2, z + sin * r2, y, 0.011 * sz, tickColor, tickColor)
        }
        val sr = radius * 0.72
        val draw = Easing.clamp01((c.intro - 0.2f) / 0.7f)
        for (pass in 0 until 2) {
            val tex = if (pass == 0) Textures.LINE_GLOW else Textures.LINE_CORE
            val width = if (pass == 0) 0.07 * sz else 0.015 * sz
            for (k in 0 until 8) {
                val line = Easing.outCubic(Easing.clamp01(draw * 1.8f - k.toFloat() * 0.1f))
                if (line <= 0.0f) continue
                val a1 = inner + k.toDouble() * (Math.PI * 2) / 8.0
                val a2 = inner + (k + 3).toDouble() * (Math.PI * 2) / 8.0
                val x1 = x + Math.cos(a1) * sr
                val z1 = z + Math.sin(a1) * sr
                var x2 = x + Math.cos(a2) * sr
                var z2 = z + Math.sin(a2) * sr
                x2 = x1 + (x2 - x1) * line.toDouble()
                z2 = z1 + (z2 - z1) * line.toDouble()
                val col = color(c, 0.5f)
                val lc = if (pass == 0) alpha(col, 0.3f * b) else core(col, 0.85f * b)
                Vfx.flatLine(tex, x1, z1, x2, z2, y, width, lc, lc)
            }
        }
        val hex = core(color(c, 0.3f), 0.75f * b)
        for (k in 0 until 6) {
            val a1 = outer * 1.5 + k.toDouble() * (Math.PI * 2) / 6.0
            val a2 = outer * 1.5 + (k + 1).toDouble() * (Math.PI * 2) / 6.0
            val r = radius * 0.34
            Vfx.flatLine(Textures.LINE_CORE, x + Math.cos(a1) * r, z + Math.sin(a1) * r, x + Math.cos(a2) * r, z + Math.sin(a2) * r, y, 0.012 * sz, hex, hex)
        }
        RenderState.decal(false)
    }

    private fun ring(c: EffectContext, tex: Int, x: Double, y: Double, z: Double, radius: Double, width: Double, a: Float, radial: Float, crisp: Boolean) {
        val col = color(c, radial)
        Vfx.flatRing(tex, x, y, z, radius, width, 128, if (crisp) core(col, a) else alpha(col, a))
    }

    private companion object {
        const val RUNES = 12
        const val TICKS = 48
    }
}
