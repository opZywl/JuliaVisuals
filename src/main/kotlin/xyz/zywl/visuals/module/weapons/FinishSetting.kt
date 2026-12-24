/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.Collections
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Choices
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting

class FinishSetting internal constructor(
    id: String,
    name: String,
    description: String,
    finishes: List<String?>,
    start: String?
) : Setting(id, name, description), HasWidget, Choices {
    private val options: List<WeaponOptions.Finish>
    private val defaultValue: WeaponOptions.Finish
    private var value: WeaponOptions.Finish

    init {
        val list = ArrayList<WeaponOptions.Finish>()
        for (s in finishes) {
            val finish = WeaponOptions.Finish.of(s)
            if (finish == null || finish === WeaponOptions.Finish.CUSTOM || list.contains(finish)) continue
            list.add(finish)
        }
        if (list.isEmpty()) list.add(WeaponOptions.Finish.STEEL_POLISHED)
        list.add(WeaponOptions.Finish.CUSTOM)
        options = Collections.unmodifiableList(list)
        val initial = WeaponOptions.Finish.of(start)
        defaultValue = if (initial != null && list.contains(initial)) initial else list[0]
        value = defaultValue
    }

    fun options(): List<WeaponOptions.Finish> = options

    override fun choices(): List<Array<String>> {
        val out = ArrayList<Array<String>>()
        for (finish in options) {
            out.add(arrayOf(finish.name, ModeSetting.displayName(finish)))
        }
        return out
    }

    fun get(): WeaponOptions.Finish = value

    fun getDefault(): WeaponOptions.Finish = defaultValue

    fun set(finish: WeaponOptions.Finish?) {
        if (finish != null && finish !== value && options.contains(finish)) {
            value = finish
            fireChanged()
        }
    }

    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = FinishWidget(this)

    override fun reset() {
        set(defaultValue)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value.name)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive) set(WeaponOptions.Finish.of(json.asString))
    }
}
