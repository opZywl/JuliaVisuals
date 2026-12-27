/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class ElectricOutline : OutlineStyle("electric", Body(0.0085, 0.15, 0.62, 0.0)) {
    private val main = color("color", "Lightning", "The color of the bolts.", 0x8FD8FF)
    private val second = color("second", "Charge", "The color of the side bolts and the light around them.", 0x6A6BFF)
    private val chaos = percent("chaos", "Chaos", "How far the bolts jump away from the edge.", 25.0, 250.0, 100.0)
    private val arcs = percent("arcs", "Face Arcs", "How often a bolt runs across a face.", 0.0, 100.0, 35.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(0.15f * share(chaos) * look.slimness(), share(arcs))
    }

    override fun beyond(look: OutlineLook): Float = look.reach + 0.16f * share(chaos) * look.slimness()
}
