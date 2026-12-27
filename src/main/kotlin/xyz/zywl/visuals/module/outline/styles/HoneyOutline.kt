/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class HoneyOutline : OutlineStyle("honey", Body(0.007, 0.16, 0.16, 80.0)) {
    private val main = color("color", "Honey", "The color of the honey.", 0xF6A623)
    private val second = color("second", "Highlight", "The color of the light on it.", 0xFFF0BE)
    private val length = percent("length", "Drips", "How far the drips run down.", 20.0, 170.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(0.56f * share(length))
    }
}
