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

internal class GalaxyWings : FeatherWings("galaxy") {
    private val space = color("color", "Space", "The deep color of space.", 0x2A1B6B)
    private val nebula = color("nebula", "Nebula", "The clouds drifting inside.", 0xC23BD9)
    private val stars = color("stars", "Starlight", "The bright gas and the edges.", 0x6FD3FF)
    private val dust = toggle("dust", "Star Dust", "Stars fall behind you.", true)

    override val reach = 1.16
    override val rig = FeatherRig(AngelWings.BONES, *Array(3) { AngelWings.ROWS[it] })
    override val arts = arrayOf(Plume(seed = 71, notches = 1, tip = 0.60, body = 0.47, barbs = 0.16, glowEdge = 0.70, glowShaft = 0.18, fluff = 0.0).texture("galaxy"))

    override fun art(row: Int): Int = 0

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(space), rgb(nebula), rgb(stars)).glow(rgb(stars), 0.42f * c.glow).effect(ArtLook.GALAXY, 1.0f, 1.0f)
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        super.wing(c, s, side, pass)
        if (pass != FxPass.GLOW) return
        halo(c, s, 0.45, 0.10, 2.4, rgb(nebula), 0.16f)
        halo(c, s, 0.72, -0.10, 2.4, rgb(stars), 0.08f)
    }

    override fun shed(c: CosmeticContext) {
        if (!dust.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 4.0, Flakes.Kind.STAR, 0.2, 1.3, -0.9, 0.4, 0.050, 1.8, if (c.rnd() < 0.5) rgb(stars) else rgb(nebula), -0.08, 0.05, 0.5, 0.05, 0.06) }
    }
}
