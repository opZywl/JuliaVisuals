/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import java.awt.Color
import java.awt.geom.Line2D
import java.util.Random
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.module.cosmetics.art.Curves

internal class DragonflyWings : WingStyle("dragonfly") {
    private val main = color("color", "Glass", "The tint of the clear wings.", 0xBFEFFF)
    private val veins = color("veins", "Veins", "The fine net of veins.", 0x123A52)
    private val mark = color("mark", "Marks", "The small dark mark near each tip.", 0x0E8FB8)

    override val reach = 1.18
    override val lag = 0.35
    override val curl = -0.05
    override val beat = 0.55
    override val pace = 3.4
    override val bias = -0.12
    private val fore = Panel(0.0, -0.12, 1.36, 0.22, 0.0, 0.0, 0.02)
    private val hind = Panel(0.0, -0.24, 1.22, 0.14, 0.0, 0.0, 0.02)
    private val foreArt = ArtTexture("dragonfly fore", 1024, 256) { paint(it, 0.0) }
    private val hindArt = ArtTexture("dragonfly hind", 1024, 320) { paint(it, 0.035) }

    override fun uses(pass: FxPass): Boolean = pass != FxPass.SOLID

    override fun wing(c: CosmeticContext, s: WingBend, side: Int, pass: FxPass) {
        if (pass == FxPass.GLOW) {
            halo(c, s, 0.6, 0.15, 1.6, rgb(main), 0.10f)
            return
        }
        val buzz = 0.10 * sin(c.time * 46.0) * (0.35 + (c.move.beat / 0.3).coerceIn(0.0, 1.0))
        val folded = (1.0 - spread(c)).coerceIn(0.0, 1.0)
        draw(c, hind, hindArt, bend(c, side, late = 2.2, dz = -0.01, open = 0.04 - buzz), -0.42 + 0.30 * folded)
        draw(c, fore, foreArt, bend(c, side, dz = 0.02, open = buzz), 0.34 - 0.75 * folded)
    }

    private fun draw(c: CosmeticContext, panel: Panel, art: ArtTexture, s: WingBend, turn: Double) {
        c.look.reset().palette(rgb(main), rgb(veins), rgb(mark)).rim(rgb(main), 0.8f).surface(1.0f, 0.55f, 0.5f)
        c.look.light = 0.3f + 0.7f * c.light
        c.look.time = (c.time % 3600.0).toFloat()
        c.look.soft = true
        if (!ArtBatch.begin(art, c.look)) return
        panel.draw(s, turn, 0.0, 1.0, -1)
        ArtBatch.end()
    }

    private fun paint(g: ArtCanvas, belly: Double) {
        val h = g.tall
        val shape = Curves.closed(
            0.005, h * 0.50, 0.06, h * 0.36, 0.20, h * 0.22, 0.45, h * 0.13, 0.72, h * 0.11, 0.90, h * 0.17, 0.985, h * 0.33,
            0.965, h * 0.55, 0.86, h * 0.74, 0.66, h * 0.84 + belly, 0.40, h * 0.86 + belly, 0.18, h * 0.76 + belly, 0.05, h * 0.60,
        )
        g.tint.color = ArtCanvas.fade(ArtCanvas.A, 0.34)
        g.tint.fill(shape)
        g.gloss.color = Color.WHITE
        g.gloss.fill(shape)
        g.clip(shape)
        val rnd = Random(11L)
        val rows = 7
        for (r in 1 until rows) {
            val y = h * (0.12 + 0.76 * r / rows)
            g.stroke(g.tint, Curves.open(0.0, h * 0.5, 0.18, h * 0.5 + (y - h * 0.5) * 0.55, 0.5, y, 0.98, h * 0.36 + (y - h * 0.36) * 0.62), 0.0034, ArtCanvas.fade(ArtCanvas.B, 0.95))
        }
        for (i in 0 until 210) {
            val x = 0.05 + 0.93 * rnd.nextDouble()
            val y = h * (0.12 + 0.78 * rnd.nextDouble())
            g.stroke(g.tint, Line2D.Double(x, y, x + 0.006 * (rnd.nextDouble() - 0.5), y + h * 0.105), 0.0022, ArtCanvas.fade(ArtCanvas.B, 0.85))
        }
        g.stroke(g.tint, Curves.open(0.0, h * 0.49, 0.06, h * 0.35, 0.20, h * 0.21, 0.45, h * 0.125, 0.72, h * 0.105, 0.90, h * 0.16), 0.011, ArtCanvas.B)
        g.stroke(g.tint, shape, 0.0065, ArtCanvas.B)
        g.tint.color = ArtCanvas.C
        g.tint.fill(Curves.closed(0.80, h * 0.115, 0.875, h * 0.14, 0.885, h * 0.25, 0.80, h * 0.22))
        g.clip(null)
    }
}
