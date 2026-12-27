/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class PixelOutline : OutlineStyle("pixel", Body(0.02, 0.18, 0.28, 0.0)) {
    private val main = color("color", "First Color", "The first color of the pixels.", 0xB388FF)
    private val second = color("second", "Second Color", "The second color of the pixels.", 0xFF8AC9)
    private val width = count("width", "Line Width", "How many pixels wide the line is.", 1, 4, 1)
    private val pixels = count("pixels", "Pixels per Block", "How many pixels fit on one edge.", 8, 32, 16)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(second))
        look.options(pixels.getFloat(), width.getFloat())
    }
}
