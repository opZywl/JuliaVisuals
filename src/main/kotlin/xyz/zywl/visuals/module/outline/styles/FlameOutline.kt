/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class FlameOutline : OutlineStyle("flame", Body(0.007, 0.34, 0.42, 0.0)) {
    private val main = color("color", "Flames", "The color of the flames.", 0xFF7A1F)
    private val second = color("second", "Core", "The color where the fire is hottest.", 0xFFD75A)
    private val height = percent("height", "Height", "How high the flames burn.", 40.0, 200.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(tall(look))
    }

    override fun beyond(look: OutlineLook): Float = Math.max(look.reach, tall(look) * 1.9f)

    private fun tall(look: OutlineLook): Float = 0.36f * share(height) * look.slimness()
}
