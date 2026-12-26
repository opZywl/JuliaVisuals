/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class CatEars : HaloStyle("catEars") {
    private val fur = color("color", "Fur", "The color of the ears.", 0x2A2430)
    private val inner = color("inner", "Inside", "The color inside the ears.", 0xFF9DBB)
    private val twitch = toggle("twitch", "Twitch", "The ears twitch now and then.", true)

    override val level = 0.0
    override val floats = 0.0

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun paint(c: CosmeticContext, pass: FxPass) {
        mesh(c, Material.CUSTOM, Finish.MATTE, 0.30f, ColorUtil.brighten(rgb(fur), 0.5f)) {
            for (side in intArrayOf(1, -1)) ear(c, side)
        }
    }

    private fun flick(c: CosmeticContext, side: Int): Double {
        if (!twitch.get()) return 0.0
        val slot = floor(c.time / 1.9).toInt()
        if (hash(slot, 40 + side) < 0.45) return 0.0
        val t = c.time - slot * 1.9
        return if (t > 0.42) 0.0 else sin(t / 0.42 * PI * 4.0) * (1.0 - t / 0.42) * 0.22
    }

    private fun ear(c: CosmeticContext, side: Int) {
        val fold = 0.30 * min(1.0, c.move.run * 0.5 + max(0.0, -c.move.climb) * 0.06 + c.move.sneak * 0.8)
        val s = c.place.reset().at(side * 0.165 * c.size, 0.505 + c.lift + (if (c.worn) 0.045 else 0.0), 0.035)
        s.turnX(c.tilt - 0.06 - fold).turnZ(side * (-0.20 - fold * 0.9 + flick(c, side))).turnY(side * 0.34)
        s.scale = c.size
        val coat = rgb(fur)
        val pink = rgb(inner)
        val rows = 7
        for (r in 0 until rows) {
            val t0 = r / rows.toDouble()
            val t1 = (r + 1.0) / rows
            val w0 = width(t0)
            val w1 = width(t1)
            val y0 = -0.030 + 0.222 * t0
            val y1 = -0.030 + 0.222 * t1
            val b0 = -0.050 * (1.0 - t0 * t0)
            val b1 = -0.050 * (1.0 - t1 * t1)
            val c0 = ColorUtil.shade(coat, (0.74 + 0.26 * t0).toFloat())
            val c1 = ColorUtil.shade(coat, (0.74 + 0.26 * t1).toFloat())
            val p0 = ColorUtil.shade(pink, (0.66 + 0.34 * t0).toFloat())
            val p1 = ColorUtil.shade(pink, (0.66 + 0.34 * t1).toFloat())
            for (k in intArrayOf(1, -1)) {
                Solid.flat(s, 0.0, y0, b0, k * w0, y0, 0.0, k * w1, y1, 0.0, 0.0, y1, b1, -1.0, c0, c1, 0.0f)
                Solid.flat(s, k * w0 * 0.70, y0, 0.010, k * w0, y0, 0.0, k * w1, y1, 0.0, k * w1 * 0.70, y1, 0.010, 1.0, c0, c1, 0.0f)
                Solid.flat(s, 0.0, y0, b0 * 0.55, k * w0 * 0.70, y0, 0.010, k * w1 * 0.70, y1, 0.010, 0.0, y1, b1 * 0.55, 1.0, p0, p1, 0.0f)
            }
        }
    }

    private fun width(t: Double): Double = 0.100 * (1.0 - t).pow(0.80) * (1.0 + 0.24 * sin(PI * t))
}
