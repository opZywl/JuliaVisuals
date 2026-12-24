/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.module.kill.SkinDust
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class ShatterStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SHATTER,
    ColorSetting("shatter.color", "Ice", "Color of the ice, its shine and the cracks.", -5708545),
) {
    private val m = DoubleArray(9)
    private val shards = setting(SliderSetting("shatter.shards", "Shard Count", "How many shards the body breaks into.", 0.5, 2.0, 1.0, 0.05).unit("x"))
    private val freeze = setting(SliderSetting("shatter.freeze", "Freeze Time", "How long the body stands frozen before it bursts.", 0.2, 1.5, 0.6, 0.05).unit(" s"))
    private val spread = setting(SliderSetting("shatter.spread", "Spread", "How far the shards fly.", 0.5, 2.0, 1.0, 0.05).unit("x"))

    private fun freezeTime(fx: KillFx): Float = freeze.getFloat() * (if (fx.crit) 0.8f else 1.0f)

    override fun seconds(fx: KillFx): Float = freezeTime(fx) + 1.9f

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        val rng = fx.rng
        val ctx = fx.ctx
        var dx = ctx.dirX
        var dz = ctx.dirZ
        var hl = Math.sqrt(dx * dx + dz * dz)
        if (hl < 1.0E-4) {
            dx = 0.0
            dz = 1.0
            hl = 1.0
        }
        dz /= hl
        val sx = -dz
        dx /= hl
        val sz = dx
        val frontX = ctx.feetX - dx * 0.17
        val frontZ = ctx.feetZ - dz * 0.17
        val startY = Math.max(ctx.feetY + 0.4, Math.min(ctx.feetY + 1.7, ctx.impactY))
        val startS = Math.max(-0.3, Math.min(0.3, (ctx.impactX - ctx.feetX) * sx + (ctx.impactZ - ctx.feetZ) * sz))
        for (k in 0 until CRACKS) {
            var ang = k * 0.6981317007977318 + rng.signed() * 0.3
            var u = startS
            var v = startY
            for (i in 0 until CRACK_POINTS) {
                val o = k * CRACK_POINTS + i
                s.cx[o] = frontX + sx * u
                s.cy[o] = v
                s.cz[o] = frontZ + sz * u
                val step = 0.12 + rng.next() * 0.1
                ang += rng.signed() * 0.6
                u = Math.max(-0.42, Math.min(0.42, u + Math.cos(ang) * step * 0.6))
                v = Math.max(ctx.feetY + 0.05, Math.min(ctx.feetY + 1.95, v + Math.sin(ang) * step))
            }
            s.crackDelay[k] = rng.next() * 0.25f
        }
        s.dust.sample(fx, fx.count(70.0f * shards.getFloat(), true), null)
        s.count = s.dust.count
        for (i in 0 until s.count) {
            s.size[i] = (0.07f + rng.next() * 0.1f) * fx.size * Math.sqrt(1.0 / Math.max(0.5, shards.getFloat().toDouble())).toFloat()
            for (c in 0 until 3) {
                val a = c * 2.1 + rng.signed() * 0.6
                val r = 0.6 + rng.next() * 0.6
                s.shape[i * 6 + c * 2] = (Math.cos(a) * r).toFloat()
                s.shape[i * 6 + c * 2 + 1] = (Math.sin(a) * r).toFloat()
            }
            var axl: Float
            do {
                s.ax[i] = rng.signed()
                s.ay[i] = rng.signed()
                s.az[i] = rng.signed()
                axl = Math.sqrt((s.ax[i] * s.ax[i] + s.ay[i] * s.ay[i] + s.az[i] * s.az[i]).toDouble()).toFloat()
            } while (axl < 0.1f)
            s.ax[i] /= axl
            s.ay[i] /= axl
            s.az[i] /= axl
            s.angle[i] = rng.next() * 6.28f
            s.landed[i] = -1.0f
        }
    }

    private fun burst(fx: KillFx, s: State) {
        s.burst = true
        val rng = fx.rng
        val ctx = fx.ctx
        val k = spread.getFloat() * (if (fx.crit) 1.35 else 1.0) * (if (fx.preview) 0.45 else 1.0)
        for (i in 0 until s.count) {
            s.x[i] = ctx.feetX + s.dust.x[i]
            s.y[i] = ctx.feetY + s.dust.y[i]
            s.z[i] = ctx.feetZ + s.dust.z[i]
            val ox = s.x[i] - ctx.impactX
            val oy = s.y[i] - ctx.impactY
            val oz = s.z[i] - ctx.impactZ
            val ol = Math.max(0.1, Math.sqrt(ox * ox + oy * oy + oz * oz))
            val speed = (2.5 + rng.next() * 3.5) * k
            s.vx[i] = ((ctx.dirX * 0.75 + ox / ol * 0.5 + rng.signed() * 0.3) * speed).toFloat()
            s.vy[i] = ((Math.max(-0.2, ctx.dirY) * 0.5 + oy / ol * 0.4 + 0.35 + rng.next() * 0.3) * speed).toFloat()
            s.vz[i] = ((ctx.dirZ * 0.75 + oz / ol * 0.5 + rng.signed() * 0.3) * speed).toFloat()
            s.spin[i] = rng.signed() * 14.0f
        }
        if (!fx.lod) {
            var i = 0
            while (i < fx.count(30.0f, true)) {
                fx.particles.spawn(
                    5, ctx.midX() + rng.signed() * 0.3, ctx.midY() + rng.signed() * 0.8, ctx.midZ() + rng.signed() * 0.3,
                    (ctx.dirX * 2.0 + rng.signed() * 2.0f).toFloat(), rng.next() * 2.0f,
                    (ctx.dirZ * 2.0 + rng.signed() * 2.0f).toFloat(), 0.5f + rng.next() * 0.4f,
                    (0.07f + rng.next() * 0.06f) * fx.size,
                ).drag(2.0f).color(color, rng.next()).alpha(fx.opacity).flags(2)
                ++i
            }
            repeat(8) {
                fx.particles.spawn(
                    8, ctx.midX() + rng.signed() * 0.3, ctx.midY() + rng.signed() * 0.7, ctx.midZ() + rng.signed() * 0.3,
                    (ctx.dirX * 1.2 + rng.signed() * 0.5).toFloat(), 0.3f + rng.next() * 0.4f,
                    (ctx.dirZ * 1.2 + rng.signed() * 0.5).toFloat(), 0.9f, (0.3f + rng.next() * 0.3f) * fx.size,
                ).end(0.8f * fx.size).drag(1.5f).color(ColorUtil.lerp(-1, color.getColor(0.5f), 0.4f)).alpha(0.45f * fx.opacity)
            }
        }
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = (fx.data as State?)!!
        if (!s.burst && fx.t >= freezeTime(fx)) burst(fx, s)
        if (!s.burst) return
        val world = fx.collider()
        for (i in 0 until s.count) {
            if (s.landed[i] >= 0.0f) continue
            s.vy[i] -= 18.0f * dt
            val drag = 1.0f - 0.4f * dt
            s.vx[i] *= drag
            s.vz[i] *= drag
            var nx = s.x[i] + s.vx[i] * dt
            var ny = s.y[i] + s.vy[i] * dt
            var nz = s.z[i] + s.vz[i] * dt
            if (world.solid(nx, ny, nz)) {
                if (!world.solid(nx, s.y[i], nz)) {
                    ny = s.y[i]
                    if (s.vy[i] < -1.8f) {
                        s.vy[i] *= -0.28f
                        s.vx[i] *= 0.6f
                        s.vz[i] *= 0.6f
                        s.spin[i] *= 0.5f
                    } else {
                        s.landed[i] = fx.t
                        s.vz[i] = 0.0f
                        s.vy[i] = 0.0f
                        s.vx[i] = 0.0f
                    }
                } else {
                    nx = s.x[i]
                    nz = s.z[i]
                    s.vx[i] *= -0.3f
                    s.vz[i] *= -0.3f
                }
            }
            s.x[i] = nx
            s.y[i] = ny
            s.z[i] = nz
            s.angle[i] += s.spin[i] * dt
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State?
        val t = fx.t
        val a = fx.alpha()
        val fz = freezeTime(fx)
        if (!s!!.burst) {
            val ice = Easing.smoothstep(0.0f, Math.min(0.25f, fz * 0.5f), t)
            val iceColor = ColorUtil.lerp(-8402689, color.getColor(0.5f) or 0xFF000000.toInt(), 0.25f)
            fx.look.tint = iceColor
            fx.look.tintAmount = 0.9f * ice
            val shine = Easing.clamp01((t - fz * 0.15f) / (fz * 0.55f))
            val band = Math.exp(-Math.pow(((shine - 0.5f) * 5.0f).toDouble(), 2.0)).toFloat()
            fx.look.glow = ColorUtil.lerp(-2559233, iceColor, 0.4f)
            fx.look.glowAmount = 0.42f * ice + 0.4f * band * (if (shine > 0.0f && shine < 1.0f) 1.0f else 0.0f)
            fx.drawBody(f)
            fx.look.glowAmount = 0.0f
            RenderState.additive()
            if (shine > 0.0f && shine < 1.0f) {
                val gx = fx.ctx.midX() + Vfx.camera().rightX * (shine - 0.5) * 0.9
                val gy = fx.ctx.feetY + 0.2 + shine * 1.7
                val gz = fx.ctx.midZ() + Vfx.camera().rightZ * (shine - 0.5) * 0.9
                Vfx.sprite(Textures.FLARE, f.rx(gx), f.ry(gy), f.rz(gz), 0.9 * fx.size, t * 3.0f, alpha(-1, 0.8f * a * band))
            }
            drawCracks(fx, f, s, Easing.clamp01((t - fz * 0.3f) / (fz * 0.65f)), a)
            return
        }
        drawShards(fx, f, s, a)
    }

    private fun drawCracks(fx: KillFx, f: FxFrame, s: State, grow: Float, a: Float) {
        if (grow <= 0.0f) return
        var offset = 0
        for (k in 0 until CRACKS) {
            val g = Easing.clamp01((grow - s.crackDelay[k]) / (1.0f - s.crackDelay[k]))
            if (g <= 0.0f) continue
            val reach = g * 6.0f
            val full = reach.toInt()
            var n = 0
            for (i in 0..Math.min(full, CRACK_POINTS - 1)) {
                val o = k * CRACK_POINTS + i
                Vfx.X[offset + n] = f.rx(s.cx[o])
                Vfx.Y[offset + n] = f.ry(s.cy[o])
                Vfx.Z[offset + n] = f.rz(s.cz[o])
                ++n
            }
            if (full + 1 < CRACK_POINTS && reach > full) {
                val o = k * CRACK_POINTS + full
                val u = reach - full
                Vfx.X[offset + n] = f.rx(s.cx[o] + (s.cx[o + 1] - s.cx[o]) * u)
                Vfx.Y[offset + n] = f.ry(s.cy[o] + (s.cy[o + 1] - s.cy[o]) * u)
                Vfx.Z[offset + n] = f.rz(s.cz[o] + (s.cz[o + 1] - s.cz[o]) * u)
                ++n
            }
            if (n < 2) continue
            for (i in 0 until n) {
                Vfx.W[offset + i] = (0.035 * fx.size * (1.0f - 0.6f * i / n)).toFloat()
                Vfx.C[offset + i] = alpha(ColorUtil.lerp(-1, color.getColor(0.5f), 0.35f), a)
            }
            Neon.add(offset, n, false)
            offset += n
        }
        Neon.flush(0.6f, 1.0f, 1.0f)
    }

    private fun drawShards(fx: KillFx, f: FxFrame, s: State, a: Float) {
        RenderState.translucent(true)
        val end = 1.0f - Easing.smoothstep(fx.styleSeconds - 0.5f, fx.styleSeconds, fx.t)
        for (i in 0 until s.count) {
            val fade = if (s.landed[i] < 0.0f) 1.0f else 1.0f - Easing.smoothstep(0.4f, 1.2f, fx.t - s.landed[i])
            val a0 = a * fade * end
            if (a0 <= 0.01f) continue
            axisAngle(s.ax[i].toDouble(), s.ay[i].toDouble(), s.az[i].toDouble(), s.angle[i].toDouble(), m)
            val sz = s.size[i].toDouble()
            val x0 = s.x[i]
            val y0 = s.y[i]
            val z0 = s.z[i]
            val base = i * 6
            val px0 = x0 + (m[0] * s.shape[base] + m[1] * s.shape[base + 1]) * sz
            val py0 = y0 + (m[3] * s.shape[base] + m[4] * s.shape[base + 1]) * sz
            val pz0 = z0 + (m[6] * s.shape[base] + m[7] * s.shape[base + 1]) * sz
            val px1 = x0 + (m[0] * s.shape[base + 2] + m[1] * s.shape[base + 3]) * sz
            val py1 = y0 + (m[3] * s.shape[base + 2] + m[4] * s.shape[base + 3]) * sz
            val pz1 = z0 + (m[6] * s.shape[base + 2] + m[7] * s.shape[base + 3]) * sz
            val px2 = x0 + (m[0] * s.shape[base + 4] + m[1] * s.shape[base + 5]) * sz
            val py2 = y0 + (m[3] * s.shape[base + 4] + m[4] * s.shape[base + 5]) * sz
            val pz2 = z0 + (m[6] * s.shape[base + 4] + m[7] * s.shape[base + 5]) * sz
            val skin = s.dust.color[i] or 0xFF000000.toInt()
            val c0 = alpha(ColorUtil.lerp(skin, -1, 0.45f), a0 * 0.95f)
            val c1 = alpha(ColorUtil.lerp(skin, color.getColor(0.5f), 0.15f), a0 * 0.9f)
            val c2 = alpha(ColorUtil.lerp(skin, -16777216, 0.2f), a0 * 0.9f)
            Vfx.triangle(f.rx(px0), f.ry(py0), f.rz(pz0), f.rx(px1), f.ry(py1), f.rz(pz1), f.rx(px2), f.ry(py2), f.rz(pz2), c0, c1, c2)
        }
        Vfx.flush()
        RenderState.additive()
        for (i in 0 until s.count) {
            val fade = if (s.landed[i] < 0.0f) 1.0f else 1.0f - Easing.smoothstep(0.4f, 1.2f, fx.t - s.landed[i])
            val a0 = a * fade * end * (0.35f + 0.65f * Math.abs(Math.sin(s.angle[i].toDouble())).toFloat())
            if (a0 <= 0.02f) continue
            axisAngle(s.ax[i].toDouble(), s.ay[i].toDouble(), s.az[i].toDouble(), s.angle[i].toDouble(), m)
            val sz = s.size[i].toDouble()
            val x0 = s.x[i]
            val y0 = s.y[i]
            val z0 = s.z[i]
            val base = i * 6
            val ax = x0 + (m[0] * s.shape[base] + m[1] * s.shape[base + 1]) * sz
            val ay = y0 + (m[3] * s.shape[base] + m[4] * s.shape[base + 1]) * sz
            val az = z0 + (m[6] * s.shape[base] + m[7] * s.shape[base + 1]) * sz
            val bx = x0 + (m[0] * s.shape[base + 2] + m[1] * s.shape[base + 3]) * sz
            val by = y0 + (m[3] * s.shape[base + 2] + m[4] * s.shape[base + 3]) * sz
            val bz = z0 + (m[6] * s.shape[base + 2] + m[7] * s.shape[base + 3]) * sz
            Vfx.line(Textures.LINE_CORE, f.rx(ax), f.ry(ay), f.rz(az), f.rx(bx), f.ry(by), f.rz(bz), 0.012 * fx.size, alpha(-1, a0), alpha(color.getColor(0.5f), a0 * 0.5f))
        }
    }

    private class State {
        val dust = SkinDust(MAX_SHARDS)
        val x = DoubleArray(MAX_SHARDS)
        val y = DoubleArray(MAX_SHARDS)
        val z = DoubleArray(MAX_SHARDS)
        val vx = FloatArray(MAX_SHARDS)
        val vy = FloatArray(MAX_SHARDS)
        val vz = FloatArray(MAX_SHARDS)
        val ax = FloatArray(MAX_SHARDS)
        val ay = FloatArray(MAX_SHARDS)
        val az = FloatArray(MAX_SHARDS)
        val angle = FloatArray(MAX_SHARDS)
        val spin = FloatArray(MAX_SHARDS)
        val size = FloatArray(MAX_SHARDS)
        val shape = FloatArray(MAX_SHARDS * 6)
        val landed = FloatArray(MAX_SHARDS)
        val cx = DoubleArray(CRACKS * CRACK_POINTS)
        val cy = DoubleArray(CRACKS * CRACK_POINTS)
        val cz = DoubleArray(CRACKS * CRACK_POINTS)
        val crackDelay = FloatArray(CRACKS)
        var count = 0
        var burst = false
    }

    companion object {
        private const val MAX_SHARDS = 160
        private const val CRACKS = 9
        private const val CRACK_POINTS = 7

        private fun axisAngle(x: Double, y: Double, z: Double, angle: Double, out: DoubleArray) {
            val c = Math.cos(angle)
            val s = Math.sin(angle)
            val t = 1.0 - c
            out[0] = t * x * x + c
            out[1] = t * x * y - s * z
            out[2] = t * x * z + s * y
            out[3] = t * x * y + s * z
            out[4] = t * y * y + c
            out[5] = t * y * z - s * x
            out[6] = t * x * z - s * y
            out[7] = t * y * z + s * x
            out[8] = t * z * z + c
        }
    }
}
