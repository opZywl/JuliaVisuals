/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

object JsJson {
    private const val MAX_ARRAY_INDEX = 0xFFFFFFFEL

    @JvmStatic
    fun stringify(e: JsonElement?): String {
        val sb = StringBuilder()
        write(e, sb)
        return sb.toString()
    }

    private fun write(e: JsonElement?, sb: StringBuilder) {
        when {
            e == null || e.isJsonNull -> sb.append("null")
            e.isJsonObject -> {
                sb.append('{')
                var first = true
                for ((key, value) in ordered(e.asJsonObject)) {
                    if (!first) {
                        sb.append(',')
                    }
                    first = false
                    string(key, sb)
                    sb.append(':')
                    write(value, sb)
                }
                sb.append('}')
            }
            e.isJsonArray -> {
                sb.append('[')
                val a = e.asJsonArray
                for (i in 0 until a.size()) {
                    if (i > 0) {
                        sb.append(',')
                    }
                    write(a.get(i), sb)
                }
                sb.append(']')
            }
            else -> {
                val p = e.asJsonPrimitive
                when {
                    p.isBoolean -> sb.append(p.asBoolean)
                    p.isNumber -> sb.append(number(p.asDouble))
                    else -> string(p.asString, sb)
                }
            }
        }
    }

    private fun ordered(o: JsonObject): List<Map.Entry<String, JsonElement>> {
        val index = ArrayList<Map.Entry<String, JsonElement>>()
        val rest = ArrayList<Map.Entry<String, JsonElement>>()
        for (entry in o.entrySet()) {
            (if (arrayIndex(entry.key) >= 0L) index else rest).add(entry)
        }
        if (index.isEmpty()) {
            return rest
        }
        index.sortBy { arrayIndex(it.key) }
        index.addAll(rest)
        return index
    }

    private fun arrayIndex(key: String): Long {
        val n = key.length
        if (n == 0 || n > 10 || (n > 1 && key[0] == '0')) {
            return -1L
        }
        var v = 0L
        for (c in key) {
            if (c < '0' || c > '9') {
                return -1L
            }
            v = v * 10L + (c - '0').toLong()
        }
        return if (v <= MAX_ARRAY_INDEX) v else -1L
    }

    private fun string(s: String, sb: StringBuilder) {
        sb.append('"')
        for (i in s.indices) {
            val c = s[i]
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ' || (c.isSurrogate() && !paired(s, i))) {
                    sb.append(String.format("\\u%04x", c.code))
                } else {
                    sb.append(c)
                }
            }
        }
        sb.append('"')
    }

    private fun paired(s: String, i: Int): Boolean {
        if (s[i].isHighSurrogate()) {
            return i + 1 < s.length && s[i + 1].isLowSurrogate()
        }
        return i > 0 && s[i - 1].isHighSurrogate()
    }

    @JvmStatic
    fun number(d: Double): String {
        if (d.isNaN() || d.isInfinite()) {
            return "null"
        }
        if (d == 0.0) {
            return "0"
        }
        val exact = BigDecimal(d)
        var shortest: BigDecimal? = null
        for (precision in 1..17) {
            val rounded = exact.round(MathContext(precision, RoundingMode.HALF_EVEN))
            if (rounded.toDouble() == d) {
                shortest = rounded
                break
            }
        }
        val b = (shortest ?: exact.round(MathContext.DECIMAL64)).stripTrailingZeros()
        val digits = b.unscaledValue().abs().toString()
        val k = digits.length
        val n = k - b.scale()
        val sb = StringBuilder()
        if (d < 0.0) {
            sb.append('-')
        }
        when {
            k <= n && n <= 21 -> {
                sb.append(digits)
                repeat(n - k) { sb.append('0') }
            }
            0 < n && n <= 21 -> sb.append(digits, 0, n).append('.').append(digits, n, k)
            -6 < n && n <= 0 -> {
                sb.append("0.")
                repeat(-n) { sb.append('0') }
                sb.append(digits)
            }
            else -> {
                sb.append(digits[0])
                if (k > 1) {
                    sb.append('.').append(digits, 1, k)
                }
                sb.append('e').append(if (n - 1 >= 0) "+" else "-").append(abs(n - 1))
            }
        }
        return sb.toString()
    }
}
