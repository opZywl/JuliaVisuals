/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.util.Random
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.ColorUtil

internal class InkWings : FeatherWings("ink") {
    private val ink = color("color", "Ink", "The color of the ink.", 0x0E0B16)
    private val wash = color("wash", "Wash", "The lighter ink at the edges.", 0x4B2F7A)
    private val edge = color("edge", "Edge Light", "The faint light around the ink.", 0xA06BFF)
    private var washing = false

    override val reach = 1.18
    override val lag = 1.5
    override val rig = FeatherRig(
        FeatherRig.Bones(upper = 0.38, fore = 0.46, hand = 0.36, a1 = 64.0, a2 = 34.0, a3 = -26.0),
        FeatherRig.Row(count = 13, from = 0.06, to = 1.0, inner = -110.0, outer = -22.0, near = 0.58, far = 1.10, width = 0.300, z = -0.012, bow = -0.50, drop = 0.06, power = 1.05, shade = 1.0),
        FeatherRig.Row(count = 11, from = 0.04, to = 0.98, inner = -106.0, outer = -20.0, near = 0.36, far = 0.62, width = 0.270, z = 0.010, bow = -0.40, drop = 0.06, power = 1.05, shade = 1.0),
        FeatherRig.Row(count = 11, from = 0.0, to = 0.97, inner = -100.0, outer = -10.0, near = 0.20, far = 0.30, width = 0.230, z = 0.026, bow = -0.20, drop = 0.0, power = 1.05, shade = 1.0),
    )
    override val arts = arrayOf(ArtTexture("ink wash", 128, 512) { wash(it) }, ArtTexture("ink brush", 192, 768) { brush(it) })

    override fun art(row: Int): Int = if (washing) 0 else 1

    override fun uses(pass: FxPass): Boolean = true

    override fun shown(i: Int): Boolean = !washing || rig.row[i] == 0

    override fun tone(i: Int): Int {
        if (!washing) return ColorUtil.shade(-1, (0.86 + 0.14 * hash(i, 23)).toFloat())
        val v = Math.round(20 + 220 * hash(i, 23)).toInt()
        return OPAQUE or (v shl 16) or (v shl 8) or v
    }

    override fun look(c: CosmeticContext, row: Int, look: ArtLook) {
        look.palette(rgb(ink), rgb(wash), rgb(edge))
        if (washing) {
            look.glow(rgb(edge), 0.8f * c.glow).effect(ArtLook.SMOKE, 0.62f, 1.0f)
            look.soft = true
            look.opacity = 0.60f
        } else {
            look.glow(rgb(edge), 0.35f * c.glow).rim(rgb(edge), 0.55f).surface(0.30f, 0.0f, 0.2f)
        }
    }

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        washing = pass == FxPass.TRANSLUCENT
        when (pass) {
            FxPass.SOLID -> feathers(c, s)
            FxPass.TRANSLUCENT -> feathers(c, s, 1.10)
            else -> halo(c, s, 0.55, -0.05, 2.4, rgb(edge), 0.10f)
        }
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side ->
            loose(c, s, if (side > 0) 0 else 1, 5.0, Flakes.Kind.SMOKE, 0.2, 1.3, -0.9, 0.2, 0.20, 1.5, ColorUtil.lerp(rgb(ink), rgb(wash), 0.3f), 0.10, -0.12, 0.5, 0.05, 0.10)
            loose(c, s, if (side > 0) 2 else 3, 1.2, Flakes.Kind.SPARK, 0.4, 1.3, -0.9, 0.2, 0.030, 1.4, rgb(edge), 0.12, 0.0, 0.5, 0.05)
        }
    }

    private fun wash(g: ArtCanvas) {
        val h = g.tall
        val rnd = Random(5L)
        for (i in 0 until 90) {
            val x = 0.5 + rnd.nextGaussian() * 0.11
            val bend = rnd.nextGaussian() * 0.10
            val end = h * (0.62 + 0.36 * rnd.nextDouble())
            val p = Path2D.Double()
            p.moveTo(x, 0.0)
            p.curveTo(x + bend, end * 0.3, x - bend, end * 0.7, 0.5 + (x - 0.5) * 0.5 + bend, end)
            g.stroke(g.tint, p, 0.05 + 0.16 * rnd.nextDouble(), ArtCanvas.fade(ArtCanvas.A, 0.11))
        }
    }

    private fun brush(g: ArtCanvas) {
        val h = g.tall
        val rnd = Random(17L)
        for (i in 0 until 150) {
            val t = (i + 0.5) / 150.0 * 2.0 - 1.0
            val x = 0.5 + t * 0.30
            val rim = Math.abs(t)
            val start = h * (0.01 + 0.03 * rnd.nextDouble() + 0.05 * rim * rim)
            val dry = 0.70 + 0.28 * rnd.nextDouble() - 0.26 * rim * rim
            val end = h * dry
            val bow = 0.05 * (1.0 - rim) * Math.signum(t)
            val tone = if (rim > 0.72 && rnd.nextDouble() < 0.6) ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.65) else ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.18 * rnd.nextDouble())
            var from = start
            while (from < end) {
                val worn = from / h
                val piece = if (worn < 0.45) end else h * (0.05 + 0.16 * rnd.nextDouble())
                val to = Math.min(end, from + piece)
                val p = Path2D.Double()
                p.moveTo(x + bow * Math.sin(from / h * Math.PI), from)
                p.quadTo(x + bow, (from + to) * 0.5, 0.5 + (x - 0.5) * (1.0 - 0.45 * to / h), to)
                g.stroke(g.tint, p, 0.0105 - 0.004 * to / h, tone)
                from = to + if (worn > 0.45) h * 0.05 * rnd.nextDouble() else h
            }
        }
        for (i in 0 until 6) {
            val x = 0.5 + rnd.nextGaussian() * 0.17
            val r = 0.006 + 0.014 * rnd.nextDouble()
            val y = h * (0.62 + 0.36 * rnd.nextDouble())
            g.tint.color = ArtCanvas.A
            g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2.4))
        }
    }
}
