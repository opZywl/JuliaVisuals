/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.glasses

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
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
import xyz.zywl.visuals.setting.Displayable

internal class LedGlasses : GlassesStyle("led") {
    enum class Mood(private val title: String, private val about: String) : Displayable {
        AUTO("Auto", "Changes by itself, and blinks"),
        CALM("Calm", "Round eyes that blink"),
        HAPPY("Happy", "Smiling eyes"),
        LOVE("Hearts", "Two beating hearts"),
        ANGRY("Angry", "A frown"),
        SLEEPY("Sleepy", "Closed eyes"),
        DIZZY("Dizzy", "Two crosses");

        override fun displayName(): String = title

        override fun description(): String = about
    }

    private val light = color("color", "Lights", "The color of the eyes.", 0x3DF0FF)
    private val love = color("love", "Hearts", "The color of the hearts.", 0xFF4F8E)
    private val main = color("panel", "Panel", "The color of the panel.", 0x0B0C12)
    private val mood = choice("mood", "Mood", "What the eyes show.", Mood::class.java, Mood.AUTO)

    override val wrap = 0.28
    override val stand = 0.324

    override fun uses(pass: FxPass): Boolean = pass != FxPass.TRANSLUCENT

    override fun frame(c: CosmeticContext, s: Front) {
        val body = rgb(main)
        mesh(c, Material.CUSTOM, Finish.SATIN, 0.14f, -1) {
            for (i in 0 until 40) {
                val a = PI * 2 * i / 40
                val x = 0.292 * Math.copySign(abs(cos(a)).pow(0.34), cos(a))
                val y = 0.104 * Math.copySign(abs(sin(a)).pow(0.40), sin(a))
                Solid.point(i, x, y, 0.0, 0.0, body)
            }
            panel(s, body)
            arms(c, 0.288, 0.020, 0.0110, 2.0, body, body, 0.08f)
        }
    }

    private fun panel(s: Front, body: Int) {
        val n = 40
        val strips = 12
        for (k in 0 until strips) {
            val x0 = -0.292 + 0.584 * k / strips
            val x1 = -0.292 + 0.584 * (k + 1) / strips
            val h0 = height(x0)
            val h1 = height(x1)
            Solid.flat(s, x0, -h0, 0.0, x1, -h1, 0.0, x1, h1, 0.0, x0, h0, 0.0, 1.0, body, body, 0.15f)
            Solid.flat(s, x0, -h0, -0.020, x1, -h1, -0.020, x1, h1, -0.020, x0, h0, -0.020, -1.0, body, body, 0.0f)
        }
        for (i in 0 until n) Solid.R[i] = 0.0105
        for (i in 0 until n) Solid.Z[i] = -0.010
        Solid.tube(s, n, 8, true, 1.0, false, 0.08f)
    }

    private fun height(x: Double): Double = 0.104 * (1.0 - (abs(x) / 0.292).coerceIn(0.0, 1.0).pow(5.9)).coerceAtLeast(0.0).pow(0.20)

    override fun shine(c: CosmeticContext, s: Front) {
        val t = c.time
        val now = if (mood.get() == Mood.AUTO) CYCLE[floor(t / 2.6).toInt().mod(CYCLE.size)] else mood.get()
        val blinking = (t % 3.7) < 0.13 && (now == Mood.CALM || now == Mood.ANGRY)
        val look = if (now == Mood.CALM && (t % 7.4) > 5.4) (if ((t % 14.8) > 7.4) 1 else -1) else 0
        val art = if (blinking) BLINK else when (now) {
            Mood.HAPPY -> HAPPY
            Mood.LOVE -> HEART
            Mood.ANGRY -> ANGRY
            Mood.SLEEPY -> SLEEPY
            Mood.DIZZY -> CROSS
            else -> EYE
        }
        val tone = if (now == Mood.LOVE) rgb(love) else rgb(light)
        val beat = if (now == Mood.LOVE) (0.75 + 0.25 * max(0.0, sin(t * 7.0))).toFloat() else 1.0f
        for (row in 0 until 7) {
            for (col in 0 until COLUMNS) {
                val eye = if (col < COLUMNS / 2) 0 else 1
                val k = (if (eye == 0) col - 1 else COLUMNS - 2 - col) - look * (if (eye == 0) 1 else -1)
                val on = k in 0..6 && art[row][k] == '#'
                val x = (col - (COLUMNS - 1) * 0.5) * PITCH
                val y = (3 - row) * PITCH
                led(s, x, y, if (on) tinted(ColorUtil.lerp(tone, -1, 0.35f), beat) else tinted(tone, 0.07f))
                if (on) {
                    s.point(x, y, 0.016)
                    Vfx.sprite(Textures.GLOW, s.x, s.y, s.z, 0.085 * c.size, 0.0f, tinted(tone, 0.30f * beat * c.glow))
                }
            }
        }
    }

    private fun led(s: Front, x: Double, y: Double, color: Int) {
        val h = PITCH * 0.38
        s.point(x - h, y - h, 0.004)
        val ax = s.x
        val ay = s.y
        val az = s.z
        s.point(x + h, y - h, 0.004)
        val bx = s.x
        val by = s.y
        val bz = s.z
        s.point(x + h, y + h, 0.004)
        val cx = s.x
        val cy = s.y
        val cz = s.z
        s.point(x - h, y + h, 0.004)
        Vfx.quad(ax, ay, az, bx, by, bz, cx, cy, cz, s.x, s.y, s.z, color, color, color, color)
    }

    private companion object {
        const val COLUMNS = 19
        const val PITCH = 0.0268
        val CYCLE = arrayOf(Mood.CALM, Mood.CALM, Mood.HAPPY, Mood.CALM, Mood.LOVE, Mood.LOVE, Mood.CALM, Mood.ANGRY, Mood.CALM, Mood.SLEEPY, Mood.HAPPY, Mood.DIZZY)
        val EYE = arrayOf(".......", "..###..", ".#####.", ".#####.", ".#####.", "..###..", ".......")
        val BLINK = arrayOf(".......", ".......", ".......", ".#####.", ".......", ".......", ".......")
        val HAPPY = arrayOf(".......", "...#...", "..###..", ".##.##.", "##...##", ".......", ".......")
        val HEART = arrayOf(".##.##.", "#######", "#######", ".#####.", "..###..", "...#...", ".......")
        val ANGRY = arrayOf("##.....", "####...", ".#####.", ".######", ".#####.", "..###..", ".......")
        val SLEEPY = arrayOf(".......", ".......", ".......", "#.....#", "##...##", ".#####.", ".......")
        val CROSS = arrayOf("#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#")
    }
}
