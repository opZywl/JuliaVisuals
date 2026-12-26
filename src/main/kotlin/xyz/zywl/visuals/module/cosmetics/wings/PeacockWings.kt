/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class PeacockWings : FeatherWings("peacock") {
    private val main = color("color", "Feathers", "The green of the train.", 0x0FA98A)
    private val eyes = color("eyes", "Eyes", "The dark heart of each eye.", 0x1B2CA8)
    private val bronze = color("bronze", "Bronze", "The ring around each eye.", 0xD8A038)

    override val lag = 0.5
    override val curl = -0.10
    override val beat = 0.55
    override val bias = -0.12
    override val rootX = 0.02
    override val rootY = -0.30
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.10, fore = 0.10, hand = 0.08, a1 = 60.0, a2 = 20.0, a3 = -20.0, shut1 = 80.0, shut2 = 60.0, shut3 = 20.0),
        FeatherRig.Row(count = 11, from = 0.0, to = 1.0, inner = 84.0, outer = -26.0, near = 1.36, far = 1.18, width = 0.340, z = -0.014, bow = -0.10, drop = 0.06, shade = 0.60, shutInner = 70.0, shutOuter = -70.0),
        FeatherRig.Row(count = 10, from = 0.0, to = 1.0, inner = 78.0, outer = -34.0, near = 1.06, far = 0.92, width = 0.300, z = 0.012, bow = -0.10, drop = 0.06, shade = 0.62, shutInner = 60.0, shutOuter = -76.0),
        FeatherRig.Row(count = 9, from = 0.0, to = 1.0, inner = 72.0, outer = -42.0, near = 0.76, far = 0.66, width = 0.250, z = 0.036, bow = -0.10, drop = 0.06, shade = 0.66, shutInner = 50.0, shutOuter = -82.0),
        FeatherRig.Row(count = 9, from = 0.0, to = 1.0, inner = 70.0, outer = -60.0, near = 0.42, far = 0.38, width = 0.170, z = 0.058, bow = -0.10, drop = 0.0, shade = 0.80, shutInner = 40.0, shutOuter = -90.0),
        FeatherRig.Row(count = 8, from = 0.0, to = 1.0, inner = 66.0, outer = -78.0, near = 0.24, far = 0.24, width = 0.130, z = 0.072, bow = 0.0, drop = 0.0, shade = 0.90, shutInner = 40.0, shutOuter = -90.0),
    )
    override val arts = arrayOf(
        ArtTexture("peacock eye", 128, 512) { Plume.eye(it) },
        Plume(seed = 52, notches = 0, tipFrom = 0.35, tip = 0.34, body = 0.48, barbs = 0.50, gloss = 1.0, edge = 0.4).texture("peacock scale"),
    )

    override fun art(row: Int): Int = if (row < 3) 0 else 1

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        if (row < 3) look.palette(rgb(main), rgb(eyes), rgb(bronze)) else look.palette(rgb(eyes), rgb(main), rgb(bronze))
        look.glow(rgb(main), 0.35f * c.glow).rim(rgb(main), 0.40f).surface(0.75f, 0.42f, 0.35f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass == FxPass.GLOW) halo(c, s, 0.45, 0.35, 2.6, rgb(main), 0.10f)
    }
}
