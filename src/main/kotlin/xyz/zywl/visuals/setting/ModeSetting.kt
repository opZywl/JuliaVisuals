/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.Locale

open class ModeSetting<E : Enum<E>>(id: String, name: String, description: String, val type: Class<E>, defaultValue: E) : Setting(id, name, description) {
    val values: Array<E> = type.enumConstants
    val default: E = defaultValue
    private var value: E = defaultValue

    var style: Style = Style.SEGMENTED
        private set

    var index: Int
        get() = value.ordinal
        set(index) {
            set(values[Math.floorMod(index, values.size)])
        }

    fun style(style: Style): ModeSetting<E> {
        this.style = style
        return this
    }

    fun get(): E = value

    fun set(value: E?) {
        if (value != null && value != this.value) {
            this.value = value
            fireChanged()
        }
    }

    internal fun setQuietly(value: Any?) {
        this.value = type.cast(value)
    }

    override fun reset() {
        set(default)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value.name)

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonPrimitive) {
            return
        }
        val wanted = json.asString
        for (constant in values) {
            if (constant.name.equals(wanted, ignoreCase = true)) {
                set(constant)
                return
            }
        }
    }

    enum class Style {
        SEGMENTED,
        CARDS,
        CHIPS
    }

    companion object {
        @JvmStatic
        fun displayName(constant: Enum<*>): String {
            if (constant is Displayable) {
                return constant.displayName()
            }
            val sb = StringBuilder()
            for (word in constant.name.lowercase(Locale.ROOT).split("_")) {
                if (word.isEmpty()) {
                    continue
                }
                if (sb.isNotEmpty()) {
                    sb.append(' ')
                }
                sb.append(word[0].uppercaseChar()).append(word.substring(1))
            }
            return sb.toString()
        }

        @JvmStatic
        fun description(constant: Enum<*>): String = if (constant is Displayable) constant.description() else ""
    }
}
