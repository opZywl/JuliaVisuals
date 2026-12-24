/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

class ParticleSystem(private val capacity: Int) {
    private var count = 0
    private var recycle = 0
    private val x = DoubleArray(capacity)
    private val y = DoubleArray(capacity)
    private val z = DoubleArray(capacity)
    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    private val vz = FloatArray(capacity)
    private val age = FloatArray(capacity)
    private val life = FloatArray(capacity)
    private val startSize = FloatArray(capacity)
    private val endSize = FloatArray(capacity)
    private val drag = FloatArray(capacity)
    private val gravity = FloatArray(capacity)
    private val rot = FloatArray(capacity)
    private val spin = FloatArray(capacity)
    private val sway = FloatArray(capacity)
    private val swayFreq = FloatArray(capacity)
    private val phase = FloatArray(capacity)
    private val color = IntArray(capacity)
    private val kind = IntArray(capacity)

    fun spawn(
        kind: Int,
        px: Double,
        py: Double,
        pz: Double,
        velX: Float,
        velY: Float,
        velZ: Float,
        life: Float,
        size: Float,
        endSize: Float,
        color: Int,
        gravity: Float,
        drag: Float,
        swayAmp: Float,
        seed: Float,
    ) {
        val i: Int
        if (count < capacity) {
            i = count++
        } else {
            i = recycle
            recycle = (recycle + 1) % capacity
        }
        this.kind[i] = kind
        x[i] = px
        y[i] = py
        z[i] = pz
        vx[i] = velX
        vy[i] = velY
        vz[i] = velZ
        age[i] = 0.0f
        this.life[i] = max(0.05f, life)
        startSize[i] = size
        this.endSize[i] = endSize
        this.color[i] = color
        this.gravity[i] = gravity
        this.drag[i] = drag
        sway[i] = swayAmp
        swayFreq[i] = 1.6f + (seed * 7.31f % 1.0f) * 1.4f
        phase[i] = seed * (PI.toFloat() * 2)
        rot[i] = (seed * 3.17f % 1.0f - 0.5f) * 0.6f
        spin[i] = (seed * 5.71f % 1.0f - 0.5f) * 1.2f
    }

    fun update(dt: Float) {
        if (dt <= 0.0f) {
            return
        }
        var i = 0
        while (i < count) {
            age[i] += dt
            if (age[i] >= life[i]) {
                removeAt(i)
                continue
            }
            vy[i] += gravity[i] * dt
            if (drag[i] > 0.0f) {
                val damp = exp((-drag[i] * dt).toDouble()).toFloat()
                vx[i] *= damp
                vy[i] *= damp
                vz[i] *= damp
            }
            x[i] += (vx[i] * dt).toDouble()
            y[i] += (vy[i] * dt).toDouble()
            z[i] += (vz[i] * dt).toDouble()
            rot[i] += spin[i] * dt
            i++
        }
    }

    private fun removeAt(i: Int) {
        val last = --count
        if (i == count) {
            return
        }
        kind[i] = kind[last]
        x[i] = x[last]
        y[i] = y[last]
        z[i] = z[last]
        vx[i] = vx[last]
        vy[i] = vy[last]
        vz[i] = vz[last]
        age[i] = age[last]
        life[i] = life[last]
        startSize[i] = startSize[last]
        endSize[i] = endSize[last]
        color[i] = color[last]
        gravity[i] = gravity[last]
        drag[i] = drag[last]
        sway[i] = sway[last]
        swayFreq[i] = swayFreq[last]
        phase[i] = phase[last]
        rot[i] = rot[last]
        spin[i] = spin[last]
    }

    fun render(offX: Double, offY: Double, offZ: Double) {
        if (count == 0) {
            return
        }
        RenderState.additive()
        for (pass in 0 until PASSES) {
            for (i in 0 until count) {
                val k = kind[i]
                val t = age[i] / life[i]
                val a = Easing.smoothstep(0.0f, 0.12f, t) * (1.0f - Easing.smoothstep(0.45f, 1.0f, t))
                if (a <= 0.003f) {
                    continue
                }
                val s = startSize[i] + (endSize[i] - startSize[i]) * t
                val wob = if (sway[i] == 0.0f) 0.0f else sway[i] * sin((age[i] * swayFreq[i] + phase[i]).toDouble()).toFloat()
                val px = x[i] - offX + wob.toDouble() * cos(phase[i].toDouble())
                val py = y[i] - offY
                val pz = z[i] - offZ + wob.toDouble() * sin(phase[i].toDouble())
                val c = color[i]
                when (pass) {
                    0 -> {
                        val glowSize = s * (if (k == SPARK) 3.2f else if (k == GLOW) 1.0f else 2.3f)
                        Vfx.sprite(Textures.GLOW, px, py, pz, glowSize.toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * (if (k == GLOW) 0.9f else 0.33f)))
                    }
                    1 -> if (k == SPARK) {
                        Vfx.sprite(Textures.SPARK, px, py, pz, s.toDouble(), 0.0f, ColorUtil.mulAlpha(ColorUtil.core(c), a))
                    }
                    2 -> if (k == HEART) {
                        Vfx.sprite(Textures.HEART, px, py, pz, s.toDouble(), rot[i], ColorUtil.mulAlpha(c, a))
                    }
                    3 -> if (k == STAR) {
                        Vfx.sprite(Textures.STAR, px, py, pz, s.toDouble(), rot[i], ColorUtil.mulAlpha(c, a))
                    }
                    else -> if (k == HEART) {
                        Vfx.sprite(Textures.HEART, px, py, pz, (s * 0.5f).toDouble(), rot[i], ColorUtil.mulAlpha(ColorUtil.core(c), a * 0.55f))
                    } else if (k == STAR) {
                        Vfx.sprite(Textures.STAR, px, py, pz, (s * 0.5f).toDouble(), rot[i], ColorUtil.mulAlpha(ColorUtil.core(c), a * 0.55f))
                    }
                }
            }
        }
    }

    fun clear() {
        count = 0
    }

    fun isEmpty(): Boolean = count == 0

    fun size(): Int = count

    companion object {
        const val GLOW = 0
        const val SPARK = 1
        const val HEART = 2
        const val STAR = 3
        private const val PASSES = 5
    }
}
