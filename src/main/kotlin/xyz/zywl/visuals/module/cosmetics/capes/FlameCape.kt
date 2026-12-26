/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.geom.Ellipse2D
import java.awt.geom.Rectangle2D
import java.util.Random
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class FlameCape : CapeStyle("flameCape") {
    private val main = color("color", "Fabric", "The color of the fabric.", 0x17111A)
    private val fire = color("fire", "Fire", "The color of the fire.", 0xFF7A1C)
    private val deep = color("deep", "Edges", "The edges of the fire.", 0xB81408)
    private val core = color("core", "Core", "The hottest part of the fire.", 0xFFF0A8)
    override val lining = color("lining", "Lining", "The color of the inside.", 0x5E0F0A)
    override val art = ArtTexture("flame cape", 320, 512) { g ->
        g.tint.color = ArtCanvas.A
        g.tint.fill(sheet())
        weave(g, 0.22, 23L)
        val rnd = Random(3L)
        g.tint.color = ArtCanvas.fade(ArtCanvas.B, 0.45)
        for (i in 0 until 40) {
            val x = rnd.nextDouble()
            val y = 0.15 + 0.9 * rnd.nextDouble()
            val r = 0.003 + 0.007 * rnd.nextDouble()
            g.tint.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
            g.glow.color = ArtCanvas.white(0.7)
            g.glow.fill(Ellipse2D.Double(x - r, y - r, r * 2, r * 2))
        }
        frame(g, 0.016, 0.014, ArtCanvas.B, 0.4)
    }
    private val flames = ArtTexture("cape flames", 128, 128) { g ->
        g.tint.color = ArtCanvas.A
        g.tint.fill(Rectangle2D.Double(0.0, 0.0, 1.0, 1.0))
    }

    override fun look(c: CosmeticContext, look: ArtLook) {
        look.palette(rgb(main), rgb(fire), rgb(core)).glow(rgb(fire), 0.6f * c.glow).rim(rgb(fire), 0.35f).surface(0.25f, 0.0f, 0.3f)
    }

    override fun over(c: CosmeticContext, pass: FxPass) {
        if (pass == FxPass.GLOW) {
            val o = (CapeCloth.ROWS - 3) * CapeCloth.COLUMNS + CapeCloth.COLUMNS / 2
            Vfx.sprite(Textures.GLOW, c.cloth.x[o], c.cloth.y[o], c.cloth.z[o] + 0.05, 1.2 * c.size, 0.0f, tinted(rgb(fire), 0.20f * c.glow))
            return
        }
        if (pass != FxPass.TRANSLUCENT) return
        c.look.reset().palette(rgb(fire), rgb(deep), rgb(core)).glow(-1, 1.0f).effect(ArtLook.FIRE, 0.10f, 1.0f)
        c.look.soft = true
        sheet(c, flames, 0.004, 1.42, 0.02)
    }

    override fun shed(c: CosmeticContext) {
        loose(c, 5.0, Flakes.Kind.EMBER, 0.032, 1.2, rgb(fire), 0.40, -0.30, 0.6, 0.08)
    }
}
