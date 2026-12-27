/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class FrostOutline : OutlineStyle("frost", Body(0.008, 0.22, 0.42, 30.0)) {
    private val main = color("color", "Ice", "The color of the thin ice.", 0xBFEBFF)
    private val second = color("second", "Frost", "The color of the crystals and the line.", 0xFFFFFF)
    private val growth = percent("growth", "Growth", "How far the crystals creep over the faces.", 20.0, 200.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(0.36f * share(growth) * look.slimness())
    }
}
