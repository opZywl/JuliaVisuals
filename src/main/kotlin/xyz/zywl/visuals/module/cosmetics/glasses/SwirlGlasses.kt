/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import java.awt.Color
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class SwirlGlasses : GlassesStyle("swirls") {
    private val main = color("color", "Frame", "The color of the thick frame.", 0x17171D)
    private val glass = color("glass", "Lenses", "The color of the lenses.", 0xF4F9FF)
    private val swirl = color("swirl", "Swirls", "The color of the spirals.", 0x33466E)
    private val spin = percent("spin", "Spin", "How fast the spirals turn.", 0.0, 300.0, 100.0)
    private val rims = Rims(Rims.circle(), 0.131, 0.108, 0.108, n = 40)
    private val art = ArtTexture("swirl", 256, 256) { paint(it) }

    override fun uses(pass: FxPass): Boolean = pass == FxPass.SOLID

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.14f, -1) {
            rims.ring(s, 0.0130, 1.0, body, 0.08f)
            link(s, 0.028, 0.012, 0.012, 0.0110, 0.95, body, 0.08f)
            arms(c, 0.244, 0.012, 0.0085, 1.4, body, body, 0.08f)
        }
        c.look.reset().palette(rgb(glass), rgb(swirl), -1).surface(1.0f, 0.0f, 0.0f).rim(-1, 0.3f)
        c.look.light = c.light
        if (!ArtBatch.begin(art, c.look)) return
        for (side in intArrayOf(1, -1)) {
            val turn = c.time * 1.9 * share(spin) * side
            var first = -1
            for (r in 0 until 7) {
                for (k in 0 until 7) {
                    val u = k / 3.0 - 1.0
                    val v = 1.0 - r / 3.0
                    val x = (u * cos(turn) - v * sin(turn)) * RADIUS
                    val y = (u * sin(turn) + v * cos(turn)) * RADIUS
                    val d = min(1.0, (x * x + y * y) / (RADIUS * RADIUS))
                    s.map(side * 0.131 + x, y, 0.004 + 0.018 * (1.0 - d), 3.4 * x, 3.4 * y, 1.0)
                    val at = ArtBatch.vertex(s, if (side > 0) k / 6.0 else 1.0 - k / 6.0, r / 6.0, -1)
                    if (first < 0) first = at
                }
            }
            ArtBatch.grid(first, 7, 7)
        }
        ArtBatch.end()
    }

    private fun paint(g: ArtCanvas) {
        val disc = Ellipse2D.Double(0.01, 0.01, 0.98, 0.98)
        g.tint.color = ArtCanvas.A
        g.tint.fill(disc)
        g.gloss.color = Color.WHITE
        g.gloss.fill(disc)
        val p = Path2D.Double()
        val n = 150
        for (i in 0..n) {
            val t = i.toDouble() / n
            val a = t * PI * 2.0 * 3.4
            val r = 0.02 + 0.44 * t
            if (i == 0) p.moveTo(0.5 + cos(a) * r, 0.5 + sin(a) * r) else p.lineTo(0.5 + cos(a) * r, 0.5 + sin(a) * r)
        }
        g.stroke(g.tint, p, 0.040, ArtCanvas.B)
    }

    private companion object {
        const val RADIUS = 0.108
    }
}
