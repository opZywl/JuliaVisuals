/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Choices
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

class WeaponChoiceSetting internal constructor(
    id: String,
    name: String,
    description: String,
    private val defaultValue: String?
) : Setting(id, name, description), HasWidget, Choices {
    private var value = defaultValue
    @JvmField var module: WeaponsModule? = null
    @JvmField var def: WeaponDef? = null

    fun get(): String? = value

    fun set(v: String?) {
        if (v != null && v != value) {
            value = v
            fireChanged()
        }
    }

    override fun choices(): List<Array<String>> {
        val out = ArrayList<Array<String>>()
        out.add(arrayOf(SAME, "Same as the right hand"))
        val currentModule = module
        if (currentModule != null) {
            for (d in currentModule.cardWeapons()) {
                if (d.twoHanded) continue
                out.add(arrayOf(d.id, d.name))
            }
        }
        return out
    }

    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = WeaponChoiceWidget(module, this, def)

    override fun reset() {
        set(defaultValue)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive) set(json.asString)
    }

    companion object {
        const val SAME = "same"
    }
}
