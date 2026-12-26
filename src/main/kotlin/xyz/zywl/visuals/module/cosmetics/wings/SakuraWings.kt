/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.RadialGradientPaint
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Blossoms
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class SakuraWings : WingStyle("sakura") {
    private val petals = color("color", "Blossoms", "The color of the petals.", 0xFFC4DC)
    private val heart = color("heart", "Hearts", "The deeper color in the middle.", 0xF2608F)
    private val bark = color("bark", "Branches", "The color of the wood.", 0x5A3830)
    private val falling = toggle("falling", "Falling Petals", "Petals keep falling from the branches.", true)

    override val reach = 1.16
    override val beat = 0.8
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.46, hand = 0.36, a1 = 64.0, a2 = 34.0, a3 = -2.0),
        FeatherRig.Row(count = 6, from = 0.24, to = 1.0, inner = -96.0, outer = -14.0, near = 0.52, far = 0.90, width = 0.1, z = 0.0, bow = -0.45, drop = 0.10, shade = 1.0),
    )
    private val flower = ArtTexture("sakura", 256, 256) { Blossoms.sakura(it, 0.5, 0.5, 0.5, 0.0, ArtCanvas.A, ArtCanvas.B, ArtCanvas.C) }

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.GLOW) {
            halo(c, s, 0.55, 0.10, 2.2, rgb(petals), 0.12f)
            return
        }
        MeshBatch.begin(Material.CUSTOM, Finish.MATTE, c.light, 0.20f, rgb(petals), true, true)
        val wood = rgb(bark)
        for (i in 0 until FeatherRig.ARM) {
            val t = i / (FeatherRig.ARM - 1.0)
            Solid.point(i, rig.armX[i] + 0.012 * sin(i * 2.1), rig.armY[i] + 0.012 * cos(i * 1.7), 0.0, 0.034 * (1.0 - 0.68 * t), wood)
        }
        Solid.tube(s, FeatherRig.ARM, 7, false, 1.0, false, 0.0f)
        for (i in 0 until rig.count) {
            for (k in 0 until TWIG) {
                twig(i, k / (TWIG - 1.0))
                Solid.point(k, atX, atY, 0.0, 0.015 * (1.0 - 0.80 * k / (TWIG - 1.0)) + 0.002, wood)
            }
            Solid.tube(s, TWIG, 5, false, 1.0, false, 0.0f)
        }
        MeshBatch.end()
        c.look.reset().palette(rgb(petals), rgb(heart), 0xFFFFF0C2.toInt()).rim(-1, 0.25f).surface(0.18f, 0.0f, 0.7f)
        c.look.light = c.light
        if (!ArtBatch.begin(flower, c.look)) return
        val behind = seenFromBehind(c, s)
        for (layer in 0 until 3) {
            val z = (if (behind) layer - 1 else 1 - layer) * 0.040
            for (i in 0 until rig.count) {
                for (k in 0 until 9) {
                    if ((k + i) % 3 != layer) continue
                    val t = 0.16 + 0.84 * k / 8.0
                    twig(i, t)
                    val n = i * 16 + k
                    val r = 0.105 - 0.035 * t + 0.030 * hash(n, 2)
                    blossom(c, s, atX + 0.07 * (hash(n, 3) - 0.5), atY + 0.07 * (hash(n, 4) - 0.5), z, r, hash(n, 5) * 6.28, n)
                }
            }
            for (k in 0 until 13) {
                if (k % 3 != layer) continue
                val a = 2 + k
                blossom(c, s, rig.armX[a] + 0.05 * (hash(k, 13) - 0.5), rig.armY[a] + 0.07 * (hash(k, 14) - 0.3), z, 0.085 + 0.045 * hash(k, 15), hash(k, 16) * 6.28, 200 + k)
            }
        }
        ArtBatch.end()
    }

    private var atX = 0.0
    private var atY = 0.0

    private fun twig(i: Int, t: Double) {
        val a = rig.angle[i] + rig.bow[i] * t * 0.5 + 0.10 * sin(t * 9.0 + i)
        atX = rig.x[i] + cos(a) * rig.length[i] * t
        atY = rig.y[i] + sin(a) * rig.length[i] * t
    }

    private fun blossom(c: CosmeticContext, s: WingBend, x: Double, y: Double, z: Double, r: Double, turn: Double, n: Int) {
        val rock = 0.10 * sin(c.time * 1.4 + n)
        val ca = cos(turn + rock) * r
        val sa = sin(turn + rock) * r
        val tx = 0.55 * (hash(n, 7) - 0.5)
        val ty = 0.55 * (hash(n, 8) - 0.5)
        val color = ColorUtil.shade(-1, (0.88 + 0.12 * hash(n, 6)).toFloat())
        val at = IntArray(4)
        for (k in 0 until 4) {
            val u = if (k == 0 || k == 3) -1.0 else 1.0
            val v = if (k < 2) -1.0 else 1.0
            val px = u * ca - v * sa
            val py = u * sa + v * ca
            s.map(x + px, y + py, z + px * tx + py * ty, -tx, -ty, 1.0)
            at[k] = ArtBatch.vertex(s, (u + 1.0) * 0.5, (v + 1.0) * 0.5, color)
        }
        ArtBatch.quad(at[0], at[1], at[2], at[3])
    }

    override fun shed(c: CosmeticContext) {
        if (!falling.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 3.4, Flakes.Kind.PETAL, 0.2, 1.3, -0.6, 0.6, 0.085, 3.4, if (c.rnd() < 0.7) rgb(petals) else ColorUtil.lerp(rgb(petals), rgb(heart), 0.4f), -0.12, 0.22, 0.9, 0.22) }
    }

    private companion object {
        const val TWIG = 9
    }
}
