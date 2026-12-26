/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class ThunderWings : WingStyle("thunder") {
    private val main = color("color", "Lightning", "The color of the bolts.", 0x4FB2FF)
    private val core = color("core", "Core", "The white-hot middle of each bolt.", 0xF2FAFF)
    private val second = color("second", "Second Bolts", "The thinner bolts between them.", 0xB06BFF)
    private val rng = Rng()

    override val reach = 1.18
    override val lag = 0.9
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.44, hand = 0.34, a1 = 66.0, a2 = 32.0, a3 = -8.0),
        FeatherRig.Row(count = 7, from = 0.12, to = 1.0, inner = -106.0, outer = 0.0, near = 0.62, far = 1.04, width = 0.1, z = 0.0, bow = 0.0, drop = 0.06, shade = 1.0),
    )

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun uses(pass: FxPass): Boolean = pass == FxPass.GLOW

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        for (k in 0 until rig.count + 1) {
            for (strand in 0 until 2) {
                val rate = 9.0 + 3.0 * hash(k, 40 + strand)
                val clock = c.time * rate + hash(k, 50 + strand) * 7.0
                val beat = floor(clock).toInt()
                val life = clock - beat
                val fade = (1.0 - life * 0.55).toFloat() * (if (strand == 0) 1.0f else 0.75f)
                rng.seed(beat * 31 + k * 7 + strand, side + 3)
                if (k == rig.count) arm(c, s, fade, strand) else bolt(c, s, k, fade, strand)
            }
        }
        val flash = (0.75 + 0.25 * hash(floor(c.time * 17.0).toInt(), 9)).toFloat()
        halo(c, s, 0.50, 0.10, 2.3, rgb(main), 0.17f * flash)
        halo(c, s, 0.10, 0.0, 0.8, rgb(core), 0.36f * flash)
        halo(c, s, 0.95, -0.10, 1.4, rgb(second), 0.09f * flash)
    }

    private fun bolt(c: CosmeticContext, s: WingBend, i: Int, fade: Float, strand: Int) {
        val a = rig.angle[i] + 0.10 * rng.signed()
        val l = rig.length[i] * (0.88 + 0.16 * rng.next())
        val x1 = rig.x[i] + cos(a) * l
        val y1 = rig.y[i] + sin(a) * l
        val n = Procedural.bolt(rng, 0, rig.x[i], rig.y[i], 0.0, x1, y1, 0.0, 4, 0.20)
        val fork = 4 + rng.nextInt(max(1, n - 8))
        val fx = Vfx.X[fork]
        val fy = Vfx.Y[fork]
        stroke(c, s, 0, n, fade, if (strand == 0) rgb(main) else rgb(second), if (strand == 0) 0.075 else 0.045)
        val b = a + (if (rng.next() < 0.5f) 0.65 else -0.65)
        val m = Procedural.bolt(rng, 0, fx, fy, 0.0, fx + cos(b) * l * 0.34, fy + sin(b) * l * 0.34, 0.0, 3, 0.22)
        stroke(c, s, 0, m, fade * 0.8f, rgb(second), 0.040)
    }

    private fun arm(c: CosmeticContext, s: WingBend, fade: Float, strand: Int) {
        var from = 0
        for (k in intArrayOf(5, 11, 16)) {
            val n = Procedural.bolt(rng, 0, rig.armX[from], rig.armY[from], 0.0, rig.armX[k], rig.armY[k], 0.0, 3, 0.16)
            stroke(c, s, 0, n, fade, rgb(main), if (strand == 0) 0.095 else 0.060)
            from = k
        }
    }

    private fun stroke(c: CosmeticContext, s: WingBend, from: Int, n: Int, fade: Float, color: Int, width: Double) {
        for (i in from until from + n) {
            s.point(Vfx.X[i], Vfx.Y[i], 0.05 * (hash(i, 77) - 0.5))
            Vfx.X[i] = s.x
            Vfx.Y[i] = s.y
            Vfx.Z[i] = s.z
        }
        for ((share, alpha) in LAYERS) {
            val hot = share < 0.5f
            for (i in from until from + n) {
                val t = (i - from) / (n - 1.0f)
                Vfx.W[i] = (width * share * (1.0 - 0.72 * t) * c.size).toFloat()
                Vfx.C[i] = tinted(if (hot) rgb(core) else color, alpha * fade * (if (hot) 1.0f else c.glow))
            }
            Vfx.ribbon(if (hot) Textures.LINE_CORE else Textures.LINE_GLOW, from, n, false)
        }
        Vfx.flush()
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 7.0, Flakes.Kind.SPARK, 0.3, 1.4, -0.9, 0.5, 0.032, 0.5, rgb(core), 0.1, 1.2, 1.0, 0.0, 0.9) }
    }

    private companion object {
        val LAYERS = arrayOf(Pair(3.2f, 0.26f), Pair(1.0f, 0.95f), Pair(0.34f, 1.0f))
    }
}
