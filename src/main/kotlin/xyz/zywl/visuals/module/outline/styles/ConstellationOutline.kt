/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class ConstellationOutline : OutlineStyle("constellation", Body(0.005, 0.13, 0.55, 30.0)) {
    private val main = color("color", "Stars", "The color of the stars.", 0xFFF6DA)
    private val second = color("second", "Lines", "The color of the lines and the night on the faces.", 0x7F9BFF)
    private val size = percent("size", "Star Size", "How big the stars on the corners are.", 40.0, 200.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(6.0f, stars(look))
    }

    override fun beyond(look: OutlineLook): Float = Math.max(look.reach, stars(look) * 1.1f)

    private fun stars(look: OutlineLook): Float = 0.21f * share(size) * look.slimness()
}
