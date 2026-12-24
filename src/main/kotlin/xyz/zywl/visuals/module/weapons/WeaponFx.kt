/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Locale
import java.util.Random
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.Entity
import net.minecraft.util.MathHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Distortion
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class WeaponFx {
    private val live = Array(MAX) { Particle() }
    private var count = 0
    private val beams = Array(8) { FloatArray(10) }
    private var beamCount = 0
    private val arcs = Array(6) { FloatArray(14) }
    private var arcCount = 0
    @JvmField var side = 0
    @JvmField var drawSide = 0
    private val beamSide = IntArray(8)
    private val arcSide = IntArray(6)
    private val shownArcs = arrayOfNulls<FloatArray>(6)
    private val heats = Array(2) { FloatArray(8) }
    private var heatCount = 0
    private val trails = arrayOf(Trail(), Trail())
    private var now = 0L
    private val random = Random()
    private var ex = 0.0
    private var ey = 0.0
    private var ez = 0.0
    private val turn = Mat4()
    private val v = FloatArray(4)
    private var atlas: DynamicTexture? = null
    private val clip = FloatArray(4)
    private var clock = 0.0f

    fun frame(e: Entity, pt: Float, now: Long) {
        this.now = now
        beamCount = 0
        arcCount = 0
        heatCount = 0
        ex = e.prevPosX + (e.posX - e.prevPosX) * pt.toDouble()
        ey = e.prevPosY + (e.posY - e.prevPosY) * pt.toDouble() + e.getEyeHeight().toDouble()
        ez = e.prevPosZ + (e.posZ - e.prevPosZ) * pt.toDouble()
        val pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt
        val yaw = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt
        turn.identity().rotate(pitch, 1.0f, 0.0f, 0.0f).rotate(yaw + 180.0f, 0.0f, 1.0f, 0.0f)
    }

    fun frameStill(now: Long) {
        this.now = now
        beamCount = 0
        arcCount = 0
        heatCount = 0
        ez = 0.0
        ey = 0.0
        ex = 0.0
        turn.identity()
    }

    fun smoke(at: FloatArray, dir: FloatArray, amount: Float, scale: Float) {
        val n = 1 + Math.round(3.0f * Math.min(1.0f, amount))
        for (i in 0 until n) {
            val p = next()
            val speed = (0.45f + 0.45f * random.nextFloat()) * (0.4f + 0.6f * Math.min(1.0f, amount)) * scale * 0.5f
            val jx = (random.nextFloat() - 0.5f) * 0.35f
            val jy = (random.nextFloat() - 0.5f) * 0.35f
            val jz = (random.nextFloat() - 0.5f) * 0.35f
            place(p, at[0] + jx * 0.04f * scale, at[1] + jy * 0.04f * scale, at[2] + jz * 0.04f * scale, (dir[0] + jx) * speed, (dir[1] + jy) * speed, (dir[2] + jz) * speed)
            p.kind = Kind.SMOKE
            p.variant = random.nextInt(4)
            p.age = 0.0f
            p.life = 1.2f + 0.8f * random.nextFloat()
            p.size = (0.03f + 0.02f * random.nextFloat()) * scale
            p.grow = (0.1f + 0.07f * random.nextFloat()) * scale
            p.angle = random.nextFloat() * 6.2832f
            p.spin = (random.nextFloat() - 0.5f) * 1.2f
            val grey = 0.42f + 0.1f * random.nextFloat()
            p.r = grey * 0.95f
            p.g = grey
            p.b = grey * 1.08f
            p.a = (0.45f + 0.2f * random.nextFloat()) * (0.25f + 0.75f * Math.min(1.0f, amount))
        }
    }

    fun mote(at: FloatArray, scale: Float, rgb: Int, rise: Float, kind: String?) {
        emitMote(at, scale, rgb, rise, kind)
    }

    fun mote(at: FloatArray, scale: Float, rgb: Int, rise: Float, kind: String?, push: FloatArray) {
        val p = emitMote(at, scale, rgb, rise, kind)
        val k = 0.6f + 0.8f * random.nextFloat()
        val spread = 0.35f * (Math.abs(push[0]) + Math.abs(push[1]) + Math.abs(push[2]))
        val vx = push[0] * k + (random.nextFloat() - 0.5f) * spread
        val vy = push[1] * k + (random.nextFloat() - 0.5f) * spread
        val vz = push[2] * k + (random.nextFloat() - 0.5f) * spread
        val m = turn.m
        p.px = m[0] * vx + m[1] * vy + m[2] * vz
        p.py = m[4] * vx + m[5] * vy + m[6] * vz
        p.pz = m[8] * vx + m[9] * vy + m[10] * vz
    }

    private fun emitMote(at: FloatArray, scale: Float, rgb: Int, rise: Float, kind: String?): Particle {
        val p = next()
        place(p, at[0], at[1], at[2], 0.0f, 0.0f, 0.0f)
        val r = (((rgb shr 16) and 0xFF)).toFloat() / 255.0f
        val g = (((rgb shr 8) and 0xFF)).toFloat() / 255.0f
        val b = (rgb and 0xFF).toFloat() / 255.0f
        p.angle = random.nextFloat() * 6.2832f
        p.spin = (random.nextFloat() - 0.5f) * 0.8f
        p.age = 0.0f
        p.variant = random.nextInt(4)
        if ("glint".equals(kind)) {
            p.kind = Kind.GLINT
            p.variant = 4
            p.life = 0.3f + 0.3f * random.nextFloat()
            p.size = 0.0042f * scale * (0.6f + 0.8f * random.nextFloat())
            p.grow = 0.0f
            p.r = 0.7f + 0.3f * r
            p.g = 0.7f + 0.3f * g
            p.b = 0.7f + 0.3f * b
            p.a = 1.0f
            p.vx = (random.nextFloat() - 0.5f) * 0.02f * scale
            p.vy = -0.01f * scale
            p.vz = (random.nextFloat() - 0.5f) * 0.02f * scale
            return p
        }
        if ("mist".equals(kind)) {
            p.kind = Kind.MIST
            p.life = 1.6f + 1.0f * random.nextFloat()
            p.size = (0.012f + 0.01f * random.nextFloat()) * scale
            p.grow = (0.05f + 0.03f * random.nextFloat()) * scale
            p.r = 0.82f + 0.12f * r
            p.g = 0.88f + 0.1f * g
            p.b = 0.95f + 0.05f * b
            p.a = 0.16f + 0.08f * random.nextFloat()
        } else {
            val ember = "ember".equals(kind)
            p.kind = if (ember) Kind.EMBER else Kind.MOTE
            p.life = if (ember) 0.7f + 0.6f * random.nextFloat() else 1.4f + 1.1f * random.nextFloat()
            p.size = (if (ember) 0.0045f else 0.004f) * scale * (0.7f + 0.6f * random.nextFloat())
            p.grow = 0.0f
            p.r = if (ember) 1.0f else 0.35f + 0.65f * r
            p.g = if (ember) 0.42f + 0.25f * random.nextFloat() else 0.35f + 0.65f * g
            p.b = if (ember) 0.08f else 0.35f + 0.65f * b
            p.a = 1.0f
        }
        p.vx = (random.nextFloat() - 0.5f) * 0.04f * scale
        p.vy = rise * scale * (0.7f + 0.6f * random.nextFloat())
        p.vz = (random.nextFloat() - 0.5f) * 0.04f * scale
        return p
    }

    fun dust(at: FloatArray, scale: Float, calm: Boolean) {
        val n = if (calm) 5 else 11
        for (i in 0 until n) {
            val p = next()
            place(p, at[0], at[1], at[2], 0.0f, 0.0f, 0.0f)
            val a = (i.toDouble() + 0.7 * random.nextDouble()) / n.toDouble() * Math.PI * 2.0
            val speed = (0.22f + 0.22f * random.nextFloat()) * scale
            p.vx = Math.cos(a.toDouble()).toFloat() * speed
            p.vz = Math.sin(a.toDouble()).toFloat() * speed
            p.vy = (0.04f + 0.06f * random.nextFloat()) * scale
            p.kind = Kind.DUST
            p.variant = random.nextInt(4)
            p.age = 0.0f
            p.life = 0.9f + 0.5f * random.nextFloat()
            p.size = (0.026f + 0.016f * random.nextFloat()) * scale
            p.grow = (0.07f + 0.05f * random.nextFloat()) * scale
            p.angle = random.nextFloat() * 6.2832f
            p.spin = (random.nextFloat() - 0.5f) * 1.0f
            val tone = 0.62f + 0.1f * random.nextFloat()
            p.r = tone * 1.06f
            p.g = tone
            p.b = tone * 0.86f
            p.a = 0.56f + 0.16f * random.nextFloat()
        }
    }

    fun leaves(a: FloatArray, b: FloatArray, n: Int, scale: Float) {
        for (i in 0 until n) {
            val p = next()
            val t = random.nextFloat()
            val dir = random.nextFloat() * 6.2832f
            val speed = (0.2f + 0.25f * random.nextFloat()) * scale
            place(p, a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, Math.cos(dir.toDouble()).toFloat() * speed, (0.12f + 0.2f * random.nextFloat()) * scale, Math.sin(dir.toDouble()).toFloat() * speed)
            p.kind = Kind.LEAF
            p.variant = 6 + random.nextInt(2)
            p.age = 0.0f
            p.life = 1.6f + 0.9f * random.nextFloat()
            p.size = (0.022f + 0.01f * random.nextFloat()) * scale
            p.grow = 0.0f
            p.angle = random.nextFloat() * 6.2832f
            p.spin = (random.nextFloat() - 0.5f) * 7.0f
            val g = random.nextFloat()
            val yellow = random.nextFloat() < 0.2f
            p.r = if (yellow) 0.62f else 0.22f + 0.12f * g
            p.g = if (yellow) 0.66f else 0.48f + 0.16f * g
            p.b = if (yellow) 0.16f else 0.12f + 0.06f * g
            p.a = 0.95f
        }
    }

    fun sparks(at: FloatArray, dir: FloatArray, n: Int, scale: Float, rgb: Int) {
        for (i in 0 until n) {
            val p = next()
            val speed = 0.8f + 1.4f * random.nextFloat()
            val jx = (random.nextFloat() - 0.5f) * 0.9f
            val jy = (random.nextFloat() - 0.5f) * 0.9f
            val jz = (random.nextFloat() - 0.5f) * 0.9f
            place(p, at[0], at[1], at[2], (dir[0] + jx) * speed, (dir[1] + jy) * speed, (dir[2] + jz) * speed)
            p.kind = Kind.SPARK
            p.variant = 4
            p.age = 0.0f
            p.life = 0.25f + 0.3f * random.nextFloat()
            p.size = (0.006f + 0.004f * random.nextFloat()) * scale
            p.grow = -p.size * 0.8f
            p.angle = 0.0f
            p.spin = 0.0f
            p.r = (((rgb shr 16) and 0xFF)).toFloat() / 255.0f
            p.g = (((rgb shr 8) and 0xFF)).toFloat() / 255.0f
            p.b = (rgb and 0xFF).toFloat() / 255.0f
            p.a = 1.0f
        }
    }

    fun beam(a: FloatArray, b: FloatArray, width: Float, rgb: Int, intensity: Float) {
        if (beamCount >= beams.size || intensity <= 0.0f) {
            return
        }
        beamSide[beamCount] = side
        val x = beams[beamCount++]
        x[0] = a[0]
        x[1] = a[1]
        x[2] = a[2]
        x[3] = b[0]
        x[4] = b[1]
        x[5] = b[2]
        x[6] = width
        x[7] = (((rgb shr 16) and 0xFF)).toFloat() / 255.0f * intensity
        x[8] = (((rgb shr 8) and 0xFF)).toFloat() / 255.0f * intensity
        x[9] = (rgb and 0xFF).toFloat() / 255.0f * intensity
    }

    fun arc(a: FloatArray, b: FloatArray, bow: FloatArray, width: Float, rgb: Int, strength: Float, seed: Int, jag: Float) {
        if (arcCount >= arcs.size || strength <= 0.01f) {
            return
        }
        arcSide[arcCount] = side
        val x = arcs[arcCount++]
        System.arraycopy(a, 0, x, 0, 3)
        System.arraycopy(b, 0, x, 3, 3)
        System.arraycopy(bow, 0, x, 6, 3)
        x[9] = width
        x[10] = java.lang.Float.intBitsToFloat(rgb)
        x[11] = Math.min(1.0f, strength)
        x[12] = java.lang.Float.intBitsToFloat(seed)
        x[13] = jag
    }

    fun shimmer(a: FloatArray, b: FloatArray, height: Float, heat: Float) {
        if (heatCount >= heats.size || heat <= 0.01f) {
            return
        }
        val x = heats[heatCount++]
        System.arraycopy(a, 0, x, 0, 3)
        System.arraycopy(b, 0, x, 3, 3)
        x[6] = height
        x[7] = Math.min(1.0f, heat)
    }

    fun hasShimmer(): Boolean {
        return heatCount > 0
    }

    fun trail(hand: Int, tip: FloatArray, base: FloatArray, rgb: Int, strength: Float, life: Float) {
        val t = trails[hand]
        if (t.size == 0 || t.time[t.head] != now) {
            t.head = (t.head + 1) % 64
            t.size = Math.min(64, t.size + 1)
        }
        System.arraycopy(tip, 0, t.tip[t.head], 0, 3)
        System.arraycopy(base, 0, t.base[t.head], 0, 3)
        t.time[t.head] = now
        t.r = (((rgb shr 16) and 0xFF)).toFloat() / 255.0f
        t.g = (((rgb shr 8) and 0xFF)).toFloat() / 255.0f
        t.b = (rgb and 0xFF).toFloat() / 255.0f
        t.strength = strength
        t.life = life
    }

    fun cutTrail(hand: Int) {
        trails[hand].size = 0
    }

    fun hasAnything(): Boolean {
        if (count > 0 || beamCount > 0 || arcCount > 0) {
            return true
        }
        for (t in trails) {
            if (t.size <= 1 || !((now - t.time[t.head]).toFloat() / 1.0E9f < t.life)) continue
            return true
        }
        return false
    }

    private fun next(): Particle {
        if (count < MAX) {
            return live[count++]
        }
        var oldest = 0
        var most = -1.0f
        for (i in 0 until count) {
            val k = live[i].age / live[i].life
            if (!(k > most)) continue
            most = k
            oldest = i
        }
        return live[oldest]
    }

    private fun place(p: Particle, x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float) {
        p.pz = 0.0f
        p.py = 0.0f
        p.px = 0.0f
        val m = turn.m
        p.x = ex + (m[0] * x).toDouble() + (m[1] * y).toDouble() + (m[2] * z).toDouble()
        p.y = ey + (m[4] * x).toDouble() + (m[5] * y).toDouble() + (m[6] * z).toDouble()
        p.z = ez + (m[8] * x).toDouble() + (m[9] * y).toDouble() + (m[10] * z).toDouble()
        p.vx = m[0] * vx + m[1] * vy + m[2] * vz
        p.vy = m[4] * vx + m[5] * vy + m[6] * vz
        p.vz = m[8] * vx + m[9] * vy + m[10] * vz
    }

    fun update(dt: Float) {
        if (dt <= 0.0f) {
            return
        }
        clock = (clock + dt) % 1000.0f
        var i = 0
        while (i < count) {
            val p = live[i]
            p.age += dt
            if (p.age >= p.life) {
                live[i] = live[--count]
                live[count] = p
                continue
            }
            if (p.kind == Kind.SMOKE) {
                val drag = Math.exp((-2.2f * dt).toDouble()).toFloat()
                p.vx *= drag
                p.vy = p.vy * drag + 0.22f * dt
                p.vz *= drag
            } else if (p.kind == Kind.SPARK) {
                p.vy -= 3.5f * dt
            } else if (p.kind == Kind.MIST) {
                val drag = Math.exp((-0.8f * dt).toDouble()).toFloat()
                p.vx *= drag
                p.vz *= drag
            } else if (p.kind == Kind.DUST) {
                val drag = Math.exp((-3.2f * dt).toDouble()).toFloat()
                p.vx *= drag
                p.vz *= drag
                p.vy = p.vy * drag - 0.015f * dt
            } else if (p.kind == Kind.LEAF) {
                val drag = Math.exp((-2.6f * dt).toDouble()).toFloat()
                p.vx = p.vx * drag + MathHelper.cos((p.age * 5.5f + p.angle).toFloat()) * 0.3f * dt
                p.vz = p.vz * drag + MathHelper.sin((p.age * 4.7f + p.angle).toFloat()) * 0.3f * dt
                p.vy += (-0.16f - p.vy) * (1.0f - Math.exp((-3.0f * dt).toDouble()).toFloat())
            } else {
                p.vx += (random.nextFloat() - 0.5f) * 0.06f * dt
                p.vz += (random.nextFloat() - 0.5f) * 0.06f * dt
            }
            p.x += (p.vx * dt).toDouble()
            p.y += (p.vy * dt).toDouble()
            p.z += (p.vz * dt).toDouble()
            if (p.px != 0.0f || p.py != 0.0f || p.pz != 0.0f) {
                val fade = Math.exp((-4.0f * dt).toDouble()).toFloat()
                p.x += (p.px * dt).toDouble()
                p.y += (p.py * dt).toDouble()
                p.z += (p.pz * dt).toDouble()
                p.px *= fade
                p.py *= fade
                p.pz *= fade
                if (Math.abs(p.px) + Math.abs(p.py) + Math.abs(p.pz) < 1.0E-4f) {
                    p.pz = 0.0f
                    p.py = 0.0f
                    p.px = 0.0f
                }
            }
            p.size = Math.max(0.001f, p.size + p.grow * dt)
            p.angle += p.spin * dt
            ++i
        }
    }

    fun isEmpty(): Boolean {
        return count == 0
    }

    fun count(): Int {
        return count
    }

    fun describe(): String {
        val b = StringBuilder()
        for (i in 0 until Math.min(count, 6)) {
            val p = live[i]
            val front = toView(p)
            b.append(String.format(Locale.ROOT, "[%s view (%.2f, %.2f, %.2f)%s size %.3f age %.2f/%.2f a %.2f] ", *arrayOf<Any?>(p.kind, v[0], v[1], v[2], (if (front) "" else " behind"), p.size, p.age, p.life, p.a)))
        }
        return b.toString()
    }

    fun clear() {
        count = 0
    }

    fun bounds(projection: Mat4, box: FloatArray) {

        for (i in 0 until count) {
            val p = live[i]
            if (!toView(p)) continue
            val s = p.size * (if (p.kind == Kind.GLINT) 3.2f else 1.0f)
            for (k in 0 until 4) {
                grow(projection, v[0] + (if ((k and 1) == 0) -s else s), v[1] + (if ((k and 2) == 0) -s else s), v[2], box)
            }
        }
        for (i in 0 until beamCount) {
            val x = beams[i]
            val w = x[6]
            for (k in 0 until 4) {
                var end = (k and 1) * 3
                grow(projection, x[end] + (if ((k and 2) == 0) -w else w), x[end + 1] + (if ((k and 2) == 0) -w else w), x[end + 2], box)
            }
        }
        for (i in 0 until arcCount) {
            val x = arcs[i]
            val w = x[9] * 3.0f + x[13] * 0.5f * Math.sqrt(((x[3] - x[0]) * (x[3] - x[0]) + (x[4] - x[1]) * (x[4] - x[1]) + (x[5] - x[2]) * (x[5] - x[2])).toDouble()).toFloat()
            for (end in 0..6 step 3) {
                for (k2 in 0 until 4) {
                    grow(projection, x[end] + (if ((k2 and 1) == 0) -w else w), x[end + 1] + (if ((k2 and 2) == 0) -w else w), x[end + 2], box)
                }
            }
        }
        for (t in trails) {
            for (j in 0 until t.size) {
                val i2 = (t.head - j + 64) % 64
                if ((now - t.time[i2]).toFloat() / 1.0E9f >= t.life) break
                grow(projection, t.tip[i2][0], t.tip[i2][1], t.tip[i2][2], box)
                grow(projection, t.base[i2][0], t.base[i2][1], t.base[i2][2], box)
            }
        }
    }

    private fun grow(projection: Mat4, x: Float, y: Float, z: Float, box: FloatArray) {
        projection.transform(x, y, z, clip)
        if (clip[3] <= 1.0E-4f) {
            return
        }
        box[0] = Math.min(box[0], clip[0] / clip[3])
        box[1] = Math.min(box[1], clip[1] / clip[3])
        box[2] = Math.max(box[2], clip[0] / clip[3])
        box[3] = Math.max(box[3], clip[1] / clip[3])
    }

    private fun toView(p: Particle): Boolean {
        val dx = (p.x - ex).toFloat()
        val dy = (p.y - ey).toFloat()
        val dz = (p.z - ez).toFloat()
        turn.direction(dx, dy, dz, v)
        return v[2] < -0.03f
    }

    fun draw(light: FloatArray) {
        if (!hasAnything()) {
            return
        }
        val texture = atlas ?: makeAtlas().also { atlas = it }
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        GlStateManager.disableTexture2D()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(texture.getGlTextureId())
        GlStateManager.disableFog()
        GlStateManager.disableLighting()
        GlStateManager.disableAlpha()
        GlStateManager.disableCull()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        val t = Tessellator.getInstance()
        val wr = t.getWorldRenderer()
        wr.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR)
        sortByDepth()
        for (i in 0 until count) {
            val alpha: Float
            val p = live[i]
            if (!toView(p)) continue
            val k = p.age / p.life
            var cr = p.r
            var cg = p.g
            var cb = p.b
            val additive = if (p.kind == Kind.SPARK || p.kind == Kind.MOTE || p.kind == Kind.EMBER || p.kind == Kind.GLINT) 1 else 0
            if (p.kind == Kind.SPARK) {
                alpha = (1.0f - k) * (1.0f - k)
            } else if (p.kind == Kind.GLINT) {
                alpha = Math.pow((1.0f - k).toDouble(), 1.5).toFloat() * (0.6f + 0.4f * Math.sin((p.age * 38.0f + p.angle * 7.0f).toDouble()).toFloat())
            } else if (p.kind == Kind.MOTE) {
                alpha = Math.sin(Math.PI * k.toDouble()).toFloat() * (0.7f + 0.3f * Math.sin((p.age * 11.0f + p.angle * 3.0f).toDouble()).toFloat())
            } else if (p.kind == Kind.EMBER) {
                alpha = (1.0f - k) * (0.65f + 0.35f * Math.sin((p.age * 27.0f + p.angle * 5.0f).toDouble()).toFloat())
            } else if (p.kind == Kind.LEAF) {
                alpha = p.a * Math.min(1.0f, k / 0.04f) * Math.min(1.0f, (1.0f - k) / 0.3f)
                cr *= light[0]
                cg *= light[1]
                cb *= light[2]
            } else {
                val fadeIn = if (p.kind == Kind.MIST) 0.2f else 0.1f
                alpha = p.a * Math.min(1.0f, k / fadeIn) * Math.pow((1.0f - k).toDouble(), 1.3f.toDouble()).toFloat()
                cr *= light[0]
                cg *= light[1]
                cb *= light[2]
            }
            val ca = if (additive != 0) 0.0f else alpha
            val rr = cr * alpha
            val gg = cg * alpha
            val bb = cb * alpha
            val cell = p.variant
            var u0 = (cell % 2).toFloat() * 0.5f
            var v0 = (cell / 2).toFloat() * 0.25f
            if (cell == 4) {
                u0 = 0.0f
                v0 = 0.0f
            }
            val u1 = u0 + 0.5f
            val v1 = v0 + 0.25f
            val s = p.size
            val c = Math.cos(p.angle.toDouble()).toFloat() * s
            val sn = Math.sin(p.angle.toDouble()).toFloat() * s
            val x = v[0]
            val y = v[1]
            val z = v[2]
            wr.pos((x - c + sn).toDouble(), (y - sn - c).toDouble(), z.toDouble()).tex(u0.toDouble(), v1.toDouble()).color(rr, gg, bb, ca).endVertex()
            wr.pos((x + c + sn).toDouble(), (y + sn - c).toDouble(), z.toDouble()).tex(u1.toDouble(), v1.toDouble()).color(rr, gg, bb, ca).endVertex()
            wr.pos((x + c - sn).toDouble(), (y + sn + c).toDouble(), z.toDouble()).tex(u1.toDouble(), v0.toDouble()).color(rr, gg, bb, ca).endVertex()
            wr.pos((x - c - sn).toDouble(), (y - sn + c).toDouble(), z.toDouble()).tex(u0.toDouble(), v0.toDouble()).color(rr, gg, bb, ca).endVertex()
            if (p.kind != Kind.GLINT) continue
            for (arm in 0 until 2) {
                val hw = if (arm == 0) s * 3.2f else s * 0.3f
                val hh = if (arm == 0) s * 0.3f else s * 3.2f
                wr.pos((x - hw).toDouble(), (y - hh).toDouble(), z.toDouble()).tex(u0.toDouble(), v1.toDouble()).color(rr * 0.8f, gg * 0.8f, bb * 0.8f, 0.0f).endVertex()
                wr.pos((x + hw).toDouble(), (y - hh).toDouble(), z.toDouble()).tex(u1.toDouble(), v1.toDouble()).color(rr * 0.8f, gg * 0.8f, bb * 0.8f, 0.0f).endVertex()
                wr.pos((x + hw).toDouble(), (y + hh).toDouble(), z.toDouble()).tex(u1.toDouble(), v0.toDouble()).color(rr * 0.8f, gg * 0.8f, bb * 0.8f, 0.0f).endVertex()
                wr.pos((x - hw).toDouble(), (y + hh).toDouble(), z.toDouble()).tex(u0.toDouble(), v0.toDouble()).color(rr * 0.8f, gg * 0.8f, bb * 0.8f, 0.0f).endVertex()
            }
        }
        t.draw()
        GlStateManager.disableTexture2D()
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR)
        for (i in 0 until beamCount) {
            if (!shows(beamSide[i])) continue
            drawBeam(wr, beams[i])
        }
        for (tr in trails) {
            drawTrail(wr, tr, now)
        }
        t.draw()
        GlStateManager.enableTexture2D()
        if (drawSide == 0) {
            drawArcs(arcs, arcCount)
        } else {
            var n = 0
            for (i2 in 0 until arcCount) {
                if (!shows(arcSide[i2])) continue
                shownArcs[n++] = arcs[i2]
            }
            drawArcs(shownArcs, n)
        }
        GlStateManager.depthMask(true)
    }

    private fun shows(s: Int): Boolean {
        return drawSide == 0 || s == 0 || s == drawSide
    }

    fun drawShimmer() {
        if (heatCount == 0 || !Distortion.refracts()) {
            return
        }
        val frameId = ++shimmerFrame
        val before = Vfx.camera()
        Vfx.setCamera(EYE)
        try {
            for (i in 0 until heatCount) {
                val x = heats[i]
                Distortion.begin(frameId, 0.009f * x[7] * testShimmer, 0xFFFFFF, 0.0f, 1.0f, true)
                for (iu in 0 until SHIMMER_ALONG) {
                    for (iv in 0 until SHIMMER_UP) {
                        shimmerCorner(x, iu, iv)
                        shimmerCorner(x, iu + 1, iv)
                        shimmerCorner(x, iu + 1, iv + 1)
                        shimmerCorner(x, iu, iv + 1)
                    }
                }
                Distortion.end()
            }
        } finally {
            Vfx.setCamera(before)
        }
    }

    private fun shimmerCorner(x: FloatArray, iu: Int, iv: Int) {
        val u = iu.toFloat() / SHIMMER_ALONG.toFloat()
        val v = iv.toFloat() / SHIMMER_UP.toFloat()
        val px = x[0] + (x[3] - x[0]) * u
        val py = x[1] + (x[4] - x[1]) * u + x[6] * (v - 0.15f)
        val pz = x[2] + (x[5] - x[2]) * u
        val l = Math.sqrt((px * px + py * py + pz * pz).toDouble()).toFloat()
        val t = clock
        val amp = Math.pow(Math.sin(Math.PI * u.toDouble()).toDouble(), 0.6).toFloat() * smooth(0.0f, 0.15f, v) * smooth(1.0f, 0.7f, v)
        val wx = (Math.sin((u * 21.0f + t * 5.3f).toDouble() + Math.sin((v * 7.0f - t * 3.1f).toDouble()) * 1.7f.toDouble()) * 0.6f.toDouble() + Math.sin((u * 9.0f - t * 2.2f + v * 5.0f).toDouble()) * 0.4f.toDouble()).toFloat()
        val wy = (Math.sin((v * 13.0f - t * 7.9f).toDouble() + Math.sin((u * 11.0f + t * 2.4f).toDouble()) * 1.3f.toDouble()) * 0.7f.toDouble() + Math.sin((u * 17.0f + t * 4.1f).toDouble()) * 0.3f.toDouble()).toFloat()
        val nx = -px / l + wx * amp * 0.9f
        val ny = -py / l + wy * amp * 0.9f
        val nz = -pz / l
        val nl = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
        Distortion.vertex(px.toDouble(), py.toDouble(), pz.toDouble(), (nx / nl).toDouble(), (ny / nl).toDouble(), (nz / nl).toDouble())
    }

    private fun drawTrail(wr: WorldRenderer, t: Trail, now: Long) {
        if (t.size < 2) {
            return
        }
        var prev = t.head
        var prevFade = fade(t, prev, now)
        for (j in 1 until t.size) {
            val i = (t.head - j + 64) % 64
            val f = fade(t, i, now)
            if (prevFade <= 0.0f) break
            val r0 = t.r * prevFade
            val g0 = t.g * prevFade
            val b0 = t.b * prevFade
            val r1 = t.r * f
            val g1 = t.g * f
            val b1 = t.b * f
            val tp = t.tip[prev]
            val bp = t.base[prev]
            val ti = t.tip[i]
            val bi = t.base[i]
            wr.pos(bp[0].toDouble(), bp[1].toDouble(), bp[2].toDouble()).color(0.0f, 0.0f, 0.0f, 0.0f).endVertex()
            wr.pos(tp[0].toDouble(), tp[1].toDouble(), tp[2].toDouble()).color(r0, g0, b0, 0.0f).endVertex()
            wr.pos(ti[0].toDouble(), ti[1].toDouble(), ti[2].toDouble()).color(r1, g1, b1, 0.0f).endVertex()
            wr.pos(bi[0].toDouble(), bi[1].toDouble(), bi[2].toDouble()).color(0.0f, 0.0f, 0.0f, 0.0f).endVertex()
            prev = i
            prevFade = f
        }
    }

    private fun sortByDepth() {
        for (i in 1 until count) {
            val p = live[i]
            val d = depth(p)
            var j = i - 1
            while (j >= 0 && depth(live[j]) > d) {
                live[j + 1] = live[j]
                --j
            }
            live[j + 1] = p
        }
    }

    private fun depth(p: Particle): Float {
        val dx = (p.x - ex).toFloat()
        val dy = (p.y - ey).toFloat()
        val dz = (p.z - ez).toFloat()
        val m = turn.m
        return m[2] * dx + m[6] * dy + m[10] * dz
    }

    fun release() {
        atlas?.deleteGlTexture()
        atlas = null
    }

    enum class Kind {
        SMOKE,
        SPARK,
        MOTE,
        EMBER,
        MIST,
        GLINT,
        DUST,
        LEAF
    }

    private class Particle {
        var x = 0.0
        var y = 0.0
        var z = 0.0
        var vx = 0.0f
        var vy = 0.0f
        var vz = 0.0f
        var px = 0.0f
        var py = 0.0f
        var pz = 0.0f
        var age = 0.0f
        var life = 0.0f
        var size = 0.0f
        var grow = 0.0f
        var angle = 0.0f
        var spin = 0.0f
        var r = 0.0f
        var g = 0.0f
        var b = 0.0f
        var a = 0.0f
        var kind: Kind? = null
        var variant = 0
    }

    private class Trail {
        val tip = Array(64) { FloatArray(3) }
        val base = Array(64) { FloatArray(3) }
        val time = LongArray(64)
        var head = 0
        var size = 0
        var r = 0.0f
        var g = 0.0f
        var b = 0.0f
        var strength = 0.0f
        var life = 0.0f
    }

    companion object {
        const val MAX = 160
        const val BOTH = 0
        const val HD = 1
        const val PIXEL = 2
        @JvmField var testShimmer = 1.0f
        private const val ATLAS = 128
        private const val ATLAS_H = 256
        private const val ARC_POINTS = 40
        private const val SHIMMER_ALONG = 16
        private const val SHIMMER_UP = 6
        private val RNG = Rng()
        private val CX = DoubleArray(3)
        private val CY = DoubleArray(3)
        private val CZ = DoubleArray(3)
        private val MAIN = IntArray(6)
        private val FORK = IntArray(6)
        private val BASE_W = FloatArray(240)
        private val EYE = Camera().apply {
            rightX = 1.0
            upY = 1.0
            forwardZ = -1.0
        }
        private val HERE = Array(1) { FloatArray(14) }
        private var shimmerFrame = -2305843009213693952L
        private val ACROSS = floatArrayOf(-1.0f, -0.42f, 0.0f, 0.42f, 1.0f)
        private val WEIGHT = floatArrayOf(0.0f, 0.42f, 1.0f, 0.42f, 0.0f)
        private val MODELVIEW = BufferUtils.createFloatBuffer(16)
        private val MV = Mat4()
        private val ALONG = floatArrayOf(-1.0f, 0.0f, 1.0f, 2.0f)
        private val ALONG_WEIGHT = floatArrayOf(0.0f, 1.0f, 1.0f, 0.0f)
        private val ALONG_POINTS = Array(4) { FloatArray(3) }

        @JvmStatic
        fun drawArcs(list: Array<out FloatArray?>, n: Int) {
            if (n <= 0) {
                return
            }
            Textures.ensureLoaded()
            for (i in 0 until n) {
                shape(list[i]!!, i)
            }
            val before = Vfx.camera()
            Vfx.setCamera(EYE)
            Vfx.resetTextureBinding()
            GlStateManager.enableBlend()
            GlStateManager.depthMask(false)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            for (layer in 0 until 3) {
                if (layer == 0) {
                    GlStateManager.tryBlendFuncSeparate(770, 1, 0, 1)
                } else if (layer == 1) {
                    GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
                }
                val width = if (layer == 0) 4.2f else if (layer == 1) 1.0f else 0.42f
                for (i in 0 until n) {
                    val x = list[i]!!
                    val rgb = java.lang.Float.floatToRawIntBits(x[10])
                    val alpha = x[11] * (if (layer == 0) 0.5f else if (layer == 1) 0.8f else 1.0f)
                    val c = if (layer == 0) rgb else mixWhite(rgb, (if (layer == 1) 0.3f else 0.85f))
                    val argb = ((Math.round(Math.min(1.0f, alpha) * 255.0f) shl 24) or (c and 0xFFFFFF))
                    val off = i * ARC_POINTS
                    for (k in off until off + MAIN[i] + FORK[i]) {
                        Vfx.W[k] = BASE_W[k] * width
                        Vfx.C[k] = argb
                    }
                    val tex = if (layer == 2) Textures.LINE_CORE else Textures.LINE_GLOW
                    Vfx.ribbon(tex, off, MAIN[i], false)
                    if (FORK[i] <= 1) continue
                    Vfx.ribbon(tex, off + MAIN[i], FORK[i], false)
                }
                Vfx.flush()
            }
            Vfx.setCamera(before)
            Vfx.resetTextureBinding()
        }

        private fun shape(x: FloatArray, i: Int) {
            val off = i * ARC_POINTS
            RNG.seed(java.lang.Float.floatToRawIntBits(x[12]), 7)
            CX[0] = x[0].toDouble()
            CY[0] = x[1].toDouble()
            CZ[0] = x[2].toDouble()
            CX[1] = x[6].toDouble()
            CY[1] = x[7].toDouble()
            CZ[1] = x[8].toDouble()
            CX[2] = x[3].toDouble()
            CY[2] = x[4].toDouble()
            CZ[2] = x[5].toDouble()
            val m = Procedural.jagged(RNG, off, CX, CY, CZ, 3, 3, x[13].toDouble(), false)
            for (k in 0 until m) {
                BASE_W[off + k] = x[9] * (0.6f + 0.4f * Math.sin(Math.PI * k.toDouble() / (m - 1).toDouble()).toFloat())
            }
            MAIN[i] = m
            FORK[i] = 0
            if (m > 6 && RNG.next() < 0.5f) {
                val from = off + m / 4 + RNG.nextInt(m / 2)
                val span = Math.sqrt(((x[3] - x[0]) * (x[3] - x[0]) + (x[4] - x[1]) * (x[4] - x[1]) + (x[5] - x[2]) * (x[5] - x[2])).toDouble())
                val ox = Vfx.X[from] - (x[0] + x[3]).toDouble() * 0.5
                val oy = Vfx.Y[from] - (x[1] + x[4]).toDouble() * 0.5
                val oz = Vfx.Z[from] - (x[2] + x[5]).toDouble() * 0.5
                val ol = Math.sqrt((ox * ox + oy * oy + oz * oz).toDouble())
                var k = if (ol < 1.0E-9) 0.0 else span * 0.45 / ol
                val ex = Vfx.X[from] + ox * k + RNG.signed().toDouble() * span * 0.25
                val ey = Vfx.Y[from] + oy * k + RNG.signed().toDouble() * span * 0.25
                val ez = Vfx.Z[from] + oz * k + RNG.signed().toDouble() * span * 0.25
                val b = Procedural.bolt(RNG, off + m, Vfx.X[from], Vfx.Y[from], Vfx.Z[from], ex, ey, ez, 2, 0.4)
                for (j in 0 until b) {
                    BASE_W[off + m + j] = x[9] * 0.55f * (1.0f - 0.8f * j.toFloat() / Math.max(1, b - 1).toFloat())
                }
                FORK[i] = b
            }
        }

        @JvmStatic
        fun drawArcsHere(arcs: FloatArray?, rgb: Int, strength: Float, salt: Int, ms: Long) {
            drawArcsHere(arcs, rgb, strength, salt, null, ms)
        }

        @JvmStatic
        fun drawArcsHere(arcs: FloatArray?, rgb: Int, strength: Float, salt: Int, beam: WeaponShader.Program?, ms: Long) {
            val g = arcs
            if (g == null || strength <= 0.0f) {
                return
            }
            val calm = Core.instance?.isReduceFlashing == true
            var on = crackle(ms, salt, g[7])
            if (on <= 0.0f) {
                return
            }
            if (calm) {
                on = 0.55f
            }
            val span = Math.sqrt(((g[3] - g[0]) * (g[3] - g[0]) + (g[4] - g[1]) * (g[4] - g[1]) + (g[5] - g[2]) * (g[5] - g[2])).toDouble()).toFloat()
            val x = HERE[0]
            val bowX = (g[0] + g[3]) * 0.5f
            val bowY = (g[1] + g[4]) * 0.5f + span * 0.35f
            val bowZ = (g[2] + g[5]) * 0.5f
            if (beam != null) {
                System.arraycopy(g, 0, x, 0, 6)
                x[6] = bowX
                x[7] = bowY
                x[8] = bowZ
                x[9] = g[6]
            } else {
                MODELVIEW.clear()
                GL11.glGetFloat(2982, MODELVIEW)
                MODELVIEW.get(MV.m)
                val a = FloatArray(4)
                val b = FloatArray(4)
                val bow = FloatArray(4)
                MV.transform(g[0], g[1], g[2], a)
                MV.transform(g[3], g[4], g[5], b)
                MV.transform(bowX, bowY, bowZ, bow)
                val scale = Math.sqrt((MV.m[0] * MV.m[0] + MV.m[1] * MV.m[1] + MV.m[2] * MV.m[2]).toDouble()).toFloat()
                System.arraycopy(a, 0, x, 0, 3)
                System.arraycopy(b, 0, x, 3, 3)
                System.arraycopy(bow, 0, x, 6, 3)
                x[9] = g[6] * scale
            }
            x[10] = java.lang.Float.intBitsToFloat(rgb)
            x[11] = Math.min(1.0f, strength * on)
            x[12] = java.lang.Float.intBitsToFloat((ms / (if (calm) 120L else 45L)).toInt() * 31 + salt)
            x[13] = 0.32f
            GlStateManager.pushMatrix()
            if (beam == null) {
                GlStateManager.loadIdentity()
            }
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.enableTexture2D()
            GlStateManager.disableLighting()
            GlStateManager.disableAlpha()
            GlStateManager.disableCull()
            GlStateManager.disableFog()
            GlStateManager.enableDepth()
            if (beam != null) {
                drawArcsTurned(HERE, 1, beam)
            } else {
                drawArcs(HERE, 1)
            }
            GlStateManager.depthMask(true)
            GlStateManager.popMatrix()
        }

        private fun drawArcsTurned(list: Array<out FloatArray?>, n: Int, beam: WeaponShader.Program) {
            Textures.ensureLoaded()
            for (i in 0 until n) {
                shape(list[i]!!, i)
            }
            GlStateManager.enableBlend()
            GlStateManager.depthMask(false)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            beam.use()
            beam.set1f("uTextured", 1.0f)
            val t = Tessellator.getInstance()
            val wr = t.getWorldRenderer()
            for (layer in 0 until 3) {
                if (layer == 0) {
                    GlStateManager.tryBlendFuncSeparate(770, 1, 0, 1)
                } else if (layer == 1) {
                    GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
                }
                val width = if (layer == 0) 4.2f else if (layer == 1) 1.0f else 0.42f
                GlStateManager.bindTexture(((if (layer == 2) Textures.LINE_CORE else Textures.LINE_GLOW)).toInt())
                wr.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL)
                for (i in 0 until n) {
                    val x = list[i]!!
                    val rgb = java.lang.Float.floatToRawIntBits(x[10])
                    val alpha = x[11] * (if (layer == 0) 0.5f else if (layer == 1) 0.8f else 1.0f)
                    val c = if (layer == 0) rgb else mixWhite(rgb, (if (layer == 1) 0.3f else 0.85f))
                    val argb = ((Math.round(Math.min(1.0f, alpha) * 255.0f) shl 24) or (c and 0xFFFFFF))
                    val off = i * ARC_POINTS
                    for (k in off until off + MAIN[i] + FORK[i]) {
                        Vfx.W[k] = BASE_W[k] * width
                        Vfx.C[k] = argb
                    }
                    turnedRibbon(wr, off, MAIN[i])
                    if (FORK[i] <= 1) continue
                    turnedRibbon(wr, off + MAIN[i], FORK[i])
                }
                t.draw()
            }
            GL20.glUseProgram(0)
            Vfx.resetTextureBinding()
        }

        private fun turnedRibbon(wr: WorldRenderer, offset: Int, n: Int) {
            val end = offset + n - 1
            for (i in offset + 1..end) {
                if ((((Vfx.C[i - 1] or Vfx.C[i])) ushr 24) == 0) continue
                turnedVertex(wr, i - 1, offset, end, -1.0f)
                turnedVertex(wr, i - 1, offset, end, 1.0f)
                turnedVertex(wr, i, offset, end, 1.0f)
                turnedVertex(wr, i, offset, end, -1.0f)
            }
        }

        private fun turnedVertex(wr: WorldRenderer, i: Int, offset: Int, end: Int, side: Float) {
            val ip = Math.max(offset, i - 1)
            val next = Math.min(end, i + 1)
            var tx = (Vfx.X[next] - Vfx.X[ip]).toFloat()
            var ty = (Vfx.Y[next] - Vfx.Y[ip]).toFloat()
            var tz = (Vfx.Z[next] - Vfx.Z[ip]).toFloat()
            val l = Math.sqrt((tx * tx + ty * ty + tz * tz).toDouble()).toFloat()
            if (l < 1.0E-9f) {
                tx = 0.0f
                ty = 1.0f
                tz = 0.0f
            } else {
                tx /= l
                ty /= l
                tz /= l
            }
            val c = Vfx.C[i]
            wr.pos(Vfx.X[i], Vfx.Y[i], Vfx.Z[i]).tex((side * Vfx.W[i] * 0.5f).toDouble(), 0.0).color((((c shr 16) and 0xFF)).toFloat() / 255.0f, (((c shr 8) and 0xFF)).toFloat() / 255.0f, (c and 0xFF).toFloat() / 255.0f, (c ushr 24).toFloat() / 255.0f).normal(tx, ty, tz).endVertex()
        }

        @JvmStatic
        fun crackle(ms: Long, salt: Int, rate: Float): Float {
            if (ViewModels.testArcs) {
                return 1.0f
            }
            val slot = ms / 70L
            val chance = Math.min(0.9f, rate * 0.11f)
            if (Rng.hash(slot.toInt(), salt) >= chance) {
                return 0.0f
            }
            return 0.55f + 0.45f * Rng.hash((ms / 35L).toInt(), salt + 1)
        }

        @JvmStatic
        fun drawGlowHere(def: WeaponDef, rgb: Int, strength: Float) {
            val g = def.glow
            if (g == null || strength <= 0.0f) {
                return
            }
            MODELVIEW.clear()
            GL11.glGetFloat(2982, MODELVIEW)
            MODELVIEW.get(MV.m)
            val a = FloatArray(4)
            val b = FloatArray(4)
            MV.transform(g[0], g[1], g[2], a)
            MV.transform(g[3], g[4], g[5], b)
            val scale = Math.sqrt((MV.m[0] * MV.m[0] + MV.m[1] * MV.m[1] + MV.m[2] * MV.m[2]).toDouble()).toFloat()
            val wide = beamOf(a, b, g[6] * scale, rgb, 0.42f * strength)
            val core = beamOf(a, b, g[6] * scale * 0.38f, mixWhite(rgb, 0.45f), 0.38f * strength)
            GlStateManager.pushMatrix()
            GlStateManager.loadIdentity()
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.disableLighting()
            GlStateManager.disableAlpha()
            GlStateManager.disableCull()
            GlStateManager.disableFog()
            GlStateManager.enableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
            val t = Tessellator.getInstance()
            val wr = t.getWorldRenderer()
            wr.begin(7, DefaultVertexFormats.POSITION_COLOR)
            drawBeam(wr, wide)
            drawBeam(wr, core)
            t.draw()
            GlStateManager.depthMask(true)
            GlStateManager.enableTexture2D()
            GlStateManager.popMatrix()
        }

        @JvmStatic
        fun drawGlowHere(def: WeaponDef, rgb: Int, strength: Float, beam: WeaponShader.Program?) {
            val g = def.glow
            if (beam == null) {
                drawGlowHere(def, rgb, strength)
                return
            }
            if (g == null || strength <= 0.0f) {
                return
            }
            val dx = g[3] - g[0]
            val dy = g[4] - g[1]
            val dz = g[5] - g[2]
            val len = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
            if (len < 1.0E-6f) {
                return
            }
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.disableLighting()
            GlStateManager.disableAlpha()
            GlStateManager.disableCull()
            GlStateManager.disableFog()
            GlStateManager.enableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
            beam.use()
            beam.set1f("uTextured", 0.0f)
            val t = Tessellator.getInstance()
            val wr = t.getWorldRenderer()
            wr.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL)
            val dir = floatArrayOf(dx / len, dy / len, dz / len)
            beamQuads(wr, g, dir, g[6] * 0.5f, rgb, 0.42f * strength)
            beamQuads(wr, g, dir, g[6] * 0.19f, mixWhite(rgb, 0.45f), 0.38f * strength)
            t.draw()
            GL20.glUseProgram(0)
            GlStateManager.depthMask(true)
            GlStateManager.enableTexture2D()
        }

        private fun beamQuads(wr: WorldRenderer, g: FloatArray, dir: FloatArray, half: Float, rgb: Int, intensity: Float) {
            val r = (((rgb shr 16) and 0xFF)).toFloat() / 255.0f * intensity
            val gr = (((rgb shr 8) and 0xFF)).toFloat() / 255.0f * intensity
            val b = (rgb and 0xFF).toFloat() / 255.0f * intensity
            for (j in 0 until ALONG.size - 1) {
                val g0 = ALONG_WEIGHT[j]
                val g1 = ALONG_WEIGHT[j + 1]
                for (k in 0 until ACROSS.size - 1) {
                    val a0 = ACROSS[k] * half
                    val a1 = ACROSS[k + 1] * half
                    val w0 = WEIGHT[k]
                    val w1 = WEIGHT[k + 1]
                    beamVertex(wr, g, dir, j, a0, half, r * w0 * g0, gr * w0 * g0, b * w0 * g0)
                    beamVertex(wr, g, dir, j + 1, a0, half, r * w0 * g1, gr * w0 * g1, b * w0 * g1)
                    beamVertex(wr, g, dir, j + 1, a1, half, r * w1 * g1, gr * w1 * g1, b * w1 * g1)
                    beamVertex(wr, g, dir, j, a1, half, r * w1 * g0, gr * w1 * g0, b * w1 * g0)
                }
            }
        }

        private fun beamVertex(wr: WorldRenderer, g: FloatArray, dir: FloatArray, j: Int, across: Float, half: Float, r: Float, gr: Float, b: Float) {
            val o = if (j <= 1) 0 else 3
            val past = if (j == 0) -half else (if (j == 3) half else 0.0f)
            wr.pos(g[o].toDouble(), g[o + 1].toDouble(), g[o + 2].toDouble()).tex(across.toDouble(), past.toDouble()).color(r, gr, b, 0.0f).normal(dir[0], dir[1], dir[2]).endVertex()
        }

        private fun beamOf(a: FloatArray, b: FloatArray, width: Float, rgb: Int, intensity: Float): FloatArray {
            return floatArrayOf(a[0], a[1], a[2], b[0], b[1], b[2], width, (((rgb shr 16) and 0xFF)).toFloat() / 255.0f * intensity, (((rgb shr 8) and 0xFF)).toFloat() / 255.0f * intensity, (rgb and 0xFF).toFloat() / 255.0f * intensity)
        }

        @JvmStatic
        fun mixWhite(rgb: Int, k: Float): Int {
            val r = Math.round((((rgb shr 16) and 0xFF)).toFloat() + (255 - (((rgb shr 16) and 0xFF))).toFloat() * k)
            val g = Math.round((((rgb shr 8) and 0xFF)).toFloat() + (255 - (((rgb shr 8) and 0xFF))).toFloat() * k)
            val b = Math.round((rgb and 0xFF).toFloat() + (255 - (rgb and 0xFF)).toFloat() * k)
            return (((r shl 16) or (g shl 8)) or b)
        }

        private fun drawBeam(wr: WorldRenderer, x: FloatArray) {
            val dx = x[3] - x[0]
            val dy = x[4] - x[1]
            val dz = x[5] - x[2]
            val len = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
            val mz = (x[2] + x[5]) * 0.5f
            val my = (x[1] + x[4]) * 0.5f
            var sx = dy * mz - dz * my
            val mx = (x[0] + x[3]) * 0.5f
            var sy = dz * mx - dx * mz
            var sz = dx * my - dy * mx
            val l = Math.sqrt((sx * sx + sy * sy + sz * sz).toDouble()).toFloat()
            if (l < 1.0E-6f || len < 1.0E-6f) {
                return
            }
            val h = x[6] * 0.5f / l
            sx *= h
            sy *= h
            sz *= h
            val e = x[6] * 0.5f / len
            val ex = dx * e
            val ey = dy * e
            val ez = dz * e
            for (j in 0 until ALONG.size - 1) {
                val p0 = alongPoint(x, j, ex, ey, ez)
                val p1 = alongPoint(x, j + 1, ex, ey, ez)
                val g0 = ALONG_WEIGHT[j]
                val g1 = ALONG_WEIGHT[j + 1]
                for (k in 0 until ACROSS.size - 1) {
                    val a0 = ACROSS[k]
                    val a1 = ACROSS[k + 1]
                    val w0 = WEIGHT[k]
                    val w1 = WEIGHT[k + 1]
                    wr.pos((p0[0] + sx * a0).toDouble(), (p0[1] + sy * a0).toDouble(), (p0[2] + sz * a0).toDouble()).color(x[7] * w0 * g0, x[8] * w0 * g0, x[9] * w0 * g0, 0.0f).endVertex()
                    wr.pos((p1[0] + sx * a0).toDouble(), (p1[1] + sy * a0).toDouble(), (p1[2] + sz * a0).toDouble()).color(x[7] * w0 * g1, x[8] * w0 * g1, x[9] * w0 * g1, 0.0f).endVertex()
                    wr.pos((p1[0] + sx * a1).toDouble(), (p1[1] + sy * a1).toDouble(), (p1[2] + sz * a1).toDouble()).color(x[7] * w1 * g1, x[8] * w1 * g1, x[9] * w1 * g1, 0.0f).endVertex()
                    wr.pos((p0[0] + sx * a1).toDouble(), (p0[1] + sy * a1).toDouble(), (p0[2] + sz * a1).toDouble()).color(x[7] * w1 * g0, x[8] * w1 * g0, x[9] * w1 * g0, 0.0f).endVertex()
                }
            }
        }

        private fun alongPoint(x: FloatArray, j: Int, ex: Float, ey: Float, ez: Float): FloatArray {
            val p = ALONG_POINTS[j]
            if (j == 0) {
                p[0] = x[0] - ex
                p[1] = x[1] - ey
                p[2] = x[2] - ez
            } else if (j == 1) {
                p[0] = x[0]
                p[1] = x[1]
                p[2] = x[2]
            } else if (j == 2) {
                p[0] = x[3]
                p[1] = x[4]
                p[2] = x[5]
            } else {
                p[0] = x[3] + ex
                p[1] = x[4] + ey
                p[2] = x[5] + ez
            }
            return p
        }

        private fun fade(t: Trail, i: Int, now: Long): Float {
            val age = (now - t.time[i]).toFloat() / 1.0E9f
            val k = 1.0f - age / t.life
            return (if (k <= 0.0f) 0.0f else k * k * t.strength)
        }

        private fun makeAtlas(): DynamicTexture {
            val tex = DynamicTexture(ATLAS, ATLAS_H)
            val data = tex.getTextureData()
            val cellSize = 64
            for (cell in 6 until 8) {
                val ox = cell % 2 * cellSize
                val oy = cell / 2 * cellSize
                val bend = if (cell == 7) 0.22f else 0.0f
                for (y in 0 until cellSize) {
                    for (x in 0 until cellSize) {
                        val px = (x.toFloat() + 0.5f) / cellSize.toFloat() * 2.0f - 1.0f
                        val py = (y.toFloat() + 0.5f) / cellSize.toFloat() * 2.0f - 1.0f
                        val mid = bend * (1.0f - py * py)
                        val along = (py + 0.9f) / 1.8f
                        val w = if (along <= 0.0f || along >= 1.0f) 0.0f else 0.46f * Math.pow(Math.sin((Math.PI * Math.pow(along.toDouble(), 0.8)).toDouble()).toDouble(), 0.85).toFloat()
                        val d = Math.abs(px - mid)
                        val a = if (w <= 0.0f) 0.0f else 1.0f - smooth(w - 0.06f, w + 0.02f, d)
                        val rib = 1.0f - smooth(0.0f, 0.05f, d)
                        val vein = Math.pow(Math.abs(Math.sin(((d * 1.4f + py).toDouble() * 9.0).toDouble())).toDouble(), 14.0).toFloat() * 0.5f
                        val lum = 0.95f - 0.25f * rib - 0.15f * vein
                        val av = Math.round(Math.max(0.0f, Math.min(1.0f, a)) * 255.0f)
                        val lv = Math.round(Math.max(0.0f, Math.min(1.0f, a * lum)) * 255.0f)
                        data[(oy + y) * ATLAS + ox + x] = ((((av shl 24) or (lv shl 16)) or (lv shl 8)) or lv)
                    }
                }
            }
            for (cell in 0 until 4) {
                val r = Random(4410L + cell.toLong() * 7919L)
                val lobes = FloatArray(12)
                for (i in 0 until lobes.size) {
                    lobes[i] = r.nextFloat()
                }
                val ox = cell % 2 * cellSize
                val oy = cell / 2 * cellSize
                for (y in 0 until cellSize) {
                    for (x in 0 until cellSize) {
                        val px = (x.toFloat() + 0.5f) / cellSize.toFloat() * 2.0f - 1.0f
                        val py = (y.toFloat() + 0.5f) / cellSize.toFloat() * 2.0f - 1.0f
                        val d = Math.sqrt((px * px + py * py).toDouble()).toFloat()
                        val ang = Math.atan2(py.toDouble(), px.toDouble()).toFloat()
                        var edge = 0.78f
                        for (k in 0 until 4) {
                            edge += 0.07f * Math.sin((ang * (k + 2).toFloat() + lobes[k] * 6.28f).toDouble()).toFloat() * lobes[4 + k]
                        }
                        val f = 1.0f - smooth(0.15f * edge, edge, d)
                        val n = 0.65f + 0.35f * (Math.sin((px.toDouble() * 7.1 + lobes[8].toDouble() * 6.0).toDouble()) * Math.sin((py.toDouble() * 6.3 + lobes[9].toDouble() * 6.0).toDouble()) + 0.5 * Math.sin(((px + py).toDouble() * 11.0 + lobes[10].toDouble() * 6.0).toDouble())).toFloat() / 1.5f
                        val a = Math.max(0.0f, Math.min(1.0f, f * n))
                        val av = Math.round(a * 255.0f)
                        data[(oy + y) * ATLAS + ox + x] = ((((av shl 24) or (av shl 16)) or (av shl 8)) or av)
                    }
                }
            }
            tex.updateDynamicTexture()
            GlStateManager.bindTexture(tex.getGlTextureId())
            GL11.glTexParameteri(3553, 10241, 9729)
            GL11.glTexParameteri(3553, 10240, 9729)
            GL11.glTexParameteri(3553, 10242, 10496)
            GL11.glTexParameteri(3553, 10243, 10496)
            return tex
        }

        private fun smooth(a: Float, b: Float, x: Float): Float {
            val t = Math.max(0.0f, Math.min(1.0f, (x - a) / (b - a)))
            return t * t * (3.0f - 2.0f * t)
        }
    }
}
