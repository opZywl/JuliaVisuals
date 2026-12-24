/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class CometSparksStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.COMET_SPARKS, spec()) {
    private val flow = FloatArray(3)
    @JvmField val tailLength = setting(SliderSetting("comets.tail", "Tail Length", "How long the comet tails are.", 0.3, 4.0, 2.2, 0.05).unit(" blocks"))
    @JvmField val curve = setting(SliderSetting("comets.curve", "Curve Amount", "How much the sparks curve.", 0.0, 100.0, 50.0, 5.0).unit("%"))
    @JvmField val dots = setting(SliderSetting("comets.dots", "Drifting Dots", "How many of them are slow, soft drifting dots.", 0.0, 100.0, 40.0, 5.0).unit("%"))

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false
        val p = pool
        val dot = (rng.next() * 100.0f).toDouble() < dots.get()
        p.d!![i] = if (dot) 1.0f else 0.0f
        p.a!![i] = rng.signed() * 0.8f
        p.b!![i] = rng.signed() * 1.6f
        p.c!![i] = rng.next() * 6.283f
        p.e!![i] = rng.next() * 6.283f
        p.size!![i] = if (dot) rng.range(0.7f, 1.6f) else rng.range(0.6f, 1.2f)
        p.life!![i] = if (dot) rng.range(6.0f, 14.0f) else rng.range(1.6f, 4.0f)
        p.age!![i] = if (fresh) rng.next() * p.life!![i] * 0.7f else 0.0f
        p.vx!![i] = rng.range(0.7f, 1.5f)
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.age!![i] >= p.life!![i]) return false
        val sp = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val nx: Double
        val ny: Double
        val nz: Double
        if (p.d!![i] > 0.5f) {
            val wx = 0.25f * Math.sin((p.age!![i] * 0.7f + p.c!![i]).toDouble()).toFloat()
            val wz = 0.25f * Math.cos((p.age!![i] * 0.6f + p.e!![i]).toDouble()).toFloat()
            nx = p.x!![i] + ((flow[0] * 0.45f + wx) * sp * dt).toDouble()
            ny = p.y!![i] + ((flow[1] * 0.4f + 0.12f * Math.sin((p.age!![i] * 0.9f + p.c!![i]).toDouble()).toFloat()) * sp * dt).toDouble()
            nz = p.z!![i] + ((flow[2] * 0.45f + wz) * sp * dt).toDouble()
        } else {
            val hs = Math.max(2.5f, Math.sqrt((flow[0] * flow[0] + flow[2] * flow[2]).toDouble()).toFloat())
            val spd = hs * p.vx!![i] * 1.35f
            val bend = curve.getFloat() / 100.0f
            p.a!![i] += p.b!![i] * bend * dt * 1.4f
            var base = Math.atan2(flow[2].toDouble(), flow[0].toDouble()).toFloat()
            if (flow[0] == 0.0f && flow[2] == 0.0f) {
                base = Math.atan2(env.wind.dirZ.toDouble(), env.wind.dirX.toDouble()).toFloat()
            }
            val head = (base + p.a!![i]).toDouble()
            nx = p.x!![i] + Math.cos(head) * spd.toDouble() * sp.toDouble() * dt.toDouble()
            nz = p.z!![i] + Math.sin(head) * spd.toDouble() * sp.toDouble() * dt.toDouble()
            ny = p.y!![i] + ((0.9f * bend * Math.sin((p.age!![i] * 2.2f + p.c!![i]).toDouble()).toFloat() + flow[1] * 0.5f) * sp * dt).toDouble()
        }
        if (env.solidAt(nx, ny, nz)) return p.d!![i] > 0.5f
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        return true
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val glowK = glowK()
        val s0 = 0.075f * size.getFloat()
        RenderState.additive()
        val len = tailLength.getFloat() * size.getFloat()
        for (i in 0 until pool.count) {
            if (pool.d!![i] > 0.5f) continue
            val alpha = spark(env, i, r, len)
            if (alpha <= 0.0f) continue
            val n = tail(env, i, len)
            if (n < 2) continue
            for (k in 0 until n) {
                val t = k.toFloat() / (n - 1).toFloat()
                Vfx.W[k] = s0 * pool.size!![i] * 1.1f * (1.0f - t * 0.8f)
                Vfx.C[k] = ColorUtil.mulAlpha(color.getColor(t), alpha * 0.8f * Math.pow((1.0f - t).toDouble(), 1.3).toFloat())
            }
            Vfx.ribbon(Textures.LINE_GLOW, 0, n, false)
            for (k in 2 until n step 2) {
                val t = k.toFloat() / (n - 1).toFloat()
                val size = s0 * pool.size!![i] * 1.1f * (1.0f - t * 0.6f)
                Vfx.sprite(Textures.SPARK, Vfx.X[k], Vfx.Y[k], Vfx.Z[k], size.toDouble(), 0.0f,
                    ColorUtil.mulAlpha(color.getColor(t), alpha * 0.8f * (1.0f - t)))
            }
        }
        Vfx.flush()
        for (i in 0 until pool.count) {
            val dot = pool.d!![i] > 0.5f
            val alpha = if (dot) this.dot(env, i, r) else spark(env, i, r, len)
            if (alpha <= 0.0f) continue
            val c = color.getColor(0.0f)
            val s = s0 * pool.size!![i] * if (dot) 1.6f else 1.0f
            if (!(glowK > 0.0f)) continue
            Vfx.sprite(Textures.GLOW, rx, ry, rz, (s * if (dot) 4.5f else 6.5f).toDouble(), 0.0f,
                ColorUtil.mulAlpha(c, alpha * (if (dot) 0.32f else 0.5f) * glowK))
        }
        Vfx.flush()
        for (i in 0 until pool.count) {
            val dot = pool.d!![i] > 0.5f
            val alpha = if (dot) this.dot(env, i, r) else spark(env, i, r, len)
            if (alpha <= 0.0f) continue
            val c = color.getColor(0.0f)
            val s = s0 * pool.size!![i] * if (dot) 1.6f else 1.0f
            Vfx.sprite(Textures.SPARK, rx, ry, rz, (s * if (dot) 1.8f else 1.5f).toDouble(), 0.0f,
                ColorUtil.mulAlpha(if (dot) c else Neon.tint(c), alpha))
        }
        Vfx.flush()
    }

    private fun spark(env: AmbientEnv, i: Int, r: Float, len: Float): Float {
        if (!place(env, i, len)) return 0.0f
        val p = pool
        val life = Easing.smoothstep(0.0f, 0.25f, p.age!![i]) * (1.0f - Easing.smoothstep(p.life!![i] - 0.5f, p.life!![i], p.age!![i]))
        val alpha = fogged(fade(env, i, r)) * life
        return if (alpha > 0.004f) alpha else 0.0f
    }

    private fun dot(env: AmbientEnv, i: Int, r: Float): Float {
        if (!place(env, i, 0.3f)) return 0.0f
        val p = pool
        val life = Easing.smoothstep(0.0f, 1.5f, p.age!![i]) * (1.0f - Easing.smoothstep(p.life!![i] - 2.0f, p.life!![i], p.age!![i]))
        val tw = 0.65f + 0.35f * Math.sin(env.time * 2.3 + p.e!![i].toDouble()).toFloat()
        val alpha = fogged(fade(env, i, r)) * life * tw * 0.7f
        return if (alpha > 0.004f) alpha else 0.0f
    }

    private fun tail(env: AmbientEnv, i: Int, maxLen: Float): Int {
        val p = pool
        var n = 0
        Vfx.X[n] = rx
        Vfx.Y[n] = ry
        Vfx.Z[n] = rz
        ++n
        var used = 0.0
        var lx = rx
        var ly = ry
        var lz = rz
        var k = 1
        while (k < p.filled!![i] && n < TAIL + 1) {
            val h = p.historyIndex(i, k)
            val x = p.hx!![h] - env.viewX
            val dx = x - lx
            val y = p.hy!![h] - env.viewY
            val dy = y - ly
            val z = p.hz!![h] - env.viewZ
            val dz = z - lz
            val seg = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (used + seg >= maxLen.toDouble()) {
                val kk = if (seg < 1.0e-9) 0.0 else (maxLen.toDouble() - used) / seg
                Vfx.X[n] = lx + dx * kk
                Vfx.Y[n] = ly + dy * kk
                Vfx.Z[n] = lz + dz * kk
                return n + 1
            }
            used += seg
            Vfx.X[n] = x
            Vfx.Y[n] = y
            Vfx.Z[n] = z
            lx = x
            ly = y
            lz = z
            ++n
            ++k
        }
        return n
    }

    private companion object {
        const val TAIL = 16

        fun spec() = AmbientStyleBase.Spec().apply {
            baseDensity = 0.008f
            nearBias = 1.4f
            opacity = 95.0f
            followWind = 90.0f
            heightMin = 0.5f
            heightMax = 10.0f
            heightLimit = 40.0f
            cap = 800
            tail = TAIL
            light = true
            color = ColorSetting("comets.color", "Color", "The sparks' color (head to tail with a gradient).", -1)
            densityHelp = "How many sparks and dots there are."
        }
    }
}
