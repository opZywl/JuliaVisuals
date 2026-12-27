/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class RippleOutline : OutlineStyle("ripple", Body(0.012, 0.24, 0.55, 35.0)) {
    private val main = color("color", "Waves", "The color of the waves.", 0x9FF3FF)
    private val second = color("second", "Water", "The color of the line and between the waves.", 0x4F8BFF)
    private val rings = percent("rings", "Rings", "How close together the waves run.", 50.0, 250.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(2.4f * share(rings), 1.15f)
    }
}
