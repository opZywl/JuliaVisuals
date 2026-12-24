/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

class TextSetting(id: String, name: String, description: String, defaultValue: String?, val maxLength: Int) : Setting(id, name, description) {
    val default: String = clean(defaultValue, maxLength)
    private var value: String = default

    fun get(): String = value

    fun set(text: String?) {
        val cleaned = clean(text, maxLength)
        if (cleaned != value) {
            value = cleaned
            fireChanged()
        }
    }

    override fun reset() {
        set(default)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive) {
            set(json.asString)
        }
    }

    companion object {
        @JvmStatic
        fun clean(text: String?, maxLength: Int): String {
            if (text == null) {
                return ""
            }
            val sb = StringBuilder(Math.min(text.length, maxLength))
            var i = 0
            while (i < text.length && sb.length < maxLength) {
                val c = text[i]
                if (c >= ' ' && c != '\u007f' && c != '§') {
                    sb.append(c)
                }
                i++
            }
            return sb.toString()
        }
    }
}
