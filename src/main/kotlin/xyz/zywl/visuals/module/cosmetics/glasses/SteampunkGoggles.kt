/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class SteampunkGoggles : GlassesStyle("steampunk") {
    private val material = made(Material.BRASS, "What the metal parts are made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xC9983F)
    private val leather = color("leather", "Leather", "The pads and the strap.", 0x4A2C1C)
    private val lens = color("lens", "Lenses", "The color of the glowing glass.", 0xFF9A2E)
    private val rims = Rims(Rims.circle(), 0.124, 0.080, 0.080, n = 32)
    private val art = rims.art("steampunk")

    override val wrap = 0.25
    override val stand = 0.318

    override fun uses(pass: FxPass): Boolean = true

    override fun frame(c: CosmeticContext, s: Front) {
        val metal = metal(material, main)
        val hide = rgb(leather)
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.12f, -1) {
            for (side in doubleArrayOf(1.0, -1.0)) Solid.lathe(s, side * 0.124, 0.0, 0.0, PAD_R, PAD_Z, 24, hide, 0.0f)
            strap(c, 0.0, 0.040, 0.285, hide, ColorUtil.brighten(hide, 0.12f))
        }
        mesh(c, material.get(), Finish.METALLIC, 0.25f, rgb(lens)) {
            for (side in doubleArrayOf(1.0, -1.0)) {
                Solid.lathe(s, side * 0.124, 0.0, 0.0, CUP_R, CUP_Z, 28, metal, 0.35f)
                for (k in 0 until 8) {
                    val a = PI * 2 * (k + 0.5) / 8
                    Solid.ball(s, side * 0.124 + cos(a) * 0.091, sin(a) * 0.091, 0.052, 0.0060, metal, 0.6f)
                }
            }
            link(s, 0.036, 0.004, 0.010, 0.0110, 1.0, metal, 0.4f, 0.020)
            s.map(0.196, 0.064, 0.056, 0.0, 0.0, 1.0)
            Clockwork.gear(s.x, s.y, s.z, s.nx, s.ny, s.nz, 0.036 * c.size, 0.010 * c.size, c.time * 1.3, 11, 4, metal, 0.5f)
            s.map(0.232, 0.026, 0.054, 0.0, 0.0, 1.0)
            Clockwork.gear(s.x, s.y, s.z, s.nx, s.ny, s.nz, 0.024 * c.size, 0.010 * c.size, -c.time * 1.3 * 11.0 / 8.0, 8, 0, metal, 0.5f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        val tone = rgb(lens)
        val look = glass(c, ColorUtil.brighten(tone, 0.15f), ColorUtil.shade(tone, 0.45f), -1, 0.94f, 0.0f)
        look.light = 0.55f + 0.45f * c.light
        rims.pane(s, art, look, 0.016, z = 0.030)
    }

    override fun shine(c: CosmeticContext, s: Front) {
        val pulse = (0.80 + 0.20 * sin(c.time * 2.3)).toFloat()
        for (side in doubleArrayOf(1.0, -1.0)) {
            s.point(side * 0.124, 0.0, 0.056)
            Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, 0.30 * c.size, 0.0f, tinted(rgb(lens), 0.42f * pulse * c.glow))
        }
    }

    private companion object {
        val PAD_R = doubleArrayOf(0.100, 0.106, 0.100)
        val PAD_Z = doubleArrayOf(-0.060, -0.030, 0.006)
        val CUP_R = doubleArrayOf(0.096, 0.101, 0.101, 0.094, 0.094, 0.099, 0.099, 0.080, 0.078)
        val CUP_Z = doubleArrayOf(0.0, 0.004, 0.018, 0.022, 0.036, 0.040, 0.052, 0.054, 0.026)
    }
}
