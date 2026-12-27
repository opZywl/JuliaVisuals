/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class DashesOutline : OutlineStyle("dashes", Body(0.015, 0.20, 0.50, 0.0)) {
    private val main = color("color", "Dashes", "The color of the dashes.", 0x7CF7FF)
    private val second = color("second", "Second Color", "The color they drift to along the edges.", 0x8A9BFF)
    private val count = count("count", "Dashes per Block", "How many dashes fit on one edge.", 2, 10, 4)
    private val share = percent("length", "Length", "How much of the way each dash fills.", 15.0, 85.0, 55.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(count.getFloat(), share(share))
    }
}
