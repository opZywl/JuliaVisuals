/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class PlanetsHalo : HaloStyle("planets") {
    private val first = color("color", "Ringed Planet", "The planet with the ring.", 0xE9B872)
    private val second = color("second", "Blue Planet", "The small blue planet.", 0x3F8CFF)
    private val third = color("third", "Red Planet", "The little red planet.", 0xE2553D)
    private val path = color("path", "Orbits", "The thin lines of the orbits.", 0x9FB6FF)
    private val speed = percent("speed", "Speed", "How fast the planets move.", 0.0, 300.0, 100.0)

    override val level = 0.66

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val t = c.time * share(speed)
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.SATIN, 0.16f, rgb(path), max(0.5f, c.light)) {
                var s = around(c, t * 0.62, ORBITS[0])
                s.turnZ(0.42).turnX(0.35)
                Solid.ball(s, 0.0, 0.0, 0.0, 0.066, rgb(first), 0.12f)
                s.turnX(-PI / 2)
                Solid.lathe(s, 0.0, 0.0, 0.0, RING_R, RING_Z, 32, ColorUtil.brighten(rgb(first), 0.35f), 0.3f)
                s = around(c, t * 1.05 + 2.1, ORBITS[1])
                Solid.ball(s, 0.0, 0.0, 0.0, 0.046, rgb(second), 0.12f)
                Solid.ball(s, 0.082 * cos(t * 3.0), 0.020, 0.082 * sin(t * 3.0), 0.014, 0xFFDCE3F0.toInt(), 0.2f)
                s = around(c, t * 1.55 + 4.4, ORBITS[2])
                Solid.ball(s, 0.0, 0.0, 0.0, 0.031, rgb(third), 0.12f)
            }
            return
        }
        for (r in ORBITS) orbit(c, ring(c), r, tinted(rgb(path), 0.60f * c.glow))
        glow(c, around(c, t * 0.62, ORBITS[0]), 0.0, 0.0, 0.0, 0.28, rgb(first), 0.30f)
        glow(c, around(c, t * 1.05 + 2.1, ORBITS[1]), 0.0, 0.0, 0.0, 0.24, rgb(second), 0.38f)
        glow(c, around(c, t * 1.55 + 4.4, ORBITS[2]), 0.0, 0.0, 0.0, 0.16, rgb(third), 0.38f)
        val s = ring(c)
        for (k in 0 until 14) {
            val a = hash(k, 1) * PI * 2
            val r = 0.12 + 0.42 * hash(k, 2)
            val blink = max(0.0, sin(c.time * (1.0 + hash(k, 3)) + k * 1.7)).pow(3.0).toFloat()
            s.point(cos(a) * r, sin(a) * r, 0.16 * (hash(k, 4) - 0.3))
            Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.065 * c.size, 0.0f, tinted(-1, blink * 0.8f * c.glow))
        }
    }

    private companion object {
        val ORBITS = doubleArrayOf(0.440, 0.330, 0.225)
        val RING_R = doubleArrayOf(0.086, 0.122, 0.122, 0.086, 0.086)
        val RING_Z = doubleArrayOf(0.003, 0.003, -0.003, -0.003, 0.003)
    }
}
