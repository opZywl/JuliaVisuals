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
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class NeonIconEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.NEON_ICON, "neon", ColorSetting("neon.color", "Color", "Neon color.", -12976278),
) {
    @JvmField val symbol: ModeSetting<Symbol> = setting(ModeSetting("neon.symbol", "Symbol", "The neon sign.", Symbol::class.java, Symbol.DOLLAR))
    @JvmField val placement: ModeSetting<Placement> = setting(ModeSetting("neon.placement", "Position", "Where the sign hovers.", Placement::class.java, Placement.ABOVE))
    @JvmField val flicker: SliderSetting = setting(SliderSetting("neon.flicker", "Flicker", "How much the tube flickers.", 0.0, 1.0, 0.4, 0.05))
    @JvmField val footRing: BooleanSetting = setting(BooleanSetting("neon.ring", "Foot Ring", "Thin neon ring around the feet.", true))

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        val index = symbol.get().ordinal
        val grow = Easing.outBack(Easing.clamp01(c.intro / 0.7f), 1.6f)
        val lit = flicker(c, 0, flicker.getFloat()) * inten
        var x = c.x
        var z = c.z
        val y = if (placement.get() == Placement.ABOVE) {
            c.y + c.height.toDouble() + 0.62 + 0.42 * sz.toDouble() + 0.05 * sz.toDouble() * Math.sin(c.time * 1.8 * spd.toDouble())
        } else {
            val cam = c.cam!!
            val dx = cam.posX - c.x
            val dz = cam.posZ - c.z
            val len = Math.sqrt(dx * dx + dz * dz)
            if (len > 1.0E-6) {
                val out = c.width.toDouble() * 0.5 + 0.35
                x += dx / len * out
                z += dz / len * out
            }
            c.y + c.height.toDouble() * 0.55 + 0.03 * Math.sin(c.time * 1.8 * spd.toDouble())
        }
        val quad = 0.62 * sz.toDouble() * grow.toDouble() / 0.64f.toDouble()
        val sway = 0.05f * Math.sin(c.time * 1.3 * spd.toDouble()).toFloat()
        val col = color(c, 0.5f)
        if (grow > 0.001f && lit > 0.003f) {
            Vfx.sprite(Textures.GLOW, x, y, z, quad * 1.15, 0.0f, alpha(col, 0.2f * lit))
            Vfx.sprite(Textures.NEON_GLOW[index], x, y, z, quad, sway, alpha(col, 0.85f * lit))
            Vfx.sprite(Textures.NEON_BODY[index], x, y, z, quad, sway, alpha(col, 0.95f * lit))
            Vfx.sprite(Textures.NEON_CORE[index], x, y, z, quad, sway, core(col, 0.9f * lit))
        }
        if (footRing.get()) {
            val ringLit = flicker(c, 1, flicker.getFloat() * 0.6f) * inten * c.groundAlpha
            val r = 0.62 * sz.toDouble() * grow.toDouble()
            val gy = c.groundY + 0.02
            if (ringLit > 0.003f && r > 0.001) {
                RenderState.decal(true)
                Vfx.flatRing(Textures.LINE_GLOW, c.x, gy, c.z, r, 0.24 * sz.toDouble(), 96, alpha(color(c, 0.0f), 0.55f * ringLit))
                Vfx.flatRing(Textures.LINE_CORE, c.x, gy, c.z, r, 0.035 * sz.toDouble(), 96, core(color(c, 0.0f), 0.95f * ringLit))
                RenderState.decal(false)
            }
        }
    }

    private fun flicker(c: EffectContext, channel: Int, amount: Float): Float {
        val t = c.time
        if (t < 0.45) {
            val step = (t / 0.045).toInt()
            val on = ((POWER_ON shr (9 - Math.min(9, step))) and 1) == 1
            return if (on) 1.0f else 0.12f
        }
        if (amount <= 0.0f) return 1.0f
        val hum = 0.93f + 0.07f * Math.sin(t * 60.0 + channel.toDouble() * 2.1).toFloat()
        val slot = Math.floor(t * 11.0).toInt()
        val roll = hash(c.seed + channel * 7919, slot)
        val dip = if (roll > 1.0f - 0.14f * amount) 0.2f + 0.5f * hash(c.seed + 31 + channel, slot) else 1.0f
        return 1.0f - amount + amount * hum * dip
    }

    enum class Symbol(private val label: String) : Displayable {
        DOLLAR("$"),
        HEART("Heart"),
        SKULL("Skull"),
        CROSSHAIR("Crosshair"),
        STAR("Star");

        override fun displayName(): String = label
        override fun description(): String = ""
    }

    enum class Placement(private val label: String) : Displayable {
        ABOVE("Above"),
        FRONT("In Front");

        override fun displayName(): String = label
        override fun description(): String = ""
    }

    private companion object {
        const val POWER_ON = 873
    }
}
