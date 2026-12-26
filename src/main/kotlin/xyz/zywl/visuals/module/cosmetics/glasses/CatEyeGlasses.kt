/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class CatEyeGlasses : GlassesStyle("catEye") {
    private val main = color("color", "Frame", "The color of the frame.", 0x9A1440)
    private val top = color("top", "Lens Top", "The upper color of the lenses.", 0x2A0D18)
    private val bottom = color("bottom", "Lens Bottom", "The lower color of the lenses.", 0xA65A78)
    private val gem = color("gem", "Gems", "The little stones on the corners.", 0xFFF2F8)
    private val rims = Rims(
        Curves.closed(-0.96, 0.10, -0.74, 0.66, 0.0, 0.76, 0.62, 1.00, 1.16, 1.44, 1.10, 0.62, 0.92, -0.18, 0.50, -0.80, -0.14, -0.94, -0.74, -0.62),
        0.138, 0.119, 0.083,
    )
    private val art = rims.art("cat eye")

    override fun uses(pass: FxPass): Boolean = true

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.45f, ColorUtil.brighten(body, 0.5f)) {
            rims.ring(s, 0.0100, 0.95, body, 0.35f) { x, y -> 1.0 + 0.95 * max(0.0, min(1.0, x * 0.5 + y * 0.55 - 0.1)) }
            link(s, 0.030, 0.030, 0.012, 0.0095, 0.9, body, 0.3f)
            arms(c, 0.270, 0.090, 0.0085, 1.7, body, body, 0.3f)
        }
        mesh(c, Material.CUSTOM, Finish.PEARLESCENT, 0.4f, -1) {
            for (side in doubleArrayOf(1.0, -1.0)) for (k in GEMS.indices) Solid.ball(s, side * GEMS[k][0], GEMS[k][1], 0.013, GEMS[k][2], rgb(gem), 0.9f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        rims.pane(s, art, glass(c, rgb(top), rgb(bottom), rgb(gem), 0.90f, 0.0f), 0.009)
    }

    override fun shine(c: CosmeticContext, s: Front) {
        for (side in intArrayOf(1, -1)) {
            for (k in GEMS.indices) {
                val blink = max(0.0, sin(c.time * 1.7 + k * 2.1 + side)).pow(9.0).toFloat()
                if (blink < 0.04f) continue
                s.point(side * GEMS[k][0], GEMS[k][1], 0.030)
                Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.085 * c.size * blink, 0.0f, tinted(rgb(gem), blink * c.glow))
            }
        }
    }

    private companion object {
        val GEMS = arrayOf(doubleArrayOf(0.262, 0.098, 0.0082), doubleArrayOf(0.243, 0.088, 0.0066), doubleArrayOf(0.227, 0.079, 0.0052))
    }
}
