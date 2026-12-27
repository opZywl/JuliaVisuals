/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class CometOutline : OutlineStyle("comet", Body(0.019, 0.34, 0.75, 0.0)) {
    private val main = color("color", "Comet", "The color of the head.", 0xFFD28A)
    private val tail = color("tail", "Tail", "The color of the tail and the resting line.", 0xFF6FA0)
    private val count = count("count", "Comets", "How many comets chase each other.", 1, 4, 2)
    private val length = percent("length", "Tail Length", "How long the tails are.", 25.0, 200.0, 100.0)
    private val rest = percent("rest", "Resting Line", "How visible the line is where no comet passes.", 0.0, 100.0, 35.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(tail))
        look.options(count.getFloat(), share(length), share(rest))
    }
}
