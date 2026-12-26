/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.cosmetics.CosmeticContext
import xyz.zywl.visuals.module.cosmetics.art.Curves
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.Displayable

internal class VisorGlasses : GlassesStyle("visor") {
    enum class Pattern(private val title: String, private val about: String) : Displayable {
        SCAN("Scan", "A light sweeps from side to side"),
        BARS("Equalizer", "Bars jump up and down"),
        PULSE("Heartbeat", "A pulse runs across the glass");

        override fun displayName(): String = title

        override fun description(): String = about
    }

    private val light = color("color", "Light", "The color of the light.", 0x25E8FF)
    private val main = color("frame", "Frame", "The color of the frame.", 0x1A1F2C)
    private val lens = color("lens", "Glass", "The color of the dark glass.", 0x0A1022)
    private val pattern = choice("pattern", "Pattern", "What the light does.", Pattern::class.java, Pattern.SCAN)
    private val rims = Rims(
        Curves.lines(-1.0, 0.40, -0.90, 0.90, 0.90, 0.90, 1.0, 0.40, 0.94, -0.35, 0.42, -0.92, 0.12, -0.50, -0.12, -0.50, -0.42, -0.92, -0.94, -0.35),
        0.0, 0.292, 0.076, n = 72,
    )
    private val art = rims.art("visor")

    override val wrap = 0.40
    override val stand = 0.326

    override fun uses(pass: FxPass): Boolean = true

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.METALLIC, 0.14f, rgb(light)) {
            rims.ring(s, 0.0095, 1.1, body, 0.35f)
            for (side in doubleArrayOf(1.0, -1.0)) {
                Solid.box(s, side * 0.297 - 0.013, -0.040, -0.075, side * 0.297 + 0.013, 0.062, 0.012, body, 0.3f)
            }
            arms(c, 0.296, 0.012, 0.0110, 1.9, body, body, 0.3f)
        }
    }

    override fun lens(c: CosmeticContext, s: Front) {
        val dark = rgb(lens)
        rims.pane(s, art, glass(c, ColorUtil.brighten(dark, 0.10f), dark, ColorUtil.lerp(rgb(light), -1, 0.4f), 0.93f, 0.10f), 0.010)
    }

    override fun shine(c: CosmeticContext, s: Front) {
        val tone = rgb(light)
        when (pattern.get()) {
            Pattern.SCAN -> {
                val at = 0.215 * sin(c.time * 2.2)
                line(c, s) { x ->
                    val d = (x - at) / 0.060
                    Pair(0.006 * 0.0, (0.22 + 0.95 * exp(-d * d)).toFloat())
                }
                s.point(at, 0.006, 0.020)
                Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, 0.24 * c.size, 0.0f, tinted(tone, 0.55f * c.glow))
            }
            Pattern.PULSE -> line(c, s) { x ->
                val run = (x / 0.50 + 0.5 - c.time * 0.62)
                val p = run - floor(run)
                val beat = if (p < 0.72) 0.0 else sin((p - 0.72) / 0.28 * PI * 4.0) * sin((p - 0.72) / 0.28 * PI)
                Pair(0.036 * beat, (0.45 + 0.55 * abs(beat)).toFloat())
            }
            Pattern.BARS -> bars(c, s)
        }
        for (side in doubleArrayOf(1.0, -1.0)) {
            s.point(side * 0.311, 0.012, -0.030)
            Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, 0.085 * c.size, 0.0f, tinted(tone, 0.8f * c.glow))
        }
    }

    private inline fun line(c: CosmeticContext, s: Front, at: (Double) -> Pair<Double, Float>) {
        val n = 41
        for (layer in 0 until 2) {
            for (i in 0 until n) {
                val x = -0.262 + 0.524 * i / (n - 1)
                val (lift, power) = at(x)
                s.point(x, 0.006 + lift, 0.018)
                Vfx.X[i] = s.x
                Vfx.Y[i] = s.y
                Vfx.Z[i] = s.z
                Vfx.W[i] = ((if (layer == 0) 0.050 else 0.014) * c.size).toFloat()
                Vfx.C[i] = tinted(if (layer == 0) rgb(light) else ColorUtil.lerp(rgb(light), -1, 0.7f), power * (if (layer == 0) 0.75f * c.glow else 1.0f))
            }
            Vfx.ribbon(if (layer == 0) Textures.LINE_GLOW else Textures.LINE_CORE, n, false)
        }
    }

    private fun bars(c: CosmeticContext, s: Front) {
        val n = 21
        for (i in 0 until n) {
            val x = -0.250 + 0.500 * i / (n - 1)
            val t = c.time
            val v = abs(sin(t * 3.1 + i * 0.9) * 0.55 + sin(t * 5.3 - i * 1.7) * 0.45)
            val room = if (abs(x) < 0.05) 0.026 else 0.040
            val h = 0.006 + room * v
            quad(s, x - 0.0075, 0.010 - h, x + 0.0075, 0.010 + h, tinted(rgb(light), 0.95f), tinted(ColorUtil.lerp(rgb(light), -1, 0.5f), 0.95f))
        }
        s.point(0.0, 0.006, 0.020)
        Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, 0.55 * c.size, 0.0f, tinted(rgb(light), 0.22f * c.glow))
    }

    private fun quad(s: Front, x0: Double, y0: Double, x1: Double, y1: Double, low: Int, high: Int) {
        s.point(x0, y0, 0.017)
        val ax = s.x
        val ay = s.y
        val az = s.z
        s.point(x1, y0, 0.017)
        val bx = s.x
        val by = s.y
        val bz = s.z
        s.point(x1, y1, 0.017)
        val cx = s.x
        val cy = s.y
        val cz = s.z
        s.point(x0, y1, 0.017)
        Vfx.quad(ax, ay, az, bx, by, bz, cx, cy, cz, s.x, s.y, s.z, low, low, high, high)
    }
}
