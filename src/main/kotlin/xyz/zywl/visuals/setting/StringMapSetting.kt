/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Collections

class StringMapSetting(id: String) : Setting(id, id, "") {
    private val values = LinkedHashMap<String, String?>()

    fun get(key: String): String? = values[key]

    fun put(key: String, value: String?) {
        val old = values.put(key, value)
        if (old == null || old != value) {
            fireChanged()
        }
    }

    fun remove(key: String) {
        if (values.remove(key) != null) {
            fireChanged()
        }
    }

    fun asMap(): Map<String, String?> = Collections.unmodifiableMap(values)

    override fun showInMenu(): Boolean = false

    override fun reset() {
        if (values.isNotEmpty()) {
            values.clear()
            fireChanged()
        }
    }

    override fun toJson(): JsonElement {
        val o = JsonObject()
        for ((key, value) in values) {
            o.addProperty(key, value)
        }
        return o
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonObject) {
            return
        }
        values.clear()
        for ((key, value) in json.asJsonObject.entrySet()) {
            if (value.isJsonPrimitive) {
                values[key] = value.asString
            }
        }
    }
}
