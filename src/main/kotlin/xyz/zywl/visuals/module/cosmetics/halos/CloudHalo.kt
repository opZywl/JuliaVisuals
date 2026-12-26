/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.halos

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.Displayable

internal class CloudHalo : HaloStyle("cloud") {
    enum class Weather(private val title: String, private val about: String) : Displayable {
        STORM("Storm", "Rain and lightning"),
        RAIN("Rain", "Only rain"),
        SNOW("Snow", "Slow snowflakes"),
        SUN("Sunny", "A small sun peeks out");

        override fun displayName(): String = title

        override fun description(): String = about
    }

    private val main = color("color", "Cloud", "The color of the cloud.", 0x8D97AB)
    private val drops = color("drops", "Drops", "The color of the rain or the snow.", 0x7CC4FF)
    private val weather = choice("weather", "Weather", "What falls from the cloud.", Weather::class.java, Weather.STORM)
    private val rng = Rng()

    override val level = 0.90

    private fun cloud(c: CosmeticContext): Placed {
        val s = c.place.reset().at(0.02 * sin(c.time * 0.7), height(c), 0.0).turnZ(c.tilt * 0.4)
        s.scale = c.size
        return s
    }

    private fun flash(c: CosmeticContext): Float {
        if (weather.get() != Weather.STORM) return 0.0f
        val slot = floor(c.time / 2.7).toInt()
        val t = c.time - slot * 2.7 - 0.4 - 1.4 * hash(slot, 3)
        if (t < 0.0 || t > 0.42) return 0.0f
        return (if (t < 0.10 || t in 0.16..0.30) 1.0 - t * 1.6 else 0.15).toFloat()
    }

    override fun paint(c: CosmeticContext, pass: FxPass) {
        val s = cloud(c)
        val lit = flash(c)
        if (pass == FxPass.SOLID) {
            val tone = if (weather.get() == Weather.STORM || weather.get() == Weather.RAIN) rgb(main) else ColorUtil.lerp(rgb(main), -1, 0.75f)
            mesh(c, Material.CUSTOM, Finish.MATTE, 0.15f, -1, min(1.0f, max(0.35f, c.light) + lit * 0.5f)) {
                for ((i, b) in BLOCKS.withIndex()) {
                    val puff = 0.004 * sin(c.time * 1.3 + i * 1.9)
                    val shade = ColorUtil.lerp(ColorUtil.shade(tone, b[6].toFloat()), -1, lit * 0.55f)
                    Solid.box(s, b[0] - puff, b[1] - puff, b[2] - puff, b[3] + puff, b[4] + puff, b[5] + puff, shade, 0.0f)
                }
            }
            if (weather.get() == Weather.SUN) {
                mesh(c, Material.CUSTOM, Finish.SATIN, 0.6f, -1, 1.0f) {
                    val t = 0.10 + 0.012 * sin(c.time * 1.1)
                    Solid.ball(s, 0.17, t + 0.05, -0.10, 0.105, 0xFFFFCE3A.toInt(), 0.4f)
                    for (k in 0 until 8) {
                        val a = PI * 2 * k / 8 + c.time * 0.5
                        Solid.prism(s, 0.17 + cos(a) * 0.12, t + 0.05 + sin(a) * 0.12, -0.10, a, 0.060, 0.013, 4, 0.0, 1.0, 0.2, 0xFFFFCE3A.toInt(), 0xFFFFEDA0.toInt(), 0.3f)
                    }
                }
            }
            return
        }
        when (weather.get()) {
            Weather.STORM, Weather.RAIN -> rain(c, s)
            Weather.SNOW -> snow(c, s)
            Weather.SUN -> glow(c, s, 0.17, 0.15, -0.10, 0.80, 0xFFFFCE3A.toInt(), 0.38f)
        }
        if (lit > 0.05f) bolt(c, s, lit)
    }

