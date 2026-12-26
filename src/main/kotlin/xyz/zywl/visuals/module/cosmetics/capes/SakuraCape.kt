/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.LinearGradientPaint
import java.awt.geom.Ellipse2D
import java.util.Random
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Blossoms
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.render.ColorUtil

internal class SakuraCape : CapeStyle("sakuraCape") {
    private val main = color("color", "Fabric", "The color of the fabric.", 0xFFE9EE)
    private val petals = color("petals", "Blossoms", "The color of the flowers.", 0xF2719A)
    private val bark = color("bark", "Branch", "The color of the branch.", 0x5B3A33)
    private val falling = toggle("falling", "Falling Petals", "Petals blow off the cape.", true)
    override val lining = color("lining", "Lining", "The color of the inside.", 0xE8839F)
    override val art = ArtTexture("sakura cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(petals), rgb(bark)).rim(-1, 0.20f).surface(0.18f, 0.0f, 0.5f)
    }

    override fun shed(c: CosmeticContext) {
        if (falling.get()) loose(c, 2.6, Flakes.Kind.PETAL, 0.075, 3.0, ColorUtil.lerp(rgb(petals), rgb(main), c.rnd().toFloat() * 0.6f), -0.08, 0.20, 0.9, 0.22)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.paint = LinearGradientPaint(0.0f, 0.0f, 0.0f, TALL.toFloat(), floatArrayOf(0.0f, 0.55f, 1.0f), arrayOf(ArtCanvas.A, ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.62)))
        g.tint.fill(sheet())
        weave(g, 0.07, 13L)
        val moon = Ellipse2D.Double(0.40, 0.16, 0.46, 0.46)
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.20)
        g.tint.fill(moon)
        branch(g, 0.050, -0.05, 0.10, 0.10, 0.30, 0.24, 0.44, 0.44, 0.52, 0.66, 0.72, 0.86, 0.90, 0.95)
        branch(g, 0.026, 0.30, 0.24, 0.50, 0.25, 0.70, 0.34, 0.86, 0.30)
        branch(g, 0.024, 0.44, 0.44, 0.34, 0.62, 0.20, 0.76, 0.14, 0.94)
        branch(g, 0.018, 0.52, 0.66, 0.60, 0.92, 0.54, 1.10)
        branch(g, 0.016, 0.72, 0.86, 0.80, 0.72, 0.92, 0.66)
        val rnd = Random(4L)
        for (p in FLOWERS) flower(g, p[0], p[1], p[2], rnd)
        for (i in 0 until 26) {
            val x = 0.06 + 0.88 * rnd.nextDouble()
            val y = 1.02 + 0.52 * rnd.nextDouble()
            Blossoms.leaf(g, x, y, 0.034 + 0.020 * rnd.nextDouble(), rnd.nextDouble() * 6.28, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.35 + 0.5 * rnd.nextDouble()))
        }
        frame(g, 0.022, 0.022, ArtCanvas.B, 0.4)
    }

    private fun branch(g: ArtCanvas, width: Double, vararg p: Double) {
        val n = p.size / 2
        for (k in 0 until 4) {
            val m = n - k * (n - 2) / 4
            if (m < 2) break
            g.stroke(g.tint, Curves.open(*p.copyOf(m * 2)), width * (0.35 + 0.65 * k / 3.0), ArtCanvas.C)
        }
        g.stroke(g.relief, Curves.open(*p), width * 0.22, ArtCanvas.white(0.22))
    }

    private fun flower(g: ArtCanvas, x: Double, y: Double, r: Double, rnd: Random) {
        Blossoms.sakura(g, x, y, r, rnd.nextDouble() * 6.28, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.26 + 0.30 * rnd.nextDouble()), ArtCanvas.B, ArtCanvas.A)
    }

    private companion object {
        val FLOWERS = arrayOf(
            doubleArrayOf(0.12, 0.17, 0.085), doubleArrayOf(0.31, 0.21, 0.105), doubleArrayOf(0.50, 0.22, 0.075), doubleArrayOf(0.70, 0.35, 0.090), doubleArrayOf(0.88, 0.29, 0.080),
            doubleArrayOf(0.43, 0.42, 0.095), doubleArrayOf(0.32, 0.62, 0.080), doubleArrayOf(0.17, 0.78, 0.095), doubleArrayOf(0.13, 0.95, 0.060), doubleArrayOf(0.55, 0.64, 0.100),
            doubleArrayOf(0.72, 0.85, 0.095), doubleArrayOf(0.90, 0.66, 0.075), doubleArrayOf(0.90, 0.95, 0.070), doubleArrayOf(0.58, 0.92, 0.070), doubleArrayOf(0.54, 1.10, 0.060),
        )
    }
}
