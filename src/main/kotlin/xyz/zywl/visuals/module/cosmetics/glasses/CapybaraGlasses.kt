/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import java.awt.Color
import java.awt.geom.Rectangle2D
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class CapybaraGlasses : GlassesStyle("capybara") {
    private val main = color("color", "Frame", "The color of the pixels.", 0x08080C)
    private val lens = color("lens", "Lenses", "The color of the dark glass.", 0x14151C)
    private val shine = color("shine", "Reflection", "The light that crosses the glass.", 0xFFFFFF)

    override val wrap = 0.0
    override val stand = 0.322
    private val art = ArtTexture("capybara lens", 512, 256) { paint(it) }

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.12f, -1) {
            Solid.sprite(s, ART, mapOf('a' to body), -WIDE * 0.5, TOP, CELL, -0.032, 0.0, 0.05f, ROW)
            for (side in intArrayOf(1, -1)) {
                val a = if (side > 0) 0.284 else -0.300
                val b = if (side > 0) 0.300 else -0.284
                Solid.box(s, a, TOP - ROW, -0.345, b, TOP, -0.030, body, 0.05f)
                Solid.box(s, a, TOP - ROW * 2.0, -0.395, b, TOP, -0.345, body, 0.05f)
            }
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        val dark = rgb(lens)
        if (!ArtBatch.begin(art, glass(c, ColorUtil.brighten(dark, 0.06f), dark, rgb(shine), 1.0f, 0.0f))) return
        val low = TOP - WIDE * 0.5
        s.map(-WIDE * 0.5, low, 0.0012, 0.0, 0.0, 1.0)
        val a = ArtBatch.vertex(s, 0.0, 1.0, -1)
        s.map(WIDE * 0.5, low, 0.0012, 0.0, 0.0, 1.0)
        val b = ArtBatch.vertex(s, 1.0, 1.0, -1)
        s.map(WIDE * 0.5, TOP, 0.0012, 0.0, 0.0, 1.0)
        val d = ArtBatch.vertex(s, 1.0, 0.0, -1)
        s.map(-WIDE * 0.5, TOP, 0.0012, 0.0, 0.0, 1.0)
        ArtBatch.quad(a, b, d, ArtBatch.vertex(s, 0.0, 0.0, -1))
        ArtBatch.end()
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.A
        g.gloss.color = Color.WHITE
        for (r in ART.indices) {
            for (k in ART[r].indices) {
                if (ART[r][k] != 'a') continue
                val cell = Rectangle2D.Double(k * CELL / WIDE, r * ROW / WIDE, CELL / WIDE, ROW / WIDE)
                g.tint.fill(cell)
                g.gloss.fill(cell)
            }
        }
    }

    private companion object {
        const val WIDE = 0.6
        const val CELL = WIDE / 18.0
        const val ROW = 0.039
        const val TOP = 0.080
        val ART = arrayOf(
            "aaaaaaaaaaaaaaaaaa",
            ".aaaaaaa..aaaaaaa.",
            "..aaaaa....aaaaa..",
            "...aaa......aaa...",
        )
    }
}
