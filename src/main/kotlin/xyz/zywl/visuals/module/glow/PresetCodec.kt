/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import java.io.ByteArrayOutputStream
import java.util.Base64
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

internal object PresetCodec {
    const val PREFIX = "FVG1-"
    private const val VERSION = 1
    private val whitespace = Regex("\\s+")

    @JvmStatic
    fun stepOf(s: Setting): Int = when (s) {
        is SliderSetting -> Math.round((s.get() - s.min) / s.step).toInt()
        is ModeSetting<*> -> s.index
        is BooleanSetting -> if (s.get()) 1 else 0
        else -> throw IllegalArgumentException("not a preset setting: " + s.id)
    }

    @JvmStatic
    fun defaultStepOf(s: Setting): Int = when (s) {
        is SliderSetting -> Math.round((s.default - s.min) / s.step).toInt()
        is ModeSetting<*> -> s.default.ordinal
        else -> if ((s as BooleanSetting).default) 1 else 0
    }

    @JvmStatic
    fun valueOf(s: Setting, step: Int): Double = when (s) {
        is SliderSetting -> Math.max(s.min, Math.min(s.max, s.min + step.toDouble() * s.step))
        is ModeSetting<*> -> Math.max(0, Math.min(s.values.size - 1, step)).toDouble()
        else -> if (step != 0) 1.0 else 0.0
    }

    @JvmStatic
    fun apply(s: Setting, step: Int) {
        when (s) {
            is SliderSetting -> s.set(valueOf(s, step))
            is ModeSetting<*> -> s.index = valueOf(s, step).toInt()
            is BooleanSetting -> s.set(step != 0)
        }
    }

    @JvmStatic
    fun encode(p: Preset): String {
        val out = ByteArrayOutputStream()
        out.write(VERSION)
        out.write(p.steps.size)
        for (step in p.steps) {
            out.write(Math.max(0, Math.min(255, step)))
        }
        out.write(if (p.hasColor) 1 else 0)
        if (p.hasColor) {
            out.write(modeCode(p.mode))
            rgb(out, p.colorA)
            rgb(out, p.colorB)
            out.write(p.direction)
        }
        val name = p.name.toByteArray(Charsets.UTF_8)
        val len = Math.min(40, name.size)
        out.write(len)
        out.write(name, 0, len)
        val body = out.toByteArray()
        out.write(checksum(body, body.size))
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    @JvmStatic
    fun decode(text: String?): Preset? {
        if (text == null) {
            return null
        }
        val t = text.replace(whitespace, "")
        if (!t.startsWith(PREFIX)) {
            return null
        }
        val b = try {
            Base64.getUrlDecoder().decode(t.substring(PREFIX.length))
        } catch (e: IllegalArgumentException) {
            return null
        }
        try {
            if (b.size < 5 || u8(b[b.size - 1]) != checksum(b, b.size - 1) || u8(b[0]) != VERSION) {
                return null
            }
            val p = Preset()
            var i = 1
            val n = u8(b[i++])
            p.steps = IntArray(n)
            for (k in 0 until n) {
                p.steps[k] = u8(b[i++])
            }
            val flags = u8(b[i++])
            if ((flags and 1) != 0) {
                p.hasColor = true
                p.mode = mode(u8(b[i++]))
                p.colorA = argb(b, i)
                i += 3
                p.colorB = argb(b, i)
                i += 3
                p.direction = u8(b[i++])
            }
            val len = u8(b[i++])
            if (i + len != b.size - 1) {
                return null
            }
            p.name = String(b, i, len, Charsets.UTF_8).trim { it <= ' ' }
            return p
        } catch (e: ArrayIndexOutOfBoundsException) {
            return null
        }
    }

    private fun u8(value: Byte): Int = value.toInt() and 0xFF

    private fun rgb(out: ByteArrayOutputStream, c: Int) {
        out.write((c shr 16) and 0xFF)
        out.write((c shr 8) and 0xFF)
        out.write(c and 0xFF)
    }

    private fun argb(bytes: ByteArray, i: Int): Int =
        0xFF000000.toInt() or (u8(bytes[i]) shl 16) or (u8(bytes[i + 1]) shl 8) or u8(bytes[i + 2])

    private fun checksum(b: ByteArray, n: Int): Int {
        var sum = 0
        for (i in 0 until n) {
            sum += u8(b[i]) * (i + 1)
        }
        return sum and 0xFF
    }

    private fun modeCode(mode: ColorSetting.Mode): Int = when (mode) {
        ColorSetting.Mode.GRADIENT -> 1
        ColorSetting.Mode.CHROMA -> 2
        ColorSetting.Mode.GLOBAL -> 3
        else -> 0
    }

    private fun mode(code: Int): ColorSetting.Mode = when (code) {
        1 -> ColorSetting.Mode.GRADIENT
        2 -> ColorSetting.Mode.CHROMA
        3 -> ColorSetting.Mode.GLOBAL
        else -> ColorSetting.Mode.STATIC
    }

    class Preset {
        @JvmField var name = ""
        @JvmField var steps = IntArray(0)
        @JvmField var hasColor = false
        @JvmField var mode = ColorSetting.Mode.STATIC
        @JvmField var colorA = -1
        @JvmField var colorB = -1
        @JvmField var direction = 0
    }
}
