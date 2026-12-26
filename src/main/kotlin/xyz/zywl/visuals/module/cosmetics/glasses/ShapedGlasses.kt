/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import java.awt.geom.Path2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class ShapedGlasses(key: String, shape: Path2D.Double, turn: Double, size: Double, main: Int, top: Int, bottom: Int) : GlassesStyle(key) {
    private val main = color("color", "Frame", "The color of the frame.", main)
    private val top = color("top", "Lens Top", "The upper color of the lenses.", top)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the lenses.", bottom)
    private val clear = percent("clear", "Clear Lenses", "How much of your eyes shows through.", 0.0, 90.0, 20.0)
    private val rims = Rims(shape, 0.141, size, size * 0.94, turn, 60)
    private val art = rims.art(key)

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.45f, ColorUtil.brighten(body, 0.6f)) {
            rims.ring(s, 0.0115, 1.0, body, 0.40f)
            link(s, 0.042, 0.018, 0.014, 0.0095, 1.0, body, 0.35f)
            arms(c, 0.246, 0.040, 0.0085, 1.35, body, body, 0.35f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), -1, 1.0f - share(clear), 0.0f), 0.016)
    }

    companion object {
        fun heart(): Path2D.Double {
            val p = Path2D.Double()
            p.moveTo(0.0, -1.02)
            p.curveTo(-0.50, -0.60, -1.10, -0.16, -1.04, 0.38)
            p.curveTo(-0.99, 0.96, -0.24, 1.04, 0.0, 0.50)
            p.curveTo(0.24, 1.04, 0.99, 0.96, 1.04, 0.38)
            p.curveTo(1.10, -0.16, 0.50, -0.60, 0.0, -1.02)
            p.closePath()
            return p
        }

        fun star(): Path2D.Double {
            val p = Path2D.Double()
            for (i in 0 until 5) {
                val a = PI / 2 + PI * 2 * i / 5
                val l = a - PI / 5
                val r = a + PI / 5
                val tx = cos(a) * 1.12
                val ty = sin(a) * 1.12
                val lx = cos(l) * 0.58
                val ly = sin(l) * 0.58
                val rx = cos(r) * 0.58
                val ry = sin(r) * 0.58
                if (i == 0) p.moveTo(lx, ly)
                p.lineTo(tx + (lx - tx) * 0.20, ty + (ly - ty) * 0.20)
                p.quadTo(tx, ty, tx + (rx - tx) * 0.20, ty + (ry - ty) * 0.20)
                p.lineTo(rx, ry)
            }
            p.closePath()
            return p
        }
    }
}
