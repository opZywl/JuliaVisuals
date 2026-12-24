/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.DoubleSupplier
import java.util.function.Supplier

class SliderSetting(
    id: String,
    name: String,
    description: String,
    val min: Double,
    val max: Double,
    defaultValue: Double,
    val step: Double
) : Setting(id, name, description) {
    private val decimals = Math.max(0, BigDecimal.valueOf(step).stripTrailingZeros().scale())
    private var infoSource: Supplier<String>? = null
    private var infoWarning: BooleanSupplier? = null
    private var trackMax: DoubleSupplier? = null
    val default: Double
    private var value: Double

    var unit: String = ""
        private set

    var isClock = false
        private set

    init {
        default = snap(defaultValue)
        value = default
    }

    val info: String?
        get() = infoSource?.get()

    val isInfoWarning: Boolean
        get() = infoWarning?.asBoolean ?: false

    var fraction: Double
        get() {
            val end = trackEnd()
            return if (end > min) Math.min(1.0, (value - min) / (end - min)) else 0.0
        }
        set(fraction) {
            set(min + Math.max(0.0, Math.min(1.0, fraction)) * (trackEnd() - min))
        }

    fun unit(unit: String): SliderSetting {
        this.unit = unit
        return this
    }

    fun clock(): SliderSetting {
        isClock = true
        return this
    }

    fun info(info: Supplier<String>?, warning: BooleanSupplier?): SliderSetting {
        infoSource = info
        infoWarning = warning
        return this
    }

    fun trackMax(trackMax: DoubleSupplier?): SliderSetting {
        this.trackMax = trackMax
        return this
    }

    private fun trackEnd(): Double {
        val supplier = trackMax ?: return max
        val t = supplier.asDouble
        return if (t.isNaN()) max else Math.max(min + step, Math.min(max, t))
    }

    fun get(): Double = value

    fun getFloat(): Float = value.toFloat()

    fun getInt(): Int = Math.round(value).toInt()

    fun set(value: Double) {
        val snapped = snap(value)
        if (snapped != this.value) {
            this.value = snapped
            fireChanged()
        }
    }

    internal fun setQuietly(value: Double) {
        this.value = value
    }

    fun format(): String {
        if (isClock) {
            val minutes = Math.round(value).toInt()
            return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
        }
        return String.format(Locale.ROOT, "%.${decimals}f", value) + unit
    }

    fun parse(text: String): Double {
        if (!isClock) {
            return text.toDouble()
        }
        val colon = text.indexOf(':')
        val hours = (if (colon < 0) text else text.substring(0, colon)).toInt()
        val minutes = if (colon < 0 || colon == text.length - 1) 0 else text.substring(colon + 1).toInt()
        if (hours < 0 || hours > 24 || minutes < 0 || minutes > 59) {
            throw NumberFormatException(text)
        }
        return (hours % 24 * 60 + minutes).toDouble()
    }

    private fun snap(raw: Double): Double {
        val clamped = Math.max(min, Math.min(max, if (raw.isNaN()) default else raw))
        val steps = Math.round((clamped - min) / step).toDouble()
        val snapped = BigDecimal.valueOf(min + steps * step).setScale(decimals, RoundingMode.HALF_UP).toDouble()
        return Math.max(min, Math.min(max, snapped))
    }

    override fun reset() {
        set(default)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive && json.asJsonPrimitive.isNumber) {
            set(json.asDouble)
        }
    }
}
