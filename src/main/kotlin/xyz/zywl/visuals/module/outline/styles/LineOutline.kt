/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline.styles

import xyz.zywl.visuals.module.outline.OutlineLook
import xyz.zywl.visuals.module.outline.OutlineStyle

internal class LineOutline : OutlineStyle("line", Body(0.008, 0.16, 0.45, 0.0, false, 0.0)) {
    private val main = color("color", "Line", "The color of the line.", 0xFFFFFF)
    private val face = color("face", "Faces", "The color of the faces, when Fill is on.", 0xFFFFFF)
    private val shadow = percent("shadow", "Shadow", "A dark edge behind the line, so it reads on bright blocks.", 0.0, 100.0, 70.0)

    override fun paint(look: OutlineLook) {
        look.colors(rgb(main), rgb(face))
        look.options(share(shadow))
    }
}
