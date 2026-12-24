/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.Collections
import java.util.Locale

open class StringListSetting(id: String, name: String, description: String, vararg defaults: String) : Setting(id, name, description) {
    val defaults: List<String> = Collections.unmodifiableList(ArrayList(defaults.asList()))
    private val values = ArrayList<String>(this.defaults)
    private var version = 0

    fun get(): List<String> = Collections.unmodifiableList(values)

    fun contains(value: String?): Boolean = indexOf(value) >= 0

    fun indexOf(value: String?): Int {
        for (i in values.indices) {
            if (values[i].equals(value, ignoreCase = true)) {
                return i
            }
        }
        return -1
    }

    fun add(value: String?) {
        if (value == null) {
            return
        }
        val trimmed = value.javaTrim()
        if (trimmed.isNotEmpty() && !contains(trimmed)) {
            values.add(trimmed)
            changed()
        }
    }

    fun remove(value: String?) {
        val i = indexOf(value)
        if (i >= 0) {
            values.removeAt(i)
            changed()
        }
    }

    fun set(list: List<String?>) {
        val clean = ArrayList<String>()
        for (entry in list) {
            if (entry == null) {
                continue
            }
            val trimmed = entry.javaTrim()
            if (trimmed.isEmpty() || clean.any { it.equals(trimmed, ignoreCase = true) }) {
                continue
            }
            clean.add(trimmed)
        }
        if (clean != values) {
            values.clear()
            values.addAll(clean)
            changed()
        }
    }

    fun move(from: Int, to: Int) {
        if (from < 0 || from >= values.size || to < 0 || to >= values.size || from == to) {
            return
        }
        values.add(to, values.removeAt(from))
        changed()
    }

    fun version(): Int = version

    private fun changed() {
        ++version
        fireChanged()
    }

    override fun showInMenu(): Boolean = false

    override fun reset() {
        set(defaults)
    }

    override fun toJson(): JsonElement {
        val array = JsonArray()
        for (value in values) {
            array.add(JsonPrimitive(value))
        }
        return array
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonArray) {
            return
        }
        val list = ArrayList<String?>()
        for (element in json.asJsonArray) {
            if (element.isJsonPrimitive) {
                list.add(element.asString)
            }
        }
        set(list)
    }

    companion object {
        @JvmStatic
        fun appKey(name: String): String {
            val key = name.javaTrim().lowercase(Locale.ROOT)
            return if (key.endsWith(".exe")) key.substring(0, key.length - 4) else key
        }
    }
}

private fun String.javaTrim(): String = trim { it <= ' ' }
