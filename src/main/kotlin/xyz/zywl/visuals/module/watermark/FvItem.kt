/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.gui.JuliaIcon
import xyz.zywl.visuals.gui.JuliaIconArt
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class FvItem(wm: WaterMarkModule) : IslandItem(wm, "fv", "Julia", "The Julia icon, always first.", null) {
    @JvmField val effect: ModeSetting<Effect>
    @JvmField val speed: SliderSetting
    @JvmField val depth: SliderSetting
    @JvmField var lastColor = 0
    private var clock = 0.0
    private var clockOverride = Double.NaN
    private var pixels = 0
    private var size = 0.0f
    private var left = 0
    private var right = 0
    private var tinted = false
    private var centerX = 0.0f
    private var centerY = 0.0f
    private var half = 0.0f
    private var focal = 0.0f
    private var rollCos = 1.0f
    private var rollSin = 0.0f
    private var yawCos = 1.0f
    private var yawSin = 0.0f
    private var pitchCos = 1.0f
    private var pitchSin = 0.0f
    private var layer = 0.0f
    private var atX = 0.0f
    private var atY = 0.0f

    init {
        shared(wm.fvColor)
        effect = option(ModeSetting("fv.effect", "Effect", "How the icon moves.", Effect::class.java, Effect.NONE).style(ModeSetting.Style.CHIPS))
        speed = option(SliderSetting("fv.speed", "Effect Speed", "How fast the silk and the effect run.", 0.25, 3.0, 1.0, 0.05).unit("×"))
        depth = option(
            SliderSetting("fv.depth", "3D Depth", "How thick the 3D icon is (at font size 13).", 1.0, 10.0, 4.0, 0.5)
                .visibleWhen<SliderSetting>(BooleanSupplier { effect.get().is3d() })
        )
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        clock += dt.toDouble() * speed.get()
    }

    @JvmName("effectTimeForTest")
    internal fun effectTimeForTest(seconds: Double) {
        clockOverride = seconds
    }

    private fun time(): Double = if (clockOverride.isNaN()) clock else clockOverride

    fun lead(s: IslandStyle): Float = s.pad * LEAD

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val unit = d.pixelsPerUnit()
        val pill = Math.round(s.height * unit)
        pixels = max(8, Math.round(s.height * SHARE * unit))
        if ((pill - pixels) % 2 != 0) pixels++
        size = pixels / unit
        return size
    }

    private fun colors(s: IslandStyle, x: Float) {
        val mode = wm.fvColor.get()
        tinted = mode != WaterMarkModule.FvColor.JULIA || colorCheck
        left = if (tinted) s.paint(mode.paint, x) else -1
        right = if (tinted) s.paint(mode.paint, x + size) else -1
        lastColor = if (tinted) s.paint(mode.paint, x + size / 2.0f) else JuliaIcon.PINK
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        measure(d, s)
        colors(s, x)
        if (colorCheck) {
            d.roundRect(x, cy - size / 2.0f, size, size, size * 0.24f, lastColor)
            return
        }
        val sheet = JuliaIcon.sheet(pixels) ?: return
        half = size / 2.0f
        centerX = d.snapX(x) + half
        centerY = d.snapY(cy - half) + half
        focal = 4.9f * s.font
        turn(0.0f, 0.0f, 0.0f)
        val t = time()
        when (effect.get()) {
            Effect.SPIN -> solid(d, s, sheet, (t % 6.0 / 6.0 * Math.PI * 2.0).toFloat(), -0.18f)
            Effect.SWING -> solid(d, s, sheet, 0.62f * sin(t * Math.PI * 2.0 / 4.0).toFloat(), -0.14f)
            Effect.FLIP -> {
                val phase = t % 4.0
                val flip = if (phase < 0.8) (Easing.inOutCubic((phase / 0.8).toFloat()) * Math.PI * 2.0).toFloat() else 0.0f
                solid(d, s, sheet, 0.34f, -0.14f + flip)
            }
            Effect.TILT -> solid(d, s, sheet, 0.38f, -0.16f)
            Effect.WAVE -> {
                centerY -= size * 0.07f * sin(t * Math.PI * 2.0 / 1.5).toFloat()
                turn(0.13f * sin(t * Math.PI * 2.0 / 3.0).toFloat(), 0.0f, 0.0f)
                icon(d, sheet)
            }
            Effect.PULSE -> {
                val beat = 0.5f + 0.5f * sin(t * Math.PI * 2.0 / 2.2).toFloat()
                shine(d, s.font * 3.4f, 0.16f + 0.24f * beat)
                half *= 1.0f + 0.08f * beat
                icon(d, sheet)
            }
            Effect.NEON -> neon(d, s, sheet, t)
            Effect.GLITCH -> glitch(d, s, sheet, t)
            Effect.NONE -> icon(d, sheet)
        }
    }

    private fun turn(roll: Float, yaw: Float, pitch: Float) {
        rollCos = cos(roll)
        rollSin = sin(roll)
        yawCos = cos(yaw)
        yawSin = sin(yaw)
        pitchCos = cos(pitch)
        pitchSin = sin(pitch)
        layer = 0.0f
    }

    private fun project(fx: Float, fy: Float) {
        val px = fx * half
        val py = fy * half
        val lx = px * rollCos - py * rollSin
        val ly = px * rollSin + py * rollCos
        val x = lx * yawCos + layer * yawSin
        val z = -lx * yawSin + layer * yawCos
        val y = ly * pitchCos - z * pitchSin
        val near = ly * pitchSin + z * pitchCos
        val k = focal / max(focal * 0.25f, focal - near)
        atX = centerX + x * k
        atY = centerY + y * k
    }

    private fun cell(
        d: IslandDraw, sheet: JuliaIcon.Sheet, cell: Int, from: Int, to: Int, parts: Int,
        top: Float = 0.0f, bottom: Float = 1.0f, slip: Float = 0.0f
    ) {
        val reach = 1.0f + sheet.margin * 2.0f
        val backX = yawCos < 0.0f
        val backY = pitchCos < 0.0f
        for (r in 0 until parts) {
            val v0 = top + (bottom - top) * r / parts
            val v1 = top + (bottom - top) * (r + 1) / parts
            val y0 = (if (backY) 1.0f - v0 * 2.0f else v0 * 2.0f - 1.0f) * reach
            val y1 = (if (backY) 1.0f - v1 * 2.0f else v1 * 2.0f - 1.0f) * reach
            for (c in 0 until parts) {
                val u0 = c.toFloat() / parts
                val u1 = (c + 1).toFloat() / parts
                val x0 = (if (backX) 1.0f - u0 * 2.0f else u0 * 2.0f - 1.0f) * reach
                val x1 = (if (backX) 1.0f - u1 * 2.0f else u1 * 2.0f - 1.0f) * reach
                project(x0, y0)
                val ax = atX + slip
                val ay = atY
                project(x1, y0)
                val bx = atX + slip
                val by = atY
                project(x1, y1)
                val cx = atX + slip
                val cy = atY
                project(x0, y1)
                d.tile(
                    ax, ay, bx, by, cx, cy, atX + slip, atY, sheet.u(cell, u0), sheet.v(cell, v0), sheet.u(cell, u1), sheet.v(cell, v1),
                    if (from == to) from else ColorUtil.lerp(from, to, u0), if (from == to) to else ColorUtil.lerp(from, to, u1)
                )
            }
        }
    }

    private fun face(d: IslandDraw, sheet: JuliaIcon.Sheet, parts: Int, light: Float, top: Float = 0.0f, bottom: Float = 1.0f, slip: Float = 0.0f) {
        val phase = JuliaIcon.phase(time())
        val a = if (light >= 1.0f) left else ColorUtil.shade(left, light)
        val b = if (light >= 1.0f) right else ColorUtil.shade(right, light)
        val mix = (phase - floor(phase)).toFloat()
        cell(d, sheet, JuliaIcon.frame(phase, tinted, false), a, b, parts, top, bottom, slip)
        cell(d, sheet, JuliaIcon.frame(phase, tinted, true), ColorUtil.mulAlpha(a, mix), ColorUtil.mulAlpha(b, mix), parts, top, bottom, slip)
        val ink = if (light >= 1.0f) letterColor() else ColorUtil.shade(letterColor(), light)
        cell(d, sheet, if (tinted) JuliaIconArt.PLAIN else JuliaIconArt.LETTER, ink, ink, parts, top, bottom, slip)
    }

    private fun letterColor(): Int = if (tinted && ColorUtil.luminance(lastColor) > 0.62f) DARK else -1

    private fun icon(d: IslandDraw, sheet: JuliaIcon.Sheet) {
        d.openTiles()
        face(d, sheet, 1, 1.0f)
        d.closeTiles(sheet.texture)
    }

    private fun solid(d: IslandDraw, s: IslandStyle, sheet: JuliaIcon.Sheet, yaw: Float, pitch: Float) {
        turn(0.0f, yaw, pitch)
        val thick = depth.getFloat() * s.font / 13.0f
        val layers = max(4, min(28, Math.ceil((thick * d.pixelsPerUnit() / 0.8f).toDouble()).toInt() + 1))
        val facing = yawCos * pitchCos
        val from = if (tinted) left else JuliaIcon.PINK
        val to = if (tinted) right else JuliaIcon.VIOLET
        d.openTiles()
        for (n in 0 until layers) {
            val depth = thick * (n / (layers - 1.0f) - 0.5f)
            layer = if (facing >= 0.0f) depth else -depth
            if (n == layers - 1) {
                face(d, sheet, 4, 0.80f + 0.20f * abs(facing))
            } else {
                val shade = 0.40f + 0.34f * n / (layers - 1.0f)
                cell(d, sheet, JuliaIconArt.TILE, ColorUtil.shade(from, shade), ColorUtil.shade(to, shade), 1)
            }
        }
        d.closeTiles(sheet.texture)
    }

    private fun shine(d: IslandDraw, size: Float, alpha: Float) {
        val a = if (tinted) left else JuliaIcon.PINK
        val b = if (tinted) right else JuliaIcon.VIOLET
        d.glow(centerX - half * 0.45f, centerY, size, ColorUtil.withAlpha(a, alpha))
        d.glow(centerX + half * 0.45f, centerY, size, ColorUtil.withAlpha(b, alpha))
    }

    private fun neon(d: IslandDraw, s: IslandStyle, sheet: JuliaIcon.Sheet, t: Double) {
        val burst = floor(t / 4.5).toLong()
        val phase = t - burst * 4.5
        var on = 1.0f
        for (k in 0 until 3) {
            val at = 0.15 + hash(burst * 7L + k) * 0.9
            if (phase >= at && phase < at + 0.04 + hash(burst * 13L + k) * 0.07) on = 0.28f
        }
        shine(d, s.font * 3.4f, 0.30f * on)
        val from = if (tinted) left else JuliaIcon.PINK
        val to = if (tinted) right else NEON
        val lit = 0.35f + 0.65f * on
        d.openTiles()
        cell(d, sheet, JuliaIconArt.TILE, ColorUtil.shade(from, 0.17f), ColorUtil.shade(to, 0.17f), 1)
        cell(d, sheet, JuliaIconArt.RIM, ColorUtil.withAlpha(from, lit), ColorUtil.withAlpha(to, lit), 1)
        val core = ColorUtil.withAlpha(ColorUtil.lerp(from, -1, 0.72f * on), lit)
        cell(d, sheet, JuliaIconArt.PLAIN, core, core, 1)
        d.closeTiles(sheet.texture)
        d.glow(centerX, centerY, size * 1.25f, ColorUtil.withAlpha(from, 0.30f * on))
    }

    private fun glitch(d: IslandDraw, s: IslandStyle, sheet: JuliaIcon.Sheet, t: Double) {
        val burst = floor(t / 2.8).toLong()
        val phase = t - burst * 2.8
        if (phase > 0.3) {
            icon(d, sheet)
            return
        }
        val step = burst * 16L + (phase / 0.05).toLong()
        val k = s.font / 13.0f
        val split = (0.8f + 1.4f * hash(step * 3L)) * k
        d.openTiles()
        cell(d, sheet, JuliaIconArt.TILE, RED, RED, 1, slip = -split)
        cell(d, sheet, JuliaIconArt.TILE, CYAN, CYAN, 1, slip = split)
        for (band in 0 until 3) {
            face(d, sheet, 1, 1.0f, band / 3.0f, (band + 1) / 3.0f, (hash(step * 5L + band * 17L) - 0.5f) * 3.6f * k)
        }
        d.closeTiles(sheet.texture)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(this, x - lead(s), cy - s.height / 2.0f, lead(s) + size + s.pad, s.height, 0, "Julia", false)
        return true
    }

    enum class Effect(private val label: String, private val details: String) : Displayable {
        NONE("None", "Only the silk moves"),
        SPIN("3D Spin", "A solid 3D tile turning slowly"),
        SWING("3D Swing", "A solid 3D tile rocking from side to side"),
        FLIP("3D Flip", "A solid 3D tile that flips over now and then"),
        TILT("3D Tilt", "A solid 3D tile at a slight angle, standing still"),
        WAVE("Wave", "It rocks like a boat on calm water"),
        PULSE("Pulse", "It breathes, with a soft glow"),
        NEON("Neon", "A glowing sign that flickers now and then"),
        GLITCH("Glitch", "Now and then it glitches: a color split and shifted slices");

        override fun displayName(): String = label

        override fun description(): String = details

        @JvmName("is3d")
        internal fun is3d(): Boolean = this == SPIN || this == SWING || this == FLIP || this == TILT
    }

    companion object {
        private const val SHARE = 0.69f
        private const val LEAD = 0.3f
        private const val DARK = 0xFF24112E.toInt()
        private const val NEON = 0xFFB07BFF.toInt()
        private const val RED = 0xB2FF3B6B.toInt()
        private const val CYAN = 0xB235E6FF.toInt()
        @JvmField var colorCheck = false

        private fun hash(n: Long): Float {
            var h = n * -7046029254386353131L
            h = h xor (h ushr 29)
            h *= -4658895280553007687L
            h = h xor (h ushr 32)
            return (h ushr 40).toFloat() / 1.6777216E7f
        }
    }
}
