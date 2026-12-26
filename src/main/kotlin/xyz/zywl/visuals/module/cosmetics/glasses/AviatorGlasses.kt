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
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class AviatorGlasses : GlassesStyle("aviator") {
    private val material = made(Material.GOLD, "What the thin frame is made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xD9B25F)
    private val top = color("top", "Lens Top", "The upper color of the lenses.", 0x2B1A10)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the lenses.", 0xC98B4E)
    private val shine = color("shine", "Reflection", "The light that crosses the glass.", 0xFFF3DC)
    private val rims = Rims(
        Curves.closed(-0.93, 0.68, -0.30, 0.93, 0.45, 0.93, 0.95, 0.66, 1.02, 0.08, 0.80, -0.52, 0.30, -0.96, -0.26, -0.94, -0.70, -0.50, -0.97, 0.12),
        0.137, 0.121, 0.112,
    )
    private val art = rims.art("aviator")

    override fun frame(c: CosmeticContext, s: Front) {
        val metal = metal(material, main)
        mesh(c, material.get(), Finish.METALLIC, 0.25f, rgb(shine)) {
            rims.ring(s, 0.0062, 1.0, metal, 0.5f)
            link(s, 0.078, 0.101, 0.006, 0.0052, 1.0, metal, 0.5f)
            link(s, 0.022, 0.040, 0.012, 0.0052, 1.0, metal, 0.5f)
            for (side in doubleArrayOf(1.0, -1.0)) Solid.ball(s, side * 0.033, -0.040, -0.020, 0.0085, metal, 0.3f)
            arms(c, 0.256, 0.066, 0.0052, 1.0, metal, metal, 0.4f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), rgb(shine), 0.90f, 0.10f), 0.012)
    }
}
