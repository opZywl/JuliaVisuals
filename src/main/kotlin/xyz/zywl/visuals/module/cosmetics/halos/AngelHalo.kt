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
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class AngelHalo : HaloStyle("angelHalo") {
    private val main = color("color", "Ring", "The color of the ring.", 0xFFD45E)
    private val light = color("light", "Light", "The light around the ring.", 0xFFF0B8)
    private val sparkles = toggle("sparkles", "Sparkles", "Little lights run around the ring.", true)

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = ring(c)
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.SATIN, 0.75f, rgb(light), 1.0f) { torus(s, RADIUS, 0.021, 0.8, ColorUtil.brighten(rgb(main), 0.12f), 0.5f) }
            return
        }
        val breath = (0.88 + 0.12 * sin(c.time * 2.0)).toFloat()
        loop(c, s, RADIUS, 0.24, tinted(rgb(main), 0.26f * breath * c.glow))
        loop(c, s, RADIUS, 0.10, tinted(rgb(light), 0.34f * breath * c.glow))
        glow(c, s, 0.0, 0.0, 0.0, 1.25, rgb(main), 0.13f * breath)
        if (!sparkles.get()) return
        for (k in 0 until 5) {
            val a = c.time * 0.9 + k * PI * 2 / 5
            val blink = (0.55 + 0.45 * sin(c.time * 4.1 + k * 1.9)).toFloat()
            s.point(cos(a) * RADIUS, sin(a) * RADIUS, 0.012)
            Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.15 * c.size * blink, 0.0f, tinted(-1, blink * c.glow))
        }
    }

    override fun shed(c: CosmeticContext) {
        if (!sparkles.get()) return
        repeat(c.due(0, 3.0)) {
            val a = c.rnd(0.0, PI * 2)
            release(c, ring(c), cos(a) * RADIUS, sin(a) * RADIUS, 0.0, Flakes.Kind.STAR, 0.045, 1.2, rgb(light), -0.05, 0.02, 0.5, 0.05, 0.05)
        }
    }

    private companion object {
        const val RADIUS = 0.255
    }
}
