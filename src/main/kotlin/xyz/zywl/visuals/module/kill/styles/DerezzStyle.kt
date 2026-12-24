/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.module.kill.SkinDust
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.DissolveShader
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class DerezzStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.DEREZZ, ColorSetting("derezz.color", "Color", "Color of the glitch lines and the edge.", -12782849)
) {
    private val glitch = setting(SliderSetting("derezz.glitch", "Glitch Time", "How long the body glitches before it breaks up.", 0.2, 1.5, 0.7, 0.05).unit(" s"))
    private val voxel = setting(SliderSetting("derezz.voxel", "Voxel Size", "How big the cubes are.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val floatSpeed = setting(SliderSetting("derezz.float", "Float Speed", "How fast the cubes rise.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    override fun seconds(fx: KillFx): Float = glitch.getFloat() + BREAK + 1.6f

    override fun start(fx: KillFx) {
        val state = State()
        fx.data = state
        val v = voxel.getFloat()
        val wanted = fx.count(380.0f / (v * v) * (if (fx.crit) 1.3f else 1.0f), false)
        state.voxels.sample(fx, Math.min(MAX_VOXELS, wanted)) { x, y, z ->
            val h = Easing.clamp01(((y - fx.ctx.feetY) / 2.0).toFloat())
            val noise = DissolveShader.noiseAt(x - fx.ctx.body.pose.x, y - fx.ctx.body.pose.y, z - fx.ctx.body.pose.z)
            DissolveShader.thresholdAt(h, noise, 0.25f, 0.06f)
        }
    }

    private fun breaking(fx: KillFx): Float = Easing.clamp01((fx.t - glitch.getFloat()) / BREAK)

    override fun update(fx: KillFx, dt: Float) {
        val state = fx.data as State
        val d = state.voxels
        val p = breaking(fx)
        val rng = fx.rng
        val size = 0.07f * voxel.getFloat() * fx.size
        val sizeD = size.toDouble()
        while (d.next < d.count && d.at[d.next] <= p) {
            val i = d.next
            d.next++
            var x = fx.ctx.feetX + d.x[i].toDouble()
            var y = fx.ctx.feetY + d.y[i].toDouble()
            var z = fx.ctx.feetZ + d.z[i].toDouble()
            x = Math.floor(x / sizeD) * sizeD + sizeD * 0.5
            y = Math.floor(y / sizeD) * sizeD + sizeD * 0.5
            z = Math.floor(z / sizeD) * sizeD + sizeD * 0.5
            val up = (0.8f + rng.next() * 0.9f) * floatSpeed.getFloat()
            fx.particles.spawn(
                10, x, y, z, rng.signed() * 0.25f, up, rng.signed() * 0.25f, 1.1f + rng.next() * 0.8f, size
            ).end(0.0f).drag(0.6f).color(d.color[i]).alpha(fx.opacity).flags(8)
                .spin(0.0f, rng.signed() * 2.0f).axis(0.0f, 1.0f, 0.0f).fade(0.0f, 0.55f)
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val state = fx.data as State
        val t = fx.t
        val a = fx.alpha()
        val p = breaking(fx)
        if (p >= 1.0f) return
        val bucket = (t / 0.055f).toInt()
        val strength = Easing.smoothstep(0.0f, 0.12f, t) * (if (fx.crit) 1.4f else 1.0f)
        var rx = Vfx.camera().rightX
        var rz = Vfx.camera().rightZ
        val length = Math.sqrt(rx * rx + rz * rz)
        if (length > 1.0E-4) {
            rx /= length
            rz /= length
        }
        state.jitter.seed(fx.seed, bucket)
        val flicker = state.jitter.next() < 0.18f
        val bodyA = if (flicker) 0.45f else 1.0f
        val bottom = fx.ctx.feetY - 0.05
        val height = 0.3
        val shader = DissolveShader.available() && p > 0.0f
        for (b in 0 until BANDS) {
            val y0 = bottom + b * height
            val y1 = y0 + height
            val glitched = state.jitter.next() < 0.45f * strength
            val shove = if (glitched) state.jitter.signed().toDouble() * 0.16 * strength else 0.0
            val band = state.bands[b]
            for (i in 0 until 6) {
                val part = band[i]
                part.copy(fx.rest[i])
                part.x += rx * shove
                part.z += rz * shove
                part.clip = true
                part.cnx = 0.0
                part.cny = 1.0
                part.cnz = 0.0
                part.cd = y0
                part.clip2 = true
                part.c2x = 0.0
                part.c2y = -1.0
                part.c2z = 0.0
                part.c2d = -y1
                part.capColor = 0
            }
            fx.look.tintAmount = 0.0f
            fx.look.dissolve = -1.0f
            fx.look.alpha = bodyA
            fx.look.glow = color.getColor(0.5f)
            fx.look.glowAmount = if (glitched) 0.35f else 0.08f
            if (shader) {
                fx.look.dissolve = p
                fx.look.sweepX = 0.0
                fx.look.sweepY = 1.0
                fx.look.sweepZ = 0.0
                fx.look.sweepFrom = fx.ctx.feetY
                fx.look.sweepLength = 2.0
                fx.look.dissolveNoise = 0.25f
                fx.look.edgeColor = color.getColor(0.5f) or OPAQUE
                fx.look.edgeWidth = 0.06f
            } else if (p > 0.0f) {
                fx.look.alpha = bodyA * (1.0f - p)
            }
            fx.drawParts(f, band)
            if (!glitched || !(p <= 0.0f)) continue
            for (g in 0 until 2) {
                val side = (if (g == 0) 1.0 else -1.0) * 0.045 * strength
                for (i in 0 until 6) {
                    band[i].x += rx * side
                    band[i].z += rz * side
                }
                fx.look.tint = if (g == 0) -54742 else -13959169
                fx.look.tintAmount = 1.0f
                fx.look.alpha = 0.5f * bodyA
                fx.look.glowAmount = 0.0f
                fx.drawParts(f, band)
                for (i in 0 until 6) {
                    band[i].x -= rx * side
                    band[i].z -= rz * side
                }
            }
        }
        fx.look.tintAmount = 0.0f
        fx.look.dissolve = -1.0f
        fx.look.alpha = 1.0f
        fx.look.glowAmount = 0.0f
        RenderState.additive()
        if (p <= 0.0f && !fx.lod) {
            for (k in 0 until 3) {
                val y = fx.ctx.feetY + (t.toDouble() * 1.3 + k * 0.37) % 1.0 * 2.0
                val hw = 0.45 * fx.size
                Vfx.line(
                    Textures.LINE_GLOW, f.rx(fx.ctx.feetX - rx * hw), f.ry(y), f.rz(fx.ctx.feetZ - rz * hw),
                    f.rx(fx.ctx.feetX + rx * hw), f.ry(y), f.rz(fx.ctx.feetZ + rz * hw), 0.05 * fx.size,
                    ColorUtil.mulAlpha(color.getColor(0.5f), 0.55f * a * strength), ColorUtil.mulAlpha(color.getColor(0.5f), 0.55f * a * strength)
                )
            }
        }
    }

    private class State {
        val bands = Array(BANDS) { BodyProxy.newParts() }
        val voxels = SkinDust(MAX_VOXELS)
        val jitter = Rng()
    }

    private companion object {
        const val BANDS = 7
        const val BREAK = 0.45f
        const val MAX_VOXELS = 700
        const val OPAQUE = -0x1000000
    }
}
