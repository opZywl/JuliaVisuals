/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import java.util.Collections
import net.minecraft.item.ItemStack
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

class WeaponRulesSetting internal constructor(private val module: WeaponsModule) : Setting(
    "rules", "Replaces", "Which held items turn into which weapon: the first rule that matches wins; drag to reorder."
), HasWidget {
    private val rules = ArrayList<WeaponRule>().apply { add(defaultRule()) }
    private var selected = 0
    private var version = 0

    override fun createWidget(): Widget = WeaponRulesWidget(module, this)

    fun get(): List<WeaponRule> = Collections.unmodifiableList(rules)

    fun version(): Int = version

    fun match(stack: ItemStack?): WeaponRule? {
        if (stack == null) return null
        val bow = WeaponRule.isBow(stack)
        for (rule in rules) {
            if (!rule.matches(stack) || (!bow && module.isBowWeapon(rule.weapon))) continue
            return rule
        }
        return null
    }

    fun selected(): Int = Math.max(0, Math.min(selected, rules.size - 1))

    fun selectedRule(): WeaponRule? = if (rules.isEmpty()) null else rules[selected()]

    fun select(index: Int) {
        selected = Math.max(0, Math.min(index, rules.size - 1))
    }

    fun add(r: WeaponRule) {
        rules.add(r)
        selected = rules.size - 1
        changed()
    }

    fun remove(index: Int) {
        if (index in rules.indices) {
            rules.removeAt(index)
            selected = Math.max(0, Math.min(selected, rules.size - 1))
            changed()
        }
    }

    fun move(from: Int, to: Int) {
        if (from !in rules.indices || to !in rules.indices || from == to) return
        rules.add(to, rules.removeAt(from))
        if (selected == from) selected = to
        changed()
    }

    fun setWeapon(r: WeaponRule, weapon: String) {
        if (weapon != r.weapon) {
            r.weapon = weapon
            changed()
        }
    }

    fun setFinish(r: WeaponRule, finish: String?) {
        if (finish != r.finish) {
            r.finish = finish
            changed()
        }
    }

    fun setStyle(r: WeaponRule, style: String?) {
        if (style != r.style) {
            r.style = style
            changed()
        }
    }

    fun setText(r: WeaponRule, text: String) {
        if (text != r.text) {
            r.text = text
            changed()
        }
    }

    fun setGroup(r: WeaponRule, g: WeaponRule.Group?): Boolean {
        r.kind = WeaponRule.Kind.GROUP
        r.group = g
        val dropped = dropBow(r)
        changed()
        return dropped
    }

    fun setItem(r: WeaponRule, item: String?, damage: Int): Boolean {
        r.kind = WeaponRule.Kind.ITEM
        r.item = item
        r.damage = damage
        val dropped = dropBow(r)
        changed()
        return dropped
    }

    private fun dropBow(r: WeaponRule): Boolean {
        if (r.takesBows() || !module.isBowWeapon(r.weapon)) return false
        r.weapon = "vanilla"
        return true
    }

    fun setName(r: WeaponRule, text: String?) {
        r.kind = WeaponRule.Kind.NAME
        r.text = text
        changed()
    }

    private fun changed() {
        ++version
        fireChanged()
    }

    override fun showInMenu(): Boolean = true

    override fun reset() {
        rules.clear()
        rules.add(defaultRule())
        selected = 0
        changed()
    }

    override fun toJson(): JsonElement {
        val array = JsonArray()
        for (rule in rules) array.add(rule.toJson())
        return array
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonArray) return
        val read = ArrayList<WeaponRule>()
        for (element in json.asJsonArray) {
            try {
                val rule = WeaponRule.fromJson(element) ?: continue
                read.add(rule)
            } catch (_: RuntimeException) {
            }
        }
        rules.clear()
        rules.addAll(read)
        selected = 0
        changed()
    }

    private companion object {
        fun defaultRule(): WeaponRule = WeaponRule.group(WeaponRule.Group.SWORDS, "vanilla")
    }
}
