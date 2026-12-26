/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.Displayable

internal class HornsHalo : HaloStyle("horns") {
    enum class Shape(private val title: String, private val about: String) : Displayable {
        DEMON("Demon", "Curved up to a sharp tip"),
        RAM("Ram", "Curled around the ears"),
        ONI("Oni", "Two short horns on the forehead");

        override fun displayName(): String = title

        override fun description(): String = about
    }

    private val main = color("color", "Horns", "The color of the horns.", 0x3A1016)
    private val tip = color("tip", "Tips", "The color of the tips.", 0xFF5A2A)
    private val shape = choice("shape", "Shape", "The shape of the horns.", Shape::class.java, Shape.DEMON)
    private val ember = toggle("ember", "Embers", "The tips glow and drop embers.", true)
    private val end = DoubleArray(3)

    override val level = 0.0
    override val floats = 0.0

    private fun base(c: CosmeticContext): Placed {
        val s = c.place.reset().at(0.0, 0.42 + c.lift + (if (c.worn) 0.04 else 0.0), 0.0).turnX(c.tilt)
        s.scale = c.size
        return s
    }

    private fun trace(side: Int, t: Double) {
        when (shape.get()) {
            Shape.DEMON -> {
                end[0] = side * (0.155 + 0.150 * sin(t * 1.9) - 0.030 * t * t)
                end[1] = 0.060 + 0.400 * t.pow(1.25)
                end[2] = 0.085 + 0.070 * sin(t * 2.6) - 0.140 * t
            }
            Shape.RAM -> {
                val a = 1.75 - t * 5.4
                val r = 0.175 * (1.0 - 0.52 * t)
                end[0] = side * (0.215 + 0.150 * t.pow(0.8))
                end[1] = -0.030 + r * sin(a)
                end[2] = -0.060 + r * cos(a)
            }
            Shape.ONI -> {
                end[0] = side * (0.120 + 0.030 * t)
                end[1] = 0.020 + 0.235 * t
                end[2] = 0.225 + 0.085 * sin(t * 1.9)
            }
        }
    }

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = base(c)
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.SATIN, 0.18f, rgb(tip)) {
                val n = 26
                val thick = if (shape.get() == Shape.RAM) 0.070 else if (shape.get() == Shape.ONI) 0.043 else 0.058
                for (side in intArrayOf(1, -1)) {
                    for (i in 0 until n) {
                        val t = i / (n - 1.0)
                        trace(side, t)
                        val rib = 1.0 + 0.085 * (if (i % 3 == 0) 1.0 else 0.0) * (1.0 - t)
                        Solid.point(i, end[0], end[1], end[2], thick * (1.0 - t).pow(0.72) * rib + 0.0005, ColorUtil.lerp(rgb(main), rgb(tip), Easing.smoothstep(0.55f, 1.0f, t.toFloat())))
                    }
                    Solid.tube(s, n, 10, false, 1.0, true, 0.15f)
                }
            }
            return
        }
        if (!ember.get()) return
        val pulse = (0.75 + 0.25 * sin(c.time * 2.7)).toFloat()
        for (side in intArrayOf(1, -1)) {
            trace(side, 0.97)
            glow(c, s, end[0], end[1], end[2], 0.26, rgb(tip), 0.60f * pulse)
        }
    }

    override fun shed(c: CosmeticContext) {
        if (!ember.get()) return
        repeat(c.due(0, 3.5)) {
            trace(if (c.rnd() < 0.5) 1 else -1, 0.95)
            release(c, base(c), end[0], end[1], end[2], Flakes.Kind.EMBER, 0.030, 1.1, rgb(tip), 0.30, -0.25, 0.6, 0.06, 0.06)
        }
    }
}
