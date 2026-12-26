/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.art

import java.awt.Color
import java.awt.RadialGradientPaint
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

internal object Blossoms {
    fun sakura(g: ArtCanvas, x: Double, y: Double, r: Double, turn: Double, petal: Color, heart: Color, dust: Color) {
        for (layer in 0 until 2) {
            for (k in 0 until 5) {
                val a = turn + PI * 2 * k / 5 + layer * PI / 5
                val l = if (layer == 0) r * 0.94 else r * 0.60
                val p = Path2D.Double()
                p.moveTo(0.0, 0.0)
                p.curveTo(-l * 0.62, -l * 0.35, -l * 0.55, -l * 0.98, -l * 0.13, -l * 0.99)
                p.lineTo(0.0, -l * 0.86)
                p.lineTo(l * 0.13, -l * 0.99)
                p.curveTo(l * 0.55, -l * 0.98, l * 0.62, -l * 0.35, 0.0, 0.0)
                p.closePath()
                put(g, p, x, y, a, l, petal, heart)
                for (v in -1..1) {
                    val b = a - PI / 2 + v * 0.17
                    g.stroke(g.relief, Line2D.Double(x + cos(b) * l * 0.25, y + sin(b) * l * 0.25, x + cos(b) * l * 0.78, y + sin(b) * l * 0.78), r * 0.014, ArtCanvas.black(0.10))
                }
            }
        }
        for (k in 0 until 11) {
            val a = PI * 2 * k / 11
            val l = r * if (k % 2 == 0) 0.27 else 0.20
            g.stroke(g.tint, Line2D.Double(x, y, x + cos(a) * l, y + sin(a) * l), r * 0.020, heart)
            disc(g, x + cos(a) * l, y + sin(a) * l, r * 0.028, dust)
        }
        disc(g, x, y, r * 0.05, ArtCanvas.mix(heart, dust, 0.5))
    }

    fun daisy(g: ArtCanvas, x: Double, y: Double, r: Double, turn: Double, petal: Color, heart: Color) {
        for (layer in 0 until 2) {
            for (k in 0 until 12) {
                val a = turn + PI * 2 * (k + layer * 0.5) / 12
                val l = r * if (layer == 0) 0.97 else 0.80
                val p = Path2D.Double()
                p.moveTo(0.0, 0.0)
                p.curveTo(-l * 0.20, -l * 0.45, -l * 0.18, -l, 0.0, -l)
                p.curveTo(l * 0.18, -l, l * 0.20, -l * 0.45, 0.0, 0.0)
                p.closePath()
                put(g, p, x, y, a, l, petal, ArtCanvas.mix(petal, heart, 0.30))
            }
        }
        disc(g, x, y, r * 0.27, heart)
        for (k in 0 until 26) {
            val a = k * 2.39996
            val l = r * 0.25 * sqrt(k / 26.0)
            g.relief.color = if (k % 2 == 0) ArtCanvas.black(0.30) else ArtCanvas.white(0.30)
            g.relief.fill(Ellipse2D.Double(x + cos(a) * l - r * 0.020, y + sin(a) * l - r * 0.020, r * 0.04, r * 0.04))
        }
    }

    fun rose(g: ArtCanvas, x: Double, y: Double, r: Double, turn: Double, petal: Color, deep: Color) {
        for (ring in 0 until 5) {
            val l = r * (0.97 - 0.19 * ring)
            val n = 6 - ring / 2
            for (k in 0 until n) {
                val a = turn + ring * 0.9 + PI * 2 * k / n
                val p = Path2D.Double()
                p.moveTo(0.0, 0.0)
                p.curveTo(-l * 0.95, -l * 0.20, -l * 0.80, -l * 1.02, 0.0, -l * 0.98)
                p.curveTo(l * 0.80, -l * 1.02, l * 0.95, -l * 0.20, 0.0, 0.0)
                p.closePath()
                put(g, p, x, y, a, l, petal, deep)
            }
        }
    }

    fun leaf(g: ArtCanvas, x: Double, y: Double, l: Double, turn: Double, color: Color) {
        val p = Path2D.Double()
        p.moveTo(0.0, 0.0)
        p.curveTo(-l * 0.38, -l * 0.30, -l * 0.26, -l * 0.80, 0.0, -l)
        p.curveTo(l * 0.26, -l * 0.80, l * 0.38, -l * 0.30, 0.0, 0.0)
        p.closePath()
        put(g, p, x, y, turn, l, color, ArtCanvas.mix(color, Color.BLACK, 0.25))
        g.stroke(g.relief, Line2D.Double(x, y, x + sin(turn) * l * 0.9, y - cos(turn) * l * 0.9), l * 0.03, ArtCanvas.white(0.30))
    }

    private fun disc(g: ArtCanvas, x: Double, y: Double, r: Double, color: Color) {
        g.tint.color = color
        g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
    }

    private fun put(g: ArtCanvas, p: Path2D.Double, x: Double, y: Double, turn: Double, l: Double, outer: Color, inner: Color) {
        p.transform(AffineTransform.getRotateInstance(turn))
        p.transform(AffineTransform.getTranslateInstance(x, y))
        g.tint.paint = RadialGradientPaint(x.toFloat(), y.toFloat(), max(1.0E-4, l).toFloat(), floatArrayOf(0.0f, 0.42f, 1.0f), arrayOf(inner, ArtCanvas.mix(outer, inner, 0.22), outer))
        g.tint.fill(p)
        g.stroke(g.relief, p, l * 0.030, ArtCanvas.black(0.18))
    }
}
