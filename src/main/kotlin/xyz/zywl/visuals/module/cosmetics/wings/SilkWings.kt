/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.geom.Line2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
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
import xyz.zywl.visuals.render.ColorUtil

internal class SilkWings : WingStyle("silk") {
    private val first = color("color", "First Silk", "The warm ribbons.", 0xFFB08A)
    private val second = color("second", "Second Silk", "The ribbons in the middle.", 0xFF6FA8)
    private val third = color("third", "Third Silk", "The cool ribbons and the shine.", 0x9A6BFF)
    private val ribbons = count("ribbons", "Ribbons", "How many ribbons on each side.", 3, 7, 6)
    private val silk = ArtTexture("silk", 64, 256) { paint(it) }

    override val reach = 1.10
    override val lag = 0.9

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.GLOW) {
            halo(c, s, 0.55, 0.10, 2.0, rgb(second), 0.12f)
            halo(c, s, 0.75, -0.40, 1.6, rgb(third), 0.10f)
            return
        }
        val n = ribbons.getInt()
        val behind = seenFromBehind(c, s)
        val wide = spread(c).coerceIn(0.2, 1.2)
        for (k in 0 until n) {
            val i = if (behind) k else n - 1 - k
            val t = if (n == 1) 0.5 else i / (n - 1.0)
            val warm = if (t < 0.5) ColorUtil.lerpOklab(rgb(first), rgb(second), (t * 2.0).toFloat()) else ColorUtil.lerpOklab(rgb(second), rgb(third), (t * 2.0 - 1.0).toFloat())
            c.look.reset().palette(warm, ColorUtil.shade(warm, 0.72f), ColorUtil.lerp(rgb(third), -1, 0.35f)).effect(ArtLook.SILK, 1.0f, 1.0f).surface(0.9f, 0.0f, 0.6f)
            c.look.time = ((c.time + i * 1.7) % 3600.0).toFloat()
            c.look.light = 0.12f + 0.88f * c.light
            if (!ArtBatch.begin(silk, c.look)) return
            ribbon(c, s, i, t, wide)
            ArtBatch.end()
        }
    }

    private fun ribbon(c: CosmeticContext, s: WingBend, i: Int, t: Double, wide: Double) {
        val from = Math.toRadians(-80.0 + (58.0 + 80.0) * t * wide)
        val bend = -0.40 - 1.40 * t
        val length = 1.02 + 0.62 * sin(PI * min(1.0, t * 0.82 + 0.10))
        val width = 0.150 + 0.050 * sin(PI * t)
        val phase = c.time * 2.1 + i * 1.1
        val strong = 1.0 + 1.6 * min(1.0, c.move.beat / 0.4)
        val low = FLOOR / (reach * c.size)
        var x = 0.05
        var y = 0.05 - 0.08 * (1.0 - t)
        var first = -1
        for (k in 0..PARTS) {
            val u = k.toDouble() / PARTS
            val a = from + bend * u * u + 0.20 * sin(phase - u * 5.0) * u * strong * 0.6
            if (k > 0) {
                x = max(0.05, x + cos(a) * length / PARTS)
                y += sin(a) * length / PARTS
            }
            val hang = if (y >= low + REST) y else low + REST * exp((y - low - REST) / REST)
            val z = (i - 2.5) * 0.012 + 0.055 * sin(phase * 1.2 - u * 6.5 + i) * u * strong
            val twist = 0.55 * sin(phase * 0.8 - u * 4.6 + i * 2.0) * (0.3 + 0.7 * u)
            val half = width * 0.5 * min(1.0, 0.42 + u * 2.4) * (1.0 - 0.10 * u)
            for (j in 0..2) {
                val v = j - 1.0
                val ox = -sin(a) * v * half * cos(twist)
                val oy = cos(a) * v * half * cos(twist)
                s.map(x + ox, hang + oy, z + v * half * sin(twist) - (if (j == 1) 0.0 else 0.012), sin(a) * sin(twist) + v * 0.35 * -sin(a), -cos(a) * sin(twist) + v * 0.35 * cos(a), cos(twist))
                val at = ArtBatch.vertex(s, j * 0.5, u, -1)
                if (first < 0) first = at
            }
        }
        ArtBatch.grid(first, 3, PARTS + 1)
    }

    override fun shed(c: CosmeticContext) {
        both(c) { s, side -> loose(c, s, if (side > 0) 0 else 1, 1.8, Flakes.Kind.STAR, 0.3, 1.2, -0.8, 0.6, 0.045, 1.5, if (c.rnd() < 0.5) rgb(first) else rgb(third), 0.05, 0.02, 0.4, 0.05, 0.05) }
    }

    private fun paint(g: ArtCanvas) {
        val h = g.tall
        val body = Curves.lines(0.03, 0.0, 0.97, 0.0, 0.97, h * 0.985, 0.5, h * 0.915, 0.03, h * 0.985)
        g.tint.color = ArtCanvas.A
        g.tint.fill(body)
        g.gloss.color = ArtCanvas.white(0.8)
        g.gloss.fill(body)
        g.clip(body)
        for (x in doubleArrayOf(0.055, 0.945)) {
            g.stroke(g.tint, Line2D.Double(x, 0.0, x, h), 0.045, ArtCanvas.B)
            g.stroke(g.relief, Line2D.Double(x + (if (x < 0.5) 0.05 else -0.05), 0.0, x + (if (x < 0.5) 0.05 else -0.05), h), 0.020, ArtCanvas.white(0.35))
        }
        for (i in 0 until 40) g.stroke(g.relief, Line2D.Double(i / 40.0, 0.0, i / 40.0, h), 0.006, if (i % 2 == 0) ArtCanvas.black(0.07) else ArtCanvas.white(0.06))
        g.clip(null)
    }

    private companion object {
        const val PARTS = 22
        const val FLOOR = -1.24
        const val REST = 0.22
    }
}
