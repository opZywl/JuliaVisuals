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

internal class SeraphWings : FeatherWings("seraph") {
    private val main = color("color", "Feathers", "The color of the feathers.", 0xFFF9EA)
    private val tips = color("tips", "Tips", "The gold the feathers end in.", 0xF2B63C)
    private val halo = color("glow", "Glow", "The light around the wings.", 0xFFD879)
    private val sparks = toggle("sparks", "Golden Sparks", "Small sparks of light rise from the wings.", true)

    override val reach = 1.0
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.34, fore = 0.42, hand = 0.30, a1 = 42.0, a2 = 16.0, a3 = -14.0),
        FeatherRig.Row(count = 13, from = 0.06, to = 1.0, inner = -88.0, outer = -16.0, near = 0.34, far = 0.86, width = 0.178, z = -0.008, bow = -0.30, drop = 0.12, shade = 0.74),
        FeatherRig.Row(count = 11, from = 0.03, to = 0.97, inner = -86.0, outer = -18.0, near = 0.22, far = 0.44, width = 0.150, z = 0.006, bow = -0.28, drop = 0.10, shade = 0.84),
        FeatherRig.Row(count = 11, from = 0.0, to = 0.96, inner = -80.0, outer = -16.0, near = 0.13, far = 0.21, width = 0.122, z = 0.019, bow = -0.20, drop = 0.0, shade = 0.92),
    )
    override val arts = arrayOf(
        Plume(seed = 11, notches = 1, tipFrom = 0.58, tip = 0.56, body = 0.46, shaftShade = 0.3, barbs = 0.24, glowTip = 0.55, gloss = 0.7).texture("seraph flight"),
        Plume(seed = 12, notches = 1, tipFrom = 0.72, tip = 0.56, body = 0.48, shaftShade = 0.3, barbs = 0.22, glowTip = 0.20).texture("seraph covert"),
    )

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(main), rgb(tips), rgb(tips))
            .glow(rgb(halo), 0.75f * c.glow)
            .rim(rgb(halo), 0.55f * c.glow)
            .surface(0.40f, 0.0f, 0.35f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) {
            val behind = c.cam.posZ > 0.0
            for (k in 0 until 3) {
                val pair = if (behind) k else 2 - k
                feathers(c, pair(c, side, pair))
            }
        } else {
            halo(c, s, 0.45, 0.10, 2.5, rgb(halo), 0.18f)
            halo(c, pair(c, side, 2), 0.8, 0.1, 1.3, rgb(halo), 0.12f)
        }
    }

    private fun pair(c: CosmeticContext, side: Int, pair: Int): WingBend = when (pair) {
        0 -> bend(c, side, size = 0.86, roll = -0.80, dy = -0.10, dz = -0.012, beat = 0.7, late = 1.3, open = -0.02)
        1 -> bend(c, side, size = 1.10, roll = -0.02, dy = -0.02, dz = 0.012, beat = 1.0, late = 0.6)
        else -> bend(c, side, size = 1.0, roll = 0.80, dy = 0.06, dz = 0.036, beat = 0.9, late = 0.0, open = 0.06)
    }

    override fun shed(c: CosmeticContext) {
        if (!sparks.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 3.2, Flakes.Kind.STAR, 0.2, 1.3, -0.7, 0.9, 0.052, 1.7, rgb(halo), 0.22, 0.0, 0.5, 0.05) }
    }
}
