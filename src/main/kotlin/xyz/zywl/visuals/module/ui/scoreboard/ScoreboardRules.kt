/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.scoreboard

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.Locale
import java.util.regex.Pattern
import net.minecraft.client.Minecraft
import net.minecraft.util.EnumChatFormatting
import xyz.zywl.visuals.setting.Setting

class ScoreboardRules(id: String) : Setting(id, "Hidden Lines", "The scoreboard lines you hid.") {
    private val rules = LinkedHashMap<String?, LinkedHashSet<String?>>()

    fun hidden(scope: String?, normalized: String?): Boolean =
        rules[ALL]?.contains(normalized) == true || rules[scope]?.contains(normalized) == true

    fun set(scope: String?, normalized: String?, hide: Boolean) {
        if (hide) {
            val s = rules.getOrPut(scope) { LinkedHashSet() }
            if (s.add(normalized)) fireChanged()
        } else {
            var changed = false
            for (set in rules.values) changed = changed or set.remove(normalized)
            if (changed) fireChanged()
        }
    }

    fun count(scope: String?): Int =
        (rules[ALL]?.size ?: 0) + (if (scope == ALL) 0 else rules[scope]?.size ?: 0)

    override fun showInMenu(): Boolean = false

    override fun reset() {
        if (rules.isNotEmpty()) {
            rules.clear()
            fireChanged()
        }
    }

    override fun toJson(): JsonElement {
        val o = JsonObject()
        for ((key, values) in rules) {
            if (values.isEmpty()) continue
            val a = JsonArray()
            for (s in values) a.add(JsonPrimitive(s))
            o.add(key, a)
        }
        return o
    }

    override fun fromJson(json: JsonElement?) {
        rules.clear()
        if (json == null || !json.isJsonObject) return
        for ((key, value) in json.asJsonObject.entrySet()) {
            if (!value.isJsonArray) continue
            val s = LinkedHashSet<String?>()
            for (v in value.asJsonArray) {
                if (v.isJsonPrimitive) s.add(v.asString)
            }
            if (s.isNotEmpty()) rules[key] = s
        }
    }

    companion object {
        const val ALL = "*"
        private val NUMBERS = Pattern.compile("[0-9]+")
        private val SPACES = Pattern.compile("\\s+")
        private val ADDRESS = Pattern.compile("(?i)^[^a-z0-9]*([a-z0-9-]+\\.)+(net|com|org|gg|io|me|co|eu|us|uk|de|fr|pl|ru|br|nl|es|it|xyz|club|tv|cc|pro|fun|world|network|games?|live|land|host|mc|online|cloud|biz|info|to)[^a-z0-9]*$")

        @JvmStatic
        fun normalize(text: String?): String {
            val plain = EnumChatFormatting.getTextWithoutFormattingCodes(text ?: "") ?: ""
            val digits = NUMBERS.matcher(plain).replaceAll("#")
            return SPACES.matcher(digits).replaceAll(" ").trim { it <= ' ' }
        }

        @JvmStatic
        fun isAddress(normalized: String): Boolean =
            normalized.length in 4..48 && ADDRESS.matcher(normalized).matches()

        @JvmStatic
        fun scope(title: String?): String {
            val mc = Minecraft.getMinecraft()
            val server = mc.currentServerData
            var host = server?.serverIP?.lowercase(Locale.ROOT)?.trim { it <= ' ' } ?: "singleplayer"
            val colon = host.lastIndexOf(':')
            if (colon > 0 && host.indexOf(':') == colon) host = host.substring(0, colon)
            return host + "|" + normalize(title).uppercase(Locale.ROOT)
        }
    }
}
