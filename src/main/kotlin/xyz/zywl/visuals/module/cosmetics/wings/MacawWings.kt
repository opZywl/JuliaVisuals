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
import xyz.zywl.visuals.render.ColorUtil

internal class MacawWings : FeatherWings("macaw") {
    private val shoulder = color("shoulder", "Shoulder", "The small feathers at the top.", 0xE8232B)
    private val middle = color("middle", "Middle", "The band across the middle.", 0xFFC414)
    private val flight = color("flight", "Long Feathers", "The long feathers at the edge.", 0x1756D6)
    private val falling = toggle("falling", "Falling Feathers", "A bright feather comes loose now and then.", true)

    override val reach = 1.14
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.46, hand = 0.36, a1 = 56.0, a2 = 24.0, a3 = -16.0),
        FeatherRig.Row(count = 16, from = 0.08, to = 1.0, inner = -102.0, outer = -20.0, near = 0.46, far = 0.92, width = 0.178, z = -0.012, bow = -0.36, drop = 0.08, power = 1.0, shade = 0.76),
        FeatherRig.Row(count = 14, from = 0.06, to = 0.98, inner = -101.0, outer = -22.0, near = 0.33, far = 0.56, width = 0.166, z = 0.002, bow = -0.32, drop = 0.08, power = 1.0, shade = 0.82),
        FeatherRig.Row(count = 14, from = 0.04, to = 0.97, inner = -99.0, outer = -24.0, near = 0.22, far = 0.36, width = 0.148, z = 0.016, bow = -0.28, drop = 0.08, power = 1.0, shade = 0.86),
        FeatherRig.Row(count = 15, from = 0.0, to = 0.97, inner = -94.0, outer = -20.0, near = 0.13, far = 0.20, width = 0.118, z = 0.030, bow = -0.20, drop = 0.0, power = 1.0, shade = 0.93),
    )
    override val arts = arrayOf(
        Plume(seed = 41, notches = 2, tipFrom = 0.50, tip = 0.60, body = 0.46, barbs = 0.40, gloss = 0.85, edge = 0.15).texture("macaw flight"),
        Plume(seed = 42, notches = 1, tipFrom = 0.48, tip = 0.54, body = 0.48, barbs = 0.36, gloss = 0.75).texture("macaw covert"),
    )

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        val blue = rgb(flight)
        val yellow = rgb(middle)
        val red = rgb(shoulder)
        when (row) {
            0 -> look.palette(blue, ColorUtil.shade(blue, 0.55f), ColorUtil.shade(blue, 0.35f))
            1 -> look.palette(ColorUtil.lerp(yellow, blue, 0.55f), blue, ColorUtil.shade(blue, 0.6f))
            2 -> look.palette(yellow, ColorUtil.lerp(yellow, blue, 0.42f), ColorUtil.shade(yellow, 0.6f))
            else -> look.palette(red, ColorUtil.lerp(red, yellow, 0.30f), ColorUtil.shade(red, 0.6f))
        }
        look.rim(ColorUtil.brighten(blue, 0.3f), 0.25f).surface(0.45f, 0.10f, 0.32f)
    }

    override fun shed(c: CosmeticContext) {
        if (!falling.get()) return
        both(c) { s, side ->
            val tint = if (c.rnd() < 0.5) rgb(shoulder) else rgb(flight)
            loose(c, s, if (side > 0) 0 else 1, 0.30, Flakes.Kind.FEATHER, 0.4, 1.1, -0.6, 0.1, 0.19, 4.0, tint, -0.05, 0.42, 1.6, 0.10)
        }
    }
}
