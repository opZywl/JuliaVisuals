/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class FlowOutline : OutlineStyle("flow", Body(0.014, 0.26, 0.55, 0.0)) {
    private val main = color("color", "First Color", "The first color of the gradient.", 0xFFB07A)
    private val second = color("second", "Second Color", "The second color of the gradient.", 0xFF6FB0)
    private val third = color("third", "Third Color", "The third color of the gradient.", 0x9A6BFF)
    private val bands = percent("bands", "Bands", "How many times the gradient repeats around the block.", 25.0, 300.0, 100.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second), rgb(third))
        look.options(share(bands))
    }
}
