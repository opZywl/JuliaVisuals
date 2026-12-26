/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class CrownHalo : HaloStyle("crown") {
    private val material = made(Material.GOLD, "What the crown is made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xF0C04C)
    private val gems = color("gems", "Gems", "The color of the big stones.", 0xE0254F)
    private val small = color("small", "Small Gems", "The color of the small stones.", 0x3C8BFF)
    private val velvet = color("velvet", "Velvet", "The soft cap inside.", 0x6E1024)
    private val points = count("points", "Points", "How many points the crown has.", 5, 10, 8)

    override val level = 0.535
    override val floats = 0.0

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = ring(c)
        val n = points.getInt()
        if (pass == FxPass.GLOW) {
            for (k in 0 until n) {
                val a = PI * 2 * (k + 0.5) / n
                val blink = max(0.0, sin(c.time * 1.6 + k * 2.4)).pow(8.0).toFloat()
                if (blink < 0.05f) continue
                s.point(cos(a) * 0.268, sin(a) * 0.268, 0.045)
                Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.14 * c.size * blink, 0.0f, tinted(-1, blink * c.glow))
            }
            return
        }
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.35f, ColorUtil.brighten(rgb(velvet), 0.5f)) { cap(s) }
        val metal = metal(material, main)
        mesh(c, material.get(), Finish.METALLIC, 0.25f, -1) {
            wall(s, n, metal)
            torus(s, 0.248, 0.0135, 1.0, metal, 0.4f, 0.004)
            torus(s, 0.249, 0.0100, 1.0, metal, 0.4f, 0.082)
            for (k in 0 until n) {
                val a = PI * 2 * k / n
                Solid.ball(s, cos(a) * 0.272, sin(a) * 0.272, 0.236, 0.0190, metal, 0.6f)
            }
        }
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.35f, -1, max(0.4f, c.light)) {
            for (k in 0 until n) {
                val a = PI * 2 * (k + 0.5) / n
                Solid.ball(s, cos(a) * 0.250, sin(a) * 0.250, 0.043, 0.0215, if (k % 2 == 0) rgb(gems) else rgb(small), 0.25f)
                val b = PI * 2 * k / n
                Solid.ball(s, cos(b) * 0.257, sin(b) * 0.257, 0.125, 0.0125, if (k % 2 == 0) rgb(small) else rgb(gems), 0.25f)
            }
        }
    }

    private fun wall(s: Space, n: Int, color: Int) {
        val steps = n * STEPS
        val turn = Solid.circle(steps)
        for (i in 0 until steps) {
            val a0 = i
            val a1 = (i + 1) % steps
            val h0 = TOPS[i % STEPS]
            val h1 = TOPS[(i + 1) % STEPS]
            val r0 = 0.243 + 0.10 * h0
            val r1 = 0.243 + 0.10 * h1
            for (face in 0..1) {
                val t = if (face == 0) 0.007 else -0.007
                val k = if (face == 0) 1.0 else -1.0
                val at = MeshBatch.stage(4)
                put(s, at, turn, a0, 0.243 + t, 0.0, k, color)
                put(s, at + 1, turn, a1, 0.243 + t, 0.0, k, color)
                put(s, at + 2, turn, a1, r1 + t, h1, k, color)
                put(s, at + 3, turn, a0, r0 + t, h0, k, color)
                MeshBatch.quad(at, at + 1, at + 2, at + 3)
            }
            val at = MeshBatch.stage(4)
            lip(s, at, turn, a0, r0 - 0.007, h0, color)
            lip(s, at + 1, turn, a1, r1 - 0.007, h1, color)
            lip(s, at + 2, turn, a1, r1 + 0.007, h1, color)
            lip(s, at + 3, turn, a0, r0 + 0.007, h0, color)
            MeshBatch.quad(at, at + 1, at + 2, at + 3)
        }
    }

    private fun put(s: Space, at: Int, turn: DoubleArray, a: Int, r: Double, z: Double, k: Double, color: Int) {
        val x = turn[a * 2]
        val y = turn[a * 2 + 1]
        s.map(x * r, y * r, z, x * k, y * k, -0.10 * k)
        Solid.put(at, s, color, 0.35f)
    }

    private fun lip(s: Space, at: Int, turn: DoubleArray, a: Int, r: Double, z: Double, color: Int) {
        s.map(turn[a * 2] * r, turn[a * 2 + 1] * r, z, 0.0, 0.0, 1.0)
        Solid.put(at, s, color, 0.5f)
    }

    private fun cap(s: Space) {
        Solid.lathe(s, 0.0, 0.0, 0.0, CAP_R, CAP_Z, 24, rgb(velvet), 0.0f)
    }

    private companion object {
        const val STEPS = 10
        val TOPS = DoubleArray(STEPS) { i ->
            val p = i.toDouble() / STEPS
            0.100 + 0.120 * (1.0 - abs(p - Math.rint(p)) * 2.0).pow(1.7)
        }
        val CAP_R = doubleArrayOf(0.236, 0.238, 0.215, 0.165, 0.090, 0.002)
        val CAP_Z = doubleArrayOf(0.0, 0.070, 0.115, 0.145, 0.160, 0.164)
    }
}
