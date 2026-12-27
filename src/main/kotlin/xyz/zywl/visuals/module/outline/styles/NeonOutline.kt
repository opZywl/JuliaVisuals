/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class NeonOutline : OutlineStyle("neon", Body(0.015, 0.34, 0.62, 0.0)) {
    private val main = color("color", "Tube", "The color of the light.", 0xFF5FA8)
    private val second = color("second", "Second Color", "The color it drifts to along the edges.", 0x9B5CFF)
    private val flicker = percent("flicker", "Flicker", "How much a tube blinks now and then, like an old sign.", 0.0, 100.0, 0.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(share(flicker))
    }
}
