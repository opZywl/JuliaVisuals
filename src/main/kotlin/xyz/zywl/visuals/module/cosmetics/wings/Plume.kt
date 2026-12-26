/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.Color
import java.awt.LinearGradientPaint
import java.awt.geom.Path2D
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class Plume(
    val seed: Int = 1,
    val tip: Double = 0.62,
    val body: Double = 0.44,
    val lean: Double = 0.10,
    val notches: Int = 2,
    val tipFrom: Double = 0.62,
    val tipMix: Double = 1.0,
    val edge: Double = 0.0,
    val shaft: Double = 0.030,
    val shaftMix: Double = 0.8,
    val barbs: Double = 0.30,
    val gloss: Double = 0.45,
    val glowTip: Double = 0.0,
    val glowShaft: Double = 0.0,
    val glowEdge: Double = 0.0,
    val bands: Int = 0,
    val fluff: Double = 0.25,
    val edgeShade: Float = 0.22f,
    val shaftShade: Double = 1.0,
) {
    fun texture(name: String): ArtTexture = ArtTexture(name, 128, 512) { paint(it) }

    private fun half(t: Double): Double {
        val grow = min(1.0, max(0.0, (t - 0.045) / 0.20)).pow(0.72)
        val shut = min(1.0, max(0.0, (1.0 - t) / tip)).pow(0.52)
        return body * grow * shut * (0.90 + 0.10 * sin(PI * t))
    }

    private fun bow(t: Double): Double = lean * 0.32 * sin(PI * min(1.0, t * 1.05))

    fun paint(g: ArtCanvas) {
        val rnd = Random(seed * 7919L)
        val tall = g.tall
        val vane = Path2D.Double()
        val n = 72
        for (i in 0..n) {
            val t = i.toDouble() / n
            val x = 0.5 + bow(t) - half(t) * (1.0 - lean)
            if (i == 0) vane.moveTo(x, t * tall * 0.985) else vane.lineTo(x, t * tall * 0.985)
        }
        for (i in n downTo 0) {
            val t = i.toDouble() / n
            vane.lineTo(0.5 + bow(t) + half(t) * (1.0 + lean), t * tall * 0.985)
        }
        vane.closePath()
        g.tint.paint = LinearGradientPaint(
            0.0f, 0.0f, 0.0f, tall.toFloat(),
            floatArrayOf(0.0f, max(0.01, tipFrom - 0.18).toFloat(), min(0.99, tipFrom + 0.22).toFloat()),
            arrayOf(ArtCanvas.A, ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, tipMix)),
        )
        g.tint.fill(vane)
        g.clip(vane)
        g.gloss.color = ArtCanvas.white(gloss)
        g.gloss.fill(vane)
        if (edge > 0.0) {
            for (k in 0 until 5) g.stroke(g.tint, vane, 0.05 + 0.055 * k, ArtCanvas.fade(ArtCanvas.B, edge * 0.24))
        }
        if (bands > 0) {
            for (b in 0 until bands) {
                val t = 0.26 + 0.66 * b / max(1.0, bands - 0.6)
                val band = Path2D.Double()
                val dip = 0.13
                val high = 0.105
                band.moveTo(0.0, t * tall + dip)
                band.quadTo(0.5 + bow(t), t * tall - dip * 1.3, 1.0, t * tall + dip)
                band.lineTo(1.0, t * tall + dip + high * 1.5)
                band.quadTo(0.5 + bow(t), t * tall - dip * 1.3 + high * 1.5, 0.0, t * tall + dip + high * 1.5)
                band.closePath()
                g.tint.color = ArtCanvas.fade(ArtCanvas.B, 0.92)
                g.tint.fill(band)
            }
        }
        barbs(g, rnd)
        val quill = Path2D.Double()
        for (i in 0..24) {
            val t = i / 24.0
            if (i == 0) quill.moveTo(0.5 + bow(0.0), 0.0) else quill.lineTo(0.5 + bow(t), t * tall * 0.95)
        }
        for (k in 0 until 3) {
            val w = shaft * (1.7 - 0.45 * k)
            g.stroke(g.relief, quill, w * 1.9, ArtCanvas.black(0.10 * shaftShade))
        }
        taper(g, quill, tall)
        g.clip(null)
        for (k in 0 until notches) notch(g, rnd, 0.34 + 0.56 * (k + rnd.nextDouble() * 0.7) / max(1, notches), if (rnd.nextBoolean()) 1 else -1)
        if (fluff > 0.0) down(g, rnd)
        if (glowEdge > 0.0) {
            g.clip(vane)
            for (k in 0 until 4) g.stroke(g.glow, vane, 0.03 + 0.05 * k, ArtCanvas.white(glowEdge * 0.26))
            g.clip(null)
        }
        if (glowTip > 0.0) {
            g.clip(vane)
            g.glow.paint = LinearGradientPaint(
                0.0f, 0.0f, 0.0f, tall.toFloat(), floatArrayOf(0.0f, min(0.9, tipFrom).toFloat(), 1.0f),
                arrayOf(Color(255, 255, 255, 0), Color(255, 255, 255, 0), ArtCanvas.white(glowTip)),
            )
            g.glow.fill(vane)
            g.clip(null)
        }
        g.shadeEdges(0.07, edgeShade)
    }

    private fun taper(g: ArtCanvas, quill: Path2D.Double, tall: Double) {
        for (k in 0 until 5) {
            val upTo = tall * (0.96 - 0.16 * k)
            g.tint.setClip(null)
            val cut = java.awt.geom.Rectangle2D.Double(0.0, 0.0, 1.0, upTo)
            g.tint.clip = cut
            g.gloss.clip = cut
            g.glow.clip = cut
            g.stroke(g.tint, quill, shaft * (0.55 + 0.16 * k), ArtCanvas.fade(ArtCanvas.C, shaftMix))
            g.stroke(g.gloss, quill, shaft * (0.55 + 0.16 * k), ArtCanvas.white(0.5))
            if (glowShaft > 0.0) g.stroke(g.glow, quill, shaft * (0.7 + 0.25 * k), ArtCanvas.white(glowShaft * 0.5))
        }
        g.clip(null)
    }

    private fun barbs(g: ArtCanvas, rnd: Random) {
        val tall = g.tall
        val rows = 74
        for (side in intArrayOf(-1, 1)) {
            for (i in 0 until rows) {
                val t = 0.03 + 0.97 * i / rows
                val x0 = 0.5 + bow(t)
                val y0 = t * tall
                val reach = half(min(0.98, t + 0.05)) * 1.12
                val drop = reach * (0.95 + 0.25 * rnd.nextDouble()) + 0.05
                val p = Path2D.Double()
                p.moveTo(x0, y0)
                p.quadTo(x0 + side * reach * 0.55, y0 + drop * 0.36, x0 + side * reach, y0 + drop)
                val dark = i % 2 == 0
                val a = barbs * (0.35 + 0.65 * rnd.nextDouble())
                g.stroke(g.relief, p, 0.010, if (dark) ArtCanvas.black(a * 0.46) else ArtCanvas.white(a * 0.50))
            }
        }
    }

    private fun notch(g: ArtCanvas, rnd: Random, t: Double, side: Int) {
        val tall = g.tall
        val w = half(t)
        val x = 0.5 + bow(t) + side * w * 1.08
        val y = t * tall + w * 1.05
        val deep = w * (0.45 + 0.45 * rnd.nextDouble())
        val p = Path2D.Double()
        p.moveTo(x + side * 0.08, y + 0.09)
        p.quadTo(x - side * deep * 0.45, y - deep * 0.30, x - side * deep, y - deep * 1.05)
        p.quadTo(x - side * deep * 0.20, y - deep * 0.55, x + side * 0.08, y - 0.05)
        p.closePath()
        g.cut(p)
    }

    private fun down(g: ArtCanvas, rnd: Random) {
        val tall = g.tall
        for (i in 0 until 26) {
            val t = 0.02 + 0.13 * rnd.nextDouble()
            val side = if (i % 2 == 0) 1 else -1
            val reach = fluff * (0.5 + 0.7 * rnd.nextDouble())
            val p = Path2D.Double()
            val y = t * tall
            p.moveTo(0.5, y)
            p.quadTo(0.5 + side * reach * 0.8, y + 0.02, 0.5 + side * reach, y + reach * (0.5 + rnd.nextDouble() * 0.6))
            g.stroke(g.tint, p, 0.022, ArtCanvas.fade(ArtCanvas.A, 0.75))
        }
    }

    companion object {
        fun eye(g: ArtCanvas) {
            val tall = g.tall
            val rnd = Random(99L)
            val stem = Path2D.Double()
            stem.moveTo(0.5, 0.0)
            stem.lineTo(0.5, tall * 0.80)
            val cy = tall - 0.60
            for (i in 0 until 130) {
                val t = 0.10 + 0.80 * i / 130.0
                val side = if (i % 2 == 0) 1 else -1
                val reach = (0.10 + 0.34 * t) * (0.75 + 0.35 * rnd.nextDouble())
                val y = t * tall * 0.93
                val p = Path2D.Double()
                p.moveTo(0.5, y)
                p.quadTo(0.5 + side * reach * 0.55, y + reach * 0.35, 0.5 + side * reach, y + reach * 1.25)
                g.stroke(g.tint, p, 0.020, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.25 + 0.55 * rnd.nextDouble()))
                g.stroke(g.gloss, p, 0.020, ArtCanvas.white(0.8))
            }
            g.stroke(g.tint, stem, 0.045, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.8))
            for (i in 0 until 90) {
                val a = PI * 2 * i / 90 + 0.03 * rnd.nextDouble()
                val r = 0.50 * (0.88 + 0.16 * rnd.nextDouble())
                val p = Path2D.Double()
                p.moveTo(0.5 + cos(a) * 0.2, cy + sin(a) * 0.26)
                p.lineTo(0.5 + cos(a) * r * 0.94, cy + sin(a) * r * 1.13)
                g.stroke(g.tint, p, 0.026, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.15 + 0.5 * abs(sin(a * 3.0))))
                g.stroke(g.gloss, p, 0.026, ArtCanvas.white(0.9))
            }
            oval(g, 0.5, cy, 0.375, 0.445, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.75), 0.62)
            oval(g, 0.5, cy, 0.325, 0.385, ArtCanvas.A, 0.45)
            oval(g, 0.5, cy + 0.02, 0.265, 0.310, ArtCanvas.C, 0.60)
            oval(g, 0.5, cy + 0.05, 0.205, 0.235, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.45), 0.66)
            val heart = Path2D.Double()
            heart.moveTo(0.5, cy - 0.06)
            heart.curveTo(0.56, cy - 0.16, 0.70, cy - 0.08, 0.655, cy + 0.07)
            heart.curveTo(0.63, cy + 0.17, 0.55, cy + 0.22, 0.5, cy + 0.24)
            heart.curveTo(0.45, cy + 0.22, 0.37, cy + 0.17, 0.345, cy + 0.07)
            heart.curveTo(0.30, cy - 0.08, 0.44, cy - 0.16, 0.5, cy - 0.06)
            g.tint.color = ArtCanvas.B
            g.tint.fill(heart)
            g.relief.color = ArtCanvas.black(0.42)
            g.relief.fill(heart)
            g.glow.color = ArtCanvas.white(0.20)
            g.glow.fill(java.awt.geom.Ellipse2D.Double(0.5 - 0.265, cy + 0.02 - 0.31, 0.53, 0.62))
        }

        private fun oval(g: ArtCanvas, x: Double, y: Double, rx: Double, ry: Double, color: Color, shade: Double) {
            val e = java.awt.geom.Ellipse2D.Double(x - rx, y - ry, rx * 2, ry * 2)
            g.tint.color = color
            g.tint.fill(e)
            g.gloss.color = Color.WHITE
            g.gloss.fill(e)
            val v = Math.round(255 * shade).toInt()
            g.relief.color = Color(v, v, v)
            g.relief.fill(e)
        }
    }
}
