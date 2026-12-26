/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Random
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class AuroraCape : CapeStyle("auroraCape") {
    private val main = color("color", "Lower Light", "The color of the lower part of the lights.", 0x3DFFB0)
    private val second = color("second", "Upper Light", "The color of the upper part of the lights.", 0x8C5BFF)
    private val land = color("land", "Mountains", "The color of the mountains.", 0x0A1120)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x0B1A2E)
    override val art = ArtTexture("aurora cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(second), rgb(land)).glow(-1, c.glow).effect(ArtLook.AURORA, 1.0f, 1.0f)
    }

    override fun over(c: CosmeticContext, pass: FxPass) {
        if (pass != FxPass.GLOW) return
        val o = CapeCloth.ROWS / 3 * CapeCloth.COLUMNS + CapeCloth.COLUMNS / 2
        Vfx.sprite(Textures.GLOW, c.cloth.x[o], c.cloth.y[o], c.cloth.z[o] + 0.05, 1.3 * c.size, 0.0f, tinted(rgb(main), 0.09f * c.glow))
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        val rnd = Random(47L)
        for (layer in 0 until 3) {
            val base = 1.02 + 0.15 * layer
            val high = 0.24 - 0.05 * layer
            val p = Path2D.Double()
            p.moveTo(-0.05, TALL + 0.1)
            var x = -0.05
            var up = false
            while (x < 1.06) {
                p.lineTo(x, base - (if (up) high * (0.55 + 0.45 * rnd.nextDouble()) else high * 0.20 * rnd.nextDouble()))
                x += 0.07 + 0.08 * rnd.nextDouble()
                up = !up
            }
            p.lineTo(1.06, TALL + 0.1)
            p.closePath()
            g.tint.color = ArtCanvas.C
            g.tint.fill(p)
            g.relief.color = Color(196 - layer * 40, 196 - layer * 40, 196 - layer * 40)
            g.relief.fill(p)
        }
        for (i in 0 until 26) {
            val x = -0.02 + i * 0.041 + 0.012 * rnd.nextDouble()
            val h = 0.13 + 0.11 * rnd.nextDouble()
            val y = 1.50
            g.tint.color = ArtCanvas.C
            g.relief.color = Color(62, 62, 62)
            for (k in 0 until 4) {
                val w = 0.014 + 0.012 * k
                val top = y - h + k * h * 0.22
                val tree = Curves.lines(x, top, x + w, top + h * 0.34, x - w, top + h * 0.34)
                g.tint.fill(tree)
                g.relief.fill(tree)
            }
        }
        g.relief.color = Color(62, 62, 62)
        g.relief.fill(Rectangle2D.Double(0.0, 1.48, 1.0, 0.2))
    }
}
