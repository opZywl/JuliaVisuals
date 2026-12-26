/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class CinemaGlasses : GlassesStyle("cinema") {
    private val main = color("color", "Cardboard", "The color of the cardboard.", 0xF6F1E7)
    private val left = color("left", "Left Lens", "The lens on the left when others look at you.", 0xFF2233)
    private val right = color("right", "Right Lens", "The lens on the right when others look at you.", 0x00CFFF)
    private val clear = percent("clear", "Clear Lenses", "How much of your eyes shows through.", 0.0, 90.0, 30.0)
    private val rims = Rims(Curves.lines(-1.0, 1.0, 1.0, 1.0, 1.0, -1.0, -1.0, -1.0), 0.143, 0.094, 0.058)
    private val art = rims.art("cinema")

    override val wrap = 0.0

    override fun frame(c: CosmeticContext, s: Front) {
        val card = rgb(main)
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.10f, -1) {
            Solid.box(s, -0.296, 0.056, -0.010, 0.296, 0.096, 0.0, card, 0.0f)
            Solid.box(s, 0.236, -0.056, -0.010, 0.296, 0.056, 0.0, card, 0.0f)
            Solid.box(s, -0.296, -0.056, -0.010, -0.236, 0.056, 0.0, card, 0.0f)
            Solid.box(s, -0.050, -0.030, -0.010, 0.050, 0.056, 0.0, card, 0.0f)
            Solid.box(s, 0.050, -0.092, -0.010, 0.296, -0.056, 0.0, card, 0.0f)
            Solid.box(s, -0.296, -0.092, -0.010, -0.050, -0.056, 0.0, card, 0.0f)
            for (side in intArrayOf(1, -1)) {
                val a = if (side > 0) 0.286 else -0.296
                Solid.box(s, a, 0.010, -0.330, a + 0.010, 0.074, -0.010, card, 0.0f)
                Solid.box(s, a, -0.030, -0.395, a + 0.010, 0.074, -0.330, card, 0.0f)
            }
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        for (side in intArrayOf(1, -1)) {
            val tone = rgb(if (side > 0) right else left)
            rims.pane(s, art, glass(c, tone, ColorUtil.shade(tone, 0.80f), -1, 1.0f - share(clear), 0.0f), 0.0, side, -0.004)
        }
    }
}
