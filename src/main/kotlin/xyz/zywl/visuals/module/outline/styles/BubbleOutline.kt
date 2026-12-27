/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class BubbleOutline : OutlineStyle("bubble", Body(0.009, 0.16, 0.32, 24.0)) {
    private val main = color("color", "Bubble", "The first color of the film.", 0xFFB6E1)
    private val second = color("second", "Second Color", "The second color of the film.", 0x9FE8FF)
    private val round = percent("round", "Roundness", "How round the corners are.", 0.0, 100.0, 60.0)
    private val rainbow = percent("rainbow", "Rainbow", "How many colors run through the film.", 25.0, 250.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(share(rainbow), share(round))
    }
}
