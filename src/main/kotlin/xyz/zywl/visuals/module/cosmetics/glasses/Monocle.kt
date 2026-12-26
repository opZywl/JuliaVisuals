/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class Monocle : GlassesStyle("monocle") {
    private val material = made(Material.GOLD, "What the ring and the chain are made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xE2B65A)
    private val lens = color("lens", "Lens", "The tint of the glass.", 0xCFE9FF)
    private val other = toggle("other", "Other Eye", "Wear it over the other eye.", false)
    private val rims = Rims(Rims.circle(), 0.122, 0.098, 0.098, n = 40)
    private val art = rims.art("monocle")

    private val side: Int
        get() = if (other.get()) -1 else 1

    override fun frame(c: CosmeticContext, s: Front) {
        val metal = metal(material, main)
        mesh(c, material.get(), Finish.METALLIC, 0.30f, -1) {
            rims.ring(s, 0.0100, 1.1, metal, 0.6f, only = side)
            rims.ring(s, 0.0040, 1.0, metal, 0.8f, 0.012, side)
            Solid.ball(s, side * 0.213, -0.030, 0.0, 0.0125, metal, 0.6f)
            chain(c, s, metal)
        }
    }

    private fun chain(c: CosmeticContext, s: Front, metal: Int) {
        val n = 22
        val swing = 0.018 * sin(c.time * 1.9) + 0.05 * c.move.turn + 0.03 * sin(c.move.stride) * c.move.run
        for (i in 0 until n) {
            val t = i / (n - 1.0)
            val x = side * (0.215 + 0.055 * t - 0.050 * sin(PI * t)) + swing * sin(PI * t)
            val y = -0.036 - 0.34 * t.pow(0.86) - 0.050 * sin(PI * t)
            val z = 0.004 - 0.060 * t + 0.4 * swing * sin(PI * t)
            if (i % 2 == 0) {
                Solid.ball(s, x, y, z, 0.0076, metal, 0.5f)
            } else {
                Solid.ball(s, x, y, z, 0.0052, metal, 0.5f)
            }
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(lens), ColorUtil.shade(rgb(lens), 0.85f), -1, 0.13f, 0.20f), 0.016, side)
    }
}
