/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.LinearGradientPaint
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.util.Random
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class RoyalCape : CapeStyle("royalCape") {
    private val main = color("color", "Velvet", "The color of the velvet.", 0xA0122E)
    private val gold = color("gold", "Gold", "The thread, the lilies and the crown.", 0xF2C14E)
    private val fur = color("fur", "Fur", "The white fur around the edges.", 0xFBF6EC)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x4E0A18)
    override val art = ArtTexture("royal cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(gold), rgb(fur)).rim(rgb(main), 0.45f).surface(0.75f, 0.0f, 0.3f)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.paint = LinearGradientPaint(0.0f, 0.0f, 0.0f, TALL.toFloat(), floatArrayOf(0.0f, 1.0f), arrayOf(ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, Color.BLACK, 0.35)))
        g.tint.fill(sheet())
        g.gloss.color = ArtCanvas.white(0.10)
        g.gloss.fill(sheet())
        weave(g, 0.20, 5L)
        for (row in 0 until 9) {
            for (col in 0..4) {
                val x = 0.14 + (col + (row % 2) * 0.5) * 0.18
                if (x > 0.88) continue
                val lily = lily(x, 0.42 + row * 0.125, 0.034)
                g.tint.color = ArtCanvas.fade(ArtCanvas.B, 0.72)
                g.tint.fill(lily)
                g.gloss.color = ArtCanvas.white(0.7)
                g.gloss.fill(lily)
            }
        }
        val disc = Ellipse2D.Double(0.24, 0.52, 0.52, 0.52)
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, Color.BLACK, 0.20)
        g.tint.fill(disc)
        g.stroke(g.tint, disc, 0.018, ArtCanvas.B)
        g.stroke(g.gloss, disc, 0.018, ArtCanvas.white(0.9))
        crown(g, 0.5, 0.79, 0.165)
        fur(g)
    }

    private fun fur(g: ArtCanvas) {
        val edge = Area(sheet())
        edge.subtract(Area(Rectangle2D.Double(0.085, 0.215, 0.83, TALL - 0.215 - 0.105)))
        g.tint.color = ArtCanvas.C
        g.tint.fill(edge)
        val rnd = Random(11L)
        g.clip(edge)
        for (i in 0 until 900) {
            val x = rnd.nextDouble()
            val y = rnd.nextDouble() * TALL
            g.stroke(g.relief, Line2D.Double(x, y, x + 0.012 * (rnd.nextDouble() - 0.5), y + 0.022), 0.004, if (i % 2 == 0) ArtCanvas.black(0.16) else ArtCanvas.white(0.10))
        }
        val spots = ArrayList<DoubleArray>()
        for (k in 0 until 8) spots.add(doubleArrayOf(0.065 + k * 0.125, 0.060))
        for (k in 0 until 7) spots.add(doubleArrayOf(0.125 + k * 0.125, 0.145))
        for (k in 0 until 11) {
            spots.add(doubleArrayOf(0.042, 0.29 + k * 0.115))
            spots.add(doubleArrayOf(0.958, 0.29 + k * 0.115))
        }
        for (k in 0 until 7) spots.add(doubleArrayOf(0.14 + k * 0.12, TALL - 0.055))
        g.tint.color = Color(26, 22, 24)
        for (s in spots) g.tint.fill(Curves.closed(s[0], s[1] - 0.022, s[0] + 0.009, s[1] + 0.004, s[0] + 0.013, s[1] + 0.026, s[0], s[1] + 0.018, s[0] - 0.013, s[1] + 0.026, s[0] - 0.009, s[1] + 0.004))
        g.clip(null)
        val line = Rectangle2D.Double(0.085, 0.215, 0.83, TALL - 0.215 - 0.105)
        g.stroke(g.tint, line, 0.022, ArtCanvas.B)
        g.stroke(g.gloss, line, 0.022, ArtCanvas.white(0.9))
        g.stroke(g.relief, line, 0.008, ArtCanvas.white(0.35))
    }

    private fun lily(x: Double, y: Double, r: Double): Area {
        val a = Area(Curves.closed(x, y - r, x + r * 0.30, y - r * 0.35, x + r * 0.10, y + r * 0.20, x - r * 0.10, y + r * 0.20, x - r * 0.30, y - r * 0.35))
        for (k in doubleArrayOf(1.0, -1.0)) {
            a.add(Area(Curves.closed(x + k * r * 0.10, y + r * 0.18, x + k * r * 0.42, y - r * 0.50, x + k * r * 0.86, y - r * 0.42, x + k * r * 0.80, y + r * 0.02, x + k * r * 0.52, y - r * 0.06, x + k * r * 0.36, y + r * 0.22)))
        }
        a.add(Area(Rectangle2D.Double(x - r * 0.42, y + r * 0.18, r * 0.84, r * 0.16)))
        a.add(Area(Curves.closed(x - r * 0.12, y + r * 0.32, x + r * 0.12, y + r * 0.32, x + r * 0.26, y + r * 0.72, x, y + r, x - r * 0.26, y + r * 0.72)))
        return a
    }

    private fun crown(g: ArtCanvas, x: Double, y: Double, r: Double) {
        val a = Area(
            Curves.lines(
                x - r, y + r * 0.42, x - r * 1.08, y - r * 0.42, x - r * 0.52, y + r * 0.02, x, y - r * 0.78, x + r * 0.52, y + r * 0.02,
                x + r * 1.08, y - r * 0.42, x + r, y + r * 0.42,
            ),
        )
        for (p in arrayOf(doubleArrayOf(-1.08, -0.52), doubleArrayOf(0.0, -0.90), doubleArrayOf(1.08, -0.52))) {
            a.add(Area(Ellipse2D.Double(x + p[0] * r - r * 0.12, y + p[1] * r - r * 0.12, r * 0.24, r * 0.24)))
        }
        a.add(Area(Rectangle2D.Double(x - r, y + r * 0.52, r * 2, r * 0.24)))
        g.tint.color = ArtCanvas.B
        g.tint.fill(a)
        g.gloss.color = Color.WHITE
        g.gloss.fill(a)
        g.stroke(g.relief, a, 0.010, ArtCanvas.black(0.35))
        for (k in -2..2) {
            val gem = Ellipse2D.Double(x + k * r * 0.40 - 0.016, y + r * 0.64 - 0.014, 0.032, 0.028)
            g.tint.color = if (k % 2 == 0) ArtCanvas.A else ArtCanvas.C
            g.tint.fill(gem)
        }
    }
}
