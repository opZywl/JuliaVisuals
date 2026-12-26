/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.Ellipse2D
import java.awt.geom.Rectangle2D
import kotlin.math.cos
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture

internal class GalaxyCape : CapeStyle("galaxyCape") {
    private val main = color("color", "Deep Space", "The dark color between the stars.", 0x2A1A78)
    private val cloud = color("cloud", "Clouds", "The color of the gas clouds.", 0xC23BD8)
    private val bright = color("bright", "Bright Clouds", "The brightest part of the clouds.", 0x4FC8FF)
    private val trim = color("trim", "Trim", "The thin line around the cape.", 0xE8D6FF)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x150E33)
    override val art = ArtTexture("galaxy cape", 320, 512) { g ->
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        g.gloss.color = ArtCanvas.white(0.6)
        g.gloss.fill(sheet())
        weave(g, 0.10, 9L)
    }
    private val line = ArtTexture("galaxy trim", 320, 512) { g ->
        for (k in 0..1) {
            val r = Rectangle2D.Double(0.035 + k * 0.030, 0.020 + k * 0.030, 0.93 - k * 0.06, TALL - 0.055 - k * 0.060)
            g.stroke(g.tint, r, if (k == 0) 0.016 else 0.006, ArtCanvas.A)
            g.stroke(g.glow, r, if (k == 0) 0.016 else 0.006, ArtCanvas.white(0.5))
        }
        for (k in 0 until 3) {
            val e = Ellipse2D.Double(0.5 - 0.17 - k * 0.055, 0.66 - 0.17 - k * 0.055, 0.34 + k * 0.11, 0.34 + k * 0.11)
            g.stroke(g.tint, e, 0.005, ArtCanvas.fade(ArtCanvas.A, 0.8))
            g.stroke(g.glow, e, 0.005, ArtCanvas.white(0.5))
            val a = 0.7 + k * 2.2
            val r = 0.17 + k * 0.055
            val p = Ellipse2D.Double(0.5 + cos(a) * r - 0.018, 0.66 + sin(a) * r - 0.018, 0.036, 0.036)
            g.tint.color = ArtCanvas.A
            g.tint.fill(p)
            g.glow.color = ArtCanvas.white(0.8)
            g.glow.fill(p)
        }
        val sun = Ellipse2D.Double(0.455, 0.615, 0.09, 0.09)
        g.tint.color = ArtCanvas.A
        g.tint.fill(sun)
        g.glow.color = Color.WHITE
        g.glow.fill(sun)
        g.haloFromTint(0.02, 0.35f)
    }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(cloud), rgb(bright)).glow(-1, c.glow).effect(ArtLook.GALAXY, 1.0f, 1.55f)
    }

    override fun over(c: CosmeticContext, pass: FxPass) {
        if (pass != FxPass.TRANSLUCENT) return
        c.look.reset().palette(rgb(trim), rgb(trim), rgb(trim)).glow(rgb(trim), 0.7f * c.glow).surface(0.5f, 0.0f, 0.2f)
        sheet(c, line, 0.003)
    }

    override fun shed(c: CosmeticContext) {
        loose(c, 1.6, Flakes.Kind.STAR, 0.045, 1.5, rgb(bright), -0.05, 0.03, 0.4, 0.05, 0.05)
    }
}
