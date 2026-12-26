/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.Rectangle2D
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class CapybaraCape : CapeStyle("capybaraCape") {
    private val main = color("color", "Capybara", "The color of the capybara.", 0xF07A3C)
    private val dark = color("dark", "Glasses", "The glasses and the outline.", 0x15130F)
    private val sky = color("sky", "Background", "The color behind it.", 0xD97757)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x3A1C12)
    override val art = ArtTexture("capybara cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(dark), rgb(sky)).rim(rgb(sky), 0.20f).surface(0.20f, 0.0f, 0.4f)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.C
        g.tint.fill(sheet())
        weave(g, 0.08, 3L)
        val cell = 1.0 / 24.0
        cloud(g, -2, 7, cell)
        cloud(g, 16, 3, cell)
        cloud(g, 17, 32, cell)
        cloud(g, -3, 35, cell)
        for (p in arrayOf(intArrayOf(4, 3), intArrayOf(11, 5), intArrayOf(20, 9), intArrayOf(3, 12), intArrayOf(21, 30), intArrayOf(10, 34), intArrayOf(4, 31))) star(g, p[0], p[1], cell)
        for (r in ART.indices) {
            for (k in ART[r].indices) {
                val color = when (ART[r][k]) {
                    '#', 'g', 'n' -> ArtCanvas.B
                    'o' -> ArtCanvas.A
                    's' -> ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.30)
                    else -> null
                } ?: continue
                g.tint.color = color
                val box = Rectangle2D.Double((k + 1) * cell, (r + 9.4) * cell, cell * 1.02, cell * 1.02)
                g.tint.fill(box)
                if (ART[r][k] == 's') {
                    g.relief.color = ArtCanvas.white(0.22)
                    g.relief.fill(box)
                }
                if (ART[r][k] == 'g') {
                    g.gloss.color = Color.WHITE
                    g.gloss.fill(box)
                }
            }
        }
        for (k in 0 until 4) {
            val box = Rectangle2D.Double((5.6 + k * 0.8) * cell, (18.4 + k * 0.5) * cell, cell * 0.8, cell * 0.5)
            if (k > 1) continue
            g.relief.color = ArtCanvas.white(0.9)
            g.tint.color = ArtCanvas.mix(ArtCanvas.B, ArtCanvas.C, 0.55)
            g.tint.fill(box)
        }
        frame(g, 0.022, 0.030, ArtCanvas.B, 0.2)
    }

    private fun cloud(g: ArtCanvas, x: Int, y: Int, cell: Double) {
        g.relief.color = ArtCanvas.black(0.14)
        for ((r, row) in arrayOf(intArrayOf(3, 4), intArrayOf(1, 7), intArrayOf(0, 9)).withIndex()) {
            g.relief.fill(Rectangle2D.Double((x + row[0]) * cell, (y + r) * cell, row[1] * cell, cell * 1.01))
        }
    }

    private fun star(g: ArtCanvas, x: Int, y: Int, cell: Double) {
        g.relief.color = ArtCanvas.white(0.45)
        val u = cell * 0.36
        g.relief.fill(Rectangle2D.Double(x * cell, y * cell + u, u * 3, u))
        g.relief.fill(Rectangle2D.Double(x * cell + u, y * cell, u, u * 3))
    }

    private companion object {
        val ART = arrayOf(
            "..#####........#####..",
            "..#ooo#........#ooo#..",
            "..#ooo##########ooo#..",
            "..##o##oooooooo##o##..",
            "...#oooooooooooooo#...",
            "..#oooooooooooooooo#..",
            "..#oooooooooooooooo#..",
            "..#oooooooooooooooo#..",
            "..gggggggggggggggggg..",
            "..#gggggggooggggggg#..",
            "..#ogggggoooogggggo#..",
            ".##oogggoooooogggoo##.",
            ".#oooooossssssoooooo#.",
            "#oooooossssssssoooooo#",
            "#oooooosnssssnsoooooo#",
            "#oooooossssssssoooooo#",
            "#ooooooossnnssooooooo#",
            "#oooooooossssoooooooo#",
            "#oooooooooooooooooooo#",
            "#oooooooooooooooooooo#",
            "#oooooooooooooooooooo#",
            "#ooo#oooooooooooo#ooo#",
            "#ooo#oooooooooooo#ooo#",
            "######################",
        )
    }
}
