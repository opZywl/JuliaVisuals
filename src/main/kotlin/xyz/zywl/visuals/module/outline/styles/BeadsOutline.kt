/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class BeadsOutline : OutlineStyle("beads", Body(0.005, 0.12, 0.42, 0.0)) {
    private val main = color("color", "Beads", "The color of every other bead, and of the string.", 0xFF8FC7)
    private val second = color("second", "Second Color", "The color of the beads between them.", 0xC79BFF)
    private val shape = choice("shape", "Shape", "What the beads look like.", BeadShape::class.java, BeadShape.HEARTS)
    private val count = count("count", "Beads per Block", "How many beads fit on one edge.", 3, 10, 5)
    private val size = percent("size", "Bead Size", "How big the beads are.", 50.0, 175.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(shape.get().ordinal.toFloat(), count.getFloat(), radius())
    }

    override fun beyond(look: OutlineLook): Float = look.reach + radius()

    private fun radius(): Float = 0.066f * share(size)
}
