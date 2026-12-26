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
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Random
import kotlin.math.pow
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class SynthwaveCape : CapeStyle("synthwaveCape") {
    private val main = color("color", "Night", "The color of the sky.", 0x2B0F55)
    private val sun = color("sun", "Sun", "The lower color of the sun.", 0xFF3F9A)
    private val sunTop = color("sunTop", "Sun Top", "The upper color of the sun.", 0xFFC94A)
    private val grid = color("grid", "Grid", "The light of the grid.", 0x35E4FF)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x160830)
    override val art = ArtTexture("synthwave cape", 640, 1024) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(sun), rgb(sunTop)).glow(rgb(grid), 1.10f * c.glow).effect(ArtLook.PULSE, 0.9f, 2.6f).rim(rgb(sun), 0.25f).surface(0.10f, 0.0f, 0.2f)
    }

    private fun paint(g: ArtCanvas) {
        val line = 0.98
        g.tint.paint = LinearGradientPaint(0.0f, 0.0f, 0.0f, line.toFloat(), floatArrayOf(0.0f, 0.55f, 1.0f), arrayOf(ArtCanvas.mix(ArtCanvas.A, Color.BLACK, 0.45), ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.70)))
        g.tint.fill(sheet())
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, Color.BLACK, 0.62)
        g.tint.fill(Rectangle2D.Double(0.0, line, 1.0, TALL - line))
        val rnd = Random(53L)
        for (i in 0 until 70) {
            val r = 0.0015 + 0.0025 * rnd.nextDouble()
            val x = rnd.nextDouble()
            val y = rnd.nextDouble() * 0.55
            g.relief.color = Color.WHITE
            g.tint.color = ArtCanvas.C
            g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        }
        val disc = Area(Ellipse2D.Double(0.18, 0.30, 0.64, 0.64))
        for (k in 0 until 7) disc.subtract(Area(Rectangle2D.Double(0.0, 0.615 + k * 0.050, 1.0, 0.007 + 0.0040 * k)))
        disc.intersect(Area(Rectangle2D.Double(0.0, 0.0, 1.0, line)))
        g.tint.paint = LinearGradientPaint(0.0f, 0.30f, 0.0f, 0.94f, floatArrayOf(0.0f, 1.0f), arrayOf(ArtCanvas.C, ArtCanvas.B))
        g.tint.fill(disc)
        g.relief.color = Color(168, 168, 168)
        g.relief.fill(disc)
        val hills = Path2D.Double()
        hills.moveTo(-0.02, line)
        for (p in HILLS) hills.lineTo(p[0], line - p[1])
        hills.lineTo(1.02, line)
        hills.closePath()
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, Color.BLACK, 0.72)
        g.tint.fill(hills)
        g.relief.color = Color(128, 128, 128)
        g.relief.fill(hills)
        g.stroke(g.glow, hills, 0.005, ArtCanvas.white(0.8))
        g.stroke(g.glow, Line2D.Double(0.0, line, 1.0, line), 0.008, Color.WHITE)
        for (k in 1 until 12) {
            val y = line + (TALL - line) * (k / 11.0).pow(1.75)
            g.stroke(g.glow, Line2D.Double(0.0, y, 1.0, y), 0.0035 + 0.0035 * k / 11.0, Color.WHITE)
        }
        for (k in -14..14) g.stroke(g.glow, Line2D.Double(0.5 + k * 0.055, line, 0.5 + k * 0.215, TALL), 0.0055, Color.WHITE)
        g.bloomGlow(0.012, 0.60f)
    }

    private companion object {
        val HILLS = arrayOf(
            doubleArrayOf(0.0, 0.10), doubleArrayOf(0.09, 0.17), doubleArrayOf(0.16, 0.08), doubleArrayOf(0.24, 0.12), doubleArrayOf(0.33, 0.02),
            doubleArrayOf(0.66, 0.02), doubleArrayOf(0.75, 0.10), doubleArrayOf(0.82, 0.06), doubleArrayOf(0.92, 0.19), doubleArrayOf(1.02, 0.09),
        )
    }
}
