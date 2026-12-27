/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class BlueprintOutline : OutlineStyle("blueprint", Body(0.0065, 0.10, 0.25, 55.0)) {
    private val main = color("color", "Ink", "The color of the drawing.", 0xEAF4FF)
    private val second = color("second", "Paper", "The color of the paper on the faces.", 0x2C6BE0)
    private val past = percent("past", "Overshoot", "How far the lines run past the corners.", 0.0, 300.0, 100.0)
    private val marks = percent("marks", "Marks", "How visible the center marks on the faces are.", 0.0, 100.0, 70.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(0.11f * share(past), share(marks))
    }

    override fun beyond(look: OutlineLook): Float = Math.max(look.reach, 0.11f * share(past) + 0.02f)
}
