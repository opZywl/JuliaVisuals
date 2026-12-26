/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.Space

internal class Panel(
    private val x0: Double,
    private val y0: Double,
    private val x1: Double,
    private val y1: Double,
    private val pivotX: Double,
    private val pivotY: Double,
    private val dome: Double,
) {
    fun draw(s: Space, turn: Double, z: Double, scale: Double, color: Int) {
        val c = cos(turn)
        val d = sin(turn)
        var first = -1
        for (r in 0..CELLS) {
            val v = r.toDouble() / CELLS
            for (k in 0..CELLS) {
                val u = k.toDouble() / CELLS
                val px = (x0 + (x1 - x0) * u - pivotX) * scale
                val py = (y1 + (y0 - y1) * v - pivotY) * scale
                val h = dome * 4.0 * u * (1.0 - u)
                val slope = dome * 4.0 * (1.0 - 2.0 * u) / ((x1 - x0) * scale)
                val rise = 0.35 * (v - 0.5)
                s.map(pivotX + px * c - py * d, pivotY + px * d + py * c, z - h, slope * c - rise * d, slope * d + rise * c, 1.0)
                val at = ArtBatch.vertex(s, u, v, color)
                if (first < 0) first = at
            }
        }
        ArtBatch.grid(first, CELLS + 1, CELLS + 1)
    }

    private companion object {
        const val CELLS = 12
    }
}
