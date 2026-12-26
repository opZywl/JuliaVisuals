/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.Flakes
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.glasses.ShapedGlasses
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material

internal class OrbitHalo(key: String, private val hearts: Boolean, main: Int, second: Int, amount: Int) : HaloStyle(key) {
    private val main = color("color", "First Color", "The color of every other one.", main)
    private val second = color("second", "Second Color", "The color of the ones between.", second)
    private val amount = count("amount", "Amount", "How many go around the head.", 3, 12, amount)
    private val speed = percent("speed", "Speed", "How fast they go around.", 0.0, 300.0, 100.0)
    private val xs = DoubleArray(POINTS)
    private val ys = DoubleArray(POINTS)

    init {
        Curves.sample(if (hearts) ShapedGlasses.heart() else ShapedGlasses.star(), POINTS, true, xs, ys)
    }

    private fun angle(c: CosmeticContext, i: Int, n: Int): Double = PI * 2 * i / n + c.time * 0.85 * share(speed)

    private fun lift(c: CosmeticContext, i: Int): Double = 0.030 * sin(c.time * 1.9 + i * 1.3)

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val n = amount.getInt()
        if (pass == FxPass.SOLID) {
            mesh(c, Material.CUSTOM, if (hearts) Finish.SATIN else Finish.METALLIC, 0.22f, -1, max(0.55f, c.light)) {
                for (i in 0 until n) {
                    val s = around(c, angle(c, i, n), RADIUS, lift(c, i))
                    if (hearts) s.turnZ(0.16 * sin(c.time * 1.7 + i)) else s.turnY(c.time * 1.3 + i).turnZ(0.3 * sin(c.time + i))
                    val beat = if (hearts) 1.0 + 0.13 * max(0.0, sin(c.time * 5.0 + i * 0.9)).pow(3.0) else 0.92 + 0.22 * hash(i, 4)
                    val r = (if (hearts) 0.060 else 0.066) * beat
                    val color = if (i % 2 == 0) rgb(main) else rgb(second)
                    for (k in 0 until POINTS) Solid.point(k, xs[k] * r, ys[k] * r, 0.0, 0.0, color)
                    Solid.plate(s, POINTS, 0.0, if (hearts) -0.05 * r else 0.0, 0.0, 0.021, 0.017, color, ColorUtil.shade(color, 0.86f), 0.18f)
                }
            }
            return
        }
        loop(c, ring(c), RADIUS, 0.070, tinted(rgb(main), 0.20f * c.glow))
        orbit(c, ring(c), RADIUS, tinted(ColorUtil.lerp(rgb(main), -1, 0.4f), 0.55f * c.glow))
        for (i in 0 until n) {
            val s = around(c, angle(c, i, n), RADIUS, lift(c, i))
            glow(c, s, 0.0, 0.0, 0.0, 0.24, if (i % 2 == 0) rgb(main) else rgb(second), 0.20f)
            if (hearts) continue
            val blink = max(0.0, sin(c.time * 2.3 + i * 2.0)).pow(6.0).toFloat()
            s.point(0.0, 0.0, 0.035)
            Vfx.sprite(Textures.SPARKLE, s.x, s.y, s.z, 0.17 * c.size * blink, 0.0f, tinted(-1, blink * c.glow))
        }
    }

    override fun shed(c: CosmeticContext) {
        val n = amount.getInt()
        repeat(c.due(0, 2.6)) {
            val i = (c.rnd() * n).toInt()
            val color = if (i % 2 == 0) rgb(main) else rgb(second)
            release(c, around(c, angle(c, i, n), RADIUS, lift(c, i)), 0.0, 0.0, 0.0, if (hearts) Flakes.Kind.HEART else Flakes.Kind.STAR, 0.055, 1.1, color, 0.12, -0.03, 0.7, 0.05, 0.05)
        }
    }

    private companion object {
        const val RADIUS = 0.315
        const val POINTS = 30
    }
}
