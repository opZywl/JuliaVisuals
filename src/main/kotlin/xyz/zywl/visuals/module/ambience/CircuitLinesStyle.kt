/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class CircuitLinesStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.CIRCUIT_LINES, spec()) {
    private val shape = Rng()
    private val pu = FloatArray(MAX_POINTS)
    private val pv = FloatArray(MAX_POINTS)
    private val along = FloatArray(MAX_POINTS)
    private var points = 0
    private val px = DoubleArray(MAX_POINTS)
    private val py = DoubleArray(MAX_POINTS)
    private val pz = DoubleArray(MAX_POINTS)
    private var dirX = 0.0
    private var dirZ = 0.0
    private val flow = FloatArray(3)
    private var qx = 0.0
    private var qy = 0.0
    private var qz = 0.0

    @JvmField val traceLength = setting(SliderSetting("circuits.length", "Length", "How long each trace is.", 1.0, 6.0, 3.0, 0.25).unit(" blocks"))
    @JvmField val rise = setting(SliderSetting("circuits.rise", "Rise Speed", "How fast the traces rise.", 0.0, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val pulseSpeed = setting(SliderSetting("circuits.pulse", "Pulse Speed", "How fast the data pulses run.", 0.2, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val thickness = setting(SliderSetting("circuits.thickness", "Thickness", "How thick the traces are.", 0.3, 3.0, 1.0, 0.05).unit("×"))
    @JvmField val nodes = setting(BooleanSetting("circuits.nodes", "Nodes", "Dots at the ends of every trace and at its bends.", true))

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) return false
        val p = pool
        p.a!![i] = rng.next() * 6.283f
        p.b!![i] = rng.next()
        val lanes = rng.next()
        p.d!![i] = if (lanes < 0.4f) 1.0f else if (lanes < 0.75f) 2.0f else 3.0f
        p.size!![i] = rng.range(0.7f, 1.3f)
        p.life!![i] = rng.range(6.0f, 12.0f)
        p.age!![i] = if (fresh) rng.next() * p.life!![i] * 0.6f else 0.0f
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        if (p.age!![i] >= p.life!![i]) return false
        val sp = speed.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        p.x!![i] += (flow[0] * 0.25f * sp * dt).toDouble()
        p.z!![i] += (flow[2] * 0.25f * sp * dt).toDouble()
        p.y!![i] += (0.28f * rise.getFloat() * sp * dt).toDouble()
        return true
    }

    private fun build(i: Int) {
        shape.seed(pool.seed!![i], 91)
        val len = traceLength.getFloat() * pool.size!![i] * size.getFloat()
        dirX = Math.cos(pool.a!![i].toDouble())
        dirZ = Math.sin(pool.a!![i].toDouble())
        val bends = if (shape.next() < 0.55f) 1 else 2
        val bendLen = len * shape.range(0.12f, 0.2f)
        val runs = len - bends.toFloat() * bendLen
        var u = 0.0f
        var v = 0.0f
        var used = 0.0f
        points = 0
        pu[points] = u
        pv[points] = v
        along[points++] = 0.0f
        for (k in 0..bends) {
            val fraction = when {
                bends == 1 && k == 0 -> shape.range(0.35f, 0.6f)
                bends == 2 && k == 0 -> shape.range(0.25f, 0.4f)
                bends == 2 && k == 1 -> shape.range(0.2f, 0.35f)
                else -> 1.0f
            }
            var run = Math.min(runs * fraction, len - used - (bends - k).toFloat() * bendLen)
            if (k == bends) run = len - used
            pu[points] = u
            v += run
            pv[points] = v
            used += run
            along[points++] = used
            if (k >= bends) continue
            val side = if (shape.next() < 0.5f) -1.0f else 1.0f
            u += side * bendLen
            pu[points] = u
            pv[points] = v
            used += bendLen
            along[points++] = used
        }
    }

    private fun lane(bx: Double, by: Double, bz: Double, lane: Int, lanes: Int, gap: Float) {
        val off = (lane.toFloat() - (lanes - 1).toFloat() / 2.0f) * gap
        for (k in 0 until points) {
            var nu = 0.0f
            var nv = 0.0f
            var n1u = 0.0f
            var n1v = 0.0f
            if (k > 0) {
                val du = pu[k] - pu[k - 1]
                val dv = pv[k] - pv[k - 1]
                val length = Math.sqrt((du * du + dv * dv).toDouble()).toFloat()
                if (length > 1.0e-5f) {
                    n1u = -dv / length
                    n1v = du / length
                    nu += n1u
                    nv += n1v
                }
            }
            if (k + 1 < points) {
                val du = pu[k + 1] - pu[k]
                val dv = pv[k + 1] - pv[k]
                val length = Math.sqrt((du * du + dv * dv).toDouble()).toFloat()
                if (length > 1.0e-5f) {
                    if (n1u == 0.0f && n1v == 0.0f) {
                        n1u = -dv / length
                        n1v = du / length
                    }
                    nu += -dv / length
                    nv += du / length
                }
            }
            val nl = Math.sqrt((nu * nu + nv * nv).toDouble()).toFloat()
            var ou = 0.0f
            var ov = 0.0f
            if (nl > 1.0e-5f) {
                nu /= nl
                nv /= nl
                val k2 = Math.max(0.5f, nu * n1u + nv * n1v)
                ou = nu * off / k2
                ov = nv * off / k2
            }
            val u = (pu[k] + ou).toDouble()
            val v = (pv[k] + ov).toDouble()
            px[k] = bx + dirX * u
            py[k] = by + v
            pz[k] = bz + dirZ * u
        }
    }

    private fun at(d: Float) {
        for (k in 1 until points) {
            if (!(d <= along[k]) && k != points - 1) continue
            val seg = along[k] - along[k - 1]
            val t = if (seg <= 1.0e-5f) 0.0f else Easing.clamp01((d - along[k - 1]) / seg)
            qx = px[k - 1] + (px[k] - px[k - 1]) * t.toDouble()
            qy = py[k - 1] + (py[k] - py[k - 1]) * t.toDouble()
            qz = pz[k - 1] + (pz[k] - pz[k - 1]) * t.toDouble()
            return
        }
        qx = px[0]
        qy = py[0]
        qz = pz[0]
    }

    private fun alpha(env: AmbientEnv, i: Int, r: Float): Float {
        val p = pool
        val life = Easing.smoothstep(0.0f, 1.2f, p.age!![i]) * (1.0f - Easing.smoothstep(p.life!![i] - 1.6f, p.life!![i], p.age!![i]))
        return fogged(fade(env, i, r)) * life
    }

    override fun draw(env: AmbientEnv) {
        val r = radius(env)
        val w = 0.026f * thickness.getFloat() * size.getFloat()
        val gap = w * 5.5f
        val glowK = glowK()
        RenderState.additive()
        for (layer in (if (glowK > 0.0f) 0 else 1) until 3) {
            for (i in 0 until pool.count) {
                val len = traceLength.getFloat() * pool.size!![i] * size.getFloat()
                if (!place(env, i, len)) continue
                val a = alpha(env, i, r)
                if (a <= 0.004f) continue
                val bx = rx
                val by = ry
                val bz = rz
                build(i)
                val lanes = pool.d!![i].toInt()
                for (ln in 0 until lanes) {
                    lane(bx, by, bz, ln, lanes, gap)
                    if (layer < 2) {
                        traces(layer, a, w, glowK)
                        continue
                    }
                    pulses(env, i, ln, a, w)
                    if (!nodes.get()) continue
                    dots(a, w, glowK, ln == lanes / 2)
                }
            }
            Vfx.flush()
        }
    }

    private fun traces(layer: Int, a: Float, w: Float, glowK: Float) {
        val tex = if (layer == 0) Textures.LINE_GLOW else Textures.LINE_CORE
        val width = if (layer == 0) w * 5.0f else w
        val la = if (layer == 0) a * 0.3f * glowK else a * 0.95f
        val total = Math.max(0.01f, along[points - 1])
        for (k in 1 until points) {
            var c0 = color.getColor(along[k - 1] / total)
            var c1 = color.getColor(along[k] / total)
            if (layer == 1) {
                c0 = Neon.tint(c0)
                c1 = Neon.tint(c1)
            }
            Vfx.line(tex, px[k - 1], py[k - 1], pz[k - 1], px[k], py[k], pz[k], width.toDouble(), ColorUtil.mulAlpha(c0, la), ColorUtil.mulAlpha(c1, la))
        }
    }

    private fun pulses(env: AmbientEnv, i: Int, lane: Int, a: Float, w: Float) {
        val total = along[points - 1]
        if (total <= 0.05f) return
        val t = env.time * pulseSpeed.getFloat().toDouble() * 1.6 / Math.max(0.5, total.toDouble()) + pool.b!![i].toDouble() + lane.toDouble() * 0.37
        val ph = t % 1.0
        val d = (ph * total.toDouble()).toFloat()
        for (s in 0 until 4) {
            val dd = d - s.toFloat() * 0.08f
            if (dd < 0.0f) break
            at(dd)
            val c = Neon.tint(color.getColor(dd / total))
            Vfx.sprite(Textures.SPARK, qx, qy, qz, (w * (7.0f - s.toFloat() * 1.3f)).toDouble(), 0.0f,
                ColorUtil.mulAlpha(c, a * (1.0f - s.toFloat() * 0.22f)))
        }
    }

    private fun dots(a: Float, w: Float, glowK: Float, vias: Boolean) {
        for (k in 0 until points) {
            val end = k == 0 || k == points - 1
            if (!end && !vias) continue
            val c = color.getColor(k.toFloat() / (points - 1).toFloat())
            val s = if (end) 5.5f else 3.8f
            Vfx.sprite(Textures.SPARK, px[k], py[k], pz[k], (w * s).toDouble(), 0.0f, ColorUtil.mulAlpha(Neon.tint(c), a * 0.9f))
            if (!end || !(glowK > 0.0f)) continue
            Vfx.sprite(Textures.GLOW, px[k], py[k], pz[k], (w * 13.0f).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * 0.22f * glowK))
        }
    }

    private companion object {
        const val MAX_POINTS = 6

        fun spec() = AmbientStyleBase.Spec().apply {
            baseDensity = 0.0016f
            nearBias = 1.25f
            opacity = 90.0f
            followWind = 10.0f
            heightMin = 1.0f
            heightMax = 10.0f
            heightLimit = 40.0f
            cap = 300
            densityHelp = "How many traces there are."
        }
    }
}
