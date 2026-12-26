/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import java.awt.Shape
import java.awt.geom.FlatteningPathIterator
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import java.util.regex.Pattern
import kotlin.math.hypot

internal object Curves {
    private val STEP: Pattern = Pattern.compile("[a-zA-Z]|-?(?:\\d+\\.?\\d*|\\.\\d+)")

    fun closed(vararg p: Double): Path2D.Double = through(p, true)

    fun open(vararg p: Double): Path2D.Double = through(p, false)

    fun lines(vararg p: Double): Path2D.Double {
        val path = Path2D.Double()
        path.moveTo(p[0], p[1])
        for (i in 1 until p.size / 2) path.lineTo(p[i * 2], p[i * 2 + 1])
        path.closePath()
        return path
    }

    private fun through(p: DoubleArray, loop: Boolean): Path2D.Double {
        val n = p.size / 2
        val path = Path2D.Double()
        path.moveTo(p[0], p[1])
        val last = if (loop) n else n - 1
        for (i in 0 until last) {
            val a = index(i - 1, n, loop)
            val b = index(i, n, loop)
            val c = index(i + 1, n, loop)
            val d = index(i + 2, n, loop)
            path.curveTo(
                p[b * 2] + (p[c * 2] - p[a * 2]) / 6.0, p[b * 2 + 1] + (p[c * 2 + 1] - p[a * 2 + 1]) / 6.0,
                p[c * 2] - (p[d * 2] - p[b * 2]) / 6.0, p[c * 2 + 1] - (p[d * 2 + 1] - p[b * 2 + 1]) / 6.0,
                p[c * 2], p[c * 2 + 1],
            )
        }
        if (loop) path.closePath()
        return path
    }

    fun svg(d: String): Path2D.Double {
        val path = Path2D.Double()
        val it = STEP.matcher(d)
        var op = ' '
        val n = DoubleArray(6)
        var got = 0
        var x = 0.0
        var y = 0.0
        while (it.find()) {
            val token = it.group()
            if (token[0].isLetter()) {
                op = token[0]
                got = 0
                if (op == 'z') path.closePath()
                continue
            }
            n[got++] = token.toDouble()
            val relative = op == 'c' || op == 'l'
            if (got < (if (op == 'c' || op == 'C') 6 else 2)) continue
            for (k in 0 until got) if (relative) n[k] += if (k % 2 == 0) x else y
            when (op) {
                'M' -> path.moveTo(n[0], n[1])
                'L', 'l' -> path.lineTo(n[0], n[1])
                else -> path.curveTo(n[0], n[1], n[2], n[3], n[4], n[5])
            }
            x = n[got - 2]
            y = n[got - 1]
            got = 0
        }
        return path
    }

    private fun index(i: Int, n: Int, loop: Boolean): Int = if (loop) Math.floorMod(i, n) else i.coerceIn(0, n - 1)

    fun sample(shape: Shape, n: Int, loop: Boolean, xs: DoubleArray, ys: DoubleArray): Int {
        val fx = ArrayList<Double>()
        val fy = ArrayList<Double>()
        val it = FlatteningPathIterator(shape.getPathIterator(null), 0.0005, 12)
        val c = DoubleArray(6)
        var sx = 0.0
        var sy = 0.0
        while (!it.isDone) {
            when (it.currentSegment(c)) {
                PathIterator.SEG_MOVETO -> {
                    if (fx.isNotEmpty()) break
                    sx = c[0]
                    sy = c[1]
                    fx.add(sx)
                    fy.add(sy)
                }
                PathIterator.SEG_LINETO -> {
                    fx.add(c[0])
                    fy.add(c[1])
                }
                PathIterator.SEG_CLOSE -> {
                    fx.add(sx)
                    fy.add(sy)
                }
            }
            it.next()
        }
        var total = 0.0
        for (i in 1 until fx.size) total += hypot(fx[i] - fx[i - 1], fy[i] - fy[i - 1])
        val step = total / (if (loop) n else n - 1)
        var walked = 0.0
        var k = 0
        for (i in 1 until fx.size) {
            val d = hypot(fx[i] - fx[i - 1], fy[i] - fy[i - 1])
            while (k < n && k * step <= walked + d + 1.0E-9) {
                val t = if (d < 1.0E-12) 0.0 else ((k * step - walked) / d).coerceIn(0.0, 1.0)
                xs[k] = fx[i - 1] + (fx[i] - fx[i - 1]) * t
                ys[k] = fy[i - 1] + (fy[i] - fy[i - 1]) * t
                k++
            }
            walked += d
        }
        while (k < n) {
            xs[k] = fx[fx.size - 1]
            ys[k] = fy[fy.size - 1]
            k++
        }
        return n
    }
}
