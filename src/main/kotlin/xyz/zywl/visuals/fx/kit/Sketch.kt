/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.stroke.Strokes
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

object Sketch {
    private const val TWO_PI = PI * 2
    private const val OPAQUE = 0xFF000000.toInt()
    private const val PAPER = 0xFFF2F2F2.toInt()

    @JvmStatic
    fun followTool(lines: ColorSetting, before: Tool, now: Tool) {
        val mod = Core.instance
        if (mod != null) {
            val config = mod.config
            val presets = mod.presets
            if ((config != null && config.isLoading) || (presets != null && presets.isApplying)) {
                return
            }
        }
        if (before != now && lines.mode == ColorSetting.Mode.STATIC && (lines.colorA and 0xFFFFFF) == (before.color() and 0xFFFFFF)) {
            lines.colorA = now.color()
        }
    }

    @JvmStatic
    fun star(p: Plane, u: Double, v: Double, r: Double): Int {
        val per = 6
        val n = 5 * per + 1
        for (k in 0 until 5) {
            val a0 = Math.toRadians((90 + 144 * k).toDouble())
            val a1 = Math.toRadians((90 + 144 * (k + 1)).toDouble())
            for (i in 0 until per) {
                val t = i.toDouble() / per.toDouble()
                p.at(k * per + i, u + (cos(a0) + (cos(a1) - cos(a0)) * t) * r, v + (sin(a0) + (sin(a1) - sin(a0)) * t) * r)
            }
        }
        p.at(n - 1, u + cos(Math.toRadians(90.0)) * r, v + sin(Math.toRadians(90.0)) * r)
        return n
    }

    @JvmStatic
    fun heart(p: Plane, u: Double, v: Double, r: Double): Int {
        val n = 40
        for (i in 0 until n) {
            val a = TWO_PI * i.toDouble() / (n.toDouble() - 1.0)
            val x = 16.0 * sin(a).pow(3.0)
            val y = 13.0 * cos(a) - 5.0 * cos(2.0 * a) - 2.0 * cos(3.0 * a) - cos(4.0 * a)
            p.at(i, u + x / 16.0 * r, v + y / 16.0 * r)
        }
        return n
    }

    @JvmStatic
    fun swirl(p: Plane, u: Double, v: Double, r: Double, turns: Double, dir: Int, start: Double): Int {
        val n = max(12, Math.round(turns * 22.0).toInt())
        for (i in 0 until n) {
            val t = i.toDouble() / (n.toDouble() - 1.0)
            val a = start + dir.toDouble() * TWO_PI * turns * t
            val rr = r * (0.12 + 0.88 * t)
            p.at(i, u + cos(a) * rr, v + sin(a) * rr)
        }
        return n
    }

    @JvmStatic
    fun loops(p: Plane, u: Double, v: Double, w: Double, r: Double, count: Int): Int {
        val n = max(16, count * 18)
        val a = w / (TWO_PI * count.toDouble())
        val b = a * 1.9
        for (i in 0 until n) {
            val th = TWO_PI * count.toDouble() * i.toDouble() / (n.toDouble() - 1.0)
            val x = a * th - b * sin(th) - w * 0.5
            val y = -b * cos(th)
            p.at(i, u + x, v + y * r / (2.0 * b))
        }
        return n
    }

    @JvmStatic
    fun bangBar(p: Plane, u: Double, v: Double, h: Double): Int {
        val per = 8
        val w = h * 0.07
        for (i in 0 until per) {
            val t = i.toDouble() / (per.toDouble() - 1.0)
            p.at(i, u - w * (1.0 - t) * 0.5, v + h * (1.0 - t) + h * 0.22)
        }
        for (i in 0 until per) {
            val t = i.toDouble() / (per.toDouble() - 1.0)
            p.at(per + i, u + w * t * 0.5 + w * 0.3 * (1.0 - t), v + h * 0.22 + h * t)
        }
        return per * 2
    }

    @JvmStatic
    fun bangDot(p: Plane, u: Double, v: Double, h: Double): Int {
        val n = 12
        val r = h * 0.06
        for (i in 0 until n) {
            val a = 2.3 * PI * i.toDouble() / (n.toDouble() - 1.0)
            p.at(i, u + cos(a) * r, v + sin(a) * r)
        }
        return n
    }

    @JvmStatic
    fun smear(p: Plane, front: Double, half: Double, swing: Double): Int {
        val m = 11
        for (i in 0 until m) {
            val v = (1.0 - 2.0 * i.toDouble() / (m.toDouble() - 1.0)) * half
            p.at(i, front + if ((i and 1) == 0) -swing else swing, v)
        }
        return m
    }

    @JvmStatic
    fun smearColor(lines: Int): Int = ColorUtil.lerp(lines or OPAQUE, PAPER, 0.65f)

    enum class Tool(
        private val displayName: String,
        private val description: String,
        private val stroke: Strokes.Tool,
        private val color: Int,
        private val width: Double,
    ) : Displayable {
        PENCIL("Pencil", "Graphite on paper", Strokes.Tool.PENCIL, 0xFF3A3A3A.toInt(), 0.032),
        MARKER("Marker", "A see-through marker", Strokes.Tool.MARKER, 0xFF2F6FED.toInt(), 0.055),
        CHALK("Chalk", "Dusty chalk", Strokes.Tool.CHALK, 0xFFF4F4F0.toInt(), 0.065);

        fun stroke(): Strokes.Tool = stroke

        fun color(): Int = color

        fun width(): Double = width

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    class Plane {
        @JvmField
        var ox = 0.0

        @JvmField
        var oy = 0.0

        @JvmField
        var oz = 0.0

        @JvmField
        var rx = 0.0

        @JvmField
        var ry = 0.0

        @JvmField
        var rz = 0.0

        @JvmField
        var ux = 0.0

        @JvmField
        var uy = 0.0

        @JvmField
        var uz = 0.0

        fun at(i: Int, u: Double, v: Double) {
            Strokes.X[i] = ox + rx * u + ux * v
            Strokes.Y[i] = oy + ry * u + uy * v
            Strokes.Z[i] = oz + rz * u + uz * v
        }

        fun normal(out: DoubleArray) {
            out[0] = ry * uz - rz * uy
            out[1] = rz * ux - rx * uz
            out[2] = rx * uy - ry * ux
        }
    }
}
