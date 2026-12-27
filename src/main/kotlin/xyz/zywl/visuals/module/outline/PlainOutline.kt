/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx

internal object PlainOutline {
    private val EDGES = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 0, 2, 1, 3, 4, 6, 5, 7, 0, 4, 1, 5, 2, 6, 3, 7)
    private const val WIDER = 8.0f
    private const val FIRE = 0xFFFFB066.toInt()

    fun draw(look: OutlineLook) {
        if (look.fill > 0.0f) faces(look)
        val done = if (look.breaking == Breaking.OFF) 0.0f else look.broken
        val hot = if (look.breaking == Breaking.HEAT) done else 0.0f
        if (done > 0.0f && hot == 0.0f) progress(look, done)
        var n = 0
        for (corner in EDGES) {
            val x = if (corner and 1 == 0) 0.0f else look.sizeX
            val y = if (corner and 2 == 0) 0.0f else look.sizeY
            val z = if (corner and 4 == 0) 0.0f else look.sizeZ
            val drift = 0.5f + 0.5f * sin((x + y + z) * 1.9f - look.time * 1.1f)
            val own = ColorUtil.lerp(opaque(look.colorA), opaque(look.colorB), drift)
            Vfx.X[n] = look.x + x
            Vfx.Y[n] = look.y + y
            Vfx.Z[n] = look.z + z
            Vfx.W[n] = look.line * WIDER * (1.0f + hot)
            Vfx.C[n] = ColorUtil.mulAlpha(ColorUtil.lerp(own, FIRE, hot), look.opacity)
            n++
            if (n and 1 == 0) Neon.add(n - 2, 2, false)
        }
        Neon.flush(look.power, 1.0f, 1.0f)
    }

    private fun faces(look: OutlineLook) {
        RenderState.translucent(false)
        val c = ColorUtil.mulAlpha(opaque(look.colorB), look.fill * look.opacity * 0.6f)
        for (face in 0 until OutlineLook.FACES) if (seen(look, face)) patch(look, face, 0.0f, 0.0f, 1.0f, 1.0f, c)
        Vfx.flush()
    }

    private fun progress(look: OutlineLook, done: Float) {
        RenderState.translucent(false)
        val c = ColorUtil.mulAlpha(opaque(look.colorA), look.opacity * 0.34f)
        for (face in 0 until OutlineLook.FACES) {
            if (!seen(look, face)) continue
            if (look.breaking == Breaking.RISE && face > OutlineLook.UP) {
                patch(look, face, 0.0f, 0.0f, 1.0f, done, c)
                continue
            }
            val wide = if (face >= OutlineLook.WEST) look.sizeZ else look.sizeX
            val tall = if (face <= OutlineLook.UP) look.sizeZ else look.sizeY
            val deep = done * min(wide, tall) * 0.5f
            val u = deep / wide
            val v = deep / tall
            patch(look, face, 0.0f, 0.0f, u, 1.0f, c)
            patch(look, face, 1.0f - u, 0.0f, 1.0f, 1.0f, c)
            patch(look, face, u, 0.0f, 1.0f - u, v, c)
            patch(look, face, u, 1.0f - v, 1.0f - u, 1.0f, c)
        }
        Vfx.flush()
    }

    private fun seen(look: OutlineLook, face: Int): Boolean = look.faces(face) && (!look.onlySide || face == look.side)

    private fun patch(look: OutlineLook, face: Int, u0: Float, v0: Float, u1: Float, v1: Float, c: Int) {
        val x0 = look.x + look.sizeX * u0
        val x1 = look.x + look.sizeX * u1
        val y0 = look.y + look.sizeY * v0
        val y1 = look.y + look.sizeY * v1
        when (face) {
            OutlineLook.DOWN, OutlineLook.UP -> {
                val at = if (face == OutlineLook.UP) look.y + look.sizeY + OutlineMesh.LIFT else look.y - OutlineMesh.LIFT
                val z0 = look.z + look.sizeZ * v0
                val z1 = look.z + look.sizeZ * v1
                Vfx.quad(x0, at, z0, x1, at, z0, x1, at, z1, x0, at, z1, c, c, c, c)
            }
            OutlineLook.NORTH, OutlineLook.SOUTH -> {
                val at = if (face == OutlineLook.SOUTH) look.z + look.sizeZ + OutlineMesh.LIFT else look.z - OutlineMesh.LIFT
                Vfx.quad(x0, y0, at, x1, y0, at, x1, y1, at, x0, y1, at, c, c, c, c)
            }
            else -> {
                val at = if (face == OutlineLook.EAST) look.x + look.sizeX + OutlineMesh.LIFT else look.x - OutlineMesh.LIFT
                val z0 = look.z + look.sizeZ * u0
                val z1 = look.z + look.sizeZ * u1
                Vfx.quad(at, y0, z0, at, y0, z1, at, y1, z1, at, y1, z0, c, c, c, c)
            }
        }
    }

    private fun opaque(c: Int): Int = c or 0xFF000000.toInt()
}
