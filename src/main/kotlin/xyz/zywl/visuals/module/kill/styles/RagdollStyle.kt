/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class RagdollStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.RAGDOLL,
    ColorSetting("ragdoll.color", "Color", "Color of the impact sparks and the flash.", -45206),
) {
    private val fling = setting(SliderSetting("ragdoll.fling", "Fling Strength", "How hard the body is thrown.", 0.2, 3.0, 1.0, 0.05).unit("x"))
    private val stiffness = setting(SliderSetting("ragdoll.stiffness", "Stiffness", "Limp (0) to stiff (1): how much the body keeps the pose it died in.", 0.0, 1.0, 0.15, 0.05))
    private val bounce = setting(SliderSetting("ragdoll.bounce", "Bounciness", "How much it bounces off the ground and walls.", 0.0, 0.8, 0.3, 0.05))
    private val gravity = setting(SliderSetting("ragdoll.gravity", "Gravity", "How heavy the body falls.", 0.4, 2.0, 1.0, 0.05).unit("x"))

    override fun seconds(fx: KillFx): Float = 2.4f

    override fun leavesBody(): Boolean = true

    override fun start(fx: KillFx) {
        val r = fx.ragdoll()
        r.gravity = 26.0f * gravity.getFloat()
        r.stiffness = stiffness.getFloat()
        for (b in r.parts) {
            b.restitution = bounce.getFloat()
            b.friction = 0.55f
        }
        val ctx = fx.ctx
        var dx = ctx.dirX
        var dy = ctx.dirY
        var dz = ctx.dirZ
        if (dy < -0.45) {
            val h = Math.sqrt(dx * dx + dz * dz)
            val k = if (h < 1.0E-4) 0.0 else Math.sqrt(0.7975) / h
            dx *= k
            dz *= k
            dy = -0.45
        }
        val strength = 6.5 * fling.getFloat() * (if (fx.crit) 1.55 else 1.0) * Math.sqrt(fx.size.toDouble()) * (if (fx.preview) 0.35 else 1.0)
        r.fling(
            ctx.impactX, ctx.impactY, ctx.impactZ,
            ctx.body.vx * 0.6, ctx.body.vy * 0.3, ctx.body.vz * 0.6,
            dx, dy, dz, strength, 5.0 * fling.getFloat() * (if (fx.crit) 1.4 else 1.0),
        )
        if (!fx.lod) {
            fx.burst(ctx.impactX, ctx.impactY, ctx.impactZ, dx, dy, dz, fx.count(if (fx.crit) 26.0f else 16.0f, false), 5.5f, 0.55f)
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.18f, fx.t)
        fx.look.glow = fx.color(0.5f)
        fx.look.glowAmount = flash * 0.85f * Math.min(1.0f, 0.4f + fx.glow)
        fx.drawBody(f)
    }
}
