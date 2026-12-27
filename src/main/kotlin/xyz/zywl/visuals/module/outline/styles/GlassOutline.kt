/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class GlassOutline : OutlineStyle("glass", Body(0.011, 0.18, 0.30, 24.0)) {
    private val main = color("color", "Light", "The color of the edges and reflections.", 0xFFFFFF)
    private val second = color("second", "Tint", "The color of the glass.", 0x9CC8FF)
    private val shine = percent("shine", "Reflection", "How strong the light that crosses the glass is.", 0.0, 100.0, 60.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(share(shine))
    }
}
