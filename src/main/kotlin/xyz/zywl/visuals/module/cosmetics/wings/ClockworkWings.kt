/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.kit.Clockwork
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class ClockworkWings : WingStyle("clockwork") {
    private val material = made(Material.BRASS, "What the frame and the gears are made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xD6A84A)
    private val plates = color("plates", "Plates", "The thin plates between the rods.", 0x8A4B2A)
    private val lamp = color("lamp", "Lamp", "The warm light inside the gears.", 0xFFB347)

    override val reach = 1.16
    override val beat = 0.8
    override val lag = 0.8
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.40, fore = 0.46, hand = 0.26, a1 = 62.0, a2 = 28.0, a3 = -16.0),
        FeatherRig.Row(count = 9, from = 0.12, to = 1.0, inner = -102.0, outer = -10.0, near = 0.54, far = 0.98, width = 0.138, z = 0.0, bow = -0.28, drop = 0.06, shade = 1.0),
    )
    private val left = DoubleArray(6)
    private val right = DoubleArray(6)
    private val ridge = DoubleArray(6)

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.GLOW) {
            for (g in GEARS) halo(c, s, rig.armX[g[0].toInt()], rig.armY[g[0].toInt()], g[1] * 3.4, rgb(lamp), 0.34f)
            halo(c, s, 0.55, 0.0, 2.0, rgb(lamp), 0.09f)
            return
        }
        val metal = metal(material, main)
        MeshBatch.begin(Material.CUSTOM, Finish.METALLIC, c.light, 0.25f, rgb(lamp), true, true)
        val leaf = rgb(plates)
        for (i in 0 until rig.count) {
            for (k in SHAPE.indices) {
                left[k] = rig.width[i] * 0.46 * SHAPE[k]
                right[k] = rig.width[i] * 0.46 * SHAPE[k]
                ridge[k] = 0.010 * SHAPE[k] + 0.001
            }
            val a = rig.angle[i]
            Solid.ridge(s, rig.x[i] + cos(a) * 0.10, rig.y[i] + sin(a) * 0.10, 0.0, a, rig.length[i] * 0.90, rig.bow[i], left, right, ridge, ColorUtil.shade(leaf, 0.7f), ColorUtil.brighten(leaf, 0.18f), 0.22f)
        }
        MeshBatch.end()
        MeshBatch.begin(material.get(), Finish.METALLIC, c.light, 0.30f, rgb(lamp), true, true)
        for (i in 0 until FeatherRig.ARM) Solid.point(i, rig.armX[i], rig.armY[i], 0.0, 0.024, metal)
        Solid.tube(s, FeatherRig.ARM, 8, false, 1.0, false, 0.35f)
        for (i in 0 until rig.count) rod(s, i, metal)
        val turn = c.time * 1.1 * c.tempo
        for ((k, g) in GEARS.withIndex()) gear(c, s, g, if (k % 2 == 0) turn / g[2] * 12.0 else -turn / g[2] * 12.0, metal)
        MeshBatch.end()
    }

    private fun rod(s: WingBend, i: Int, color: Int) {
        val n = 9
        var x = rig.x[i]
        var y = rig.y[i]
        for (k in 0 until n) {
            val t = k / (n - 1.0)
            val a = rig.angle[i] + rig.bow[i] * (t - 0.35)
            if (k > 0) {
                x += cos(a) * rig.length[i] * 1.02 / (n - 1)
                y += sin(a) * rig.length[i] * 1.02 / (n - 1)
            }
            Solid.point(k, x, y, 0.0, if (k == n - 1) 0.018 else 0.0105, color)
        }
        Solid.tube(s, n, 6, false, 1.0, false, 0.35f)
    }

    private fun gear(c: CosmeticContext, s: WingBend, g: DoubleArray, turn: Double, color: Int) {
        val at = g[0].toInt()
        for (z in doubleArrayOf(g[3], -g[3])) {
            s.map(rig.armX[at], rig.armY[at], z, 0.0, 0.0, 1.0)
            Clockwork.gear(s.x, s.y, s.z, s.nx, s.ny, s.nz, g[1] * c.size * reach, 0.026 * c.size, turn, g[2].toInt(), 5, color, 0.45f)
        }
    }

    private companion object {
        val SHAPE = doubleArrayOf(0.45, 0.95, 1.0, 0.98, 0.80, 0.0)
        val GEARS = arrayOf(
            doubleArrayOf(0.0, 0.066, 10.0, 0.040),
            doubleArrayOf(3.0, 0.088, 11.0, 0.052),
            doubleArrayOf(6.0, 0.125, 15.0, 0.040),
            doubleArrayOf(9.0, 0.080, 10.0, 0.052),
            doubleArrayOf(12.0, 0.100, 12.0, 0.040),
            doubleArrayOf(16.0, 0.062, 9.0, 0.040),
        )
    }
}
