/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import java.awt.Color
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space

internal class Rims(shape: Path2D.Double, private val cx: Double, private val rx: Double, private val ry: Double, turn: Double = 0.0, private val n: Int = 48) {
    private val xs = DoubleArray(n)
    private val ys = DoubleArray(n)
    private val sides = if (cx == 0.0) intArrayOf(1) else intArrayOf(1, -1)
    private val half: Double
    private val mid: Double

    init {
        val path = Path2D.Double(shape)
        path.transform(AffineTransform.getScaleInstance(rx, ry))
        path.transform(AffineTransform.getRotateInstance(turn))
        path.transform(AffineTransform.getTranslateInstance(cx, 0.0))
        Curves.sample(path, n, true, xs, ys)
        var right = 0.0
        var top = -9.0
        var low = 9.0
        for (i in 0 until n) {
            right = max(right, xs[i])
            top = max(top, ys[i])
            low = min(low, ys[i])
        }
        half = max(right, top - low) * 1.05
        mid = (top + low) * 0.5
    }

    fun path(side: Int): Path2D.Double {
        val p = Path2D.Double()
        for (i in 0 until n) {
            val u = 0.5 + xs[i] * side / (half * 2.0)
            val v = 0.25 - (ys[i] - mid) / (half * 2.0)
            if (i == 0) p.moveTo(u, v) else p.lineTo(u, v)
        }
        p.closePath()
        return p
    }

    fun art(name: String): ArtTexture = ArtTexture("$name lens", 512, 256) { g ->
        g.tint.color = ArtCanvas.A
        g.gloss.color = Color.WHITE
        for (side in sides) {
            val p = path(side)
            g.tint.fill(p)
            g.gloss.fill(p)
        }
    }

    fun ring(s: Space, thick: Double, flat: Double, color: Int, glint: Float, z: Double = 0.0, only: Int = 0, grow: (Double, Double) -> Double = EVEN) {
        for (side in sides) {
            if (only != 0 && side != only) continue
            for (i in 0 until n) Solid.point(i, xs[i] * side, ys[i], z, thick * grow((xs[i] - cx) / rx, ys[i] / ry), color)
            Solid.tube(s, n, 8, true, flat, false, glint)
        }
    }

    fun pane(s: Space, art: ArtTexture, look: ArtLook, dome: Double, only: Int = 0, z: Double = 0.0) {
        if (!ArtBatch.begin(art, look)) return
        for (side in if (cx == 0.0) sides else BOTH) {
            if (only != 0 && side != only) continue
            var first = -1
            for (r in 0 until ROWS) {
                val v = r / (ROWS - 1.0)
                val y = mid + half * (0.5 - v)
                for (c in 0 until COLUMNS) {
                    val u = if (cx == 0.0) c / (COLUMNS - 1.0) else 0.5 + side * 0.5 * c / (COLUMNS - 1.0)
                    val x = (u * 2.0 - 1.0) * half
                    val dx = (x - cx * side) / rx
                    val dy = y / ry
                    val d = min(1.0, dx * dx + dy * dy)
                    s.map(x, y, z + dome * (1.0 - d), 2.0 * dome * dx / rx, 2.0 * dome * dy / ry, 1.0)
                    val at = ArtBatch.vertex(s, u, v, -1)
                    if (first < 0) first = at
                }
            }
            ArtBatch.grid(first, COLUMNS, ROWS)
        }
        ArtBatch.end()
    }

    fun across(y: Double, out: DoubleArray): Boolean {
        var from = 9.0
        var to = -9.0
        for (i in 0 until n) {
            val j = (i + 1) % n
            if ((ys[i] - y) * (ys[j] - y) > 0.0 || ys[i] == ys[j]) continue
            val x = xs[i] + (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i])
            from = min(from, x)
            to = max(to, x)
        }
        out[0] = from
        out[1] = to
        return to > from
    }

    companion object {
        private const val COLUMNS = 15
        private const val ROWS = 11
        private val BOTH = intArrayOf(1, -1)
        val EVEN: (Double, Double) -> Double = { _, _ -> 1.0 }

        fun circle(): Path2D.Double {
            val p = Path2D.Double()
            p.append(Ellipse2D.Double(-1.0, -1.0, 2.0, 2.0), false)
            return p
        }
    }
}
