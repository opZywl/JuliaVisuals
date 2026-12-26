/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class Flakes(private val room: Int) {
    enum class Kind(val shines: Boolean, val tumbles: Boolean) {
        FEATHER(false, true),
        PETAL(false, true),
        LEAF(false, true),
        SNOW(true, false),
        HEART(false, false),
        STAR(true, false),
        SPARK(true, false),
        EMBER(true, false),
        GLOW(true, false),
        SMOKE(false, false),
        PIXEL(false, false),
    }

    private val kinds = arrayOfNulls<Kind>(room)
    private val pos = DoubleArray(room * 3)
    private val speed = FloatArray(room * 3)
    private val age = FloatArray(room)
    private val life = FloatArray(room)
    private val size = FloatArray(room)
    private val grow = FloatArray(room)
    private val pull = FloatArray(room)
    private val drag = FloatArray(room)
    private val swing = FloatArray(room)
    private val turn = FloatArray(room)
    private val spin = FloatArray(room)
    private val seed = FloatArray(room)
    private val color = IntArray(room)
    private val floats = arrayOf(age, life, size, grow, pull, drag, swing, turn, spin, seed)
    private var count = 0
    private var next = 0

    fun spawn(
        kind: Kind, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double,
        life: Double, size: Double, grow: Double, color: Int, pull: Double, drag: Double, swing: Double, seed: Double,
    ) {
        val i: Int
        if (count < room) {
            i = count++
        } else {
            i = next
            next = (next + 1) % room
        }
        kinds[i] = kind
        pos[i * 3] = x
        pos[i * 3 + 1] = y
        pos[i * 3 + 2] = z
        speed[i * 3] = vx.toFloat()
        speed[i * 3 + 1] = vy.toFloat()
        speed[i * 3 + 2] = vz.toFloat()
        age[i] = 0.0f
        this.life[i] = max(0.05, life).toFloat()
        this.size[i] = size.toFloat()
        this.grow[i] = grow.toFloat()
        this.color[i] = color
        this.pull[i] = pull.toFloat()
        this.drag[i] = drag.toFloat()
        this.swing[i] = swing.toFloat()
        this.seed[i] = seed.toFloat()
        turn[i] = (seed * 6.2831853).toFloat()
        spin[i] = ((seed * 7.13 % 1.0 - 0.5) * 2.6).toFloat()
    }

    fun update(dt: Float) {
        if (dt <= 0.0f) return
        var i = 0
        while (i < count) {
            age[i] += dt
            if (age[i] >= life[i]) {
                drop(i)
                continue
            }
            val damp = exp(-drag[i] * dt)
            speed[i * 3 + 1] -= pull[i] * dt
            for (k in 0 until 3) {
                speed[i * 3 + k] *= damp
                pos[i * 3 + k] += (speed[i * 3 + k] * dt).toDouble()
            }
            turn[i] += spin[i] * dt
            i++
        }
    }

    private fun drop(i: Int) {
        val last = --count
        if (i == last) return
        kinds[i] = kinds[last]
        for (k in 0 until 3) {
            pos[i * 3 + k] = pos[last * 3 + k]
            speed[i * 3 + k] = speed[last * 3 + k]
        }
        for (a in floats) a[i] = a[last]
        color[i] = color[last]
    }

    fun isEmpty(): Boolean = count == 0

    fun size(): Int = count

    fun clear() {
        count = 0
    }

    fun draw(offX: Double, offY: Double, offZ: Double, light: Float, shining: Boolean) {
        if (count == 0) return
        if (shining) RenderState.additive() else RenderState.translucent(false)
        for (i in 0 until count) {
            val kind = kinds[i] ?: continue
            if (kind.shines != shining) continue
            val t = age[i] / life[i]
            val a = Easing.smoothstep(0.0f, 0.10f, t) * (1.0f - Easing.smoothstep(0.62f, 1.0f, t))
            if (a <= 0.004f) continue
            val s = (size[i] + (grow[i] - size[i]) * t).toDouble()
            val sway = swing[i] * sin(age[i] * 2.1f + seed[i] * 9.0f)
            val px = pos[i * 3] - offX + sway * cos(seed[i] * 6.28f)
            val py = pos[i * 3 + 1] - offY
            val pz = pos[i * 3 + 2] - offZ + sway * sin(seed[i] * 6.28f)
            val c = color[i]
            when (kind) {
                Kind.FEATHER -> leaf(Textures.FEATHER, px, py, pz, s, i, ColorUtil.mulAlpha(ColorUtil.shade(c, light), a))
                Kind.PETAL -> leaf(Textures.PETAL, px, py, pz, s, i, ColorUtil.mulAlpha(ColorUtil.shade(c, light), a))
                Kind.LEAF -> leaf(Textures.LEAF, px, py, pz, s, i, ColorUtil.mulAlpha(ColorUtil.shade(c, light), a))
                Kind.HEART -> Vfx.sprite(Textures.HEART, px, py, pz, s, turn[i] * 0.15f, ColorUtil.mulAlpha(c, a))
                Kind.SMOKE -> Vfx.sprite(Textures.SMOKE, px, py, pz, s, turn[i], ColorUtil.mulAlpha(c, a * 0.55f))
                Kind.PIXEL -> Vfx.sprite(Textures.WHITE, px, py, pz, s, 0.0f, ColorUtil.mulAlpha(ColorUtil.shade(c, light), a))
                Kind.SNOW -> {
                    Vfx.sprite(Textures.GLOW, px, py, pz, s * 1.8, 0.0f, ColorUtil.mulAlpha(c, a * 0.28f))
                    Vfx.sprite(Textures.SNOWFLAKE, px, py, pz, s, turn[i], ColorUtil.mulAlpha(c, a))
                }
                Kind.STAR -> twinkle(Textures.SPARKLE, px, py, pz, s, i, c, a)
                Kind.SPARK -> twinkle(Textures.SPARK, px, py, pz, s, i, c, a)
                Kind.EMBER -> {
                    val hot = ColorUtil.lerp(ColorUtil.core(c), c, Easing.smoothstep(0.0f, 0.5f, t))
                    Vfx.sprite(Textures.GLOW, px, py, pz, s * 2.6, 0.0f, ColorUtil.mulAlpha(c, a * 0.40f))
                    Vfx.sprite(Textures.SPARK, px, py, pz, s, 0.0f, ColorUtil.mulAlpha(hot, a))
                }
                Kind.GLOW -> Vfx.sprite(Textures.GLOW, px, py, pz, s, 0.0f, ColorUtil.mulAlpha(c, a * 0.6f))
            }
        }
        Vfx.flush()
    }

    private fun twinkle(texture: Int, x: Double, y: Double, z: Double, s: Double, i: Int, c: Int, a: Float) {
        val blink = 0.62f + 0.38f * sin(age[i] * 9.0f + seed[i] * 20.0f)
        Vfx.sprite(Textures.GLOW, x, y, z, s * 1.9, 0.0f, ColorUtil.mulAlpha(c, a * 0.34f * blink))
        Vfx.sprite(texture, x, y, z, s * blink, turn[i] * 0.2f, ColorUtil.mulAlpha(ColorUtil.core(c), a))
    }

    private fun leaf(texture: Int, x: Double, y: Double, z: Double, s: Double, i: Int, c: Int) {
        val yaw = turn[i] * 0.8 + seed[i] * 6.0
        val rock = sin(age[i] * 2.1 + seed[i] * 9.0)
        val roll = 0.9 * rock + seed[i] * 2.4
        val lean = 0.35 + 0.55 * cos(age[i] * 1.7 + seed[i] * 5.0)
        val cy = cos(yaw)
        val sy = sin(yaw)
        val cr = cos(roll)
        val sr = sin(roll)
        val cl = cos(lean)
        val sl = sin(lean)
        val h = s * 0.5
        val ax = cy * cr * h
        val ay = sr * h
        val az = sy * cr * h
        val bx = (-cy * sr * cl - sy * sl) * h
        val by = cr * cl * h
        val bz = (-sy * sr * cl + cy * sl) * h
        Vfx.quadUV(
            texture,
            x - ax - bx, y - ay - by, z - az - bz, 0.0, 1.0, c,
            x + ax - bx, y + ay - by, z + az - bz, 1.0, 1.0, c,
            x + ax + bx, y + ay + by, z + az + bz, 1.0, 0.0, c,
            x - ax + bx, y - ay + by, z - az + bz, 0.0, 0.0, c,
        )
    }
}
