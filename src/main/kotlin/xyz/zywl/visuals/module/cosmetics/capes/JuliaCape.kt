/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.LinearGradientPaint
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import xyz.zywl.visuals.gui.JuliaIconArt
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.render.ColorUtil

internal class JuliaCape : CapeStyle("juliaCape") {
    private val top = color("color", "Peach", "The color at the top of the silk.", 0xFFB48C)
    private val middle = color("middle", "Pink", "The color in the middle.", 0xF24A9C)
    private val bottom = color("bottom", "Violet", "The color at the bottom.", 0x7440F2)
    private val letter = color("letter", "Letter", "The color of the J.", 0xFFFFFF)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x4A1F8F)
    override val art = ArtTexture("julia cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(top), rgb(middle), rgb(bottom)).glow(rgb(letter), 0.95f).effect(ArtLook.SILK, 1.0f, 1.0f).surface(0.55f, 0.0f, 0.4f)
    }

    override fun shed(c: CosmeticContext) {
        loose(c, 1.4, Flakes.Kind.STAR, 0.045, 1.4, ColorUtil.lerp(rgb(top), -1, 0.4f), 0.0, 0.03, 0.4, 0.06, 0.05)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.paint = LinearGradientPaint(0.2f, 0.0f, 0.8f, TALL.toFloat(), floatArrayOf(0.0f, 0.42f, 1.0f), arrayOf(ArtCanvas.A, ArtCanvas.B, ArtCanvas.C))
        g.tint.fill(sheet())
        g.gloss.color = Color.WHITE
        g.gloss.fill(sheet())
        val k = 0.80 / 128.0
        val at = AffineTransform(k, 0.0, 0.0, k, 0.5 - 65.0 * k, 0.76 - 64.0 * k)
        for (d in arrayOf(JuliaIconArt.LOWER, JuliaIconArt.UPPER)) {
            val p = Curves.svg(d)
            p.transform(at)
            val under = Path2D.Double(p)
            under.transform(AffineTransform.getTranslateInstance(0.010, 0.014))
            g.relief.color = ArtCanvas.black(0.30)
            g.relief.fill(under)
            g.glow.color = Color.WHITE
            g.glow.fill(p)
        }
        for (e in arrayOf(doubleArrayOf(34.0, 88.0), doubleArrayOf(72.0, 43.0))) {
            val x = 0.5 + (e[0] - 65.0) * k
            val y = 0.76 + (e[1] - 64.0) * k
            g.glow.color = Color.WHITE
            g.glow.fill(Ellipse2D.Double(x - 0.018, y - 0.018, 0.036, 0.036))
        }
        for (inset in doubleArrayOf(0.030, 0.058)) {
            val r = Rectangle2D.Double(inset, inset * 0.6, 1.0 - inset * 2.0, TALL - inset * 1.6)
            g.stroke(g.glow, r, if (inset < 0.04) 0.012 else 0.004, ArtCanvas.white(if (inset < 0.04) 0.75 else 0.5))
        }
    }
}
