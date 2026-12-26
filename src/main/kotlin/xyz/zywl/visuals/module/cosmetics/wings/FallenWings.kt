/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.render.ColorUtil

internal class FallenWings : FeatherWings("fallen") {
    private val main = color("color", "Feathers", "The color of the feathers.", 0x1A1721)
    private val sheen = color("sheen", "Sheen", "The shine that moves over the feathers.", 0x6B3FB0)
    private val ember = color("ember", "Ember", "The light burning at the tips.", 0xFF3B5C)
    private val torn = toggle("torn", "Torn", "Missing feathers and ragged edges.", true)
    private val falling = toggle("falling", "Falling Feathers", "Black feathers keep coming loose.", true)

    override val reach = 1.18
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.44, hand = 0.34, a1 = 60.0, a2 = 34.0, a3 = -48.0),
        FeatherRig.Row(count = 15, from = 0.08, to = 1.0, inner = -112.0, outer = -52.0, near = 0.52, far = 1.02, width = 0.170, z = -0.012, bow = -0.46, drop = 0.10, power = 1.2, shade = 0.74),
        FeatherRig.Row(count = 13, from = 0.06, to = 0.98, inner = -108.0, outer = -50.0, near = 0.32, far = 0.55, width = 0.156, z = 0.004, bow = -0.40, drop = 0.10, power = 1.2, shade = 0.82),
        FeatherRig.Row(count = 13, from = 0.03, to = 0.97, inner = -104.0, outer = -46.0, near = 0.20, far = 0.33, width = 0.132, z = 0.018, bow = -0.30, drop = 0.08, power = 1.2, shade = 0.88),
        FeatherRig.Row(count = 15, from = 0.0, to = 0.97, inner = -96.0, outer = -40.0, near = 0.12, far = 0.18, width = 0.106, z = 0.031, bow = -0.20, drop = 0.0, power = 1.2, shade = 0.93),
    )
    override val arts = arrayOf(
        Plume(seed = 21, notches = 7, tipFrom = 0.55, tip = 0.92, body = 0.45, barbs = 0.55, gloss = 0.95, glowTip = 0.75).texture("fallen flight"),
        Plume(seed = 22, notches = 4, tipFrom = 0.62, tip = 0.80, body = 0.47, barbs = 0.50, gloss = 0.95).texture("fallen covert"),
    )

    override fun shown(i: Int): Boolean = !torn.get() || rig.row[i] > 1 || hash(i, 31) > 0.13

    override fun tone(i: Int): Int = ColorUtil.shade(-1, (0.80 + 0.20 * hash(i, 5)).toFloat())

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(ColorUtil.lerp(rgb(main), rgb(sheen), 0.07f * row), ColorUtil.lerp(rgb(main), rgb(sheen), 0.35f + 0.07f * row), rgb(sheen))
            .glow(rgb(ember), (0.55f + 0.25f * sin(c.time * 1.7 + row).toFloat()) * c.glow)
            .rim(rgb(sheen), 0.95f)
            .surface(0.62f, 0.34f, 0.15f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass == FxPass.GLOW) halo(c, s, 0.75, -0.25, 2.0, rgb(sheen), 0.13f)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side ->
            if (falling.get()) loose(c, s, if (side > 0) 0 else 1, 0.55, Flakes.Kind.FEATHER, 0.3, 1.1, -0.9, 0.1, 0.19, 4.0, ColorUtil.lerp(rgb(main), rgb(sheen), 0.25f), -0.08, 0.46, 1.6, 0.12)
            loose(c, s, if (side > 0) 2 else 3, 1.4, Flakes.Kind.EMBER, 0.4, 1.2, -1.0, -0.2, 0.035, 1.5, rgb(ember), 0.20, -0.1, 0.6, 0.06)
        }
    }
}
