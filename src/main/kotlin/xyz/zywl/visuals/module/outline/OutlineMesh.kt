/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11

internal object OutlineMesh {
    const val LIFT = 0.002
    const val PATCHES = 9
    private const val MIDDLE = 4
    private const val SOFT = 0.05f
    private const val ACROSS = 0x122
    private const val UPWARD = 0x001

    private val size = DoubleArray(3)
    private val eye = DoubleArray(3)
    private val sides = Array(OutlineLook.FACES) { FloatArray(PATCHES) }
    private lateinit var out: WorldRenderer
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0
    private var along = 0
    private var positive = false
    private var front = 0.0
    private var plane = 0.0
    private var share = 0.0

    fun acrossAxis(along: Int): Int = ACROSS shr along * 4 and 15

    fun upwardAxis(along: Int): Int = UPWARD shr along * 4 and 15

    fun patch(across: Int, up: Int): Int = (up + 1) * 3 + across + 1

    fun draw(look: OutlineLook) {
        x = look.x
        y = look.y
        z = look.z
        size[0] = look.sizeY.toDouble()
        size[1] = look.sizeZ.toDouble()
        size[2] = look.sizeX.toDouble()
        eye[0] = look.eyeY.toDouble()
        eye[1] = look.eyeZ.toDouble()
        eye[2] = look.eyeX.toDouble()
        for (face in 0 until OutlineLook.FACES) shares(look, face)
        val tessellator = Tessellator.getInstance()
        out = tessellator.worldRenderer
        out.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL)
        for (face in 0 until OutlineLook.FACES) face(look, face)
        tessellator.draw()
    }

    private fun shares(look: OutlineLook, face: Int) {
        val own = face shr 1
        val sign = if (face and 1 == 1) 1 else -1
        val u = acrossAxis(own)
        val v = upwardAxis(own)
        for (patch in 0 until PATCHES) {
            if (patch == MIDDLE) continue
            val across = patch % 3 - 1
            val up = patch / 3 - 1
            var best = 0.0f
            if (across != 0) best = max(best, rival(look, own, sign, u, across, v, up, u))
            if (up != 0) best = max(best, rival(look, own, sign, u, across, v, up, v))
            val mine = rival(look, own, sign, u, across, v, up, own)
            sides[face][patch] = smooth((mine - best + SOFT) / (2.0f * SOFT))
        }
    }

    private fun rival(look: OutlineLook, own: Int, sign: Int, u: Int, across: Int, v: Int, up: Int, of: Int): Float {
        AT[own] = sign
        AT[u] = across
        AT[v] = up
        val face = of * 2 + if (AT[of] > 0) 1 else 0
        val patch = patch(AT[acrossAxis(of)], AT[upwardAxis(of)])
        if (look.buried[face] shr patch and 1 == 1) return -1.0f
        var all = 0.0
        var to = 0.0
        for (k in 0..2) {
            val spot = if (AT[k] < 0) 0.0 else if (AT[k] > 0) size[k] else size[k] * 0.5
            val d = eye[k] - spot
            all += d * d
            if (k == of) to = abs(d)
        }
        return if (all < 1.0E-9) 0.0f else (to / sqrt(all)).toFloat()
    }

    private val AT = IntArray(3)

    private fun smooth(t: Float): Float {
        val k = max(0.0f, min(1.0f, t))
        return k * k * (3.0f - 2.0f * k)
    }

    private fun face(look: OutlineLook, face: Int) {
        along = face shr 1
        positive = face and 1 == 1
        front = if (look.faces(face)) 1.0 else 0.0
        val w = size[acrossAxis(along)]
        val h = size[upwardAxis(along)]
        val m = min(w, h) * 0.5
        val wide = w >= h
        val pu = m
        val pv = m
        val qu = if (wide) w - m else m
        val qv = if (wide) m else h - m
        val own = sides[face]
        val c00 = own[patch(-1, -1)]
        val c10 = own[patch(1, -1)]
        val c01 = own[patch(-1, 1)]
        val c11 = own[patch(1, 1)]
        lay(look, face, MIDDLE)
        share = own[patch(-1, 0)].toDouble()
        quad(0.0, 0.0, c00, pu, pv, c00, if (wide) pu else qu, if (wide) pv else qv, c01, 0.0, h, c01)
        share = own[patch(1, 0)].toDouble()
        quad(w, 0.0, c10, w, h, c11, qu, qv, c11, if (wide) qu else pu, if (wide) qv else pv, c10)
        share = own[patch(0, -1)].toDouble()
        quad(0.0, 0.0, c00, w, 0.0, c10, if (wide) qu else pu, if (wide) qv else pv, c10, pu, pv, c00)
        share = own[patch(0, 1)].toDouble()
        quad(0.0, h, c01, if (wide) pu else qu, if (wide) pv else qv, c01, qu, qv, c11, w, h, c11)
        val r = look.extent.toDouble()
        if (r <= 0.0) return
        lay(look, face, patch(-1, 0))
        quad(-r, 0.0, c00, 0.0, 0.0, c00, 0.0, h, c01, -r, h, c01)
        lay(look, face, patch(1, 0))
        quad(w, 0.0, c10, w + r, 0.0, c10, w + r, h, c11, w, h, c11)
        lay(look, face, patch(0, -1))
        quad(0.0, -r, c00, w, -r, c10, w, 0.0, c10, 0.0, 0.0, c00)
        lay(look, face, patch(0, 1))
        quad(0.0, h, c01, w, h, c11, w, h + r, c11, 0.0, h + r, c01)
        outer(look, face, -1, -1, 0.0, 0.0, -r, -r, c00)
        outer(look, face, 1, -1, w, 0.0, r, -r, c10)
        outer(look, face, -1, 1, 0.0, h, -r, r, c01)
        outer(look, face, 1, 1, w, h, r, r, c11)
    }

    private fun outer(look: OutlineLook, face: Int, across: Int, up: Int, u: Double, v: Double, du: Double, dv: Double, at: Float) {
        lay(look, face, patch(across, up))
        share = sides[face][patch(across, 0)].toDouble()
        quad(u, v, at, u + du, v, at, u + du, v + dv, at, u + du, v + dv, at)
        share = sides[face][patch(0, up)].toDouble()
        quad(u, v, at, u + du, v + dv, at, u, v + dv, at, u, v + dv, at)
    }

    private fun lay(look: OutlineLook, face: Int, patch: Int) {
        val lift = if (look.laid[face] shr patch and 1 == 1) -LIFT else LIFT
        plane = if (positive) size[along] + lift else -lift
        share = sides[face][patch].toDouble()
    }

    private fun quad(
        u1: Double, v1: Double, c1: Float, u2: Double, v2: Double, c2: Float, u3: Double, v3: Double, c3: Float, u4: Double, v4: Double, c4: Float,
    ) {
        put(u1, v1, c1)
        put(u2, v2, c2)
        put(u3, v3, c3)
        put(u4, v4, c4)
    }

    private fun put(u: Double, v: Double, corner: Float) {
        val n = if (positive) 1.0f else -1.0f
        when (along) {
            0 -> out.pos(x + u, y + plane, z + v)
            1 -> out.pos(x + u, y + v, z + plane)
            else -> out.pos(x + plane, y + v, z + u)
        }
        out.tex(front, share).color(corner, 0.0f, 0.0f, 1.0f)
        out.normal(if (along == 2) n else 0.0f, if (along == 0) n else 0.0f, if (along == 1) n else 0.0f).endVertex()
    }
}
