/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook

internal class AngelWings : FeatherWings("angel") {
    private val main = color("color", "Feathers", "The color of the feathers.", 0xFFFFFF)
    private val tips = color("tips", "Tips", "The color the feathers turn into at the tips.", 0xDCE6FF)
    private val halo = color("glow", "Glow", "The light around the wings.", 0xFFE9A8)
    private val falling = toggle("falling", "Falling Feathers", "A feather comes loose now and then.", true)

    override val reach = 1.16
    override val rig = FeatherRig(BONES, *ROWS)
    override val arts = arrayOf(
        Plume(seed = 1, notches = 2, tipFrom = 0.60, tip = 0.46, body = 0.47, shaftShade = 0.35, barbs = 0.24, glowTip = 0.14).texture("angel flight"),
        Plume(seed = 2, notches = 1, tipFrom = 0.66, tip = 0.52, body = 0.48, shaftShade = 0.30, barbs = 0.22).texture("angel covert"),
    )

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(main), rgb(tips), rgb(tips))
            .glow(rgb(halo), 0.9f * c.glow)
            .rim(rgb(halo), 0.40f * c.glow)
            .surface(0.20f, 0.0f, 0.35f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass != FxPass.GLOW) return
        val light = rgb(halo)
        halo(c, s, 0.50, 0.10, 2.1, light, 0.15f)
        halo(c, s, 0.90, -0.10, 1.5, light, 0.09f)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side ->
            if (falling.get()) loose(c, s, if (side > 0) 0 else 1, 0.26, Flakes.Kind.FEATHER, 0.4, 1.1, -0.6, 0.1, 0.20, 4.2, rgb(main), -0.05, 0.42, 1.6, 0.10)
            loose(c, s, if (side > 0) 2 else 3, 1.1, Flakes.Kind.STAR, 0.2, 1.3, -0.6, 0.5, 0.05, 1.6, rgb(halo), 0.06, 0.0, 0.4, 0.03)
        }
    }

    companion object {
        val BONES = FeatherRig.Bones(upper = 0.40, fore = 0.46, hand = 0.30, a1 = 70.0, a2 = 32.0, a3 = -38.0)
        val ROWS = arrayOf(
            FeatherRig.Row(count = 17, from = 0.08, to = 1.0, inner = -104.0, outer = -36.0, near = 0.46, far = 1.00, width = 0.198, z = -0.012, bow = -0.38, drop = 0.16, power = 1.05, shade = 0.74),
            FeatherRig.Row(count = 14, from = 0.06, to = 0.98, inner = -103.0, outer = -38.0, near = 0.31, far = 0.54, width = 0.168, z = 0.004, bow = -0.32, drop = 0.12, power = 1.05, shade = 0.82),
            FeatherRig.Row(count = 13, from = 0.03, to = 0.97, inner = -101.0, outer = -40.0, near = 0.20, far = 0.33, width = 0.142, z = 0.018, bow = -0.28, drop = 0.08, power = 1.05, shade = 0.88),
            FeatherRig.Row(count = 15, from = 0.0, to = 0.97, inner = -94.0, outer = -36.0, near = 0.12, far = 0.18, width = 0.112, z = 0.031, bow = -0.20, drop = 0.0, power = 1.05, shade = 0.93),
        )
    }
}
