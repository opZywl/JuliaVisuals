/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.render.Vfx

internal class NeonWings : WingStyle("neon") {
    private val outer = color("color", "Outline", "The tube around the wing.", 0xFF3FB4)
    private val inner = color("inner", "Feathers", "The tubes inside.", 0x35E4FF)
    private val flicker = toggle("flicker", "Flicker", "The tubes flicker now and then, like an old sign.", true)

    override val reach = 1.16
    override val beat = 0.9
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.46, hand = 0.30, a1 = 66.0, a2 = 32.0, a3 = -28.0),
        FeatherRig.Row(count = 7, from = 0.10, to = 1.0, inner = -104.0, outer = -30.0, near = 0.50, far = 1.02, width = 0.25, z = 0.0, bow = -0.34, drop = 0.06, shade = 1.0),
        FeatherRig.Row(count = 6, from = 0.16, to = 0.94, inner = -100.0, outer = -34.0, near = 0.24, far = 0.44, width = 0.20, z = 0.0, bow = -0.30, drop = 0.0, shade = 1.0),
    )

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun uses(pass: FxPass): Boolean = pass == FxPass.GLOW

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        val step = floor(c.time * 14.0).toInt()
        val off = flicker.get() && hash(floor(c.time * 0.37).toInt(), 3) > 0.62 && hash(step, 8) > 0.55
        val power = if (off) 0.35f else 1.0f
        var at = 0
        at = outline(c, s, at, tinted(rgb(outer), power))
        for (i in 0 until rig.count) {
            if (at + 40 > Vfx.MAX_POINTS) break
            at = feather(c, s, i, at, tinted(if (i < rig.rows[0].count) rgb(outer) else rgb(inner), power))
        }
        Neon.flush(1.15f * c.glow, 1.0f, 1.0f)
        halo(c, s, 0.55, 0.0, 2.2, rgb(outer), 0.15f * power)
        halo(c, s, 0.35, 0.10, 1.4, rgb(inner), 0.13f * power)
    }

    private fun outline(c: CosmeticContext, s: WingBend, from: Int, color: Int): Int {
        for (i in 0 until FeatherRig.ARM) {
            s.point(rig.armX[i], rig.armY[i], 0.0)
            put(from + i, s, c, color)
        }
        Neon.add(from, FeatherRig.ARM, false)
        return from + FeatherRig.ARM
    }

    private fun feather(c: CosmeticContext, s: WingBend, i: Int, from: Int, color: Int): Int {
        val n = 12
        for (pass in 0 until 2) {
            var x = rig.x[i]
            var y = rig.y[i]
            for (k in 0 until n) {
                val t = k / (n - 1.0)
                val a = rig.angle[i] + rig.bow[i] * (t - 0.35)
                if (k > 0) {
                    x += cos(a) * rig.length[i] / (n - 1)
                    y += sin(a) * rig.length[i] / (n - 1)
                }
                val half = rig.width[i] * 0.42 * sin(PI * t.pow(0.72)).pow(0.72) * if (pass == 0) 1.0 else -1.0
                s.point(x - sin(a) * half, y + cos(a) * half, 0.0)
                put(if (pass == 0) from + k else from + 2 * n - 1 - k, s, c, color)
            }
        }
        Neon.add(from, n * 2, false)
        return from + n * 2
    }

    private fun put(i: Int, s: WingBend, c: CosmeticContext, color: Int) {
        Vfx.X[i] = s.x
        Vfx.Y[i] = s.y
        Vfx.Z[i] = s.z
        Vfx.W[i] = (0.050 * c.size).toFloat()
        Vfx.C[i] = color
    }
}
