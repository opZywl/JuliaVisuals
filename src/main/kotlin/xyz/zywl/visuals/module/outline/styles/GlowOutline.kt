/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class GlowOutline : OutlineStyle("glow", Body(0.007, 0.46, 0.56, 0.0)) {
    private val main = color("color", "Glow", "The color of the light.", 0xFFB38A)
    private val second = color("second", "Second Color", "The color it drifts to along the edges.", 0xFF6FB5)
    private val breath = percent("breath", "Breathing", "How much the light rises and falls.", 0.0, 100.0, 35.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(share(breath))
    }
}
