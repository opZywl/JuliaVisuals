/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class ShutterGlasses : GlassesStyle("shutter") {
    private val main = color("color", "Frame", "The color of the glasses.", 0x23B9FF)
    private val slats = count("slats", "Slats", "How many bars cross each side.", 3, 7, 5)
    private val rims = Rims(
        Curves.closed(-0.92, 0.55, -0.50, 0.90, 0.25, 0.95, 0.86, 0.80, 1.02, 0.25, 0.90, -0.45, 0.45, -0.95, -0.20, -0.98, -0.72, -0.65, -0.94, 0.0),
        0.142, 0.123, 0.100,
    )
    private val span = DoubleArray(2)

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.45f, ColorUtil.brighten(body, 0.6f)) {
            rims.ring(s, 0.0135, 0.95, body, 0.35f)
            link(s, 0.030, 0.034, 0.012, 0.0115, 0.95, body, 0.35f)
            arms(c, 0.266, 0.050, 0.0095, 1.7, body, body, 0.35f)
            val n = slats.getInt()
            for (k in 1..n) {
                val y = 0.098 - 0.196 * k / (n + 1)
                if (!rims.across(y, span)) continue
                for (side in doubleArrayOf(1.0, -1.0)) {
                    for (i in 0..6) Solid.point(i, side * (span[0] + (span[1] - span[0]) * i / 6.0), y, 0.0, 0.0068, body)
                    Solid.tube(s, 7, 6, false, 1.5, false, 0.35f)
                }
            }
        }
    }
}
