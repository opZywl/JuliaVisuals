/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.LinearGradientPaint
import java.awt.geom.AffineTransform
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.render.ColorUtil

internal class TornCape : CapeStyle("tornCape") {
    private val main = color("color", "Fabric", "The color of the old fabric.", 0x34343E)
    private val dark = color("dark", "Worn Parts", "The dirty and burned edges.", 0x121217)
    private val thread = color("thread", "Stitches", "The thread holding the patches.", 0xA8293A)
    private val mist = toggle("mist", "Mist", "Dark mist comes off the edges.", true)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x1B1B22)
    override val art = ArtTexture("torn cape", 320, 512) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(dark), rgb(thread)).rim(ColorUtil.brighten(rgb(main), 0.4f), 0.35f).surface(0.12f, 0.0f, 0.4f)
    }

    override fun shed(c: CosmeticContext) {
        if (mist.get()) loose(c, 2.4, Flakes.Kind.SMOKE, 0.16, 1.5, rgb(dark), -0.06, -0.02, 0.5, 0.06)
    }

    private fun paint(g: ArtCanvas) {
        val rnd = Random(29L)
        g.tint.paint = LinearGradientPaint(0.0f, 0.0f, 0.0f, TALL.toFloat(), floatArrayOf(0.0f, 0.55f, 1.0f), arrayOf(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.15), ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.85)))
        g.tint.fill(sheet())
        weave(g, 0.38, 31L)
        for (i in 0 until 170) g.stroke(g.relief, Line2D.Double(0.0, i * TALL / 170, 1.0, i * TALL / 170 + 0.004 * (rnd.nextDouble() - 0.5)), 0.0022, ArtCanvas.black(0.16))
        patch(g, 0.60, 0.44, 0.24, 0.21, 0.12)
        patch(g, 0.13, 0.80, 0.19, 0.24, -0.09)
        var x = -0.03
        while (x < 1.02) {
            val w = 0.055 + 0.095 * rnd.nextDouble()
            val h = 0.10 + 0.40 * rnd.nextDouble() * rnd.nextDouble() + 0.05
            val lean = (rnd.nextDouble() - 0.5) * 0.06
            g.cut(Curves.lines(x, TALL + 0.01, x + w * 0.22, TALL - h * 0.45, x + w * 0.5 + lean, TALL - h, x + w * 0.74, TALL - h * 0.5, x + w, TALL + 0.01))
            x += w * (0.86 + 0.4 * rnd.nextDouble())
        }
        for (side in 0..1) {
            for (k in 0 until 5) {
                val y = 0.50 + k * 0.22 + 0.10 * rnd.nextDouble()
                val d = 0.03 + 0.07 * rnd.nextDouble()
                val e = if (side == 0) -0.01 else 1.01
                val i = if (side == 0) d else 1.0 - d
                g.cut(Curves.lines(e, y - 0.035, i, y + 0.010, e, y + 0.040))
            }
        }
        for (h in arrayOf(doubleArrayOf(0.40, 1.00, 0.055), doubleArrayOf(0.74, 0.90, 0.036), doubleArrayOf(0.30, 0.50, 0.026), doubleArrayOf(0.64, 1.20, 0.045))) {
            val p = DoubleArray(20)
            for (k in 0 until 10) {
                val a = PI * 2 * k / 10
                val q = h[2] * (0.55 + 0.75 * rnd.nextDouble())
                p[k * 2] = h[0] + cos(a) * q * 0.75
                p[k * 2 + 1] = h[1] + sin(a) * q * 1.25
            }
            g.cut(Curves.lines(*p))
        }
        g.shadeEdges(0.020, 0.75f)
    }

    private fun patch(g: ArtCanvas, x: Double, y: Double, w: Double, h: Double, turn: Double) {
        val p = Path2D.Double(Rectangle2D.Double(-w / 2, -h / 2, w, h))
        p.transform(AffineTransform.getRotateInstance(turn))
        p.transform(AffineTransform.getTranslateInstance(x + w / 2, y + h / 2))
        g.tint.color = ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, 0.55)
        g.tint.fill(p)
        val n = 26
        val xs = DoubleArray(n)
        val ys = DoubleArray(n)
        Curves.sample(p, n, true, xs, ys)
        for (i in 0 until n) {
            val a = atan2(ys[i] - (y + h / 2), xs[i] - (x + w / 2))
            g.stroke(g.tint, Line2D.Double(xs[i] - cos(a) * 0.015, ys[i] - sin(a) * 0.015, xs[i] + cos(a) * 0.015, ys[i] + sin(a) * 0.015), 0.008, ArtCanvas.C)
        }
    }
}
