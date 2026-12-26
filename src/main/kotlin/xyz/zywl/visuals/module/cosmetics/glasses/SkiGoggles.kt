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

internal class SkiGoggles : GlassesStyle("ski") {
    private val main = color("color", "Frame", "The color of the frame.", 0xF3F5FA)
    private val top = color("top", "Lens Top", "The upper color of the mirror.", 0xFF7A2F)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the mirror.", 0x7A2BFF)
    private val strap = color("strap", "Strap", "The color of the strap.", 0x1B1E2A)
    private val mirror = percent("mirror", "Mirror", "How strong the rainbow mirror is.", 0.0, 100.0, 65.0)
    private val rims = Rims(
        Curves.closed(
            -1.0, 0.10, -0.95, 0.66, -0.55, 0.95, 0.0, 0.99, 0.55, 0.95, 0.95, 0.66, 1.0, 0.10, 0.90, -0.60, 0.55, -0.98, 0.24, -0.84,
            0.0, -0.50, -0.24, -0.84, -0.55, -0.98, -0.90, -0.60,
        ),
        0.0, 0.282, 0.128, n = 64,
    )
    private val art = rims.art("ski")

    override val wrap = 0.42
    override val stand = 0.334

    override fun frame(c: CosmeticContext, s: Front) {
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.15f, -1) {
            rims.ring(s, 0.0230, 0.9, ColorUtil.shade(rgb(strap), 1.0f), 0.0f, -0.024)
            strap(c, 0.0, 0.046, 0.272, rgb(strap), rgb(top))
        }
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.35f, -1) {
            rims.ring(s, 0.0185, 0.9, rgb(main), 0.30f)
            for (side in doubleArrayOf(1.0, -1.0)) Solid.box(s, side * 0.290 - 0.014, -0.040, -0.030, side * 0.290 + 0.014, 0.046, 0.016, rgb(main), 0.2f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), -1, 0.98f, share(mirror)), 0.020)
    }
}
