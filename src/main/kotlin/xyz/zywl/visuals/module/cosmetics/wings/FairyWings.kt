/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.Color
import java.awt.RadialGradientPaint
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class FairyWings : PanelWings("fairy") {
    private val main = color("color", "Glass", "The tint of the clear wings.", 0xA8F0FF)
    private val second = color("second", "Second Tint", "The color toward the tips.", 0xFF9BE8)
    private val veins = color("veins", "Veins", "The light running along the veins.", 0xFFFFFF)
    private val dust = toggle("dust", "Fairy Dust", "Glitter falls from the wings.", true)

    override val reach = 1.10
    override val beat = 1.1
    override val pace = 1.7
    override val fore = Panel(0.0, -0.10, 1.00, 1.18, 0.0, 0.0, 0.05)
    override val hind = Panel(0.0, -0.98, 0.94, 0.08, 0.0, 0.0, 0.04)
    override val foreArt = ArtTexture("fairy fore", 512, 512) { paint(it, WingShapes.fairyFore(), doubleArrayOf(0.02, 0.90), -1.20, -0.25, false) }
    override val hindArt = ArtTexture("fairy hind", 512, 512) { paint(it, WingShapes.fairyHind(), doubleArrayOf(0.03, 0.07), 0.12, 0.95, true) }

    override fun uses(pass: FxPass): Boolean = pass != FxPass.SOLID

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(second), rgb(veins)).glow(rgb(veins), 0.75f * c.glow).rim(rgb(second), 0.9f).surface(1.0f, 0.62f, 0.5f)
        look.soft = true
        look.light = 0.45f + 0.55f * look.light
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.TRANSLUCENT) {
            panels(c, s, side)
            return
        }
        halo(c, s, 0.45, 0.25, 2.0, rgb(main), 0.18f)
        halo(c, s, 0.40, -0.45, 1.4, rgb(second), 0.14f)
    }

    override fun shed(c: CosmeticContext) {
        if (!dust.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 6.5, Flakes.Kind.STAR, 0.1, 1.0, -0.8, 0.9, 0.045, 1.7, if (c.rnd() < 0.5) rgb(main) else rgb(second), -0.12, 0.10, 0.4, 0.08, 0.08) }
    }

    private fun paint(g: ArtCanvas, shape: Path2D.Double, root: DoubleArray, from: Double, to: Double, back: Boolean) {
        g.tint.paint = RadialGradientPaint(root[0].toFloat(), root[1].toFloat(), 1.15f, floatArrayOf(0.0f, 0.45f, 1.0f), arrayOf(ArtCanvas.fade(ArtCanvas.A, 0.62), ArtCanvas.fade(ArtCanvas.A, 0.36), ArtCanvas.fade(ArtCanvas.B, 0.62)))
        g.tint.fill(shape)
        g.gloss.color = Color.WHITE
        g.gloss.fill(shape)
        g.clip(shape)
        val rnd = Random(if (back) 7L else 3L)
        val lines = WingShapes.veins(root, from, to, if (back) 6 else 6, 1.35, if (back) -0.14 else 0.16)
        for (v in lines) line(g, v, 0.013)
        for (i in 0 until 26) {
            val a = from + (to - from) * rnd.nextDouble()
            val r = 0.35 + 0.65 * rnd.nextDouble()
            val x = root[0] + cos(a) * r
            val y = root[1] + sin(a) * r
            val b = a + (if (rnd.nextBoolean()) 0.65 else -0.65)
            line(g, Line2D.Double(x, y, x + cos(b) * 0.11, y + sin(b) * 0.11), 0.006)
        }
        line(g, shape, 0.026)
        g.clip(null)
        g.bloomGlow(0.012, 0.7f)
    }

    private fun line(g: ArtCanvas, shape: java.awt.Shape, w: Double) {
        g.stroke(g.tint, shape, w, ArtCanvas.fade(ArtCanvas.C, 0.92))
        g.stroke(g.glow, shape, w, ArtCanvas.white(0.75))
    }
}
