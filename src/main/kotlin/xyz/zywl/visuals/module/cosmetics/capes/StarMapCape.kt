/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.RadialGradientPaint
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class StarMapCape : CapeStyle("starMapCape") {
    private val main = color("color", "Night", "The color of the sky.", 0x0C1740)
    private val haze = color("haze", "Milky Way", "The soft band of light.", 0x3C4FA8)
    private val gold = color("gold", "Lines", "The lines and the moon.", 0xF3D489)
    private val light = color("light", "Stars", "The light of the stars.", 0xEAF1FF)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x070C22)
    override val art = ArtTexture("star map cape", 640, 1024) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(haze), rgb(gold)).glow(rgb(light), 1.15f * c.glow).effect(ArtLook.PULSE, 0.8f, 0.0f).rim(rgb(haze), 0.30f).surface(0.25f, 0.0f, 0.2f)
    }

    override fun shed(c: CosmeticContext) {
        loose(c, 1.0, Flakes.Kind.STAR, 0.040, 1.6, rgb(light), -0.03, 0.02, 0.4, 0.04, 0.04)
    }

    private fun paint(g: ArtCanvas) {
        val rnd = Random(41L)
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        for (i in 0 until 130) {
            val t = rnd.nextDouble()
            val x = 1.05 - 1.1 * t + 0.16 * rnd.nextGaussian()
            val y = 0.15 + 1.35 * t + 0.10 * rnd.nextGaussian()
            val r = 0.05 + 0.10 * rnd.nextDouble()
            g.tint.paint = RadialGradientPaint(x.toFloat(), y.toFloat(), r.toFloat(), floatArrayOf(0.0f, 1.0f), arrayOf(ArtCanvas.fade(ArtCanvas.B, 0.16), ArtCanvas.fade(ArtCanvas.B, 0.0)))
            g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        }
        for (i in 0 until 330) star(g, rnd.nextDouble(), rnd.nextDouble() * TALL, 0.0016 + 0.0026 * rnd.nextDouble() * rnd.nextDouble(), rnd.nextInt(256), 0.75)
        for (k in 0 until 3) g.stroke(g.tint, Ellipse2D.Double(0.5 - 0.40 + k * 0.012, 0.78 - 0.40 + k * 0.012, 0.80 - k * 0.024, 0.80 - k * 0.024), if (k == 0) 0.006 else 0.002, ArtCanvas.fade(ArtCanvas.C, 0.75))
        for (k in 0 until 48) {
            val a = PI * 2 * k / 48
            val l = if (k % 4 == 0) 0.030 else 0.014
            g.stroke(g.tint, Line2D.Double(0.5 + cos(a) * 0.376, 0.78 + sin(a) * 0.376, 0.5 + cos(a) * (0.376 - l), 0.78 + sin(a) * (0.376 - l)), 0.003, ArtCanvas.fade(ArtCanvas.C, 0.8))
        }
        draw(g, ORION, ORION_LINES, 0.32, 0.50, 0.36, rnd)
        draw(g, DIPPER, DIPPER_LINES, 0.12, 0.16, 0.62, rnd)
        draw(g, SWAN, SWAN_LINES, 0.16, 1.18, 0.40, rnd)
        draw(g, QUEEN, QUEEN_LINES, 0.62, 1.22, 0.28, rnd)
        for (k in -2..2) moon(g, 0.5 + k * 0.105, 1.500, 0.030, k)
        frame(g, 0.022, 0.012, ArtCanvas.C, 0.6)
        g.bloomGlow(0.010, 0.70f)
    }

    private fun star(g: ArtCanvas, x: Double, y: Double, r: Double, phase: Int, power: Double) {
        g.glow.color = ArtCanvas.white(power)
        g.glow.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        g.gloss.color = Color(phase, phase, phase)
        g.gloss.fill(Ellipse2D.Double(x - r * 4, y - r * 4, r * 8, r * 8))
    }

    private fun draw(g: ArtCanvas, stars: DoubleArray, lines: IntArray, x: Double, y: Double, size: Double, rnd: Random) {
        for (i in 0 until lines.size / 2) {
            val a = lines[i * 2] * 2
            val b = lines[i * 2 + 1] * 2
            g.stroke(g.tint, Line2D.Double(x + stars[a] * size, y + stars[a + 1] * size, x + stars[b] * size, y + stars[b + 1] * size), 0.0045, ArtCanvas.fade(ArtCanvas.C, 0.85))
        }
        for (i in 0 until stars.size / 2) {
            val px = x + stars[i * 2] * size
            val py = y + stars[i * 2 + 1] * size
            star(g, px, py, 0.0085 + 0.004 * rnd.nextDouble(), rnd.nextInt(256), 1.0)
            for (k in 0..1) {
                val l = 0.022
                g.stroke(g.glow, if (k == 0) Line2D.Double(px - l, py, px + l, py) else Line2D.Double(px, py - l, px, py + l), 0.003, ArtCanvas.white(0.7))
            }
        }
    }

    private fun moon(g: ArtCanvas, x: Double, y: Double, r: Double, phase: Int) {
        val disc = Area(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        if (phase != 0) disc.subtract(Area(Ellipse2D.Double(x - r + phase * r * -0.55, y - r, r * 2, r * 2)))
        g.tint.color = ArtCanvas.C
        g.tint.fill(disc)
        g.stroke(g.tint, Ellipse2D.Double(x - r, y - r, r * 2, r * 2), 0.003, ArtCanvas.C)
    }

    private companion object {
        val ORION = doubleArrayOf(0.12, 0.05, 0.80, 0.12, 0.38, 0.48, 0.50, 0.50, 0.62, 0.52, 0.24, 0.98, 0.94, 0.92, 0.46, -0.12)
        val ORION_LINES = intArrayOf(0, 2, 1, 4, 2, 3, 3, 4, 2, 5, 4, 6, 0, 7, 1, 7, 0, 1, 5, 6)
        val DIPPER = doubleArrayOf(0.0, 0.05, 0.22, 0.0, 0.40, 0.09, 0.58, 0.16, 0.64, 0.34, 0.94, 0.36, 1.0, 0.13)
        val DIPPER_LINES = intArrayOf(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 3)
        val SWAN = doubleArrayOf(0.50, 0.0, 0.46, 0.34, 0.40, 0.92, 0.04, 0.20, 0.92, 0.38)
        val SWAN_LINES = intArrayOf(0, 1, 1, 2, 3, 1, 1, 4)
        val QUEEN = doubleArrayOf(0.0, 0.10, 0.24, 0.46, 0.50, 0.16, 0.74, 0.56, 1.0, 0.22)
        val QUEEN_LINES = intArrayOf(0, 1, 1, 2, 2, 3, 3, 4)
    }
}
