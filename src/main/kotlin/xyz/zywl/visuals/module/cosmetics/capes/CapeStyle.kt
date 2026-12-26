/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.capes

import java.awt.Color
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.util.Random
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.CosmeticStyle
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.ArtCanvas
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.ArtTexture
import xyz.zywl.visuals.setting.ColorSetting

internal abstract class CapeStyle(key: String) : CosmeticStyle(key) {
    protected abstract val art: ArtTexture
    protected abstract val lining: ColorSetting

    protected abstract fun look(c: CosmeticContext, look: ArtLook)

    protected open fun over(c: CosmeticContext, pass: FxPass) {
    }

    final override fun draw(c: CosmeticContext, pass: FxPass) {
        if (pass == FxPass.SOLID) {
            c.cloth.shape(c, WIDTH * c.open, LENGTH * c.size, c.strength)
            c.look.reset()
            look(c, c.look)
            sheet(c, art, 0.0)
            val inside = rgb(lining)
            c.look.reset().palette(inside, inside, inside).surface(0.12f, 0.0f, 0.4f)
            sheet(c, art, -0.009)
        }
        over(c, pass)
    }

    protected fun sheet(c: CosmeticContext, art: ArtTexture, out: Double, from: Double = 0.0, to: Double = 1.0) {
        c.look.light = c.light
        c.look.time = (c.time % 3600.0).toFloat()
        if (!ArtBatch.begin(art, c.look)) return
        val cloth = c.cloth
        for (r in 0 until CapeCloth.ROWS) {
            val v = r / (CapeCloth.ROWS - 1.0)
            for (k in 0 until CapeCloth.COLUMNS) {
                val o = r * CapeCloth.COLUMNS + k
                ArtBatch.vertex(
                    cloth.x[o] + cloth.nx[o] * out, cloth.y[o] + cloth.ny[o] * out, cloth.z[o] + cloth.nz[o] * out,
                    k / (CapeCloth.COLUMNS - 1.0), from + (to - from) * v, cloth.nx[o], cloth.ny[o], cloth.nz[o], -1,
                )
            }
        }
        ArtBatch.grid(0, CapeCloth.COLUMNS, CapeCloth.ROWS)
        ArtBatch.end()
    }

    protected fun loose(
        c: CosmeticContext, perSecond: Double, kind: Flakes.Kind, size: Double, life: Double, color: Int,
        rise: Double, pull: Double, drag: Double, swing: Double, spread: Double = 0.10,
    ) {
        repeat(c.due(0, perSecond)) {
            val r = c.rnd(CapeCloth.ROWS * 0.45, CapeCloth.ROWS - 0.01).toInt()
            val o = r * CapeCloth.COLUMNS + c.rnd(0.0, CapeCloth.COLUMNS - 0.01).toInt()
            release(c, c.place.reset(), c.cloth.x[o], c.cloth.y[o], c.cloth.z[o] + 0.02, kind, size, life, color, rise, pull, drag, swing, spread)
        }
    }

    protected companion object {
        const val WIDTH = 0.60
        const val LENGTH = 1.02
        const val TALL = 1.6

        fun sheet(): Rectangle2D.Double = Rectangle2D.Double(0.0, 0.0, 1.0, TALL)

        fun weave(g: ArtCanvas, strength: Double, seed: Long) {
            val rnd = Random(seed)
            for (i in 0 until 130) {
                val x = rnd.nextDouble()
                val y = rnd.nextDouble() * TALL
                val l = 0.10 + 0.4 * rnd.nextDouble()
                g.stroke(g.relief, Line2D.Double(x, y, x + 0.01 * (rnd.nextDouble() - 0.5), y + l), 0.004 + 0.006 * rnd.nextDouble(), if (i % 2 == 0) ArtCanvas.black(strength * rnd.nextDouble()) else ArtCanvas.white(strength * rnd.nextDouble()))
            }
        }

        fun frame(g: ArtCanvas, inset: Double, width: Double, color: Color, shine: Double) {
            val r = Rectangle2D.Double(inset, inset * 0.6, 1.0 - inset * 2.0, TALL - inset * 1.6)
            g.stroke(g.tint, r, width, color)
            g.stroke(g.gloss, r, width, ArtCanvas.white(shine))
            g.stroke(g.relief, r, width, ArtCanvas.white(0.18))
            g.stroke(g.relief, r, width * 0.35, ArtCanvas.white(0.35))
        }
    }
}
