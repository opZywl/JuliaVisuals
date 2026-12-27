/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class RevealOutline : OutlineStyle("reveal", Body(0.013, 0.30, 0.85, 45.0, false)) {
    private val main = color("color", "Light", "The color near your crosshair.", 0xFFFFFF)
    private val second = color("second", "Edge of the Light", "The color where the light runs out.", 0x8FB4FF)
    private val radius = percent("radius", "Radius", "How far the light of the crosshair reaches.", 40.0, 250.0, 100.0)
    private val rest = percent("rest", "Resting Line", "How visible the line is away from the crosshair.", 0.0, 100.0, 15.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(0.62f * share(radius), share(rest))
    }
}
