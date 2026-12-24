/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.util.Locale
import kotlin.math.cbrt
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object ColorUtil {
    private const val OPAQUE = 0xFF000000.toInt()

    @JvmStatic
    fun alpha(c: Int): Int = c ushr 24

    @JvmStatic
    fun red(c: Int): Int = (c shr 16) and 0xFF

    @JvmStatic
    fun green(c: Int): Int = (c shr 8) and 0xFF

    @JvmStatic
    fun blue(c: Int): Int = c and 0xFF

    @JvmStatic
    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (clamp255(a) shl 24) or (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b)

    @JvmStatic
    fun argb(a: Float, r: Float, g: Float, b: Float): Int =
        argb(Math.round(a * 255.0f), Math.round(r * 255.0f), Math.round(g * 255.0f), Math.round(b * 255.0f))

    @JvmStatic
    fun withAlpha(c: Int, alpha: Int): Int = (clamp255(alpha) shl 24) or (c and 0xFFFFFF)

    @JvmStatic
    fun withAlpha(c: Int, alpha: Float): Int = withAlpha(c, Math.round(alpha * 255.0f))

    @JvmStatic
    fun mulAlpha(c: Int, factor: Float): Int {
        if (factor >= 1.0f) {
            return c
        }
        if (factor <= 0.0f) {
            return c and 0xFFFFFF
        }
        return withAlpha(c, (alpha(c).toFloat() * factor + 0.5f).toInt())
    }

    @JvmStatic
    fun lerp(c1: Int, c2: Int, t: Float): Int {
        if (t <= 0.0f) {
            return c1
        }
        if (t >= 1.0f) {
            return c2
        }
        val a = (alpha(c1).toFloat() + (alpha(c2) - alpha(c1)).toFloat() * t + 0.5f).toInt()
        val r = (red(c1).toFloat() + (red(c2) - red(c1)).toFloat() * t + 0.5f).toInt()
        val g = (green(c1).toFloat() + (green(c2) - green(c1)).toFloat() * t + 0.5f).toInt()
        val b = (blue(c1).toFloat() + (blue(c2) - blue(c1)).toFloat() * t + 0.5f).toInt()
        return argb(a, r, g, b)
    }

    @JvmStatic
    fun lerpOklab(c1: Int, c2: Int, t: Float): Int {
        if (t <= 0.0f) {
            return c1
        }
        if (t >= 1.0f) {
            return c2
        }
        val a = toOklab(c1)
        val b = toOklab(c2)
        val l = a[0] + (b[0] - a[0]) * t.toDouble()
        val ca = a[1] + (b[1] - a[1]) * t.toDouble()
        val cb = a[2] + (b[2] - a[2]) * t.toDouble()
        val alpha = (alpha(c1).toFloat() + (alpha(c2) - alpha(c1)).toFloat() * t + 0.5f).toInt()
        return fromOklab(l, ca, cb, alpha)
    }

    private fun toOklab(c: Int): DoubleArray {
        val r = toLinear(red(c).toDouble() / 255.0)
        val g = toLinear(green(c).toDouble() / 255.0)
        val b = toLinear(blue(c).toDouble() / 255.0)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return doubleArrayOf(
            0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s,
        )
    }

    private fun fromOklab(lightness: Double, ca: Double, cb: Double, alpha: Int): Int {
        var l = lightness + 0.3963377774 * ca + 0.2158037573 * cb
        var m = lightness - 0.1055613458 * ca - 0.0638541728 * cb
        var s = lightness - 0.0894841775 * ca - 1.291485548 * cb
        l = l * l * l
        m = m * m * m
        s = s * s * s
        val r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val b = -0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s
        return argb(
            alpha,
            Math.round(toSrgb(r) * 255.0).toInt(),
            Math.round(toSrgb(g) * 255.0).toInt(),
            Math.round(toSrgb(b) * 255.0).toInt(),
        )
    }

    private fun toLinear(v: Double): Double = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private fun toSrgb(value: Double): Double {
        val v = max(0.0, min(1.0, value))
        return if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(0.4166666666666667) - 0.055
    }

    @JvmStatic
    fun hsv(h: Float, s: Float, v: Float): Int {
        val hue = h - floor(h.toDouble()).toFloat()
        val sat = max(0.0f, min(1.0f, s))
        val value = max(0.0f, min(1.0f, v))
        val h6 = hue * 6.0f
        val sector = h6.toInt()
        val f = h6 - sector.toFloat()
        val p = value * (1.0f - sat)
        val q = value * (1.0f - sat * f)
        val t = value * (1.0f - sat * (1.0f - f))
        val r: Float
        val g: Float
        val b: Float
        when (sector) {
            0 -> {
                r = value
                g = t
                b = p
            }
            1 -> {
                r = q
                g = value
                b = p
            }
            2 -> {
                r = p
                g = value
                b = t
            }
            3 -> {
                r = p
                g = q
                b = value
            }
            4 -> {
                r = t
                g = p
                b = value
            }
            else -> {
                r = value
                g = p
                b = q
            }
        }
        return argb(1.0f, r, g, b)
    }

    @JvmStatic
    fun toHsv(c: Int, out: FloatArray): FloatArray {
        val r = red(c).toFloat() / 255.0f
        val g = green(c).toFloat() / 255.0f
        val b = blue(c).toFloat() / 255.0f
        val most = max(r, max(g, b))
        val least = min(r, min(g, b))
        val d = most - least
        var h = if (d <= 0.0f) {
            0.0f
        } else if (most == r) {
            (g - b) / d / 6.0f
        } else if (most == g) {
            ((b - r) / d + 2.0f) / 6.0f
        } else {
            ((r - g) / d + 4.0f) / 6.0f
        }
        if (h < 0.0f) {
            h += 1.0f
        }
        out[0] = h
        out[1] = if (most <= 0.0f) 0.0f else d / most
        out[2] = most
        return out
    }

    @JvmStatic
    fun core(c: Int): Int {
        val r = red(c)
        val g = green(c)
        val b = blue(c)
        return argb(
            alpha(c),
            r + ((255 - r).toFloat() * 0.62f).toInt(),
            g + ((255 - g).toFloat() * 0.62f).toInt(),
            b + ((255 - b).toFloat() * 0.62f).toInt(),
        )
    }

    @JvmStatic
    fun brighten(c: Int, amount: Float): Int = lerp(c, c or 0xFFFFFF, amount)

    @JvmStatic
    fun shade(c: Int, factor: Float): Int =
        argb(alpha(c), (red(c).toFloat() * factor).toInt(), (green(c).toFloat() * factor).toInt(), (blue(c).toFloat() * factor).toInt())

    @JvmStatic
    fun multiply(a: Int, b: Int): Int =
        argb(alpha(a) * alpha(b) / 255, red(a) * red(b) / 255, green(a) * green(b) / 255, blue(a) * blue(b) / 255)

    @JvmStatic
    fun luminance(c: Int): Float =
        (0.2126f * red(c).toFloat() + 0.7152f * green(c).toFloat() + 0.0722f * blue(c).toFloat()) / 255.0f

    @JvmStatic
    fun toHex(c: Int): String = String.format(Locale.ROOT, "#%06X", c and 0xFFFFFF)

    @JvmStatic
    fun toHexArgb(c: Int): String = String.format(Locale.ROOT, "#%08X", c)

    @JvmStatic
    fun parseHex(text: String?, fallback: Int): Int {
        if (text == null) {
            return fallback
        }
        var s = text.trim { it <= ' ' }
        if (s.startsWith("#")) {
            s = s.substring(1)
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2)
        }
        try {
            when (s.length) {
                3 -> {
                    val r = s.substring(0, 1).toInt(16)
                    val g = s.substring(1, 2).toInt(16)
                    val b = s.substring(2, 3).toInt(16)
                    return argb(255, r * 17, g * 17, b * 17)
                }
                6 -> return OPAQUE or s.toInt(16)
                8 -> return s.toLong(16).toInt()
            }
        } catch (ignored: NumberFormatException) {
        }
        return fallback
    }

    private fun clamp255(v: Int): Int = if (v < 0) 0 else if (v > 255) 255 else v
}
