/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.geom.Line2D
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.render.material.MeshBatch

internal class MechaWings : WingStyle("mecha") {
    private val armor = color("color", "Armor", "The color of the plates.", 0xEDF1F7)
    private val frame = color("frame", "Frame", "The joints and the arms.", 0x2C3448)
    private val energy = color("energy", "Energy", "The jets and the light in the seams.", 0x35CFFF)
    private val jets = toggle("jets", "Jets", "Blades of energy behind each plate.", true)

    override val reach = 1.12
    override val beat = 0.75
    override val curl = -0.05
    override val lag = 0.7
    private val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.36, fore = 0.46, hand = 0.26, a1 = 62.0, a2 = 26.0, a3 = -8.0),
        FeatherRig.Row(count = 6, from = 0.16, to = 1.0, inner = -92.0, outer = -8.0, near = 0.46, far = 0.74, width = 0.165, z = 0.0, bow = 0.0, drop = 0.0, shade = 1.0),
    )
    private val jet = ArtTexture("mecha jet", 64, 256) { paint(it) }

    override fun prepare(c: CosmeticContext, pass: FxPass) {
        rig.pose(spread(c))
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.SOLID) metal(c, s) else light(c, s)
    }

    private fun metal(c: CosmeticContext, s: WingBend) {
        MeshBatch.begin(Material.CUSTOM, Finish.METALLIC, c.light, 0.30f, rgb(energy), true, true)
        val dark = rgb(frame)
        for (i in 0 until FeatherRig.ARM) {
            val t = i / (FeatherRig.ARM - 1.0)
            Solid.point(i, rig.armX[i], rig.armY[i], 0.0, 0.038 * (1.0 - 0.35 * t), dark)
        }
        Solid.tube(s, FeatherRig.ARM, 8, false, 1.0, false, 0.25f)
        for (i in 0 until rig.count) {
            val a = rig.angle[i]
            Solid.point(0, rig.x[i], rig.y[i], 0.0, 0.020, dark)
            Solid.point(1, rig.x[i] + cos(a) * 0.16, rig.y[i] + sin(a) * 0.16, 0.0, 0.016, dark)
            Solid.tube(s, 2, 8, false, 1.0, false, 0.25f)
        }
        Solid.ball(s, 0.0, 0.0, 0.0, 0.078, dark, 0.3f)
        Solid.ball(s, rig.armX[6], rig.armY[6], 0.0, 0.058, dark, 0.3f)
        Solid.ball(s, rig.armX[12], rig.armY[12], 0.0, 0.050, dark, 0.3f)
        MeshBatch.end()
        MeshBatch.begin(Material.CUSTOM, Finish.SATIN, c.light, 0.35f, -1, true, true)
        val white = rgb(armor)
        val rim = ColorUtil.shade(white, 0.70f)
        for (i in 0 until rig.count) {
            val l = rig.length[i]
            val w = rig.width[i]
            plate(s, i, 0.10, 0.0, l * 0.74, w * 0.50, 0.026, white, rim)
        }
        arm(s, 1, 5, 0.052, white, rim)
        arm(s, 7, 11, 0.046, white, rim)
        MeshBatch.end()
    }

    private fun plate(s: WingBend, i: Int, from: Double, shift: Double, length: Double, half: Double, depth: Double, face: Int, rim: Int) {
        val a = rig.angle[i]
        val u = doubleArrayOf(0.0, 0.16, 0.80, 1.0, 1.0, 0.62, 0.0)
        val v = doubleArrayOf(0.62, 1.0, 0.86, 0.34, -0.20, -1.0, -0.70)
        var mx = 0.0
        var my = 0.0
        for (k in 0 until 7) {
            val along = from + u[k] * length
            val across = v[k] * half + shift
            val x = rig.x[i] + cos(a) * along - sin(a) * across
            val y = rig.y[i] + sin(a) * along + cos(a) * across
            Solid.point(k, x, y, 0.0, 0.0, face)
            mx += x / 7
            my += y / 7
        }
        Solid.plate(s, 7, mx, my, 0.0, depth, 0.012, face, rim, 0.18f)
    }

    private fun arm(s: WingBend, from: Int, to: Int, half: Double, face: Int, rim: Int) {
        val x0 = rig.armX[from]
        val y0 = rig.armY[from]
        val x1 = rig.armX[to]
        val y1 = rig.armY[to]
        val a = atan2(y1 - y0, x1 - x0)
        val l = hypot(x1 - x0, y1 - y0)
        val u = doubleArrayOf(0.0, 0.15, 0.85, 1.0, 0.85, 0.15)
        val v = doubleArrayOf(0.0, 1.0, 0.9, 0.0, -0.9, -1.0)
        for (k in 0 until 6) Solid.point(k, x0 + cos(a) * l * u[k] - sin(a) * half * v[k], y0 + sin(a) * l * u[k] + cos(a) * half * v[k], 0.0, 0.0, face)
        Solid.plate(s, 6, (x0 + x1) * 0.5, (y0 + y1) * 0.5, 0.0, 0.050, 0.014, face, rim, 0.18f)
    }

    private fun light(c: CosmeticContext, s: WingBend) {
        val power = 0.72 + 0.28 * min(1.0, c.move.beat / 0.35 + c.move.run * 0.5)
        if (jets.get()) {
            c.look.reset().palette(rgb(energy), ColorUtil.shade(rgb(energy), 0.55f), -1).glow(-1, 1.0f).effect(ArtLook.ENERGY, 1.0f, 1.0f)
            c.look.time = ((c.time * 2.0) % 3600.0).toFloat()
            c.look.soft = true
            c.look.opacity = 0.9f
            if (ArtBatch.begin(jet, c.look)) {
                for (i in 0 until rig.count) {
                    val a = rig.angle[i]
                    val from = rig.length[i] * 0.72 + 0.05
                    val l = (0.34 + 0.20 * rig.along[i]) * power * (0.94 + 0.06 * sin(c.time * 31.0 + i))
                    FeatherRig.strip(s, rig.x[i] + cos(a) * from, rig.y[i] + sin(a) * from, 0.0, a, l, rig.width[i] * 0.92, 0.0, -1, 1.0)
                    FeatherRig.strip(s, rig.x[i] + cos(a) * from, rig.y[i] + sin(a) * from, 0.0, a, l * 0.7, rig.width[i] * 0.45, 0.0, -1, 1.0)
                }
                ArtBatch.end()
            }
        }
        for (i in 0 until rig.count) {
            val a = rig.angle[i]
            for (z in doubleArrayOf(0.030, -0.030)) {
                s.point(rig.x[i] + cos(a) * 0.18, rig.y[i] + sin(a) * 0.18, z)
                val x = s.x
                val y = s.y
                val zz = s.z
                s.point(rig.x[i] + cos(a) * rig.length[i] * 0.66, rig.y[i] + sin(a) * rig.length[i] * 0.66, z)
                Vfx.line(Textures.LINE_GLOW, x, y, zz, s.x, s.y, s.z, 0.034 * c.size, tinted(rgb(energy), 0.95f * c.glow), tinted(rgb(energy), 0.55f * c.glow))
                Vfx.line(Textures.LINE_CORE, x, y, zz, s.x, s.y, s.z, 0.012 * c.size, tinted(-1, 0.85f * c.glow), tinted(-1, 0.35f * c.glow))
            }
        }
        halo(c, s, 0.0, 0.0, 0.34, rgb(energy), 0.75f)
        halo(c, s, 0.75, -0.10, 2.0, rgb(energy), 0.15f * power.toFloat())
    }

    override fun shed(c: CosmeticContext) {
        if (!jets.get()) return
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 4.0, Flakes.Kind.SPARK, 0.5, 1.4, -0.7, 0.0, 0.032, 0.7, rgb(energy), -0.7, 0.0, 0.8, 0.0, 0.2) }
    }

    private fun paint(g: ArtCanvas) {
        val h = g.tall
        for (k in 0 until 14) {
            val w = 0.48 * (1.0 - k / 14.0)
            val p = Curves.closed(0.5 - w * 0.55, 0.0, 0.5 + w * 0.55, 0.0, 0.5 + w, h * 0.22, 0.5 + w * 0.7, h * 0.62, 0.5, h * (0.99 - 0.02 * k), 0.5 - w * 0.7, h * 0.62, 0.5 - w, h * 0.22)
            g.tint.color = ArtCanvas.fade(ArtCanvas.A, 0.13)
            g.tint.fill(p)
        }
        g.stroke(g.glow, Line2D.Double(0.5, 0.0, 0.5, h * 0.70), 0.16, ArtCanvas.white(0.9))
        g.bloomGlow(0.08, 0.6f)
    }
}
