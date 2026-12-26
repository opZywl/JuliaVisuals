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
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class PixelWings : WingStyle("pixel") {
    private val main = color("color", "Main", "The color of most pixels.", 0xF4F7FF)
    private val shade = color("shade", "Shade", "The darker pixels.", 0xA9BCE8)
    private val outline = color("outline", "Outline", "The pixels around the edge.", 0x34406B)
    private val retro = toggle("retro", "Retro Frames", "The wings flap in a few steps, like an old game.", true)

    override val rootX = 0.02
    override val lag = 0.2
    override val curl = 0.0
    override val beat = 1.3

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        val m = c.move
        if (retro.get()) {
            val swing = sin(m.flap(pace * c.tempo)) * m.beat * beat * c.strength
            val step = Math.round(swing / 0.16) * 0.16
            val rest = Math.round((m.open + (1.0 - c.open) * 0.95) / 0.12) * 0.12
            s.pose(side.toDouble(), c.size, rest + step, 0.0, 0.0, 0.0, 0.0, Math.round(m.raise / 0.12) * 0.12 + c.lift, 0.0)
        }
        val colors = mapOf('o' to rgb(outline), 'a' to rgb(main), 'b' to rgb(shade), 'c' to ColorUtil.brighten(rgb(main), 0.6f))
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, c.light, 0.0f, -1, true, true)
        Solid.sprite(s, ART, colors, 0.0, 0.62, 0.0625, -0.03125, 0.03125, 0.0f)
        MeshBatch.end()
    }

    private companion object {
        val ART = arrayOf(
            "......oooooo........",
            "....oocccccaoo......",
            "...occcccaaaaaoo....",
            "..occccaaaaaaaaaoo..",
            ".occcaaaaaaaaaaaaaoo",
            ".occaaabbaaaaaaaaaao",
            "occaaabaaabbaaaaaaao",
            "ocaaaabaaabaaabbaaao",
            "ocaaabbaaabaaabaaabo",
            "ocaaabaaabbaaabaaabo",
            ".oaaabaaabaaabbaabo.",
            ".obaabaaabaaabaaabo.",
            ".obbaobaabaaabaabo..",
            "..obbo.obbaobaabo...",
            "...oo...obbo.obbo...",
            ".........oo...oo....",
        )
    }
}
