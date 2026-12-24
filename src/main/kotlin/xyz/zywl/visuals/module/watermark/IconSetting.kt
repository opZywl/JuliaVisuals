/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.util.EnumMap
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Choices
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting

internal class IconSetting(
    id: String,
    name: String,
    description: String,
    private val defaultIcon: IslandIcons.Icon?,
    vararg choices: IslandIcons.Icon
) : Setting(id, name, description), HasWidget, Choices {
    private val allowed = choices
    private val tips = EnumMap<IslandIcons.Icon, String?>(IslandIcons.Icon::class.java)
    private var value = defaultIcon

    @JvmName("tip")
    internal fun tip(icon: IslandIcons.Icon, text: String?): IconSetting {
        tips[icon] = text
        return this
    }

    @JvmName("get")
    internal fun get(): IslandIcons.Icon? = value

    @JvmName("set")
    internal fun set(icon: IslandIcons.Icon?) {
        if (icon != value && (icon == null || allowed.contains(icon))) {
            value = icon
            fireChanged()
        }
    }

    @JvmName("icons")
    internal fun icons(): Array<out IslandIcons.Icon> = allowed

    override fun choices(): List<Array<String>> {
        val out = ArrayList<Array<String>>()
        out.add(arrayOf("NONE", "No icon"))
        for (icon in allowed) out.add(arrayOf(icon.name, ModeSetting.displayName(icon)))
        return out
    }

    @JvmName("describe")
    internal fun describe(icon: IslandIcons.Icon?): String {
        if (icon == null) return "No icon"
        return tips[icon] ?: ModeSetting.displayName(icon)
    }

    override fun createWidget(): Widget = IconPickerWidget(this)

    override fun reset() {
        set(defaultIcon)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value?.name ?: "NONE")

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonPrimitive) return
        val encoded = json.asString
        if ("NONE".equals(encoded, ignoreCase = true)) {
            set(null)
            return
        }
        for (icon in allowed) {
            if (icon.name.equals(encoded, ignoreCase = true)) {
                set(icon)
                return
            }
        }
    }
}
