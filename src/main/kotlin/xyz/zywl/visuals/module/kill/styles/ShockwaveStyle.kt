/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.fx.WarpShell
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.util.BlockPos

class ShockwaveStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SHOCKWAVE, ColorSetting("shockwave.color", "Color", "Color of the flash and the ring.", -18340)
) {
    private val radius: SliderSetting
    private val strength: SliderSetting
    private val debris: SliderSetting
    private val distortion: BooleanSetting
    private val m = DoubleArray(9)
    private val px = DoubleArray(8)
    private val py = DoubleArray(8)
    private val pz = DoubleArray(8)

    init {
        radius = setting(SliderSetting("shockwave.radius", "Radius", "How far the ring races out.", 3.0, 10.0, 6.0, 0.5).unit(" blocks"))
        strength = setting(SliderSetting("shockwave.strength", "Strength", "How hard the body is thrown and the debris lifted.", 0.3, 2.0, 1.0, 0.05).unit("x"))
        debris = setting(SliderSetting("shockwave.debris", "Debris", "How much ground is lifted.", 0.0, 2.0, 1.0, 0.05).unit("x"))
        distortion = setting(BooleanSetting("shockwave.distortion", "Distortion", "The swelling shell bends the scene behind it.", true))
    }

    override fun seconds(fx: KillFx): Float {
        return 1.9f
    }

    override fun leavesBody(): Boolean {
        return true
    }

    private fun reach(fx: KillFx): Double {
        return Math.min(if (fx.preview) 2.4 else 1.0E9, (radius.getFloat() * fx.size).toDouble() * (if (fx.crit) 1.3 else 1.0))
    }

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        val mc = Minecraft.getMinecraft()
        val world = if (fx.preview) null else mc.theWorld
        val r = reach(fx)
        s.ground = if (world == null) Terrain.HeightField.flat(fx.ctx.groundY) else Terrain.HeightField.sample(world, fx.ctx.feetX, fx.ctx.groundY, fx.ctx.feetZ, r + 1.0, 1)
        s.texture = Textures.STONE
        s.u0 = 0.0f
        s.v0 = 0.0f
        s.du = 1.0f
        s.dv = 1.0f
        if (world != null) {
            try {
                val below = BlockPos(fx.ctx.feetX, fx.ctx.groundY - 0.5, fx.ctx.feetZ)
                val state = world.getBlockState(below)
                val sprite = if (state.getBlock().getMaterial().isSolid()) {
                    mc.getBlockRendererDispatcher().getBlockModelShapes().getTexture(state)
                } else null
                if (sprite != null) {
                    s.texture = BodyProxy.texture(TextureMap.locationBlocksTexture)
                    s.u0 = sprite.getMinU()
                    s.v0 = sprite.getMinV()
                    s.du = sprite.getMaxU() - sprite.getMinU()
                    s.dv = sprite.getMaxV() - sprite.getMinV()
                }
            } catch (_: RuntimeException) {
                // Keep the default stone texture if the local block sprite is unavailable.
            }
        }
        val rng = fx.rng
        s.count = Math.min(MAX_DEBRIS, fx.count(30.0f * debris.getFloat() * (r / 6.0).toFloat(), true))
        if (debris.getFloat() <= 0.0f) {
            s.count = 0
        }
        for (i in 0 until s.count) {
            var axl: Float
            s.ringAngle[i] = rng.next() * 6.2832f
            val dist = (r * (0.18 + 0.8 * Math.sqrt(rng.next().toDouble()))).toFloat()
            s.born[i] = WAVE_SECONDS * Math.pow(dist.toDouble() / r, 1.5).toFloat()
            s.x[i] = fx.ctx.feetX + Math.cos(s.ringAngle[i].toDouble()) * dist.toDouble()
            s.z[i] = fx.ctx.feetZ + Math.sin(s.ringAngle[i].toDouble()) * dist.toDouble()
            val g = s.ground.at(s.x[i], s.z[i])
            s.y[i] = if (g.isNaN()) fx.ctx.groundY else g
            val lift = strength.getFloat() * (1.0f - 0.5f * dist / r.toFloat())
            s.vx[i] = Math.cos(s.ringAngle[i].toDouble()).toFloat() * (1.5f + rng.next() * 2.0f) * lift
            s.vz[i] = Math.sin(s.ringAngle[i].toDouble()).toFloat() * (1.5f + rng.next() * 2.0f) * lift
            s.vy[i] = (3.5f + rng.next() * 3.5f) * lift
            do {
                s.ax[i] = rng.signed()
                s.ay[i] = rng.signed()
                s.az[i] = rng.signed()
                axl = Math.sqrt((s.ax[i] * s.ax[i] + s.ay[i] * s.ay[i] + s.az[i] * s.az[i]).toDouble()).toFloat()
            } while (axl < 0.1f)
            s.ax[i] /= axl
            s.ay[i] /= axl
            s.az[i] /= axl
            s.spin[i] = rng.signed() * 10.0f
            s.angle[i] = rng.next() * 6.2832f
            s.size[i] = (0.07f + rng.next() * 0.09f) * fx.size
            s.u[i] = rng.next() * 0.75f
            s.v[i] = rng.next() * 0.75f
            s.landed[i] = -1.0f
        }
        fx.ragdoll().fling(fx.ctx.impactX, fx.ctx.impactY, fx.ctx.impactZ, fx.ctx.body.vx * 0.5, 0.0, fx.ctx.body.vz * 0.5, fx.ctx.dirX, Math.max(-0.3, fx.ctx.dirY) + 0.25, fx.ctx.dirZ, 7.5 * strength.getFloat().toDouble() * (if (fx.crit) 1.4 else 1.0) * (if (fx.preview) 0.35 else 1.0), 4.5 * strength.getFloat().toDouble())
        if (!fx.lod) {
            fx.burst(fx.ctx.midX(), fx.ctx.midY(), fx.ctx.midZ(), fx.ctx.dirX, fx.ctx.dirY, fx.ctx.dirZ, fx.count(14.0f, true), 6.0f, 0.9f)
        }
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State
        val solid = fx.collider()
        for (i in 0 until s.count) {
            if (fx.t < s.born[i] || s.landed[i] >= 0.0f) continue
            s.vy[i] -= 20.0f * dt
            var nx = s.x[i] + (s.vx[i] * dt).toDouble()
            var ny = s.y[i] + (s.vy[i] * dt).toDouble()
            var nz = s.z[i] + (s.vz[i] * dt).toDouble()
            if (!fx.preview && solid.solid(nx, s.y[i] + s.size[i].toDouble(), nz)) {
                s.vx[i] *= -0.35f
                s.vz[i] *= -0.35f
                nx = s.x[i]
                nz = s.z[i]
            }
            val g = s.ground.at(nx, nz)
            val floor = (if (g.isNaN()) fx.ctx.groundY else g) + s.size[i].toDouble()
            if (ny < floor && s.vy[i] < 0.0f) {
                ny = floor
                if (s.vy[i] < -2.5f) {
                    s.vy[i] *= -0.3f
                    s.vx[i] *= 0.5f
                    s.vz[i] *= 0.5f
                    s.spin[i] *= 0.5f
                } else {
                    s.landed[i] = fx.t
                    s.vz[i] = 0.0f
                    s.vy[i] = 0.0f
                    s.vx[i] = 0.0f
                }
            }
            s.x[i] = nx
            s.y[i] = ny
            s.z[i] = nz
            s.angle[i] += s.spin[i] * dt
        }
        val steps = Math.min(24, (Easing.clamp01(fx.t / WAVE_SECONDS) * 24.0f).toInt())
        if (!fx.lod) {
            val r = reach(fx)
            while (s.dustDone < steps) {
                val k = s.dustDone
                ++s.dustDone
                val dr = r * Math.pow((k + 1).toDouble() / 24.0, 0.66)
                for (j in 0 until 3) {
                    val a = fx.rng.next().toDouble() * 6.2832
                    val x = fx.ctx.feetX + Math.cos(a) * dr
                    val z = fx.ctx.feetZ + Math.sin(a) * dr
                    val g = s.ground.at(x, z)
                    fx.particles.spawn(8, x, (if (g.isNaN()) fx.ctx.groundY else g) + 0.1, z, Math.cos(a).toFloat() * 1.2f, 0.3f + fx.rng.next() * 0.4f, Math.sin(a).toFloat() * 1.2f, 1.2f + fx.rng.next() * 0.6f, (0.35f + fx.rng.next() * 0.3f) * fx.size).end(0.9f * fx.size).drag(1.4f).color(-6648712).alpha(0.5f * fx.opacity)
                }
            }
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State
        val t = fx.t
        val a = fx.alpha()
        val r = reach(fx)
        val cx = f.rx(fx.ctx.midX())
        val cy = f.ry(fx.ctx.midY())
        val cz = f.rz(fx.ctx.midZ())
        val flash = 1.0f - Easing.smoothstep(0.0f, 0.25f, t)
        fx.look.glow = color.getColor(0.5f)
        fx.look.glowAmount = 0.8f * flash
        fx.drawBody(f)
        RenderState.additive()
        if (flash > 0.01f) {
            val g = Math.max(0.35f, fx.glow)
            Vfx.sprite(Textures.GLOW, cx, cy, cz, 5.5 * fx.size.toDouble() * (if (fx.crit) 1.3 else 1.0), 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.6f * a * flash * g))
            Vfx.sprite(Textures.FLARE, cx, cy, cz, 3.2 * fx.size.toDouble(), t * 2.0f, ColorUtil.mulAlpha(ColorUtil.core(color.getColor(0.5f)), 0.9f * a * flash))
        }
        val shellT = Easing.clamp01(t / 0.6f)
        if (shellT < 1.0f && !fx.lod) {
            val sr = 0.4 + r * 0.55 * Easing.outCubic(shellT).toDouble()
            val sa = a * (1.0f - shellT)
            if (distortion.get()) {
                WarpShell.draw(f, fx.ctx.midX(), fx.ctx.midY(), fx.ctx.midZ(), sr, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0, 1.0, 0.0, 0.0, 1.0, false, 1.4f, color.getColor(0.5f), 0.6f, sa, Distortion.refracts() && !f.preview)
                RenderState.additive()
            } else {
                Vfx.sprite(Textures.BUBBLE, cx, cy, cz, sr * 2.0, 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.5f * sa))
            }
        }
        val waveT = Easing.clamp01(t / WAVE_SECONDS)
        if (waveT < 1.0f || t < 1.15f) {
            val wr = r * Math.pow(waveT.toDouble(), 0.66)
            val wa = a * (1.0f - Easing.smoothstep(0.55f, 1.0f, Easing.clamp01(t / 1.15f)))
            if (wa > 0.01f && wr > 0.05) {
                Neon.ring(f, s.ground, fx.ctx.feetX, fx.ctx.feetZ, wr, 0.12 * fx.size.toDouble(), 72, color, 0, wa, t * 0.2f)
                RenderState.decal(true)
                val band = 0.9 * fx.size.toDouble()
                Vfx.flatBand(Textures.WAVE, f.rx(fx.ctx.feetX), f.ry(fx.ctx.groundY) + 0.03, f.rz(fx.ctx.feetZ), Math.max(0.0, wr - band), wr, 0.0, Math.PI * 2, 72, ColorUtil.mulAlpha(color.getColor(0.3f), 0.55f * wa))
                RenderState.decal(false)
            }
        }
        drawDebris(fx, f, s, a)
    }

    private fun drawDebris(fx: KillFx, f: FxFrame, s: State, a: Float) {
        if (s.count == 0) {
            return
        }
        RenderState.translucent(true)
        for (i in 0 until s.count) {
            if (fx.t < s.born[i]) continue
            val fade = if (s.landed[i] < 0.0f) 1.0f else 1.0f - Easing.smoothstep(0.35f, 0.9f, fx.t - s.landed[i])
            val grow = Easing.outCubic(Easing.clamp01((fx.t - s.born[i]) / 0.08f))
            val alpha = a * fade * (1.0f - Easing.smoothstep(fx.styleSeconds - 0.3f, fx.styleSeconds, fx.t))
            if (alpha <= 0.01f) continue
            axisAngle(s.ax[i].toDouble(), s.ay[i].toDouble(), s.az[i].toDouble(), s.angle[i].toDouble(), m)
            val h = (s.size[i] * grow).toDouble()
            val u0 = s.u0 + s.u[i] * s.du
            val v0 = s.v0 + s.v[i] * s.dv
            val u1 = u0 + s.du * 0.25f
            val v1 = v0 + s.dv * 0.25f
            cube(f, s.texture, s.x[i], s.y[i], s.z[i], h, u0, v0, u1, v1, alpha)
        }
        Vfx.flush()
        RenderState.additive()
    }

    private fun cube(f: FxFrame, texture: Int, x: Double, y: Double, z: Double, h: Double, u0: Float, v0: Float, u1: Float, v1: Float, alpha: Float) {
        for (c in 0 until 8) {
            val lx = if ((c and 1) != 0) h else -h
            val ly = if ((c and 2) != 0) h else -h
            val lz = if ((c and 4) != 0) h else -h
            px[c] = f.rx(x) + m[0] * lx + m[1] * ly + m[2] * lz
            py[c] = f.ry(y) + m[3] * lx + m[4] * ly + m[5] * lz
            pz[c] = f.rz(z) + m[6] * lx + m[7] * ly + m[8] * lz
        }
        for (face in FACES) {
            val ay = py[face[1]] - py[face[0]]
            val bz = pz[face[3]] - pz[face[0]]
            val az = pz[face[1]] - pz[face[0]]
            val by = py[face[3]] - py[face[0]]
            var nx = ay * bz - az * by
            val bx = px[face[3]] - px[face[0]]
            val ax = px[face[1]] - px[face[0]]
            var ny = az * bx - ax * bz
            var nz = ax * by - ay * bx
            val nl = Math.sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1.0E-12) continue
            val mx = (px[face[0]] + px[face[2]]) * 0.5 - f.rx(x)
            val my = (py[face[0]] + py[face[2]]) * 0.5 - f.ry(y)
            val mz = (pz[face[0]] + pz[face[2]]) * 0.5 - f.rz(z)
            if (nx * mx + ny * my + nz * mz < 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val cx = px[face[0]] - Vfx.camera().posX
            val cy = py[face[0]] - Vfx.camera().posY
            val cz = pz[face[0]] - Vfx.camera().posZ
            if (nx * cx + ny * cy + nz * cz > 0.0) continue
            val shade = (0.62 + 0.38 * Math.max(0.0, ny / nl) + 0.12 * Math.abs(nx / nl)).toFloat()
            val g = Math.min(255, Math.round(255.0f * shade))
            val c = (Math.max(0, Math.min(255, Math.round(alpha * 255.0f))) shl 24) or (g shl 16) or (g shl 8) or g
            Vfx.quadUV(texture, px[face[0]], py[face[0]], pz[face[0]], u0.toDouble(), v0.toDouble(), c, px[face[1]], py[face[1]], pz[face[1]], u1.toDouble(), v0.toDouble(), c, px[face[2]], py[face[2]], pz[face[2]], u1.toDouble(), v1.toDouble(), c, px[face[3]], py[face[3]], pz[face[3]], u0.toDouble(), v1.toDouble(), c)
        }
    }

    private class State {
        val x = DoubleArray(MAX_DEBRIS)
        val y = DoubleArray(MAX_DEBRIS)
        val z = DoubleArray(MAX_DEBRIS)
        val vx = FloatArray(MAX_DEBRIS)
        val vy = FloatArray(MAX_DEBRIS)
        val vz = FloatArray(MAX_DEBRIS)
        val ax = FloatArray(MAX_DEBRIS)
        val ay = FloatArray(MAX_DEBRIS)
        val az = FloatArray(MAX_DEBRIS)
        val angle = FloatArray(MAX_DEBRIS)
        val spin = FloatArray(MAX_DEBRIS)
        val size = FloatArray(MAX_DEBRIS)
        val born = FloatArray(MAX_DEBRIS)
        val landed = FloatArray(MAX_DEBRIS)
        val u = FloatArray(MAX_DEBRIS)
        val v = FloatArray(MAX_DEBRIS)
        val ringAngle = FloatArray(MAX_DEBRIS)
        var count: Int = 0
        var spawned: Int = 0
        lateinit var ground: Terrain.HeightField
        var texture: Int = 0
        var u0: Float = 0.0f
        var v0: Float = 0.0f
        var du: Float = 0.0f
        var dv: Float = 0.0f
        var dustDone: Int = 0
    }

    private companion object {
        private const val MAX_DEBRIS = 72
        private const val WAVE_SECONDS = 0.75f
        private val FACES = arrayOf(intArrayOf(0, 1, 3, 2), intArrayOf(4, 6, 7, 5), intArrayOf(0, 4, 5, 1), intArrayOf(2, 3, 7, 6), intArrayOf(0, 2, 6, 4), intArrayOf(1, 5, 7, 3))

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
