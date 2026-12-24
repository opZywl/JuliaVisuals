/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.MiniMesh
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class FxParticles @JvmOverloads constructor(private val capacity: Int, @JvmField var preview: Boolean = false) {
    private var count = 0
    private var recycle = 0
    private var cur = 0
    private val x = DoubleArray(capacity)
    private val y = DoubleArray(capacity)
    private val z = DoubleArray(capacity)
    private val ground = DoubleArray(capacity)
    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    private val vz = FloatArray(capacity)
    private val age = FloatArray(capacity)
    private val life = FloatArray(capacity)
    private val size = FloatArray(capacity)
    private val endSize = FloatArray(capacity)
    private val gravity = FloatArray(capacity)
    private val drag = FloatArray(capacity)
    private val rot = FloatArray(capacity)
    private val spin = FloatArray(capacity)
    private val ax = FloatArray(capacity)
    private val ay = FloatArray(capacity)
    private val az = FloatArray(capacity)
    private val restitution = FloatArray(capacity)
    private val follow = FloatArray(capacity)
    private val colorT = FloatArray(capacity)
    private val colorTo = FloatArray(capacity)
    private val alpha = FloatArray(capacity)
    private val fadeIn = FloatArray(capacity)
    private val fadeOut = FloatArray(capacity)
    private val swayAmp = FloatArray(capacity)
    private val swayPhase = FloatArray(capacity)
    private val hot = FloatArray(capacity)
    private val wind = FloatArray(capacity)
    private val windNow = FloatArray(3)
    private val kind = IntArray(capacity)
    private val color = IntArray(capacity)
    private val flags = IntArray(capacity)
    private val bounces = IntArray(capacity)
    private val texture = IntArray(capacity)
    private val source = arrayOfNulls<ColorSetting>(capacity)
    private val anchor = arrayOfNulls<Anchor>(capacity)
    private val shape = FloatArray(capacity * SHAPE_FLOATS)
    private var colorTime = 0.0
    private var textureCount = 0

    fun spawn(kind: Int, px: Double, py: Double, pz: Double, velX: Float, velY: Float, velZ: Float, life: Float, size: Float): FxParticles {
        val i: Int
        if (count < capacity) {
            i = count++
        } else {
            i = recycle
            recycle = (recycle + 1) % capacity
        }
        cur = i
        this.kind[i] = kind
        x[i] = px
        y[i] = py
        z[i] = pz
        vx[i] = velX
        vy[i] = velY
        vz[i] = velZ
        age[i] = 0f
        this.life[i] = max(0.03f, life)
        this.size[i] = size
        endSize[i] = size
        gravity[i] = 0f
        drag[i] = 0f
        rot[i] = 0f
        spin[i] = 0f
        ax[i] = 0f
        ay[i] = 1f
        az[i] = 0f
        ground[i] = Double.NaN
        bounces[i] = 0
        restitution[i] = 0.4f
        anchor[i] = null
        follow[i] = 0f
        source[i] = null
        colorT[i] = 0f
        colorTo[i] = Float.NaN
        color[i] = -1
        alpha[i] = 1f
        fadeIn[i] = 0.06f
        fadeOut[i] = 0.55f
        swayAmp[i] = 0f
        swayPhase[i] = 0f
        hot[i] = 0f
        wind[i] = 0f
        flags[i] = 0
        texture[i] = 0
        return this
    }

    fun wind(weight: Float): FxParticles {
        wind[cur] = weight
        return this
    }

    fun end(endSize: Float): FxParticles {
        this.endSize[cur] = endSize
        return this
    }

    fun gravity(g: Float): FxParticles {
        gravity[cur] = g
        return this
    }

    fun drag(d: Float): FxParticles {
        drag[cur] = d
        return this
    }

    fun color(setting: ColorSetting?, t: Float): FxParticles {
        source[cur] = setting
        colorT[cur] = t
        return this
    }

    fun color(argb: Int): FxParticles {
        source[cur] = null
        color[cur] = argb
        return this
    }

    fun colorAge(t: Float): FxParticles {
        colorTo[cur] = t
        return this
    }

    fun alpha(a: Float): FxParticles {
        alpha[cur] = a
        return this
    }

    fun hot(h: Float): FxParticles {
        hot[cur] = h
        return this
    }

    fun fade(fadeIn: Float, outStart: Float): FxParticles {
        this.fadeIn[cur] = fadeIn
        fadeOut[cur] = outStart
        return this
    }

    fun follow(a: Anchor?, weight: Float): FxParticles {
        anchor[cur] = a
        follow[cur] = weight
        return this
    }

    fun ground(groundY: Double, bounces: Int, restitution: Float): FxParticles {
        ground[cur] = groundY
        this.bounces[cur] = bounces
        this.restitution[cur] = restitution
        return this
    }

    fun spin(rotation: Float, spin: Float): FxParticles {
        rot[cur] = rotation
        this.spin[cur] = spin
        return this
    }

    fun axis(x: Float, y: Float, z: Float): FxParticles {
        ax[cur] = x
        ay[cur] = y
        az[cur] = z
        return this
    }

    fun texture(tex: Int): FxParticles {
        texture[cur] = tex
        return this
    }

    fun delay(seconds: Float): FxParticles {
        age[cur] = -seconds
        return this
    }

    fun flags(f: Int): FxParticles {
        flags[cur] = flags[cur] or f
        return this
    }

    fun sway(amplitude: Float, phase: Float): FxParticles {
        swayAmp[cur] = amplitude
        swayPhase[cur] = phase
        return this
    }

    fun shard(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, rX: Double, rY: Double, rZ: Double, uX: Double, uY: Double, uZ: Double): FxParticles {
        val o = cur * SHAPE_FLOATS
        shape[o] = x0
        shape[o + 1] = y0
        shape[o + 2] = x1
        shape[o + 3] = y1
        shape[o + 4] = x2
        shape[o + 5] = y2
        shape[o + 6] = rX.toFloat()
        shape[o + 7] = rY.toFloat()
        shape[o + 8] = rZ.toFloat()
        shape[o + 9] = uX.toFloat()
        shape[o + 10] = uY.toFloat()
        shape[o + 11] = uZ.toFloat()
        return this
    }

    fun update(dt: Float) {
        if (dt <= 0f) {
            return
        }
        val frame = FxFrame.currentFrame()
        var windAsked = false
        var i = 0
        while (i < count) {
            val a = anchor[i]
            if (a != null && follow[i] != 0f && a.frame == frame) {
                x[i] = x[i] + a.dx * follow[i].toDouble()
                y[i] = y[i] + a.dy * follow[i].toDouble()
                z[i] = z[i] + a.dz * follow[i].toDouble()
            }
            if (age[i] < 0f) {
                age[i] = age[i] + dt
                i++
                continue
            }
            age[i] = age[i] + dt
            if (age[i] >= life[i]) {
                removeAt(i)
                continue
            }
            if ((flags[i] and SETTLED) != 0) {
                i++
                continue
            }
            vy[i] = vy[i] - gravity[i] * dt
            if (drag[i] > 0f) {
                val damp = exp(-drag[i] * dt)
                vx[i] = vx[i] * damp
                vy[i] = vy[i] * damp
                vz[i] = vz[i] * damp
            }
            if (swayAmp[i] != 0f) {
                val w = 3.1f + swayPhase[i] % 1f
                val s = swayAmp[i] * w * cos(age[i] * w + swayPhase[i]) * dt
                vx[i] = vx[i] + s * cos(swayPhase[i] * 7.3f)
                vz[i] = vz[i] + s * sin(swayPhase[i] * 7.3f)
            }
            if (wind[i] != 0f) {
                if (!windAsked) {
                    Breeze.at(x[i], y[i], z[i], preview, windNow)
                    windAsked = true
                }
                x[i] = x[i] + (windNow[0] * wind[i] * dt).toDouble()
                y[i] = y[i] + (windNow[1] * wind[i] * dt).toDouble()
                z[i] = z[i] + (windNow[2] * wind[i] * dt).toDouble()
            }
            x[i] = x[i] + (vx[i] * dt).toDouble()
            y[i] = y[i] + (vy[i] * dt).toDouble()
            z[i] = z[i] + (vz[i] * dt).toDouble()
            rot[i] = rot[i] + spin[i] * dt
            if (!ground[i].isNaN() && y[i] < ground[i] && vy[i] <= 0f) {
                land(i)
            }
            i++
        }
    }

    private fun land(i: Int) {
        if ((flags[i] and SETTLE) != 0) {
            y[i] = ground[i]
            vz[i] = 0f
            vy[i] = 0f
            vx[i] = 0f
            flags[i] = flags[i] or SETTLED
        } else if (bounces[i] > 0) {
            y[i] = ground[i] + (ground[i] - y[i]) * restitution[i].toDouble()
            vy[i] = -vy[i] * restitution[i]
            vx[i] = vx[i] * 0.72f
            vz[i] = vz[i] * 0.72f
            spin[i] = spin[i] * 0.6f
            bounces[i] = bounces[i] - 1
        } else {
            y[i] = ground[i]
            vx[i] = vx[i] * 0.2f
            vz[i] = vz[i] * 0.2f
            vy[i] = 0f
            gravity[i] = 0f
            life[i] = min(life[i], age[i] + 0.12f)
        }
    }

    private fun removeAt(i: Int) {
        val last = --count
        if (i == count) {
            anchor[i] = null
            source[i] = null
            return
        }
        x[i] = x[last]
        y[i] = y[last]
        z[i] = z[last]
        ground[i] = ground[last]
        vx[i] = vx[last]
        vy[i] = vy[last]
        vz[i] = vz[last]
        age[i] = age[last]
        life[i] = life[last]
        size[i] = size[last]
        endSize[i] = endSize[last]
        gravity[i] = gravity[last]
        drag[i] = drag[last]
        rot[i] = rot[last]
        spin[i] = spin[last]
        ax[i] = ax[last]
        ay[i] = ay[last]
        az[i] = az[last]
        restitution[i] = restitution[last]
        follow[i] = follow[last]
        colorT[i] = colorT[last]
        colorTo[i] = colorTo[last]
        alpha[i] = alpha[last]
        fadeIn[i] = fadeIn[last]
        fadeOut[i] = fadeOut[last]
        swayAmp[i] = swayAmp[last]
        swayPhase[i] = swayPhase[last]
        hot[i] = hot[last]
        wind[i] = wind[last]
        kind[i] = kind[last]
        color[i] = color[last]
        flags[i] = flags[last]
        bounces[i] = bounces[last]
        texture[i] = texture[last]
        source[i] = source[last]
        anchor[i] = anchor[last]
        System.arraycopy(shape, last * SHAPE_FLOATS, shape, i * SHAPE_FLOATS, SHAPE_FLOATS)
        anchor[last] = null
        source[last] = null
    }

    private fun baseColor(i: Int): Int {
        val s = source[i] ?: return color[i]
        val to = colorTo[i]
        return s.getColor(if (to.isNaN()) colorT[i] else colorT[i] + (to - colorT[i]) * lifeT(i), colorTime)
    }

    private fun lifeT(i: Int): Float = Easing.clamp01(age[i] / life[i])

    private fun fadeAlpha(i: Int, t: Float): Float {
        val fadeInPart = if (fadeIn[i] <= 0f) 1f else Easing.smoothstep(0f, fadeIn[i], t)
        val fadeOutPart = 1f - Easing.smoothstep(fadeOut[i], 1f, t)
        var a = fadeInPart * fadeOutPart * alpha[i]
        if ((flags[i] and TWINKLE) != 0) {
            a *= 0.55f + 0.45f * sin(age[i] * (17f + swayPhase[i] * 11f) + swayPhase[i] * 40f)
        }
        return a
    }

    private fun sizeAt(i: Int, t: Float): Float {
        var s = size[i] + (endSize[i] - size[i]) * t
        if ((flags[i] and POP) != 0) {
            s *= max(0f, Easing.outBack(Easing.clamp01(t / 0.2f), 2.2f))
        }
        return s
    }

    private fun emberColor(c: Int, t: Float): Int {
        if (t < 0.18f) {
            return ColorUtil.lerp(ColorUtil.core(c), c, t / 0.18f)
        }
        return ColorUtil.shade(c, 1f - 0.6f * Easing.smoothstep(0.4f, 1f, t))
    }

    private fun sprite(tex: Int, i: Int, offX: Double, offY: Double, offZ: Double, size: Float, rotation: Float, c: Int) {
        Vfx.sprite(tex, x[i] - offX, y[i] - offY, z[i] - offZ, size.toDouble(), rotation, c)
    }

    fun render(offX: Double, offY: Double, offZ: Double) {
        if (count == 0) {
            return
        }
        colorTime = ColorSetting.clock()
        collectTextures()
        RenderState.translucent(false)
        for (i in 0 until count) {
            if (kind[i] == DUST && visible(i)) {
                sprite(Textures.SMOKE, i, offX, offY, offZ, size(i), rot[i], ColorUtil.mulAlpha(baseColor(i), alphaOf(i)))
            }
        }
        for (i in 0 until count) {
            if (kind[i] == SPECK && visible(i)) {
                sprite(Textures.WHITE, i, offX, offY, offZ, size(i), rot[i], ColorUtil.mulAlpha(baseColor(i), alphaOf(i)))
            }
        }
        for (tx in 0 until textureCount) {
            for (i in 0 until count) {
                if (kind[i] == FLUTTER && texture[i] == TEXTURES[tx] && visible(i)) {
                    drawFlutter(i, x[i] - offX, y[i] - offY, z[i] - offZ, size(i), ColorUtil.mulAlpha(baseColor(i), alphaOf(i)))
                }
            }
        }
        for (i in 0 until count) {
            val k = kind[i]
            if ((k != CUBE && k != SHARD) || !visible(i)) {
                continue
            }
            val px = x[i] - offX
            val py = y[i] - offY
            val pz = z[i] - offZ
            MiniMesh.rotation(ax[i].toDouble(), ay[i].toDouble(), az[i].toDouble(), rot[i].toDouble())
            if (k == CUBE) {
                MiniMesh.cubeFaces(px, py, pz, size(i).toDouble() * 0.5, baseColor(i), alphaOf(i) * 0.9f)
            } else {
                placeShard(i, px, py, pz, size(i))
                MiniMesh.shardFace(baseColor(i), alphaOf(i) * 0.45f)
            }
        }
        for (i in 0 until count) {
            if (kind[i] == STREAK && visible(i)) {
                streak(i, offX, offY, offZ, Textures.LINE_GLOW, 1.7f, ColorUtil.mulAlpha(baseColor(i), alphaOf(i) * 0.8f))
            }
        }
        for (i in 0 until count) {
            val k = kind[i]
            if ((k != SPARK && k != MOTE && k != EMBER) || !visible(i)) {
                continue
            }
            val c = if (k == EMBER) emberColor(baseColor(i), lifeT(i)) else baseColor(i)
            sprite(Textures.SPARK, i, offX, offY, offZ, size(i) * 1.5f, 0f, ColorUtil.mulAlpha(c, alphaOf(i) * 0.75f))
        }
        for (i in 0 until count) {
            if (kind[i] == SPARKLE && visible(i)) {
                sprite(Textures.SPARKLE, i, offX, offY, offZ, size(i) * twinkle(i), rot[i], ColorUtil.mulAlpha(baseColor(i), alphaOf(i) * 0.9f))
            }
        }
        for (i in 0 until count) {
            if (kind[i] == DROPLET && visible(i)) {
                sprite(Textures.BUBBLE, i, offX, offY, offZ, size(i), 0f, ColorUtil.mulAlpha(baseColor(i), alphaOf(i) * 0.8f))
            }
        }
        for (tx in 0 until textureCount) {
            for (i in 0 until count) {
                if (kind[i] == ICON && texture[i] == TEXTURES[tx] && visible(i)) {
                    sprite(texture[i], i, offX, offY, offZ, size(i), rot[i], ColorUtil.mulAlpha(baseColor(i), alphaOf(i)))
                }
            }
        }
        RenderState.additive()
        for (i in 0 until count) {
            val k = kind[i]
            if (k == DUST || k == FLUTTER || k == SHARD || k == STREAK || k == SPECK || !visible(i)) {
                continue
            }
            val s = size(i)
            val a = alphaOf(i)
            var c = baseColor(i)
            val halo: Float
            val haloA: Float
            when (k) {
                GLOW -> {
                    halo = 1f
                    haloA = 0.9f
                }
                SPARK -> {
                    halo = 3.2f
                    haloA = 0.35f
                }
                MOTE -> {
                    halo = 2.6f
                    haloA = 0.4f
                }
                EMBER -> {
                    halo = 3.4f
                    haloA = 0.35f
                    c = emberColor(c, lifeT(i))
                }
                CUBE -> {
                    halo = 2.8f
                    haloA = if ((flags[i] and SOLID) != 0) 0.07f else 0.25f
                }
                DROPLET -> {
                    halo = 2.4f
                    haloA = 0.25f
                }
                else -> {
                    halo = 1.8f
                    haloA = 0.25f
                }
            }
            sprite(Textures.GLOW, i, offX, offY, offZ, s * halo, 0f, ColorUtil.mulAlpha(c, a * haloA))
        }
        for (i in 0 until count) {
            val k = kind[i]
            if ((k != SPARK && k != MOTE && k != EMBER && k != DROPLET) || !visible(i)) {
                continue
            }
            val c = if (k == EMBER) emberColor(baseColor(i), lifeT(i)) else baseColor(i)
            val core = ColorUtil.lerp(Neon.tint(c), -1, hot[i])
            val s = size(i) * (if (k == MOTE) 0.7f else if (k == DROPLET) 0.3f else 0.9f)
            val oy = if (k == DROPLET) size(i).toDouble() * 0.18 else 0.0
            Vfx.sprite(Textures.SPARK, x[i] - offX, y[i] - offY + oy, z[i] - offZ, s.toDouble(), 0f, ColorUtil.mulAlpha(core, alphaOf(i)))
        }
        for (i in 0 until count) {
            if (kind[i] == STREAK && visible(i)) {
                streak(i, offX, offY, offZ, Textures.LINE_GLOW, 3.4f, ColorUtil.mulAlpha(baseColor(i), alphaOf(i) * 0.3f))
            }
        }
        for (i in 0 until count) {
            if (kind[i] == STREAK && visible(i)) {
                val core = ColorUtil.lerp(Neon.tint(baseColor(i)), -1, hot[i])
                streak(i, offX, offY, offZ, Textures.LINE_CORE, 0.55f, ColorUtil.mulAlpha(core, alphaOf(i)))
            }
        }
        for (i in 0 until count) {
            val k = kind[i]
            if ((k != CUBE && k != SHARD) || !visible(i)) {
                continue
            }
            val px = x[i] - offX
            val py = y[i] - offY
            val pz = z[i] - offZ
            val c = baseColor(i)
            val s = size(i)
            val a = alphaOf(i)
            MiniMesh.rotation(ax[i].toDouble(), ay[i].toDouble(), az[i].toDouble(), rot[i].toDouble())
            if (k == CUBE) {
                val solid = (flags[i] and SOLID) != 0
                MiniMesh.cubeEdges(px, py, pz, s.toDouble() * 0.5, if (solid) c else Neon.tint(c), a * (if (solid) 0.35f else 0.9f), max(0.006, s.toDouble() * 0.08))
                continue
            }
            placeShard(i, px, py, pz, s)
            val glint = MiniMesh.shardGlint()
            MiniMesh.shardEdges(ColorUtil.lerp(Neon.tint(c), -1, glint), a * (0.6f + 0.4f * glint), 0.012 + 0.01 * glint.toDouble())
            if (glint > 0.05f) {
                Vfx.sprite(Textures.FLARE, MiniMesh.shardCenterX(), MiniMesh.shardCenterY(), MiniMesh.shardCenterZ(), (s * 0.9f * glint).toDouble(), rot[i], ColorUtil.mulAlpha(-1, a * glint))
            }
        }
        for (i in 0 until count) {
            if (kind[i] == SPARKLE && visible(i)) {
                sprite(Textures.SPARKLE, i, offX, offY, offZ, size(i) * twinkle(i) * 0.55f, rot[i], ColorUtil.mulAlpha(Neon.tint(baseColor(i)), alphaOf(i)))
            }
        }
        for (tx in 0 until textureCount) {
            for (i in 0 until count) {
                if (kind[i] == ICON && texture[i] == TEXTURES[tx] && visible(i)) {
                    sprite(texture[i], i, offX, offY, offZ, size(i) * 0.55f, rot[i], ColorUtil.mulAlpha(Neon.tint(baseColor(i)), alphaOf(i) * 0.45f))
                }
            }
        }
    }

    private fun visible(i: Int): Boolean = age[i] >= 0f && alphaOf(i) > 0.003f

    private fun alphaOf(i: Int): Float = fadeAlpha(i, lifeT(i))

    private fun size(i: Int): Float = sizeAt(i, lifeT(i))

    private fun twinkle(i: Int): Float = 0.75f + 0.25f * sin(age[i] * 23f + swayPhase[i] * 31f)

    private fun streak(i: Int, offX: Double, offY: Double, offZ: Double, tex: Int, width: Float, c: Int) {
        val px = x[i] - offX
        val py = y[i] - offY
        val pz = z[i] - offZ
        val speed = sqrt(vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i])
        val s = size(i)
        val len = min(0.7f, max(s * 1.5f, speed * 0.045f))
        val k = if (speed > 1.0E-4f) (len / speed).toDouble() else 0.0
        Vfx.line(tex, px, py, pz, px - vx[i].toDouble() * k, py - vy[i].toDouble() * k, pz - vz[i].toDouble() * k, (s * width).toDouble(), c, c and 0xFFFFFF)
    }

    private fun collectTextures() {
        textureCount = 0
        for (i in 0 until count) {
            if (kind[i] != ICON && kind[i] != FLUTTER) {
                continue
            }
            val t = texture[i]
            var known = false
            for (j in 0 until textureCount) {
                if (TEXTURES[j] == t) {
                    known = true
                    break
                }
            }
            if (known || textureCount >= TEXTURES.size) {
                continue
            }
            TEXTURES[textureCount++] = t
        }
    }

    private fun placeShard(i: Int, px: Double, py: Double, pz: Double, s: Float) {
        val o = i * SHAPE_FLOATS
        MiniMesh.placeShard(
            px, py, pz, shape, o,
            shape[o + 6].toDouble(), shape[o + 7].toDouble(), shape[o + 8].toDouble(),
            shape[o + 9].toDouble(), shape[o + 10].toDouble(), shape[o + 11].toDouble(),
            s.toDouble(),
        )
    }

    private fun drawFlutter(i: Int, px: Double, py: Double, pz: Double, s: Float, c: Int) {
        val tex = texture[i]
        val half = s.toDouble() * 0.5
        if ((flags[i] and SETTLED) != 0) {
            Vfx.flatSprite(tex, px, py + Ground.LIFT, pz, half, rot[i].toDouble(), c)
            return
        }
        val yaw = rot[i].toDouble()
        val rock = 0.55 * sin(age[i].toDouble() * 5.3 + swayPhase[i].toDouble() * 6.0)
        MiniMesh.rotation(ax[i].toDouble(), ay[i].toDouble(), az[i].toDouble(), rock + 0.6)
        val c1 = cos(yaw)
        val s1 = sin(yaw)
        val ux = c1 * half
        val uz = s1 * half
        val vxl = -s1 * half
        val vzl = c1 * half
        corner(ux, 0.0, uz, vxl, 0.0, vzl, -1, -1, 0)
        corner(ux, 0.0, uz, vxl, 0.0, vzl, 1, -1, 3)
        corner(ux, 0.0, uz, vxl, 0.0, vzl, 1, 1, 6)
        corner(ux, 0.0, uz, vxl, 0.0, vzl, -1, 1, 9)
        Vfx.quadUV(
            tex,
            px + CORNER[0], py + CORNER[1], pz + CORNER[2], 0.0, 1.0, c,
            px + CORNER[3], py + CORNER[4], pz + CORNER[5], 1.0, 1.0, c,
            px + CORNER[6], py + CORNER[7], pz + CORNER[8], 1.0, 0.0, c,
            px + CORNER[9], py + CORNER[10], pz + CORNER[11], 0.0, 0.0, c,
        )
    }

    fun clear() {
        for (i in 0 until count) {
            anchor[i] = null
            source[i] = null
        }
        count = 0
        recycle = 0
    }

    fun isEmpty(): Boolean = count == 0

    fun size(): Int = count

    companion object {
        const val GLOW = 0
        const val SPARK = 1
        const val STREAK = 2
        const val MOTE = 3
        const val ICON = 4
        const val SPARKLE = 5
        const val DROPLET = 6
        const val EMBER = 7
        const val DUST = 8
        const val FLUTTER = 9
        const val CUBE = 10
        const val SHARD = 11
        const val SPECK = 12
        const val POP = 1
        const val TWINKLE = 2
        const val SETTLE = 4
        const val SOLID = 8
        private const val SETTLED = 0x10000
        private const val SHAPE_FLOATS = 12
        private val TEXTURES = IntArray(8)
        private val CORNER = DoubleArray(12)

        private fun corner(ux: Double, uy: Double, uz: Double, vx: Double, vy: Double, vz: Double, a: Int, b: Int, o: Int) {
            val lx = ux * a.toDouble() + vx * b.toDouble()
            val ly = uy * a.toDouble() + vy * b.toDouble()
            val lz = uz * a.toDouble() + vz * b.toDouble()
            CORNER[o] = MiniMesh.rx(lx, ly, lz)
            CORNER[o + 1] = MiniMesh.ry(lx, ly, lz)
            CORNER[o + 2] = MiniMesh.rz(lx, ly, lz)
        }
    }
}
