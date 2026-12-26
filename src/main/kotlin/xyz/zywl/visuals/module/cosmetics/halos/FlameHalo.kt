/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.cos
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
import xyz.zywl.visuals.render.Textures

internal class FlameHalo : HaloStyle("flame") {
    private val main = color("color", "Flame", "The color of the fire.", 0xFF8A1E)
    private val deep = color("deep", "Edges", "The color of the edges of the fire.", 0xD81E08)
    private val core = color("core", "Core", "The hottest part.", 0xFFF3B0)
    private val art = ArtTexture("flame ring", 256, 256) { g ->
        g.tint.color = ArtCanvas.A
        g.tint.fill(Curves.closed(0.10, 0.02, 0.50, -0.02, 0.90, 0.02, 0.88, 0.40, 0.66, 0.78, 0.50, 0.99, 0.34, 0.78, 0.12, 0.40))
    }

    override val level = 0.66

    override fun uses(pass: FxPass): Boolean = pass != FxPass.SOLID

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = ring(c)
        if (pass == FxPass.GLOW) {
            val flick = (0.85 + 0.15 * sin(c.time * 11.0) * sin(c.time * 7.3)).toFloat()
            loop(c, s, RADIUS, 0.22, tinted(rgb(main), 0.26f * flick * c.glow))
            loop(c, s, RADIUS, 0.055, tinted(rgb(core), 0.30f * flick * c.glow))
            glow(c, s, 0.0, 0.0, 0.05, 1.35, rgb(main), 0.22f * flick)
            return
        }
        c.look.reset().palette(rgb(main), rgb(deep), rgb(core)).glow(-1, 1.0f).effect(ArtLook.FIRE, 0.75f, 1.0f)
        c.look.time = (c.time % 3600.0).toFloat()
        c.look.soft = true
        if (!ArtBatch.begin(art, c.look)) return
        val n = 18
        for (i in 0 until n) {
            val a = PI * 2 * i / n + 0.08 * sin(c.time * 2.0 + i)
            val tall = 0.235 + 0.085 * sin(c.time * 5.3 + i * 2.1) + 0.05 * hash(i, 2)
            val wide = 0.082
            val seed = ColorUtil.lerp(0xFF000000.toInt(), 0xFFFF0000.toInt(), hash(i, 5).toFloat()) or 0x00FFFF
            var first = -1
            for (r in 0..4) {
                val v = r / 4.0
                val out = RADIUS + 0.045 * v * v
                for (k in 0..1) {
                    val b = a + (k - 0.5) * 2.0 * wide / RADIUS * (1.0 - 0.15 * v)
                    s.map(cos(b) * out, sin(b) * out, -0.010 + tall * v, cos(b), sin(b), 0.3)
                    val at = ArtBatch.vertex(s, k.toDouble(), v, seed)
                    if (first < 0) first = at
                }
            }
            ArtBatch.grid(first, 2, 5)
        }
        ArtBatch.end()
    }

    override fun shed(c: CosmeticContext) {
        repeat(c.due(0, 9.0)) {
            val a = c.rnd(0.0, PI * 2)
            release(c, ring(c), cos(a) * RADIUS, sin(a) * RADIUS, 0.10, Flakes.Kind.EMBER, 0.030, 0.9, rgb(main), 0.55, -0.35, 0.6, 0.08, 0.06)
        }
    }

    private companion object {
        const val RADIUS = 0.265
    }
}
