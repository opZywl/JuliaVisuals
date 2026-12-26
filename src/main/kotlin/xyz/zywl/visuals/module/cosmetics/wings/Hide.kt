/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.LinearGradientPaint
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class Hide(
    private val seed: Int,
    private val tears: Int = 0,
    private val veins: Double = 0.6,
    private val glowVeins: Double = 0.0,
    private val folds: Double = 0.35,
    private val edge: Double = 0.75,
    private val holes: Int = 0,
) {
    fun texture(name: String): ArtTexture = ArtTexture(name, 256, 256) { paint(it) }

    private fun paint(g: ArtCanvas) {
        val rnd = Random(seed * 6151L)
        val all = Rectangle2D.Double(0.0, 0.0, 1.0, 1.0)
        g.tint.paint = LinearGradientPaint(
            0.0f, 0.0f, 0.0f, 1.0f, floatArrayOf(0.0f, 0.45f, 1.0f),
            arrayOf(ArtCanvas.mix(ArtCanvas.A, ArtCanvas.C, 0.25), ArtCanvas.A, ArtCanvas.mix(ArtCanvas.A, ArtCanvas.B, edge)),
        )
        g.tint.fill(all)
        g.gloss.color = ArtCanvas.white(0.45)
        g.gloss.fill(all)
        for (i in 0 until 46) {
            val u = 0.03 + 0.94 * rnd.nextDouble()
            val p = Path2D.Double()
            p.moveTo(0.5 + (u - 0.5) * 0.7, 0.0)
            p.quadTo(u + (rnd.nextDouble() - 0.5) * 0.06, 0.45, u + (rnd.nextDouble() - 0.5) * 0.10, 0.55 + 0.45 * rnd.nextDouble())
            val a = folds * (0.3 + 0.7 * rnd.nextDouble())
            g.stroke(g.relief, p, 0.006 + 0.012 * rnd.nextDouble(), if (i % 2 == 0) ArtCanvas.black(a * 0.5) else ArtCanvas.white(a * 0.4))
        }
        for (side in 0..1) {
            for (i in 0 until 6) vein(g, rnd, side, 0.06 + 0.15 * i + 0.05 * rnd.nextDouble())
        }
        for (side in 0..1) {
            val x = side.toDouble()
            for (k in 0 until 5) g.stroke(g.relief, Line2D.Double(x, 0.0, x, 1.0), 0.05 + 0.055 * k, ArtCanvas.black(0.085))
        }
        g.stroke(g.relief, Line2D.Double(0.0, 1.0, 1.0, 1.0), 0.035, ArtCanvas.black(0.35))
        for (i in 0 until tears) tear(g, rnd, (i + 0.25 + 0.5 * rnd.nextDouble()) / tears)
        for (i in 0 until holes) hole(g, rnd)
        if (glowVeins > 0.0) g.bloomGlow(0.02, 0.5f)
    }

    private fun vein(g: ArtCanvas, rnd: Random, side: Int, v: Double) {
        var x = side.toDouble()
        var y = v
        var a = if (side == 0) 0.75 else PI - 0.75
        var w = 0.016
        val p = Path2D.Double()
        p.moveTo(x, y)
        for (k in 0 until 9) {
            a += (rnd.nextDouble() - 0.5) * 0.55 + (PI * 0.5 - a) * 0.10
            x += cos(a) * 0.055
            y += sin(a) * 0.055
            p.lineTo(x, y)
            if (k == 3 || k == 5) twig(g, rnd, x, y, a + (if (rnd.nextBoolean()) 0.7 else -0.7), w * 0.7)
        }
        w = 0.013
        g.stroke(g.tint, p, w, ArtCanvas.fade(ArtCanvas.C, veins))
        g.stroke(g.relief, p, w * 0.8, ArtCanvas.white(0.22 * veins))
        if (glowVeins > 0.0) g.stroke(g.glow, p, w, ArtCanvas.white(glowVeins))
    }

    private fun twig(g: ArtCanvas, rnd: Random, x0: Double, y0: Double, a0: Double, w: Double) {
        var x = x0
        var y = y0
        var a = a0
        val p = Path2D.Double()
        p.moveTo(x, y)
        for (k in 0 until 5) {
            a += (rnd.nextDouble() - 0.5) * 0.6
            x += cos(a) * 0.045
            y += sin(a) * 0.045
            p.lineTo(x, y)
        }
        g.stroke(g.tint, p, w * 0.6, ArtCanvas.fade(ArtCanvas.C, veins * 0.8))
        if (glowVeins > 0.0) g.stroke(g.glow, p, w * 0.6, ArtCanvas.white(glowVeins * 0.8))
    }

    private fun tear(g: ArtCanvas, rnd: Random, u: Double) {
        val deep = 0.16 + 0.34 * rnd.nextDouble() * rnd.nextDouble()
        val wide = 0.035 + 0.05 * rnd.nextDouble()
        val lean = (rnd.nextDouble() - 0.5) * 0.12
        g.cut(Curves.lines(u - wide, 1.02, u - wide * 0.5 + lean * 0.4, 1.0 - deep * 0.55, u + lean, 1.0 - deep, u + wide * 0.7 + lean * 0.4, 1.0 - deep * 0.45, u + wide, 1.02))
    }

    private fun hole(g: ArtCanvas, rnd: Random) {
        val x = 0.2 + 0.6 * rnd.nextDouble()
        val y = 0.35 + 0.42 * rnd.nextDouble()
        val r = 0.03 + 0.045 * rnd.nextDouble()
        val pts = DoubleArray(18)
        for (i in 0 until 9) {
            val a = PI * 2 * i / 9
            val q = r * (0.6 + 0.7 * rnd.nextDouble())
            pts[i * 2] = x + cos(a) * q * 0.7
            pts[i * 2 + 1] = y + sin(a) * q * 1.3
        }
        g.cut(Curves.lines(*pts))
    }
}
