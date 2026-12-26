/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.Color
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class StainedGlassWings : PanelWings("stainedGlass") {
    private val first = color("color", "First Glass", "The warm panes.", 0xE8365B)
    private val second = color("second", "Second Glass", "The cool panes.", 0x2F6BFF)
    private val third = color("third", "Third Glass", "The bright panes.", 0xFFC23A)

    override val reach = 1.12
    override val beat = 0.95
    override val fore = Panel(0.0, -0.26, 1.18, 0.98, 0.0, 0.0, 0.05)
    override val hind = Panel(0.0, -1.00, 1.00, 0.10, 0.0, 0.0, 0.04)
    override val foreArt = ArtTexture("glass fore", 512, 512) { paint(it, WingShapes.fore(), doubleArrayOf(0.03, 0.80), -1.05, 0.10, false) }
    override val hindArt = ArtTexture("glass hind", 512, 512) { paint(it, WingShapes.hind(), doubleArrayOf(0.035, 0.09), 0.02, 1.25, true) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(first), rgb(second), rgb(third)).glow(-1, 0.0f).rim(rgb(third), 0.25f).surface(0.95f, 0.12f, 1.0f)
        look.light = 0.40f + 0.60f * look.light
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass != FxPass.GLOW) return
        halo(c, s, 0.55, 0.35, 1.5, rgb(first), 0.14f)
        halo(c, s, 0.45, -0.40, 1.4, rgb(second), 0.14f)
        halo(c, s, 0.15, 0.0, 0.9, rgb(third), 0.16f)
    }

    private fun paint(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        val rnd = Random(if (back) 21L else 20L)
        g.clip(shape)
        val fans = 7
        val rings = doubleArrayOf(0.0, 0.26, 0.48, 0.70, 0.92, 1.35)
        val bounds = Array(fans + 1) { from - 0.12 + (to - from + 0.24) * it / fans }
        val radius = Array(fans + 1) { f -> DoubleArray(rings.size) { r -> rings[r] * (if (r == 0 || r == rings.size - 1) 1.0 else 0.88 + 0.24 * rnd.nextDouble()) + 0.0 * f } }
        val panes = arrayOf(ArtCanvas.A, ArtCanvas.B, ArtCanvas.C, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.5), ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.5))
        for (f in 0 until fans) {
            for (r in 0 until rings.size - 1) {
                val p = Curves.lines(
                    root[0] + cos(bounds[f]) * radius[f][r], root[1] + sin(bounds[f]) * radius[f][r],
                    root[0] + cos(bounds[f + 1]) * radius[f + 1][r], root[1] + sin(bounds[f + 1]) * radius[f + 1][r],
                    root[0] + cos(bounds[f + 1]) * radius[f + 1][r + 1], root[1] + sin(bounds[f + 1]) * radius[f + 1][r + 1],
                    root[0] + cos(bounds[f]) * radius[f][r + 1], root[1] + sin(bounds[f]) * radius[f][r + 1],
                )
                g.tint.color = panes[(f * 2 + r * 3 + rnd.nextInt(2)) % panes.size]
                g.tint.fill(p)
                val v = 104 + rnd.nextInt(74)
                g.relief.color = Color(v, v, v)
                g.relief.fill(p)
            }
        }
        g.gloss.color = Color.WHITE
        g.gloss.fill(shape)
        for (i in 0 until 60) {
            val x = rnd.nextDouble()
            val y = rnd.nextDouble()
            g.stroke(g.relief, Curves.open(x, y, x + 0.05, y + 0.02, x + 0.12, y - 0.01), 0.012, if (i % 2 == 0) ArtCanvas.white(0.10) else ArtCanvas.black(0.08))
        }
        for (f in 0..fans) lead(g, Line2D.Double(root[0], root[1], root[0] + cos(bounds[f]) * 1.4, root[1] + sin(bounds[f]) * 1.4), 0.020)
        for (r in 1 until rings.size - 1) {
            for (f in 0 until fans) {
                lead(
                    g,
                    Line2D.Double(
                        root[0] + cos(bounds[f]) * radius[f][r], root[1] + sin(bounds[f]) * radius[f][r],
                        root[0] + cos(bounds[f + 1]) * radius[f + 1][r], root[1] + sin(bounds[f + 1]) * radius[f + 1][r],
                    ),
                    0.020,
                )
            }
        }
        lead(g, shape, 0.052)
        g.clip(null)
    }

    private fun lead(g: ArtCanvas, shape: java.awt.Shape, w: Double) {
        g.stroke(g.tint, shape, w, Color(28, 28, 34))
        g.stroke(g.relief, shape, w, Color(118, 118, 118))
        g.stroke(g.relief, shape, w * 0.35, Color(205, 205, 205))
    }
}
