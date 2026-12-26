/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.geom.Line2D
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class HologramWings : FeatherWings("hologram") {
    private val lower = color("color", "Low", "The color at the bottom of the projection.", 0x1E6BFF)
    private val upper = color("upper", "High", "The color at the top of the projection.", 0x8A4DFF)
    private val lines = color("lines", "Lines", "The bright edges and the scan line.", 0x7CF6FF)

    override val reach = 1.14
    override val beat = 0.8
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.46, hand = 0.34, a1 = 62.0, a2 = 26.0, a3 = -24.0),
        FeatherRig.Row(count = 11, from = 0.08, to = 1.0, inner = -104.0, outer = -24.0, near = 0.50, far = 1.00, width = 0.200, z = 0.0, bow = 0.0, drop = 0.10, shade = 1.0),
        FeatherRig.Row(count = 8, from = 0.04, to = 0.96, inner = -100.0, outer = -26.0, near = 0.26, far = 0.46, width = 0.200, z = 0.05, bow = 0.0, drop = 0.10, shade = 1.0),
    )
    override val arts = arrayOf(ArtTexture("hologram", 128, 512) { paint(it) })

    override fun art(row: Int): Int = 0

    override fun uses(pass: FxPass): Boolean = pass == FxPass.GLOW

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(lower), rgb(upper), rgb(lines)).effect(ArtLook.HOLOGRAM, 1.0f, 1.0f)
        look.opacity = 0.62f
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        feathers(c, s)
        halo(c, s, 0.45, 0.10, 2.0, rgb(lower), 0.20f)
        halo(c, s, 0.05, 0.0, 0.7, rgb(lines), 0.35f)
    }

    private fun paint(g: ArtCanvas) {
        val h = g.tall
        val blade = Curves.lines(0.30, 0.02, 0.70, 0.02, 0.94, h * 0.30, 0.94, h * 0.78, 0.50, h * 0.985, 0.06, h * 0.78, 0.06, h * 0.30)
        g.tint.color = ArtCanvas.A
        g.tint.fill(blade)
        g.clip(blade)
        g.stroke(g.glow, blade, 0.09, ArtCanvas.white(1.0))
        for (i in 1 until 9) {
            val y = h * i / 9.0
            g.stroke(g.glow, Line2D.Double(0.5, y, 0.0, y - 0.18), 0.016, ArtCanvas.white(0.45))
            g.stroke(g.glow, Line2D.Double(0.5, y, 1.0, y - 0.18), 0.016, ArtCanvas.white(0.45))
        }
        g.stroke(g.glow, Line2D.Double(0.5, 0.0, 0.5, h), 0.034, ArtCanvas.white(0.8))
        g.clip(null)
        g.bloomGlow(0.05, 0.5f)
    }
}
