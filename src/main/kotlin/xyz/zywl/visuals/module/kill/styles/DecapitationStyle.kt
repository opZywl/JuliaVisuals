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
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class DecapitationStyle(module: KillEffectsModule) : KillStyleBase(
    module,
    KillStyle.DECAPITATION,
    ColorSetting("decap.color", "Color", "Color of the burst and the neck.", -50340),
) {
    private val neck = DoubleArray(3)
    private val launch = setting(SliderSetting("decap.launch", "Launch Strength", "How hard the head flies off.", 0.3, 2.0, 1.0, 0.05).unit("x"))
    private val spin = setting(SliderSetting("decap.spin", "Spin", "How fast the head spins.", 0.0, 2.0, 1.0, 0.05).unit("x"))
    private val body = setting(ModeSetting("decap.body", "Body", "What the body does after a beat.", Body::class.java, Body.COLLAPSE))
    private val burstSize = setting(SliderSetting("decap.burst", "Burst Size", "How much comes out of the neck.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    override fun seconds(fx: KillFx): Float = 2.6f

    override fun leavesBody(): Boolean = true

    override fun start(fx: KillFx) {
        fx.data = State()
        val r = fx.ragdoll()
        r.detach(0)
        r.hold()
        val head = r.parts[0]
        head.restitution = 0.42f
        head.friction = 0.3f
        var dx = fx.ctx.dirX
        var dz = fx.ctx.dirZ
        var hl = Math.sqrt(dx * dx + dz * dz)
        if (hl < 1.0e-4) {
            dx = 0.0
            dz = 1.0
            hl = 1.0
        }
        val speed = 4.2 * launch.getFloat().toDouble() * (if (fx.crit) 1.35 else 1.0) * Math.sqrt(fx.size.toDouble()) * (if (fx.preview) 0.4 else 1.0)
        val up = 3.6 * launch.getFloat().toDouble() * (if (fx.crit) 1.2 else 1.0) + Math.max(0.0, -fx.ctx.dirY) * 1.5
        val w = 11.0 * spin.getFloat().toDouble()
        dx /= hl
        dz /= hl
        head.setVelocity(
            dx * speed + fx.ctx.body.vx * 0.5,
            up,
            dz * speed + fx.ctx.body.vz * 0.5,
            dz * w + (fx.rng.signed() * 2.0f).toDouble(),
            (fx.rng.signed() * 3.0f).toDouble(),
            -dx * w + (fx.rng.signed() * 2.0f).toDouble(),
            0.008333333333333333,
        )
        neckBurst(fx, 1.0f)
    }

    private fun neckPoint(fx: KillFx) {
        val b = fx.parts[1]
        val k = 0.3515625
        neck[0] = b.x - b.r[1] * k
        neck[1] = b.y - b.r[4] * k
        neck[2] = b.z - b.r[7] * k
    }

    private fun neckBurst(fx: KillFx, amount: Float) {
        if (burstSize.getFloat() <= 0.0f || fx.lod && amount < 1.0f) return
        fx.applyRagdoll()
        neckPoint(fx)
        val b = fx.parts[1]
        val ux = -b.r[1]
        val uy = -b.r[4]
        val uz = -b.r[7]
        val n = fx.count(22.0f * burstSize.getFloat() * amount, true)
        fx.burst(neck[0], neck[1], neck[2], ux + fx.ctx.dirX * 0.4, uy, uz + fx.ctx.dirZ * 0.4, n, 3.8f * (0.6f + 0.4f * amount), 0.45f)
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State
        val r = fx.ragdoll()
        if (s.spurts < 3 && fx.t >= s.nextSpurt) {
            ++s.spurts
            s.nextSpurt += 0.11f
            neckBurst(fx, 0.35f)
        }
        if (!s.let && fx.t >= BEAT && body.get() != Body.STAY) {
            s.let = true
            if (body.get() == Body.FALL_OVER) {
                r.stiffness = 1.0f
                r.wake()
                val b = fx.parts[1]
                r.fling(b.x, b.y + 0.4, b.z, 0.0, 0.0, 0.0, fx.ctx.dirX, 0.0, fx.ctx.dirZ, 0.6, 2.2)
            } else {
                r.stiffness = 0.0f
                r.wake()
                val b = fx.parts[1]
                r.fling(b.x, b.y, b.z, 0.0, 0.0, 0.0, fx.ctx.dirX * 0.4, -1.0, fx.ctx.dirZ * 0.4, 1.2, 1.2)
            }
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        fx.look.glowAmount = 0.0f
        fx.drawBody(f)
        val a = fx.alpha() * (1.0f - fx.endPhase())
        if (a <= 0.01f) return
        neckPoint(fx)
        val b = fx.parts[1]
        val hx = 0.234375
        val hz = 0.1171875
        val rx = b.r[0] * hx
        val ry = b.r[3] * hx
        val rz = b.r[6] * hx
        val fx2 = b.r[2] * hz
        val fy2 = b.r[5] * hz
        val fz2 = b.r[8] * hz
        val ox = -b.r[1] * 0.004
        val oy = -b.r[4] * 0.004
        val oz = -b.r[7] * 0.004
        val cx = f.rx(neck[0]) + ox
        val cy = f.ry(neck[1]) + oy
        val cz = f.rz(neck[2]) + oz
        if (fx.classicRed) {
            RenderState.translucent(false)
            val c = alpha(-9565429, a)
            Vfx.quad(
                cx - rx - fx2, cy - ry - fy2, cz - rz - fz2,
                cx + rx - fx2, cy + ry - fy2, cz + rz - fz2,
                cx + rx + fx2, cy + ry + fy2, cz + rz + fz2,
                cx - rx + fx2, cy - ry + fy2, cz - rz + fz2,
                c, c, c, c,
            )
            Vfx.flush()
            RenderState.additive()
        } else {
            val c = alpha(color.getColor(0.5f), a * 0.9f)
            val hot = core(color.getColor(0.5f), a)
            Vfx.quadUV(
                Textures.GLOW,
                cx - rx - fx2, cy - ry - fy2, cz - rz - fz2, 0.0, 0.0, c,
                cx + rx - fx2, cy + ry - fy2, cz + rz - fz2, 1.0, 0.0, c,
                cx + rx + fx2, cy + ry + fy2, cz + rz + fz2, 1.0, 1.0, hot,
                cx - rx + fx2, cy - ry + fy2, cz - rz + fz2, 0.0, 1.0, c,
            )
            val glow = Math.max(0.3f, fx.glow) * (1.0f - Easing.smoothstep(0.3f, 1.4f, fx.t))
            Vfx.sprite(Textures.GLOW, cx, cy, cz, 0.7 * fx.size.toDouble(), 0.0f, alpha(ColorUtil.core(color.getColor(0.5f)), 0.5f * a * glow))
        }
    }

    internal enum class Body(private val label: String, private val help: String) : Displayable {
        COLLAPSE("Collapse", "Crumples to the ground"),
        FALL_OVER("Fall Over", "Topples like a plank"),
        STAY("Stay Standing", "Stays on its feet");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class State {
        @JvmField var let = false
        @JvmField var spurted = false
        @JvmField var nextSpurt = 0.08f
        @JvmField var spurts = 0
    }

    private companion object {
        const val BEAT = 0.45f
    }
}
