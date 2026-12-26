/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.max
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class ClassicGlasses : GlassesStyle("classic") {
    private val main = color("color", "Frame", "The color of the thick frame.", 0x101014)
    private val top = color("top", "Lens Top", "The upper color of the lenses.", 0x16211B)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the lenses.", 0x4A6B57)
    private val rivet = color("rivet", "Rivets", "The small metal pieces at the corners.", 0xE8EBF0)
    private val rims = Rims(
        Curves.closed(-0.94, 0.62, -0.55, 0.86, 0.20, 0.90, 0.86, 0.98, 1.06, 0.66, 0.90, -0.30, 0.52, -0.90, -0.10, -1.0, -0.66, -0.80, -0.90, -0.10),
        0.142, 0.121, 0.087,
    )
    private val art = rims.art("classic")

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.14f, -1) {
            rims.ring(s, 0.0150, 0.85, body, 0.12f) { x, y -> 1.0 + 0.45 * max(0.0, y) + 0.25 * max(0.0, x * y) }
            link(s, 0.030, 0.042, 0.010, 0.0125, 0.9, body, 0.12f)
            arms(c, 0.268, 0.070, 0.0105, 1.75, body, body, 0.12f)
        }
        mesh(c, Material.CUSTOM, Finish.METALLIC, 0.0f, -1) {
            for (side in doubleArrayOf(1.0, -1.0)) {
                Solid.ball(s, side * 0.262, 0.076, 0.013, 0.0062, rgb(rivet), 0.6f)
                Solid.ball(s, side * 0.246, 0.079, 0.015, 0.0062, rgb(rivet), 0.6f)
            }
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), -1, 0.94f, 0.0f), 0.008, z = -0.004)
    }
}
