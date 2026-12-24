/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import java.util.Locale
import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class DoodleEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.DOODLE, "doodle",
    ColorSetting("doodle.color", "Lines", "The circle's and the arrows' lines.", ColorSetting.Mode.STATIC, -12961222, -13668371, 1.0),
    true
) {
    @JvmField val highlights: ColorSetting = setting(ColorSetting(
        "doodle.highlights", "Highlights", "The stars, the crown and the hearts.", ColorSetting.Mode.STATIC, -14020, -37986, 1.0
    ).secondary())

    init {
        signature(highlights, -14020)
    }

    @JvmField val tool: ModeSetting<Sketch.Tool> = setting(ModeSetting(
        "doodle.tool", "Tool", "Pencil, marker or chalk. With Lines Static and still the tool's color, switching the tool switches the color too.",
        Sketch.Tool::class.java, Sketch.Tool.PENCIL
    ).style(ModeSetting.Style.CHIPS))
    @JvmField val doodles: ModeSetting<Doodles> = setting(ModeSetting(
        "doodle.doodles", "Doodles", "What is drawn round the target besides the circle and the arrows.",
        Doodles::class.java, Doodles.STARS
    ).style(ModeSetting.Style.CHIPS))
    @JvmField val lineWidth: SliderSetting = look(setting(SliderSetting(
        "doodle.lineWidth", "Line Width", "How thick the lines are.", 50.0, 200.0, 100.0, 5.0
    ).unit("%")))
    @JvmField val wobble: SliderSetting = look(setting(SliderSetting(
        "doodle.wobble", "Wobble", "How shaky the hand is.", 0.0, 100.0, 50.0, 5.0
    ).unit("%")))
    @JvmField val boil: SliderSetting = look(setting(SliderSetting(
        "doodle.boil", "Boiling", "How many times a second the lines are redrawn with a new wobble.", 0.0, 12.0, 10.0, 1.0
    ).unit("/s")))

    private val style = Strokes.Style()
    private var lastTool = tool.get()
    private var ox = 0.0
    private var oy = 0.0
    private var oz = 0.0
    private var rx = 0.0
    private var ry = 0.0
    private var rz = 0.0
    private var ux = 0.0
    private var uy = 0.0
    private var uz = 0.0
    private var fx = 0.0
    private var fy = 0.0
    private var fz = 0.0
    private var radU = 0.0
    private var radV = 0.0
    private var s = 0.0
    private var crownV = 0.0
    private val plane = Sketch.Plane()

    init {
        tool.addListener { toolChanged() }
    }

    private fun toolChanged() {
        val now = tool.get()
        val before = lastTool
        lastTool = now
        Sketch.followTool(color, before, now)
    }

    override fun render(c: EffectContext, pass: FxPass?) {
        val alpha = intensity(c)
        if (alpha <= 0.003f) return
        if (pass == FxPass.TRANSLUCENT) {
            layout(c)
            draw(c, alpha)
        } else if (pass == FxPass.GLOW && c.night > 0.01f && tool.get() == Sketch.Tool.PENCIL) {
            layout(c)
            nightLight(c, alpha)
        }
    }

    private fun layout(c: EffectContext) {
        s = size(c).toDouble()
        val cam = c.cam ?: Vfx.camera()
        rx = cam.rightX
        ry = cam.rightY
        rz = cam.rightZ
        ux = cam.upX
        uy = cam.upY
        uz = cam.upZ
        fx = cam.forwardX
        fy = cam.forwardY
        fz = cam.forwardZ
        val hl = Math.sqrt(fx * fx + fz * fz)
        val back = if (hl < 1.0E-6) 0.0 else BEHIND / hl
        val cy = c.y + c.height.toDouble() * 0.55
        ox = c.x + fx * back
        oy = cy
        oz = c.z + fz * back
        radU = 0.72 * s
        radV = Math.min(0.95 * s, cy - c.groundY - 0.05)
        val nameBottom = c.nameBottom.toDouble()
        val headTop = c.headTop.toDouble()
        if (nameBottom > headTop + 0.01) {
            radV = Math.min(radV, c.y + nameBottom - 0.05 - cy)
        }
        radV = Math.max(0.3, radV)
        var crown = headTop + 0.04
        if (nameBottom > headTop + 0.01) {
            crown = Math.min(crown, nameBottom - 0.2)
        }
        crownV = c.y + crown - cy
        plane.ox = ox
        plane.oy = oy
        plane.oz = oz
        plane.rx = rx
        plane.ry = ry
        plane.rz = rz
        plane.ux = ux
        plane.uy = uy
        plane.uz = uz
    }

    private fun at(i: Int, u: Double, v: Double) {
        Strokes.X[i] = ox + rx * u + ux * v
        Strokes.Y[i] = oy + ry * u + uy * v
        Strokes.Z[i] = oz + rz * u + uz * v
    }

    private fun draw(c: EffectContext, alpha: Float) {
        val t = c.time
        val tl = tool.get()
        val lines = color(c, 0.5f)
        val high = highlights.getColor(0.5f)
        val width = tl.width() * lineWidth.getFloat().toDouble() / 100.0 * s
        val out = c.outro
        val fade = alpha * (1.0f - Easing.smoothstep(0.6f, 1.0f, out))
        val erase = Easing.clamp01(out * 1.15f)
        val seed = if (boil.getInt() <= 0) 0 else Math.floor(t * boil.getFloat().toDouble() * speed().toDouble()).toInt()
        val amount = wobble.getFloat().toDouble() / 100.0 * 0.035 * s
        val n = 96
        for (i in 0 until n) {
            val a = Math.toRadians(110.0) - 6.7230082786821574 * i.toDouble() / (n.toDouble() - 1.0)
            val r = 1.0 + 0.035 * Math.sin(a * 2.0 + 0.6) + 0.04 * i.toDouble() / (n.toDouble() - 1.0)
            at(i, Math.cos(a) * radU * r, Math.sin(a) * radV * r)
        }
        line(c, n, tl, lines, width, fade, step(t, 0.0, 0.2), erase, seed, amount, 0)
        arrow(c, -1.5 * s, 0.85 * radV, -0.86 * radU, 0.32 * radV, tl, lines, width, fade, t, 0.2, erase, seed, amount, 1)
        arrow(c, 1.5 * s, -0.6 * radV, 0.88 * radU, -0.24 * radV, tl, lines, width, fade, t, 0.33, erase, seed, amount, 4)
        val d = doodles.get()
        var start = 0.46
        if (d == Doodles.STARS || d == Doodles.ALL) {
            star(c, 1.08 * s, 0.68 * radV, 0.13 * s, tl, high, width, fade, step(t, start, 0.05), erase, seed, amount, 7, t)
            star(c, -1.12 * s, -0.42 * radV, 0.1 * s, tl, high, width, fade, step(t, start + 0.04, 0.05), erase, seed, amount, 8, t)
            start += 0.08
        }
        if (d == Doodles.CROWN || d == Doodles.ALL) {
            crown(c, tl, high, width, fade, step(t, start, 0.06), erase, seed, amount, 9, t)
            start += 0.06
        }
        if (d == Doodles.HEARTS || d == Doodles.ALL) {
            heart(c, 1.1 * s, 0.12 * radV, 0.12 * s, tl, high, width, fade, step(t, start, 0.05), erase, seed, amount, 10, t)
            heart(c, -1.06 * s, 0.95 * radV, 0.1 * s, tl, high, width, fade, step(t, start + 0.04, 0.05), erase, seed, amount, 11, t)
        }
        if (out > 0.0f && out < 1.0f) {
            val front = (-1.7 + 3.4 * erase.toDouble()) * s
            val m = Sketch.smear(plane, front, radV + 0.15 * s, 0.07 * s)
            style.reset()
            style.tool = Strokes.Tool.CHALK
            style.color = Sketch.smearColor(lines)
            style.width = width * 3.2
            style.alpha = alpha * 0.32f * (1.0f - out)
            style.light = c.light
            Strokes.draw(m, style)
        }
    }

    private fun line(
        c: EffectContext, n: Int, tl: Sketch.Tool, color: Int, width: Double, alpha: Float,
        progress: Float, erase: Float, seed: Int, amount: Double, index: Int
    ) {
        if (progress <= 0.0f) return
        Strokes.wobble(n, amount, seed * 31 + index * 7 + 1, fx, fy, fz)
        style.reset()
        style.tool = tl.stroke()
        style.color = color
        style.width = width
        style.alpha = alpha
        style.progress = progress
        style.erase = erase
        style.eraseX = rx
        style.eraseY = ry
        style.eraseZ = rz
        style.tile = 0.5
        style.light = c.light
        Strokes.draw(n, style)
    }

    private fun arrow(
        c: EffectContext, u0: Double, v0: Double, u1: Double, v1: Double, tl: Sketch.Tool, color: Int,
        width: Double, alpha: Float, t: Double, start: Double, erase: Float, seed: Int, amount: Double, index: Int
    ) {
        val n = 28
        val du = u1 - u0
        val dv = v1 - v0
        val len = Math.sqrt(du * du + dv * dv)
        val pu = -dv / len
        val pv = du / len
        for (i in 0 until n) {
            val k = i.toDouble() / (n.toDouble() - 1.0)
            val bow = Math.sin(Math.PI * k) * 0.07 * len
            at(i, u0 + du * k + pu * bow, v0 + dv * k + pv * bow)
        }
        line(c, n, tl, color, width, alpha, step(t, start, 0.07), erase, seed, amount, index)
        val hu = -du / len
        val hv = -dv / len
        val head = 0.18 * s
        for (side in -1..1 step 2) {
            val a = Math.toRadians(28.0) * side.toDouble()
            val ca = Math.cos(a)
            val sa = Math.sin(a)
            val bu = hu * ca - hv * sa
            val bv = hu * sa + hv * ca
            val m = 8
            for (i in 0 until m) {
                val k = i.toDouble() / (m.toDouble() - 1.0)
                at(i, u1 + bu * head * k, v1 + bv * head * k)
            }
            line(
                c, m, tl, color, width, alpha, step(t, start + 0.07 + (side + 1).toDouble() * 0.015, 0.03),
                erase, seed, amount * 0.5, index + 1 + (side + 1) / 2
            )
        }
    }

    private fun star(
        c: EffectContext, u: Double, v: Double, r: Double, tl: Sketch.Tool, color: Int, width: Double,
        alpha: Float, progress: Float, erase: Float, seed: Int, amount: Double, index: Int, t: Double
    ) {
        val n = Sketch.star(plane, u, v + bounce(t, index), r)
        line(c, n, tl, color, width * 0.85, alpha, progress, erase, seed, amount * 0.35, index)
    }

    private fun heart(
        c: EffectContext, u: Double, v: Double, r: Double, tl: Sketch.Tool, color: Int, width: Double,
        alpha: Float, progress: Float, erase: Float, seed: Int, amount: Double, index: Int, t: Double
    ) {
        val n = Sketch.heart(plane, u, v + bounce(t, index), r)
        line(c, n, tl, color, width * 0.85, alpha, progress, erase, seed, amount * 0.35, index)
    }

    private fun crown(
        c: EffectContext, tl: Sketch.Tool, color: Int, width: Double, alpha: Float, progress: Float,
        erase: Float, seed: Int, amount: Double, index: Int, t: Double
    ) {
        val w = 0.17 * s
        val h = 0.16 * s
        val v0 = crownV + bounce(t, index) * 0.5
        val pts = arrayOf(
            doubleArrayOf(-w, 0.0), doubleArrayOf(-w, h * 0.85), doubleArrayOf(-w * 0.5, h * 0.4),
            doubleArrayOf(0.0, h), doubleArrayOf(w * 0.5, h * 0.4), doubleArrayOf(w, h * 0.85),
            doubleArrayOf(w, 0.0), doubleArrayOf(-w, 0.0)
        )
        val per = 5
        val n = (pts.size - 1) * per + 1
        for (p in 0 until pts.size - 1) {
            for (i in 0 until per) {
                val k = i.toDouble() / per.toDouble()
                at(p * per + i, pts[p][0] + (pts[p + 1][0] - pts[p][0]) * k, v0 + pts[p][1] + (pts[p + 1][1] - pts[p][1]) * k)
            }
        }
        at(n - 1, pts[pts.size - 1][0], v0 + pts[pts.size - 1][1])
        line(c, n, tl, color, width * 0.85, alpha, progress, erase, seed, amount * 0.3, index)
    }

    private fun bounce(t: Double, index: Int): Double =
        Math.abs(Math.sin(t * 3.0 * speed().toDouble() + index.toDouble() * 1.3)) * 0.04 * s

    private fun nightLight(c: EffectContext, alpha: Float) {
        val a = alpha * c.night * 0.1f * (1.0f - Easing.clamp01(c.outro)) * step(c.time, 0.0, 0.2)
        if (a <= 0.003f) return
        val n = 24
        for (i in 0 until n) {
            val ang = Math.PI * 2 * i.toDouble() / n.toDouble()
            val u = Math.cos(ang) * radU
            val v = Math.sin(ang) * radV
            Vfx.sprite(
                Textures.GLOW, ox + rx * u + ux * v, oy + ry * u + uy * v, oz + rz * u + uz * v,
                (0.28f * s.toFloat()).toDouble(), 0.0f, ColorUtil.mulAlpha(NIGHT, a)
            )
        }
    }

    fun stateForTest(c: EffectContext): String {
        layout(c)
        return String.format(
            Locale.ROOT, "%s, lines %s, circle %.2f x %.2f (top %.2f above the feet; name tag from %.2f)",
            tool.get().displayName(), ColorUtil.toHex(color.colorA), radU * 2.0, radV * 2.0, oy + radV - c.y, c.nameBottom
        )
    }

    enum class Doodles(private val displayName: String, private val description: String) : Displayable {
        CIRCLE_ARROWS("Circle + arrows", "Just the circle and the arrows"),
        STARS("Stars", "And a few stars"),
        CROWN("Crown", "And a crown on the head"),
        HEARTS("Hearts", "And a few hearts"),
        ALL("All", "Stars, a crown and hearts");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private companion object {
        const val NIGHT = -3549953
        const val BEHIND = 0.45

        fun step(t: Double, start: Double, dur: Double): Float =
            Easing.outCubic(Easing.clamp01(((t - start) / dur).toFloat()))
    }
}
