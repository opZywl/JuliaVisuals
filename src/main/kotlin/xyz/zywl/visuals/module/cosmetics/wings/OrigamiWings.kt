/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class OrigamiWings : WingStyle("origami") {
    private val paper = color("color", "Paper", "The front of the paper.", 0xFFF3E6)
    private val back = color("back", "Second Paper", "The color of every other fold.", 0xFF9FB2)
    private val edge = color("edge", "Edge", "The line along the folds.", 0xE0607E)

    override val reach = 1.14
    override val lag = 0.9
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.46, hand = 0.34, a1 = 66.0, a2 = 32.0, a3 = -20.0),
        FeatherRig.Row(count = 19, from = 0.0, to = 1.0, inner = -106.0, outer = -18.0, near = 0.46, far = 0.98, width = 0.10, z = 0.0, bow = 0.0, drop = 0.04, power = 1.0, shade = 1.0),
    )

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, 0.15f + 0.85f * c.light, 0.10f, -1, true, true)
        val deep = 0.030 + 0.030 * (1.0 - spread(c)).coerceIn(0.0, 1.0)
        layer(s, 1.0, 0.0, deep, rgb(paper), rgb(back))
        layer(s, 0.52, 0.030, deep * 0.8, rgb(back), rgb(paper))
        layer(s, 0.26, 0.055, deep * 0.6, rgb(paper), rgb(back))
        MeshBatch.end()
    }

    private fun layer(s: WingBend, reach: Double, z: Double, deep: Double, even: Int, odd: Int) {
        val n = rig.count
        for (i in 0 until n - 1) {
            val z0 = z + if (i % 2 == 0) deep else -deep
            val z1 = z + if (i % 2 == 0) -deep else deep
            val cut0 = if (i % 2 == 0) 1.0 else 0.90
            val cut1 = if (i % 2 == 0) 0.90 else 1.0
            val color = if (i % 2 == 0) even else odd
            val ax = rig.x[i]
            val ay = rig.y[i]
            val bx = rig.x[i + 1]
            val by = rig.y[i + 1]
            val l0 = rig.length[i] * reach * cut0
            val l1 = rig.length[i + 1] * reach * cut1
            val cx = bx + cos(rig.angle[i + 1]) * l1
            val cy = by + sin(rig.angle[i + 1]) * l1
            val dx = ax + cos(rig.angle[i]) * l0
            val dy = ay + sin(rig.angle[i]) * l0
            for (side in doubleArrayOf(1.0, -1.0)) {
                val lift = side * 0.004
                Solid.flat(s, ax, ay, z0 * 0.35 + lift, bx, by, z1 * 0.35 + lift, cx, cy, z1 + lift, dx, dy, z0 + lift, side, ColorUtil.shade(color, 0.90f), color, 0.0f)
            }
        }
        for (i in 0 until n) {
            val zz = z + if (i % 2 == 0) deep else -deep
            val l = rig.length[i] * reach * if (i % 2 == 0) 1.0 else 0.90
            Solid.point(0, rig.x[i], rig.y[i], zz * 0.35, 0.0045, rgb(edge))
            Solid.point(1, rig.x[i] + cos(rig.angle[i]) * l, rig.y[i] + sin(rig.angle[i]) * l, zz, 0.0045, rgb(edge))
            Solid.tube(s, 2, 4, false, 1.0, false, 0.0f)
        }
    }
}
