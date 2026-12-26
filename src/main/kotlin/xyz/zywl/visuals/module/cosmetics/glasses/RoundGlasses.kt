/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class RoundGlasses : GlassesStyle("round") {
    private val material = made(Material.SILVER, "What the thin frame is made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xC9CED8)
    private val top = color("top", "Lens Top", "The upper color of the lenses.", 0xFF6B4A)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the lenses.", 0xFFC45E)
    private val clear = percent("clear", "Clear Lenses", "How much of your eyes shows through.", 0.0, 90.0, 30.0)
    private val rims = Rims(Rims.circle(), 0.128, 0.102, 0.102, n = 40)
    private val art = rims.art("round")

    override fun frame(c: CosmeticContext, s: Front) {
        val metal = metal(material, main)
        mesh(c, material.get(), Finish.METALLIC, 0.25f, -1) {
            rims.ring(s, 0.0068, 1.0, metal, 0.5f)
            link(s, 0.034, 0.030, 0.024, 0.0056, 1.0, metal, 0.5f)
            for (side in doubleArrayOf(1.0, -1.0)) Solid.ball(s, side * 0.036, -0.038, -0.020, 0.0080, metal, 0.3f)
            arms(c, 0.230, 0.020, 0.0050, 1.0, metal, metal, 0.4f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), -1, 1.0f - share(clear), 0.12f), 0.010)
    }
}
