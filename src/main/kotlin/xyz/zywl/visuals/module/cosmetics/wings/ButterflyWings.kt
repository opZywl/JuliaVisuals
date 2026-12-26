/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.Color
import java.awt.RadialGradientPaint
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import kotlin.math.pow
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.render.ColorUtil

internal class ButterflyWings(key: String, private val pattern: Pattern, main: Int, border: Int, spots: Int) : PanelWings(key) {
    enum class Pattern { MONARCH, MORPHO, SWALLOWTAIL }

    private val main = color("color", "Wings", "The main color of the wings.", main)
    private val border = color("border", "Border", "The edge and the veins.", border)
    private val spots = color("spots", "Spots", "The spots along the edge.", spots)
    private val dust = toggle("dust", "Wing Dust", "Fine glittering dust falls from the wings.", true)

    override val reach = 1.10
    override val fore = Panel(0.0, -0.26, 1.22, 0.96, 0.0, 0.0, 0.05)
    override val hind = if (pattern == Pattern.SWALLOWTAIL) Panel(0.0, -1.12, 1.06, 0.10, 0.0, 0.0, 0.04) else Panel(0.0, -0.92, 0.98, 0.10, 0.0, 0.0, 0.04)
    override val foreArt = ArtTexture("$key fore", 512, 512) { paint(it, WingShapes.fore(), doubleArrayOf(0.03, 0.80), -1.05, 0.10, false) }
    override val hindArt = ArtTexture("$key hind", 512, 512) {
        paint(it, if (pattern == Pattern.SWALLOWTAIL) WingShapes.tailed() else WingShapes.hind(), doubleArrayOf(0.035, 0.09), -0.02, 1.30, true)
    }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(border), rgb(spots)).rim(rgb(main), 0.20f)
        if (pattern == Pattern.MORPHO) look.surface(0.95f, 0.55f, 0.35f).glow(rgb(main), 0.40f * c.glow) else look.surface(0.35f, 0.06f, 0.70f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass == FxPass.GLOW && pattern == Pattern.MORPHO) halo(c, s, 0.5, 0.15, 2.2, rgb(main), 0.14f)
    }

    override fun shed(c: CosmeticContext) {
        if (!dust.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 2.6, Flakes.Kind.SPARK, 0.2, 1.1, -0.6, 0.6, 0.030, 1.7, ColorUtil.brighten(rgb(main), 0.4f), -0.10, 0.05, 0.6, 0.05, 0.06) }
    }

    private fun paint(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        g.tint.color = ArtCanvas.B
        g.tint.fill(shape)
        g.gloss.color = ArtCanvas.white(0.35)
        g.gloss.fill(shape)
        g.clip(shape)
        when (pattern) {
            Pattern.MONARCH -> monarch(g, shape, root, from, to, back)
            Pattern.MORPHO -> morpho(g, shape, root, from, to, back)
            Pattern.SWALLOWTAIL -> swallowtail(g, shape, root, from, to, back)
        }
        g.clip(null)
        g.shadeEdges(0.012, 0.35f)
    }

    private fun inner(shape: Path2D.Double, inset: Double, back: Boolean): Path2D.Double =
        Curves.closed(*WingShapes.along(shape, 40, inset, if (back) 0.36 else 0.42, if (back) 0.34 else 0.58))

    private fun monarch(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        val field = inner(shape, 0.115, back)
        g.tint.paint = RadialGradientPaint(root[0].toFloat(), root[1].toFloat(), 1.05f, floatArrayOf(0.0f, 0.55f, 1.0f), arrayOf(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.28), ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.16)))
        g.tint.fill(field)
        if (!back) {
            g.tint.color = ArtCanvas.B
            g.tint.fill(Curves.closed(0.70, 0.02, 0.62, 0.20, 0.72, 0.36, 0.90, 0.42, 1.02, 0.30, 1.0, 0.0))
        }
        for (v in WingShapes.veins(root, from, to, if (back) 8 else 7, 1.3, if (back) -0.10 else 0.08)) g.stroke(g.tint, v, 0.020, ArtCanvas.B)
        g.stroke(g.tint, field, 0.018, ArtCanvas.B)
        val cell = if (back) Curves.closed(0.05, 0.10, 0.28, 0.12, 0.42, 0.24, 0.36, 0.38, 0.20, 0.34) else Curves.closed(0.05, 0.80, 0.24, 0.52, 0.46, 0.38, 0.52, 0.50, 0.34, 0.70)
        g.stroke(g.tint, cell, 0.020, ArtCanvas.B)
        dots(g, shape, back, 34, 0.034, 0.0125)
        dots(g, shape, back, 26, 0.076, 0.0165)
        if (!back) for (d in arrayOf(doubleArrayOf(0.74, 0.17, 0.030), doubleArrayOf(0.83, 0.22, 0.026), doubleArrayOf(0.80, 0.31, 0.022), doubleArrayOf(0.70, 0.27, 0.020))) spot(g, d[0], d[1], d[2])
    }

    private fun morpho(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        for (k in 0 until 7) {
            val field = inner(shape, 0.055 + 0.020 * k, back)
            g.tint.color = ArtCanvas.fade(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.55 - 0.09 * k), 0.5)
            g.tint.fill(field)
        }
        val field = inner(shape, 0.17, back)
        g.gloss.color = ArtCanvas.white(1.0)
        g.gloss.fill(inner(shape, 0.07, back))
        g.tint.paint = RadialGradientPaint(root[0].toFloat(), root[1].toFloat(), 0.95f, floatArrayOf(0.0f, 0.4f, 1.0f), arrayOf(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.45), ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.12), ArtCanvas.A))
        g.tint.fill(field)
        g.glow.paint = RadialGradientPaint(root[0].toFloat(), root[1].toFloat(), 0.95f, floatArrayOf(0.0f, 1.0f), arrayOf(ArtCanvas.white(0.75), ArtCanvas.white(0.10)))
        g.glow.fill(field)
        for (v in WingShapes.veins(root, from, to, if (back) 9 else 8, 1.3, if (back) -0.10 else 0.08)) {
            g.stroke(g.tint, v, 0.007, ArtCanvas.fade(ArtCanvas.B, 0.85))
            g.stroke(g.relief, v, 0.018, ArtCanvas.black(0.12))
        }
        dots(g, shape, back, 24, 0.034, 0.0115)
    }

    private fun swallowtail(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        val field = inner(shape, if (back) 0.10 else 0.105, back)
        g.tint.color = ArtCanvas.A
        g.tint.fill(field)
        if (back) {
            for (v in WingShapes.veins(root, from + 0.05, to - 0.15, 5, 1.2, -0.06)) g.stroke(g.tint, v, 0.010, ArtCanvas.B)
            g.stroke(g.tint, Curves.open(0.04, 0.14, 0.20, 0.34, 0.34, 0.52, 0.46, 0.62), 0.050, ArtCanvas.B)
            for (d in arrayOf(doubleArrayOf(0.80, 0.33), doubleArrayOf(0.735, 0.43), doubleArrayOf(0.655, 0.515), doubleArrayOf(0.56, 0.575))) {
                val e = Ellipse2D.Double(d[0] - 0.040, d[1] - 0.030, 0.080, 0.060)
                g.tint.color = ArtCanvas.C
                g.tint.fill(e)
                g.glow.color = ArtCanvas.white(0.25)
                g.glow.fill(e)
            }
        } else {
            for (i in 0 until 5) {
                val t = 0.20 + 0.155 * i
                val x = 0.03 + 0.90 * t
                val y = 0.80 - 0.74 * t.pow(0.80)
                g.stroke(g.tint, Curves.open(x - 0.04, y - 0.06, x + 0.05, y + 0.12, x + 0.07, y + (0.30 - 0.035 * i)), 0.060 - 0.006 * i, ArtCanvas.B)
            }
            for (v in WingShapes.veins(root, from, to, 6, 1.3, 0.06)) g.stroke(g.tint, v, 0.009, ArtCanvas.B)
        }
        dots(g, shape, back, 26, 0.045, 0.0150, ArtCanvas.A)
    }

    private fun dots(g: ArtCanvas, shape: Path2D.Double, back: Boolean, n: Int, inset: Double, r: Double, color: Color = ArtCanvas.C) {
        val p = WingShapes.along(shape, n, inset, if (back) 0.36 else 0.42, if (back) 0.34 else 0.58)
        for (i in 0 until n) {
            val x = p[i * 2]
            val y = p[i * 2 + 1]
            val outer = if (back) x > 0.46 || y > 0.46 else x > 0.56 && y < 0.88
            if (outer) spot(g, x, y, r, color)
        }
    }

    private fun spot(g: ArtCanvas, x: Double, y: Double, r: Double, color: Color = ArtCanvas.C) {
        g.tint.color = color
        g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
    }
}
