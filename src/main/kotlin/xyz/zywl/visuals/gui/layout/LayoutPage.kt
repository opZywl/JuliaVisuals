/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

class LayoutPage internal constructor(
    @JvmField val key: String,
    @JvmField val title: String,
    @JvmField val parent: LayoutPage?,
    @JvmField val style: SettingStyle?,
    @JvmField val styleSwitch: BooleanSetting?,
    @JvmField val description: String?,
    @JvmField val tab: MiniSection?
) {
    internal constructor(
        key: String,
        title: String,
        parent: LayoutPage?,
        style: SettingStyle?,
        styleSwitch: BooleanSetting?,
        description: String?
    ) : this(key, title, parent, style, styleSwitch, description, null)

    @JvmField
    val groups: MutableList<LayoutGroup> = ArrayList()

    @JvmField
    internal var headerless = false

    fun isSection(): Boolean = parent == null

    fun isTab(): Boolean = tab != null

    fun tabPage(): LayoutPage? {
        var page: LayoutPage? = this
        while (page != null) {
            if (page.tab != null) return page
            page = page.parent
        }
        return null
    }

    fun path(): String? {
        val above = parent ?: return null
        val up = above.path()
        return if (up == null) title else "$up › $title"
    }

    fun settings(): List<Setting> {
        val out = ArrayList<Setting>()
        for (group in groups) {
            out.addAll(group.members())
        }
        return out
    }

    fun count(): Int = settings().size

    override fun toString(): String = if (key.isEmpty()) "(section)" else key
}
