/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class CheckerCape : CapeStyle("checkerCape") {
    private val main = color("color", "First Squares", "The color of the dark squares.", 0x14151A)
    private val second = color("second", "Second Squares", "The color of the light squares.", 0xF4F5F8)
    private val stripe = color("stripe", "Stripe", "The stripes on the sides.", 0xE3263A)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x8E1524)
    override val art = ArtTexture("checker cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(second), rgb(stripe)).rim(-1, 0.18f).surface(0.45f, 0.0f, 0.3f)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        g.gloss.color = ArtCanvas.white(0.5)
        g.gloss.fill(sheet())
        val cell = 0.80 / 6.0
        for (r in 0 until 13) {
            for (k in 0 until 6) {
                if ((r + k) % 2 == 0) continue
                g.tint.color = ArtCanvas.B
                g.tint.fill(Rectangle2D.Double(0.10 + k * cell, r * cell, cell, cell))
            }
        }
        weave(g, 0.10, 21L)
        for (x in doubleArrayOf(0.0, 0.90)) {
            g.tint.color = ArtCanvas.C
            g.tint.fill(Rectangle2D.Double(x, 0.0, 0.10, TALL))
        }
        for (x in doubleArrayOf(0.10, 0.90)) {
            g.stroke(g.tint, Line2D.Double(x, 0.0, x, TALL), 0.014, ArtCanvas.B)
            g.stroke(g.relief, Line2D.Double(x, 0.0, x, TALL), 0.005, ArtCanvas.black(0.4))
        }
    }
}
