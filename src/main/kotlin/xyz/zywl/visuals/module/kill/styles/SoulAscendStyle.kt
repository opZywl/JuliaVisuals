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
import xyz.zywl.visuals.render.PoseSnapshot
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SoulAscendStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SOUL_ASCEND,
    ColorSetting("soul.color", "Color", "Color of the soul, its halo and sparkles.", -6297601),
) {
    private val ghost = Silhouette.Look()
    private val point = DoubleArray(3)
    private val rise = setting(SliderSetting("soul.rise", "Rise Height", "How high the soul rises before it dissolves.", 1.5, 5.0, 3.0, 0.25).unit(" blocks"))
    private val riseSpeed = setting(SliderSetting("soul.speed", "Rise Speed", "How fast it rises.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val halo = setting(BooleanSetting("soul.halo", "Halo", "A thin ring floating over the soul's head.", true))

    private fun riseSeconds(): Float = 2.2f / riseSpeed.getFloat()

    override fun seconds(fx: KillFx): Float = 0.3f + riseSeconds() + 0.9f

    override fun start(fx: KillFx) {
        val s = State()
        s.pose.copy(fx.ctx.body.pose)
        s.pose.deathAngle = 0.0f
        s.pose.limbSwingAmount = 0.0f
        s.pose.swingProgress = 0.0f
        s.pose.sneaking = false
        s.pose.netHeadYaw = 0.0f
        s.pose.headPitch = -8.0f
        s.pose.heldItemRight = 0
        fx.data = s
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State?
        val t = fx.t
        val a = fx.alpha()
        val up = Easing.inOutSine(Easing.clamp01((t - 0.3f) / riseSeconds()))
        val height = Math.min(if (fx.preview) 1.6 else 1.0E9, (rise.getFloat() * fx.size) * (if (fx.crit) 1.25 else 1.0))
        val leave = Easing.clamp01((t - 0.3f - riseSeconds() * 0.85f) / 0.9f)
        fx.look.alpha = 1.0f - Easing.smoothstep(0.35f, 0.3f + riseSeconds() * 0.8f, t)
        fx.look.glow = color.getColor(0.3f)
        fx.look.glowAmount = 0.35f * (1.0f - Easing.smoothstep(0.2f, 1.2f, t)) * Easing.smoothstep(0.0f, 0.25f, t)
        fx.drawBody(f)
        fx.look.alpha = 1.0f
        fx.look.glowAmount = 0.0f
        RenderState.additive()
        val sway = Math.sin(t * 2.1) * 0.12 * up
        val swayZ = Math.sin(t * 1.6 + 1.0) * 0.07 * up
        val dy = height * up
        val emerge = Easing.smoothstep(0.05f, 0.45f, t)
        val ga = a * emerge * (1.0f - Easing.smoothstep(0.6f, 1.0f, leave))
        if (ga > 0.003f) {
            ghost.reset()
            ghost.color = color
            ghost.alpha = ga
            ghost.fill = 0.24f
            ghost.rim = 0.75f
            ghost.inflate = 0.35f
            ghost.rimWidth = 0.9f
            ghost.additive = true
            ghost.shiftX = sway
            ghost.shiftY = dy
            ghost.shiftZ = swayZ
            ghost.dissolve = if (leave > 0.0f) leave * 1.1f else -1.0f
            Silhouette.draw(s!!.pose, f.viewX, f.viewY, f.viewZ, ghost)
            val rate = if (leave > 0.0f) 120.0f else 10.0f
            s.sparkled += rate * f.dt * (if (fx.lod) 0.4f else 1.0f) * fx.intensity
            while (s.sparkled >= 1.0f) {
                s.sparkled -= 1.0f
                Silhouette.randomPoint(fx.rng.next(), fx.rng.next(), fx.rng.next(), point)
                fx.particles.spawn(
                    5, point[0], point[1], point[2], fx.rng.signed() * 0.3f, 0.4f + fx.rng.next() * 0.6f, fx.rng.signed() * 0.3f,
                    0.7f + fx.rng.next() * 0.5f, (0.06f + fx.rng.next() * 0.05f) * fx.size,
                ).drag(0.8f).color(color, fx.rng.next()).alpha(fx.opacity).flags(2)
            }
        }
        if (halo.get() && ga > 0.01f) {
            val hx = f.rx(fx.ctx.feetX + sway)
            val hy = f.ry(fx.ctx.feetY + 2.15 + dy)
            val hz = f.rz(fx.ctx.feetZ + swayZ)
            val ha = ga * Easing.smoothstep(0.25f, 0.7f, t)
            val r = 0.3 * fx.size
            val c = color.getColor(0.9f)
            Vfx.flatRing(Textures.LINE_GLOW, hx, hy, hz, r, 0.16 * fx.size, 48, alpha(c, 0.55f * ha))
            Vfx.flatRing(Textures.LINE_CORE, hx, hy, hz, r, 0.035 * fx.size, 48, core(c, 0.95f * ha))
            Vfx.sprite(Textures.GLOW, hx, hy, hz, 0.9 * fx.size, 0.0f, alpha(ColorUtil.core(c), 0.25f * ha * Math.max(0.3f, fx.glow)))
        }
        val lift = a * Easing.smoothstep(0.1f, 0.4f, t) * (1.0f - Easing.smoothstep(0.6f, 1.6f, t))
        if (lift > 0.01f) {
            Vfx.sprite(Textures.GLOW, f.rx(fx.ctx.midX()), f.ry(fx.ctx.midY() + 0.3), f.rz(fx.ctx.midZ()), 2.2 * fx.size, 0.0f, alpha(color.getColor(0.4f), 0.3f * lift * Math.max(0.3f, fx.glow)))
        }
    }

    private class State {
        val pose = PoseSnapshot()
        var sparkled = 0.0f
    }
}
