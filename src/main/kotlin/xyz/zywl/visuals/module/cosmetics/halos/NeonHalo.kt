/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.module.cosmetics.glasses.Rims
import xyz.zywl.visuals.module.cosmetics.glasses.ShapedGlasses
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.Displayable

internal class NeonHalo : HaloStyle("neonHalo") {
    enum class Shape(private val title: String, private val about: String) : Displayable {
        RING("Ring", "Two round tubes"),
        HEART("Heart", "Two hearts, one inside the other"),
        STAR("Star", "A star inside a ring");

        override fun displayName(): String = title

        override fun description(): String = about
    }

    private val main = color("color", "Outer Tube", "The color of the outer tube.", 0xFF3FB4)
    private val second = color("second", "Inner Tube", "The color of the inner tube.", 0x35E4FF)
    private val shape = choice("shape", "Shape", "The shape of the sign.", Shape::class.java, Shape.RING)
    private val flicker = toggle("flicker", "Flicker", "The tubes flicker now and then.", true)
    private val xs = DoubleArray(POINTS)
    private val ys = DoubleArray(POINTS)
    private var known: Shape? = null

        override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = ring(c, if (shape.get() == Shape.RING) 0.0 else PI + 0.18 * sin(c.time * 0.8))
        val off = flicker.get() && hash(floor(c.time * 0.41).toInt(), 6) > 0.60 && hash(floor(c.time * 15.0).toInt(), 9) > 0.55
        val power = if (off) 0.35f else 1.0f
        val kind = shape.get()
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, Finish.MATTE, 0.0f, -1, 1.0f) {
                outline(if (kind == Shape.STAR) Shape.RING else kind)
                tube(s, 0.285, 0.0, ColorUtil.lerp(rgb(main), -1, 0.62f * power))
                outline(kind)
                tube(s, if (kind == Shape.STAR) 0.235 else 0.200, 0.028, ColorUtil.lerp(rgb(second), -1, 0.62f))
            }
            return
        }
        outline(if (kind == Shape.STAR) Shape.RING else kind)
        trail(c, s, xs, ys, POINTS, 0.285, 0.085, tinted(rgb(main), 0.62f * power * c.glow))
        outline(kind)
        trail(c, s, xs, ys, POINTS, if (kind == Shape.STAR) 0.235 else 0.200, 0.085, tinted(rgb(second), 0.62f * c.glow), 0.028)
        glow(c, s, 0.0, 0.0, 0.0, 1.05, rgb(main), 0.15f * power)
        glow(c, s, 0.0, 0.0, 0.03, 0.70, rgb(second), 0.12f)
    }

    private fun outline(kind: Shape) {
        if (known == kind) return
        known = kind
        val path = when (kind) {
            Shape.RING -> Rims.circle()
            Shape.HEART -> ShapedGlasses.heart()
            Shape.STAR -> ShapedGlasses.star()
        }
        Curves.sample(path, POINTS, true, xs, ys)
    }

    private fun tube(s: Space, radius: Double, z: Double, color: Int) {
        for (i in 0 until POINTS) Solid.point(i, xs[i] * radius, ys[i] * radius, z, 0.0095, color)
        Solid.tube(s, POINTS, 7, true, 1.0, false, 0.0f)
    }

    private companion object {
        const val POINTS = 80
    }
}
