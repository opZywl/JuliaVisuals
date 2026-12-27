/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class HologramOutline : OutlineStyle("hologram", Body(0.010, 0.24, 0.55, 40.0)) {
    private val main = color("color", "Lines", "The color of the lines and the top.", 0x4DF0FF)
    private val second = color("second", "Projection", "The color of the light on the faces.", 0x2A8BFF)
    private val scan = count("scan", "Scan Lines", "How many scan lines run over the block.", 4, 24, 12)
    private val glitch = percent("glitch", "Glitches", "How often the picture slips.", 0.0, 100.0, 45.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(scan.getFloat(), share(glitch))
    }
}
