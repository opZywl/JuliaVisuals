/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class BlossomOutline : OutlineStyle("blossom", Body(0.008, 0.20, 0.22, 0.0)) {
    private val main = color("color", "Petals", "The color of the flowers.", 0xFFB3D1)
    private val vine = color("vine", "Vine", "The color of the vine and its leaves.", 0x7FC98A)
    private val heart = color("heart", "Center", "The color in the middle of each flower.", 0xFFD873)
    private val size = percent("size", "Flower Size", "How big the flowers are.", 50.0, 180.0, 100.0)
    private val more = toggle("more", "More Flowers", "A smaller flower in the middle of every edge too.", true)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(vine), rgb(heart))
        look.options(radius(look), if (more.get()) 1.0f else 0.0f)
    }

    override fun beyond(look: OutlineLook): Float = Math.max(look.reach * 1.1f + 0.04f, radius(look) * 1.15f)

    private fun radius(look: OutlineLook): Float = 0.128f * share(size) * look.slimness()
}
