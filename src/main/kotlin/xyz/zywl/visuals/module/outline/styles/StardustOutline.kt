/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class StardustOutline : OutlineStyle("stardust", Body(0.006, 0.24, 0.60, 0.0)) {
    private val main = color("color", "Stars", "The color of the stars.", 0xFFF2C4)
    private val second = color("second", "Dust", "The color of the light between them.", 0xB9A2FF)
    private val count = count("count", "Stars per Block", "How many stars shine along one edge.", 2, 9, 5)
    private val size = percent("size", "Star Size", "How big the stars get.", 40.0, 220.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(count.getFloat(), 0.092f * share(size))
    }

    override fun beyond(look: OutlineLook): Float = look.reach + 0.092f * share(size)
}
