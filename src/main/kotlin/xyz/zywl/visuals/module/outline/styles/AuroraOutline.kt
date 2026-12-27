/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class AuroraOutline : OutlineStyle("aurora", Body(0.010, 0.22, 0.75, 0.0)) {
    private val main = color("color", "Aurora", "The color at the foot of the curtains.", 0x6BFFC9)
    private val second = color("second", "Top", "The color at the top of the curtains.", 0x8E7BFF)
    private val height = percent("height", "Height", "How high the curtains rise above the block.", 40.0, 200.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(tall(look))
    }

    override fun beyond(look: OutlineLook): Float = Math.max(look.reach, tall(look) * 1.27f)

    private fun tall(look: OutlineLook): Float = 0.58f * share(height) * look.slimness()
}
