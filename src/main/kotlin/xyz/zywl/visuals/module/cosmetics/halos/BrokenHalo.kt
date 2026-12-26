/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class BrokenHalo : HaloStyle("broken") {
    private val main = color("color", "Shards", "The color of the broken ring.", 0x2B2438)
    private val light = color("light", "Light", "The light leaking from the cracks.", 0x9C5BFF)

    override fun paint(c: CosmeticContext, pass: FxPass) {
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.SATIN, 0.55f, rgb(light)) {
                for (k in ARCS.indices) shard(c, k)
            }
            return
        }
        val flick = (0.82 + 0.18 * hash(floor(c.time * 12.0).toInt(), 5)).toFloat()
        for (k in ARCS.indices) {
            val s = place(c, k)
            val n = 9
            for (i in 0 until n) {
                val a = ARCS[k][0] + (ARCS[k][1] - ARCS[k][0]) * i / (n - 1)
                glow(c, s, cos(a) * RADIUS, sin(a) * RADIUS, 0.0, 0.15, rgb(light), 0.20f * flick)
            }
            for (e in 0..1) glow(c, s, cos(ARCS[k][e]) * RADIUS, sin(ARCS[k][e]) * RADIUS, 0.0, 0.17, rgb(light), 0.55f * flick)
        }
        glow(c, ring(c), 0.0, 0.0, 0.0, 1.1, rgb(light), 0.15f * flick)
    }

    private fun place(c: CosmeticContext, k: Int): Placed {
        val t = c.time * (0.9 + 0.3 * hash(k, 1)) + k * 1.7
        val out = 0.010 + 0.012 * sin(t * 0.8)
        val mid = (ARCS[k][0] + ARCS[k][1]) * 0.5
        val s = ring(c, c.time * 0.18, 0.018 * sin(t))
        s.point(cos(mid) * out, sin(mid) * out, 0.0)
        s.at(s.x, s.y, s.z)
        return s.turnX(0.10 * sin(t * 0.7)).turnY(0.10 * cos(t * 0.6))
    }

    private fun shard(c: CosmeticContext, k: Int) {
        val s = place(c, k)
        val n = 14
        val body = rgb(main)
        for (i in 0 until n) {
            val t = i / (n - 1.0)
            val a = ARCS[k][0] + (ARCS[k][1] - ARCS[k][0]) * t
            val rough = 0.82 + 0.36 * hash(k * 20 + i, 7)
            val thick = 0.026 * min(1.0, min(t, 1.0 - t) * 7.0 + 0.10) * rough
            Solid.point(i, cos(a) * RADIUS, sin(a) * RADIUS, 0.0, thick, body)
        }
        Solid.tube(s, n, 6, false, 1.0, false, 0.10f)
        if (k % 2 == 0) {
            val a = (ARCS[k][0] + ARCS[k][1]) * 0.5
            Solid.prism(s, cos(a) * RADIUS, sin(a) * RADIUS, 0.0, a, 0.115, 0.018, 4, 0.4, 0.8, 0.25, body, ColorUtil.lerp(body, rgb(light), 0.5f), 0.4f)
        }
    }

    override fun shed(c: CosmeticContext) {
        repeat(c.due(0, 4.0)) {
            val arc = ARCS[(c.rnd() * ARCS.size).toInt().coerceAtMost(ARCS.size - 1)]
            val a = arc[if (c.rnd() < 0.5) 0 else 1] + c.time * 0.18
            release(c, ring(c), cos(a) * RADIUS, sin(a) * RADIUS, 0.0, Flakes.Kind.SPARK, 0.032, 0.9, rgb(light), 0.10, 0.45, 0.8, 0.05, 0.15)
        }
    }

    private companion object {
        const val RADIUS = 0.262
        val ARCS = arrayOf(
            doubleArrayOf(0.10, 1.30), doubleArrayOf(1.48, 2.02), doubleArrayOf(2.22, 3.55), doubleArrayOf(3.72, 4.10), doubleArrayOf(4.36, 5.28), doubleArrayOf(5.48, 6.10),
        )
    }
}
