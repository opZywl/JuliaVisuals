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
import xyz.zywl.visuals.render.ColorUtil
import java.util.Collections

class ItemRulesSetting(id: String, name: String, description: String, val presets: PresetSetting) : Setting(id, name, description) {
    private val rules = ArrayList<Rule>()
    private val colorChanged = Runnable { fireChanged() }

    fun get(): List<Rule> = Collections.unmodifiableList(rules)

    fun find(item: String?): Rule? {
        if (item == null) {
            return null
        }
        return rules.firstOrNull { it.item == item }
    }

    fun add(item: String): Rule {
        val existing = find(item)
        if (existing != null) {
            return existing
        }
        val rule = Rule(item)
        rules.add(rule)
        fireChanged()
        return rule
    }

    fun remove(rule: Rule?) {
        if (rule != null && rules.remove(rule)) {
            fireChanged()
        }
    }

    fun setPreset(rule: Rule, preset: String?) {
        if (preset != rule.preset) {
            rule.preset = preset
            fireChanged()
        }
    }

    fun cyclePreset(rule: Rule, dir: Int) {
        val chips = presets.chips()
        var index = -1
        for (i in chips.indices) {
            if (chips[i].id == rule.preset) {
                index = i
            }
        }
        val next = Math.floorMod(index + 1 + dir, chips.size + 1) - 1
        setPreset(rule, if (next < 0) null else chips[next].id)
    }

    fun setColor(rule: Rule, on: Boolean, start: Int) {
        if (on && rule.color == null) {
            rule.color = newColor(start)
            fireChanged()
        } else if (!on && rule.color != null) {
            rule.color = null
            fireChanged()
        }
    }

    private fun newColor(start: Int): ColorSetting {
        val color = ColorSetting("color", "Color", "The glow color for this item.", ColorSetting.Mode.STATIC, start, ColorUtil.core(start), 1.0)
        color.addListener(colorChanged)
        return color
    }

    override fun reset() {
        if (rules.isNotEmpty()) {
            rules.clear()
            fireChanged()
        }
    }

    override fun toJson(): JsonElement {
        val array = JsonArray()
        for (rule in rules) {
            val o = JsonObject()
            o.addProperty("item", rule.item)
            rule.preset?.let { o.addProperty("preset", it) }
            rule.color?.let { o.add("color", it.toJson()) }
            array.add(o)
        }
        return array
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonArray) {
            return
        }
        rules.clear()
        for (element in json.asJsonArray) {
            try {
                if (!element.isJsonObject || !element.asJsonObject.has("item")) {
                    continue
                }
                val o = element.asJsonObject
                val item = o.get("item").asString.trim { it <= ' ' }
                if (item.isEmpty() || find(item) != null) {
                    continue
                }
                val rule = Rule(item)
                if (o.has("preset")) {
                    rule.preset = o.get("preset").asString
                }
                if (o.has("color") && o.get("color").isJsonObject) {
                    val color = newColor(-1)
                    rule.color = color
                    color.fromJson(o.get("color"))
                }
                rules.add(rule)
            } catch (ignored: RuntimeException) {
            }
        }
    }

    class Rule internal constructor(@JvmField val item: String) {
        var preset: String? = null
            internal set

        var color: ColorSetting? = null
            internal set
    }
}
