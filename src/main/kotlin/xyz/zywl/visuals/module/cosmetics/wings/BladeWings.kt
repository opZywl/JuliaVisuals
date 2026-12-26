/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class BladeWings : WingStyle("blades") {
    private val material = made(Material.SILVER, "What the blades are made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xC7D0DE)
    private val edge = color("edge", "Edge Light", "The light running along the edges.", 0xFF2F55)

    override val reach = 1.16
    override val beat = 0.8
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.44, hand = 0.32, a1 = 64.0, a2 = 30.0, a3 = -20.0),
        FeatherRig.Row(count = 10, from = 0.10, to = 1.0, inner = -104.0, outer = -10.0, near = 0.50, far = 1.12, width = 0.118, z = -0.010, bow = -0.30, drop = 0.08, shade = 1.0),
        FeatherRig.Row(count = 9, from = 0.05, to = 0.97, inner = -100.0, outer = -12.0, near = 0.28, far = 0.52, width = 0.104, z = 0.026, bow = -0.26, drop = 0.08, shade = 1.0),
        FeatherRig.Row(count = 9, from = 0.0, to = 0.96, inner = -92.0, outer = -4.0, near = 0.15, far = 0.24, width = 0.088, z = 0.056, bow = -0.16, drop = 0.0, shade = 1.0),
    )
    private val left = DoubleArray(SHAPE.size)
    private val right = DoubleArray(SHAPE.size)
    private val ridge = DoubleArray(SHAPE.size)

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) {
            MeshBatch.begin(material.get(), Finish.METALLIC, c.light, 0.35f, rgb(edge), true, true)
            val base = metal(material, main)
            for (i in 0 until rig.count) {
                for (k in SHAPE.indices) {
                    left[k] = rig.width[i] * 0.42 * SHAPE[k]
                    right[k] = rig.width[i] * 0.60 * BACK[k]
                    ridge[k] = rig.width[i] * 0.16 * SHAPE[k] + 0.002
                }
                Solid.ridge(s, rig.x[i], rig.y[i], rig.z[i], rig.angle[i], rig.length[i], rig.bow[i], left, right, ridge, ColorUtil.shade(base, 0.34f), ColorUtil.shade(base, 0.70f), 0.10f)
            }
            MeshBatch.end()
            return
        }
        val pulse = c.time * 0.55
        for (i in 0 until rig.rows[0].count) edge(c, s, i, pulse)
        Vfx.flush()
        halo(c, s, 0.55, 0.05, 2.0, rgb(edge), 0.11f)
    }

    private fun edge(c: CosmeticContext, s: WingBend, i: Int, pulse: Double) {
        val n = 14
        var x = rig.x[i]
        var y = rig.y[i]
        for (k in 0 until n) {
            val t = k / (n - 1.0)
            val a = rig.angle[i] + rig.bow[i] * (t - 0.35)
            if (k > 0) {
                x += cos(a) * rig.length[i] / (n - 1)
                y += sin(a) * rig.length[i] / (n - 1)
            }
            val w = rig.width[i] * 0.60 * at(BACK, t)
            s.point(x + sin(a) * w, y - cos(a) * w, rig.z[i])
            val run = (t * 0.8 - pulse - rig.along[i] * 0.6)
            val wave = (1.0 - (run - floor(run))).pow(3.0)
            Vfx.X[k] = s.x
            Vfx.Y[k] = s.y
            Vfx.Z[k] = s.z
            Vfx.W[k] = (0.026 * c.size).toFloat()
            Vfx.C[k] = tinted(rgb(edge), (0.30f + 0.70f * wave.toFloat()) * c.glow)
        }
        Vfx.ribbon(Textures.LINE_GLOW, n, false)
        for (k in 0 until n) {
            Vfx.W[k] = Vfx.W[k] * 0.45f
            Vfx.C[k] = ColorUtil.lerp(Vfx.C[k], ColorUtil.withAlpha(-1, ColorUtil.alpha(Vfx.C[k])), 0.6f)
        }
        Vfx.ribbon(Textures.LINE_CORE, n, false)
    }

    private fun at(shape: DoubleArray, t: Double): Double {
        val f = (t * (shape.size - 1)).coerceIn(0.0, shape.size - 1.0001)
        val i = f.toInt()
        return shape[i] + (shape[i + 1] - shape[i]) * (f - i)
    }

    private companion object {
        val SHAPE = doubleArrayOf(0.30, 0.82, 1.0, 1.0, 0.94, 0.72, 0.0)
        val BACK = doubleArrayOf(0.30, 0.70, 0.92, 1.0, 1.0, 0.62, 0.0)
    }
}