    private fun rain(c: CosmeticContext, s: Space) {
        for (i in 0 until 26) {
            val p = c.time * (1.7 + 0.5 * hash(i, 1)) + hash(i, 2)
            val t = p - floor(p)
            val lane = floor(p).toInt()
            val x = (hash(i, 11 + lane % 7) - 0.5) * 0.46
            val z = (hash(i, 31 + lane % 5) - 0.5) * 0.30
            val floorY = if (abs(x) < 0.28 && abs(z) < 0.28) -0.37 else -0.62
            val y = -0.075 + (floorY + 0.075) * t
            s.point(x, y, z)
            val ax = s.x
            val ay = s.y
            val az = s.z
            s.point(x, y + 0.055, z)
            Vfx.line(Textures.LINE_CORE, ax, ay, az, s.x, s.y, s.z, 0.013 * c.size, tinted(rgb(drops), 0.90f), tinted(rgb(drops), 0.10f))
            if (t > 0.86) {
                s.point(x, floorY, z)
                val k = (t - 0.86) / 0.14
                Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, (0.02 + 0.06 * k) * c.size, 0.0f, tinted(rgb(drops), (0.8 * (1.0 - k)).toFloat()))
            }
        }
    }

    private fun snow(c: CosmeticContext, s: Space) {
        for (i in 0 until 16) {
            val p = c.time * (0.34 + 0.12 * hash(i, 1)) + hash(i, 2)
            val t = p - floor(p)
            val lane = floor(p).toInt()
            val x = (hash(i, 11 + lane % 7) - 0.5) * 0.46 + 0.03 * sin(c.time * 1.4 + i)
            val z = (hash(i, 31 + lane % 5) - 0.5) * 0.30 + 0.03 * cos(c.time * 1.2 + i)
            s.point(x, -0.075 - 0.45 * t, z)
            val fade = min(1.0, min(t * 6.0, (1.0 - t) * 5.0)).toFloat()
            Vfx.sprite(Textures.SNOWFLAKE, s.x, s.y, s.z, 0.050 * c.size, (c.time + i).toFloat(), tinted(ColorUtil.lerp(rgb(drops), -1, 0.8f), 0.95f * fade))
        }
    }

    private fun bolt(c: CosmeticContext, s: Space, lit: Float) {
        val slot = floor(c.time / 2.7).toInt()
        rng.seed(slot * 13 + 5)
        val x = (hash(slot, 8) - 0.5) * 0.30
        val n = Procedural.bolt(rng, 0, x, -0.06, 0.05, x + 0.10 * (hash(slot, 9) - 0.5), -0.36, 0.05, 3, 0.24)
        for (i in 0 until n) {
            s.point(Vfx.X[i], Vfx.Y[i], Vfx.Z[i])
            Vfx.X[i] = s.x
            Vfx.Y[i] = s.y
            Vfx.Z[i] = s.z
        }
        for (layer in 0..1) {
            for (i in 0 until n) {
                Vfx.W[i] = ((if (layer == 0) 0.13 else 0.022) * c.size).toFloat()
                Vfx.C[i] = tinted(if (layer == 0) 0xFFFFE27A.toInt() else -1, lit * if (layer == 0) 0.55f * c.glow else 1.0f)
            }
            Vfx.ribbon(if (layer == 0) Textures.LINE_GLOW else Textures.LINE_CORE, n, false)
        }
        glow(c, s, 0.0, 0.0, 0.0, 0.95, 0xFFFFF1B8.toInt(), 0.40f * lit)
    }

    private companion object {
        val BLOCKS = arrayOf(
            doubleArrayOf(-0.27, -0.07, -0.16, 0.27, 0.04, 0.16, 0.84),
            doubleArrayOf(-0.33, -0.04, -0.09, -0.20, 0.06, 0.09, 0.90),
            doubleArrayOf(0.21, -0.05, -0.10, 0.35, 0.05, 0.08, 0.88),
            doubleArrayOf(-0.19, 0.01, -0.12, 0.05, 0.14, 0.12, 0.97),
            doubleArrayOf(0.00, 0.00, -0.13, 0.20, 0.10, 0.10, 0.94),
            doubleArrayOf(-0.12, 0.08, -0.08, 0.03, 0.19, 0.07, 1.0),
            doubleArrayOf(-0.10, -0.06, 0.10, 0.17, 0.05, 0.20, 0.92),
            doubleArrayOf(-0.16, -0.05, -0.21, 0.10, 0.06, -0.12, 0.86),
        )
    }
}
