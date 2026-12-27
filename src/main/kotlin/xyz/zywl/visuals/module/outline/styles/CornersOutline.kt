/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class CornersOutline : OutlineStyle("corners", Body(0.018, 0.22, 0.45, 0.0)) {
    private val main = color("color", "Corners", "The color of the corners.", 0xFFFFFF)
    private val light = color("light", "Glow", "The color of the light and the faces.", 0xFF7FC0)
    private val length = percent("length", "Length", "How far each corner runs along its edges.", 15.0, 100.0, 50.0)
    private val pulse = percent("pulse", "Pulse", "How much the corners grow and shrink.", 0.0, 100.0, 35.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(light))
        look.options(share(length), share(pulse))
    }
}
