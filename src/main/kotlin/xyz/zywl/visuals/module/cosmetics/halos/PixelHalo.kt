/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class PixelHalo : HaloStyle("pixelHalo") {
    private val main = color("color", "Blocks", "The color of the blocks.", 0xFFCB45)
    private val light = color("light", "Highlight", "The color that runs around.", 0xFFFBE0)

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = ring(c)
        val turn = floor(c.time * 9.0) / 24.0
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.MATTE, 0.0f, -1, max(0.6f, c.light)) {
                for (r in ART.indices) for (k in ART[r].indices) if (ART[r][k] == 'a') {
                    val x = (k - 5.5) * CELL
                    val y = (4.5 - r) * CELL
                    val at = shine(x + CELL / 2, y + CELL / 2, turn)
                    Solid.box(s, x, y, -CELL * 0.5, x + CELL, y + CELL, CELL * 0.5, ColorUtil.lerp(ColorUtil.shade(rgb(main), 0.82f), rgb(light), at), 0.0f)
                }
            }
            return
        }
        glow(c, s, 0.0, 0.0, 0.0, 1.15, rgb(main), 0.24f)
        loop(c, s, 0.268, 0.24, tinted(rgb(main), 0.32f * c.glow))
    }

    private fun shine(x: Double, y: Double, turn: Double): Float {
        val a = atan2(y, x) / (PI * 2) - turn
        val p = (a - floor(a)) * 2.0
        val q = p - floor(p)
        return (floor((1.0 - q).pow(2.2) * 5.0) / 5.0).toFloat()
    }

    private companion object {
        const val CELL = 0.058
        val ART = arrayOf(
            "...aaaaa...",
            ".aa.....aa.",
            ".a.......a.",
            "a.........a",
            "a.........a",
            "a.........a",
            "a.........a",
            "a.........a",
            ".a.......a.",
            ".aa.....aa.",
            "...aaaaa...",
        )
    }
}
