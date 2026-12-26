/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class WavesCape : CapeStyle("wavesCape") {
    private val sea = color("color", "Sea", "The color of the waves.", 0x1B4B8F)
    private val foam = color("foam", "Paper", "The sky and the foam.", 0xF6F0E1)
    private val sun = color("sun", "Sun", "The color of the sun.", 0xE5452F)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x0F2A55)
    override val art = ArtTexture("waves cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(sea), rgb(foam), rgb(sun)).rim(rgb(foam), 0.12f).surface(0.18f, 0.0f, 0.4f)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.B
        g.tint.fill(sheet())
        weave(g, 0.08, 17L)
        g.tint.color = ArtCanvas.C
        g.tint.fill(Ellipse2D.Double(0.23, 0.22, 0.54, 0.54))
        for (k in 0 until 4) {
            val y = 0.40 + k * 0.105
            g.stroke(g.tint, Line2D.Double(0.10 + 0.09 * k, y, 0.42 + 0.16 * (k % 2), y), 0.016, ArtCanvas.B)
            g.stroke(g.tint, Line2D.Double(0.58 - 0.10 * (k % 2), y + 0.035, 0.95 - 0.07 * k, y + 0.035), 0.012, ArtCanvas.B)
        }
        val r = 0.125
        for (row in 0 until 18) {
            for (col in -1..4) {
                val x = (col + (row % 2) * 0.5) * r * 2.0
                val y = 0.86 + row * r * 0.52 + 0.05 * sin(x * 5.0)
                val shade = 0.10 * hash(row, col).coerceIn(0.0, 1.0)
                for (k in 0 until 5) {
                    val q = r * (1.02 - 0.20 * k)
                    g.tint.color = if (k % 2 == 0) ArtCanvas.B else ArtCanvas.mix(ArtCanvas.A, if (k == 1) Color.BLACK else ArtCanvas.B, if (k == 1) shade else 0.18 + shade)
                    g.tint.fill(Ellipse2D.Double(x - q, y - q, q * 2, q * 2))
                    if (k == 0) continue
                    val i = q - 0.009
                    g.tint.color = ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, if (k % 2 == 0) 0.30 else 0.06)
                    g.tint.fill(Ellipse2D.Double(x - i, y - i, i * 2, i * 2))
                }
            }
        }
        frame(g, 0.020, 0.024, ArtCanvas.A, 0.3)
    }
}
