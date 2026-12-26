/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtLook

internal class OwlWings : FeatherWings("owl") {
    private val main = color("color", "Feathers", "The light part of the feathers.", 0xF3E6D0)
    private val bars = color("bars", "Bars", "The dark bars across them.", 0x6A4527)
    private val shoulder = color("shoulder", "Shoulder", "The small feathers at the top.", 0xA97B4C)
    private val falling = toggle("falling", "Falling Feathers", "A feather comes loose now and then.", true)

    override val reach = 1.10
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.42, hand = 0.34, a1 = 50.0, a2 = 22.0, a3 = -10.0),
        FeatherRig.Row(count = 15, from = 0.08, to = 1.0, inner = -100.0, outer = -14.0, near = 0.50, far = 0.88, width = 0.232, z = -0.012, bow = -0.36, drop = 0.10, power = 1.05, shade = 0.76),
        FeatherRig.Row(count = 13, from = 0.06, to = 0.98, inner = -99.0, outer = -18.0, near = 0.32, far = 0.48, width = 0.196, z = 0.004, bow = -0.32, drop = 0.10, power = 1.05, shade = 0.84),
        FeatherRig.Row(count = 13, from = 0.03, to = 0.97, inner = -97.0, outer = -20.0, near = 0.21, far = 0.31, width = 0.160, z = 0.018, bow = -0.28, drop = 0.08, power = 1.05, shade = 0.88),
        FeatherRig.Row(count = 15, from = 0.0, to = 0.97, inner = -92.0, outer = -16.0, near = 0.13, far = 0.18, width = 0.120, z = 0.031, bow = -0.20, drop = 0.0, power = 1.05, shade = 0.93),
    )
    override val arts = arrayOf(
        Plume(seed = 31, notches = 2, bands = 6, tipFrom = 0.98, tipMix = 0.2, tip = 0.30, body = 0.47, shaftShade = 0.5, barbs = 0.34, shaftMix = 0.5).texture("owl flight"),
        Plume(seed = 32, notches = 1, bands = 3, tipFrom = 0.98, tipMix = 0.2, tip = 0.34, body = 0.48, shaftShade = 0.4, barbs = 0.30, shaftMix = 0.5).texture("owl covert"),
        Plume(seed = 33, notches = 1, bands = 0, tipFrom = 0.50, tipMix = 0.8, tip = 0.40, body = 0.48, shaftShade = 0.4, barbs = 0.34, edge = 0.5, shaftMix = 0.4).texture("owl shoulder"),
    )

    override fun art(row: Int): Int = intArrayOf(0, 1, 2, 2)[row]

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        if (row < 2) look.palette(rgb(main), rgb(bars), rgb(bars)) else look.palette(rgb(shoulder), rgb(main), rgb(bars))
        look.rim(rgb(main), 0.18f).surface(0.10f, 0.0f, 0.30f)
    }

    override fun shed(c: CosmeticContext) {
        if (!falling.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 0.26, Flakes.Kind.FEATHER, 0.4, 1.1, -0.6, 0.1, 0.19, 4.0, rgb(shoulder), -0.05, 0.42, 1.6, 0.10) }
    }
}
