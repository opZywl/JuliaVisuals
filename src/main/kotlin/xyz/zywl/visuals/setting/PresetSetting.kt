/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Collections

abstract class PresetSetting protected constructor(id: String, name: String, description: String, private val defaultSelected: String?) : Setting(id, name, description) {
    private val user = ArrayList<Array<String>>()

    var selected: String? = defaultSelected
        private set

    abstract fun chips(): List<Chip>

    abstract fun current(): String?

    abstract fun apply(id: String?)

    abstract fun applySuggestedColor(id: String?)

    abstract fun saveCurrent(): String

    abstract fun exportCode(): String?

    abstract fun codeOf(id: String?): String?

    abstract fun importCode(code: String?): String

    protected fun select(id: String?) {
        if (id != null && id != selected) {
            selected = id
            fireChanged()
        }
    }

    fun userPresets(): List<Array<String>> = Collections.unmodifiableList(user)

    protected fun userCode(id: String?): String? {
        if (id == null || !id.startsWith(USER)) {
            return null
        }
        val presetName = id.substring(USER.length)
        return user.firstOrNull { it[0] == presetName }?.get(1)
    }

    protected fun putUser(presetName: String, code: String): String {
        val existing = user.firstOrNull { it[0] == presetName }
        if (existing != null) {
            existing[1] = code
        } else {
            user.add(arrayOf(presetName, code))
        }
        fireChanged()
        return USER + presetName
    }

    protected fun freeName(base: String): String {
        var candidate = base
        var n = 2
        while (userCode(USER + candidate) != null) {
            candidate = "$base $n"
            ++n
        }
        return candidate
    }

    fun remove(id: String?) {
        if (id == null || !id.startsWith(USER)) {
            return
        }
        val presetName = id.substring(USER.length)
        val at = user.indexOfFirst { it[0] == presetName }
        if (at < 0) {
            return
        }
        user.removeAt(at)
        if (id == selected) {
            selected = CUSTOM
        }
        fireChanged()
    }

    override fun reset() {
        select(defaultSelected)
    }

    override fun toJson(): JsonElement {
        val o = JsonObject()
        o.addProperty("selected", selected)
        val list = JsonArray()
        for (preset in user) {
            val entry = JsonObject()
            entry.addProperty("name", preset[0])
            entry.addProperty("code", preset[1])
            list.add(entry)
        }
        o.add("user", list)
        return o
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonObject) {
            return
        }
        val o = json.asJsonObject
        try {
            if (o.has("user") && o.get("user").isJsonArray) {
                user.clear()
                for (element in o.getAsJsonArray("user")) {
                    if (!element.isJsonObject) {
                        continue
                    }
                    val entry = element.asJsonObject
                    if (!entry.has("name") || !entry.has("code")) {
                        continue
                    }
                    val presetName = entry.get("name").asString.trim { it <= ' ' }
                    val code = entry.get("code").asString.trim { it <= ' ' }
                    if (presetName.isEmpty() || code.isEmpty() || userCode(USER + presetName) != null) {
                        continue
                    }
                    user.add(arrayOf(presetName, code))
                }
            }
            if (o.has("selected")) {
                selected = o.get("selected").asString
            }
        } catch (ignored: RuntimeException) {
        }
    }

    class Chip(
        @JvmField val id: String,
        @JvmField val name: String,
        @JvmField val description: String?,
        @JvmField val colorA: Int,
        @JvmField val colorB: Int,
        @JvmField val mode: ColorSetting.Mode?,
        @JvmField val removable: Boolean
    )

    companion object {
        const val CUSTOM = "custom"
        const val USER = "user:"
    }
}
