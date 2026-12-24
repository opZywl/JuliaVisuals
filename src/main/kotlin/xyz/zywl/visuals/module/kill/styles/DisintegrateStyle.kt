/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.module.kill.SkinDust
import xyz.zywl.visuals.render.DissolveShader
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class DisintegrateStyle(module: KillEffectsModule) : KillStyleBase(
    module,
    KillStyle.DISINTEGRATE,
    ColorSetting("disintegrate.color", "Edge Glow", "Color of the burning edge and the embers.", -34257),
) {
    private val start = setting(ModeSetting("disintegrate.start", "Start Point", "Where the crumbling begins.", Start::class.java, Start.HIT_POINT))
    private val sweepSpeed = setting(SliderSetting("disintegrate.speed", "Crumble Speed", "How fast the edge sweeps across the body.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val dust = setting(SliderSetting("disintegrate.dust", "Dust Amount", "How many specks the body turns into.", 0.25, 2.0, 1.0, 0.05).unit("x"))
    private val drift = setting(SliderSetting("disintegrate.drift", "Drift", "How far the dust drifts away.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    private fun sweepSeconds(fx: KillFx): Float = SWEEP / sweepSpeed.getFloat() * (if (fx.crit) 0.8f else 1.0f)

    override fun seconds(fx: KillFx): Float = FREEZE + sweepSeconds(fx) + DRIFT_OUT

    private fun edge(fx: KillFx): Float = if (fx.crit) 0.12f else 0.08f

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        when (start.get()) {
            Start.TOP_DOWN -> {
                s.sx = 0.0
                s.sy = -1.0
                s.sz = 0.0
                s.from = -(fx.ctx.feetY + 2.05)
                s.length = 2.15
            }
            Start.BOTTOM_UP -> {
                s.sx = 0.0
                s.sy = 1.0
                s.sz = 0.0
                s.from = fx.ctx.feetY - 0.1
                s.length = 2.15
            }
            Start.HIT_POINT -> {
                val l = Math.sqrt(fx.ctx.dirX * fx.ctx.dirX + fx.ctx.dirY * fx.ctx.dirY + fx.ctx.dirZ * fx.ctx.dirZ)
                s.sx = fx.ctx.dirX / l
                s.sy = fx.ctx.dirY / l
                s.sz = fx.ctx.dirZ / l
                s.from = fx.ctx.impactX * s.sx + fx.ctx.impactY * s.sy + fx.ctx.impactZ * s.sz - 0.35
                s.length = 1.25
            }
        }
        val edge = edge(fx)
        s.dust.sample(fx, fx.count(900.0f * dust.getFloat(), true)) { x, y, z ->
            val sweep = Easing.clamp01(((x * s.sx + y * s.sy + z * s.sz - s.from) / s.length).toFloat())
            val noise = DissolveShader.noiseAt(x - fx.ctx.body.pose.x, y - fx.ctx.body.pose.y, z - fx.ctx.body.pose.z)
            DissolveShader.thresholdAt(sweep, noise, NOISE, edge)
        }
        val ambience = Core.instance!!.ambience
        if (fx.preview || ambience == null || !ambience.windAt(fx.ctx.midX(), fx.ctx.midY(), fx.ctx.midZ(), s.wind)) {
            s.wind[0] = (fx.ctx.dirX * 1.2).toFloat()
            s.wind[1] = 0.2f
            s.wind[2] = (fx.ctx.dirZ * 1.2).toFloat()
        }
    }

    private fun progress(fx: KillFx): Float = fx.phase(FREEZE, FREEZE + sweepSeconds(fx))

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State
        val d = s.dust
        val p = progress(fx)
        val drifts = drift.getFloat()
        val shader = DissolveShader.available()
        val rng = fx.rng
        while (d.next < d.count && d.at[d.next] <= p) {
            val i = d.next
            ++d.next
            val x = fx.ctx.feetX + d.x[i].toDouble()
            val y = fx.ctx.feetY + d.y[i].toDouble()
            val z = fx.ctx.feetZ + d.z[i].toDouble()
            val vx = s.wind[0] * 0.45f * drifts + rng.signed() * 0.25f
            val vy = s.wind[1] * 0.45f * drifts + (0.25f + rng.next() * 0.55f) * (0.5f + 0.5f * drifts)
            val vz = s.wind[2] * 0.45f * drifts + rng.signed() * 0.25f
            fx.particles.spawn(12, x, y, z, vx, vy, vz, 1.1f + rng.next() * 0.9f, (0.03f + rng.next() * 0.025f) * fx.size)
                .drag(0.7f).end(0.008f).color(d.color[i]).alpha(fx.opacity).fade(0.0f, 0.45f).spin(rng.next() * 6.3f, rng.signed() * 5.0f)
            val draw = rng.next()
            val likelihood = (if (shader) 0.07f else 0.2f) * (if (fx.lod) 0.5f else 1.0f)
            if (!(draw < likelihood)) continue
            fx.particles.spawn(7, x, y, z, vx * 0.6f, vy * 0.8f + 0.3f, vz * 0.6f, 0.5f + rng.next() * 0.5f, (0.04f + rng.next() * 0.03f) * fx.size)
                .drag(1.2f).color(color, rng.next()).alpha(fx.opacity).hot(0.8f)
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State
        val p = progress(fx)
        if (p >= 1.0f) return
        fx.look.tint = -4607318
        fx.look.tintAmount = 0.25f * Easing.smoothstep(0.0f, FREEZE, fx.t)
        fx.look.glow = color.getColor(0.5f)
        fx.look.glowAmount = 0.18f * Easing.smoothstep(0.1f, FREEZE, fx.t) * (1.0f - Easing.smoothstep(0.0f, 0.15f, p)) * Math.max(0.3f, fx.glow)
        if (DissolveShader.available()) {
            fx.look.dissolve = p
            fx.look.sweepX = s.sx
            fx.look.sweepY = s.sy
            fx.look.sweepZ = s.sz
            fx.look.sweepFrom = s.from
            fx.look.sweepLength = s.length
            fx.look.dissolveNoise = NOISE
            fx.look.edgeColor = color.getColor(0.5f) or -0x1000000
            fx.look.edgeWidth = edge(fx)
        } else {
            fx.look.dissolve = -1.0f
            fx.look.alpha = 1.0f - Easing.smoothstep(0.0f, 0.95f, p)
        }
        fx.drawBody(f)
        fx.look.alpha = 1.0f
    }

    internal enum class Start(private val label: String, private val help: String) : Displayable {
        HIT_POINT("Hit Point", "From where the killing blow landed"),
        TOP_DOWN("Top Down", "From the head down"),
        BOTTOM_UP("Bottom Up", "From the feet up");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    private class State {
        @JvmField val dust = SkinDust(MAX_DUST)
        @JvmField var sx = 0.0
        @JvmField var sy = 0.0
        @JvmField var sz = 0.0
        @JvmField var from = 0.0
        @JvmField var length = 0.0
        @JvmField val wind = FloatArray(3)
    }

    private companion object {
        const val FREEZE = 0.35f
        const val SWEEP = 1.6f
        const val DRIFT_OUT = 1.0f
        const val NOISE = 0.5f
        const val MAX_DUST = 1400
    }
}
