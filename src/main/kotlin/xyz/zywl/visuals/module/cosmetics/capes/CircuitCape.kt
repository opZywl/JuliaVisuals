/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Random
import kotlin.math.abs
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class CircuitCape : CapeStyle("circuitCape") {
    private val main = color("color", "Board", "The color of the board.", 0x07221C)
    private val copper = color("copper", "Traces", "The color of the resting traces.", 0x126B52)
    private val chip = color("chip", "Chip", "The color of the chip.", 0x0B0E12)
    private val light = color("light", "Light", "The pulses running along the traces.", 0x3DFFB4)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x041410)
    override val art = ArtTexture("circuit cape", 640, 1024) { paint(it) }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(copper), rgb(chip)).glow(rgb(light), 1.05f * c.glow).effect(ArtLook.PULSE, 1.0f, 0.0f).rim(rgb(light), 0.18f).surface(0.18f, 0.0f, 0.2f)
    }

    private fun paint(g: ArtCanvas) {
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        val rnd = Random(37L)
        val step = 1.0 / 26.0
        val used = HashSet<Int>()
        for (i in 0 until 64) {
            var x = 1 + rnd.nextInt(24)
            var y = 1 + rnd.nextInt(39)
            if (abs(x - 13) < 5 && abs(y - 18) < 5) continue
            var dx = Math.signum((x - 13).toDouble()).toInt()
            var dy = Math.signum((y - 18).toDouble()).toInt()
            if (rnd.nextBoolean()) dx = 0 else if (rnd.nextBoolean()) dy = 0
            if (dx == 0 && dy == 0) dy = 1
            val p = Path2D.Double()
            p.moveTo(x * step, y * step)
            val x0 = x
            val y0 = y
            var moved = 0
            for (k in 0 until 5 + rnd.nextInt(9)) {
                val nx = x + dx
                val ny = y + dy
                if (nx < 1 || nx > 25 || ny < 1 || ny > 40 || !used.add(nx * 64 + ny)) break
                x = nx
                y = ny
                p.lineTo(x * step, y * step)
                moved++
                if (rnd.nextInt(3) == 0) {
                    val t = dx
                    if (dx != 0 && dy != 0) {
                        if (rnd.nextBoolean()) dx = 0 else dy = 0
                    } else {
                        dx = if (dx == 0) (if (rnd.nextBoolean()) 1 else -1) else dx
                        dy = if (dy == 0) (if (rnd.nextBoolean()) 1 else -1) else dy
                        if (rnd.nextBoolean()) dx = t
                        if (dx == 0 && dy == 0) dy = 1
                    }
                }
            }
            if (moved < 2) continue
            trace(g, p, rnd.nextInt(256))
            pad(g, x0 * step, y0 * step)
            pad(g, x * step, y * step)
        }
        val body = Rectangle2D.Double(0.34, 0.53, 0.32, 0.32)
        for (k in 0 until 7) {
            val o = 0.365 + k * 0.045
            for (l in arrayOf(
                Line2D.Double(o, 0.44, o, 0.94),
                Line2D.Double(0.25, o + 0.19, 0.75, o + 0.19),
            )) trace(g, Path2D.Double(l), 40 * k)
        }
        g.tint.color = ArtCanvas.C
        g.tint.fill(body)
        g.glow.color = Color.BLACK
        g.glow.fill(body)
        g.stroke(g.relief, body, 0.012, ArtCanvas.white(0.5))
        val k = 0.24 / 128.0
        val at = AffineTransform(k, 0.0, 0.0, k, 0.5 - 65.0 * k, 0.69 - 64.0 * k)
        val mark = Curves.svg("M84 18L96 18L96 78C96 104 78 116 58 116C40 116 28 104 28 88L42 88C42 98 48 103 58 103C72 103 82 95 82 78L82 31L64 31L64 18z")
        mark.transform(at)
        g.glow.color = Color.WHITE
        g.glow.fill(mark)
        g.gloss.color = Color(20, 20, 20)
        g.gloss.fill(mark)
        g.bloomGlow(0.010, 0.55f)
    }

    private fun trace(g: ArtCanvas, p: Path2D.Double, phase: Int) {
        g.stroke(g.tint, p, 0.013, ArtCanvas.B)
        g.stroke(g.glow, p, 0.010, Color.WHITE)
        g.stroke(g.gloss, p, 0.030, Color(phase, phase, phase))
    }

    private fun pad(g: ArtCanvas, x: Double, y: Double) {
        g.tint.color = ArtCanvas.B
        g.tint.fill(Ellipse2D.Double(x - 0.013, y - 0.013, 0.026, 0.026))
        g.glow.color = Color.WHITE
        g.glow.fill(Ellipse2D.Double(x - 0.012, y - 0.012, 0.024, 0.024))
        g.tint.color = ArtCanvas.A
        g.tint.fill(Ellipse2D.Double(x - 0.005, y - 0.005, 0.010, 0.010))
        g.glow.color = Color.BLACK
        g.glow.fill(Ellipse2D.Double(x - 0.005, y - 0.005, 0.010, 0.010))
    }
}
