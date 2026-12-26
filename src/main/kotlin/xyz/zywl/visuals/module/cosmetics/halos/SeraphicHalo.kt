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
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class SeraphicHalo : HaloStyle("seraphic") {
    private val material = made(Material.GOLD, "What the sun is made of.")
    private val main = color("color", "Custom Color", "The color of a Custom material.", 0xF3C75B)
    private val light = color("light", "Light", "The light behind the head.", 0xFFE7A0)
    private val rays = count("rays", "Rays", "How many rays the sun has.", 8, 24, 16)
    private val side = DoubleArray(4)
    private val high = DoubleArray(4)

    override val level = 0.27
    override val floats = 0.35

    private fun sun(c: CosmeticContext, spin: Double): Placed {
        val s = c.place.reset().at(0.0, height(c), -0.360).turnX(c.tilt * 0.5).turnZ(spin)
        s.scale = c.size
        return s
    }

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val spin = c.time * 0.16
        val n = rays.getInt()
        if (pass == FxPass.SOLID) {
            val metal = metal(material, main)
            mesh(c, material.get(), Finish.METALLIC, 0.45f, rgb(light), max(0.45f, c.light)) {
                val s = sun(c, spin)
                for (i in 0 until n) {
                    val a = PI * 2 * i / n
                    val long = i % 2 == 0
                    val w = (if (long) 0.030 else 0.019) * 16.0 / max(12, n)
                    for (k in SHAPE.indices) {
                        side[k] = w * SHAPE[k]
                        high[k] = 0.014 * SHAPE[k]
                    }
                    val r = 0.345
                    Solid.ridge(s, cos(a) * r, sin(a) * r, 0.0, a, if (long) 0.235 else 0.125, 0.0, side, side, high, metal, metal, 0.55f)
                }
                Solid.lathe(s, 0.0, 0.0, 0.0, RING_R, RING_Z, 48, metal, 0.45f)
                val back = sun(c, -spin * 1.6)
                torus(back, 0.262, 0.0085, 1.0, metal, 0.5f)
                for (k in 0 until 12) {
                    val a = PI * 2 * k / 12
                    Solid.ball(back, cos(a) * 0.262, sin(a) * 0.262, 0.0, if (k % 3 == 0) 0.018 else 0.011, metal, 0.7f)
                }
            }
            return
        }
        val s = sun(c, spin)
        val breath = (0.85 + 0.15 * sin(c.time * 1.6)).toFloat()
        glow(c, s, 0.0, 0.0, -0.03, 1.55, rgb(light), 0.34f * breath)
        loop(c, s, 0.315, 0.16, tinted(rgb(light), 0.42f * breath * c.glow))
        for (i in 0 until n step 2) {
            val a = PI * 2 * i / n
            val blink = max(0.0, sin(c.time * 1.9 + i * 1.3)).pow(5.0).toFloat()
            s.point(cos(a) * 0.575, sin(a) * 0.575, 0.01)
            Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.13 * c.size * blink, 0.0f, tinted(-1, blink * c.glow))
        }
    }

    private companion object {
        val SHAPE = doubleArrayOf(0.70, 1.0, 0.62, 0.0)
        val RING_R = doubleArrayOf(0.338, 0.348, 0.348, 0.338, 0.300, 0.292, 0.292, 0.300, 0.338)
        val RING_Z = doubleArrayOf(-0.014, -0.006, 0.006, 0.014, 0.014, 0.006, -0.006, -0.014, -0.014)
    }
}
