/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.RadialGradientPaint
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class LunaMothWings : PanelWings("lunaMoth") {
    private val main = color("color", "Wings", "The soft color of the wings.", 0xBDF2C4)
    private val edge = color("edge", "Edge", "The line along the front edge.", 0xA33F7C)
    private val moon = color("moon", "Moon Spots", "The moons on each wing and their light.", 0xFFF1A6)

    override val reach = 1.10
    override val beat = 1.0
    override val pace = 0.85
    override val fore = Panel(0.0, -0.24, 1.18, 0.94, 0.0, 0.0, 0.05)
    override val openHind = 0.20
    override val hind = Panel(0.0, -1.30, 0.96, 0.09, 0.0, 0.0, 0.04)
    override val foreArt = ArtTexture("luna fore", 512, 512) { paint(it, WingShapes.lunaFore(), false) }
    override val hindArt = ArtTexture("luna hind", 512, 768) { paint(it, stretch(WingShapes.luna(), it.tall), true) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(edge), rgb(moon)).glow(rgb(moon), 0.75f * c.glow).rim(rgb(moon), 0.35f * c.glow).surface(0.28f, 0.10f, 0.75f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass == FxPass.GLOW) halo(c, s, 0.45, 0.05, 2.3, rgb(main), 0.13f)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 1.8, Flakes.Kind.GLOW, 0.2, 1.0, -1.2, 0.5, 0.085, 2.2, rgb(moon), -0.05, 0.02, 0.4, 0.10, 0.05) }
    }

    private fun stretch(p: Path2D.Double, tall: Double): Path2D.Double {
        p.transform(AffineTransform.getScaleInstance(1.0, tall))
        return p
    }

    private fun paint(g: ArtCanvas, shape: Path2D.Double, back: Boolean) {
        g.tint.color = ArtCanvas.A
        g.tint.fill(shape)
        g.gloss.color = ArtCanvas.white(0.5)
        g.gloss.fill(shape)
        g.clip(shape)
        val root = if (back) doubleArrayOf(0.03, 0.07) else doubleArrayOf(0.03, 0.80)
        g.tint.paint = RadialGradientPaint(root[0].toFloat(), root[1].toFloat(), 0.55f, floatArrayOf(0.0f, 1.0f), arrayOf(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.75), ArtCanvas.fade(ArtCanvas.A, 0.0)))
        g.tint.fill(shape)
        for (v in WingShapes.veins(root, if (back) 0.10 else -0.98, if (back) 1.42 else 0.06, if (back) 7 else 7, 1.7, if (back) -0.05 else 0.08)) {
            g.stroke(g.tint, v, 0.008, ArtCanvas.fade(ArtCanvas.C, 0.75))
            g.stroke(g.relief, v, 0.020, ArtCanvas.black(0.10))
        }
        if (!back) {
            val front = Curves.open(0.030, 0.800, 0.110, 0.620, 0.260, 0.420, 0.470, 0.270, 0.700, 0.200, 0.880, 0.190, 0.975, 0.230)
            g.stroke(g.tint, front, 0.070, ArtCanvas.B)
            g.stroke(g.tint, front, 0.026, ArtCanvas.mix(ArtCanvas.B, ArtCanvas.C, 0.55))
            moon(g, 0.52, 0.47, 0.062)
        } else {
            moon(g, 0.36, 0.33, 0.066)
        }
        g.stroke(g.tint, shape, 0.022, ArtCanvas.fade(ArtCanvas.C, 0.85))
        g.clip(null)
        g.shadeEdges(0.02, 0.22f)
    }

    private fun moon(g: ArtCanvas, x: Double, y: Double, r: Double) {
        g.tint.color = ArtCanvas.B
        g.tint.fill(Ellipse2D.Double(x - r * 1.18, y - r * 1.18, r * 2.36, r * 2.36))
        g.tint.color = ArtCanvas.C
        g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        g.glow.color = ArtCanvas.white(0.9)
        g.glow.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.35)
        g.tint.fill(Ellipse2D.Double(x - r * 0.35, y - r * 0.75, r * 1.2, r * 1.5))
        g.glow.color = ArtCanvas.black(0.9)
        g.glow.fill(Ellipse2D.Double(x - r * 0.35, y - r * 0.75, r * 1.2, r * 1.5))
    }
}
