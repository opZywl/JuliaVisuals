/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import java.util.IdentityHashMap
import java.util.LinkedHashMap
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

class SectionLayout internal constructor(@JvmField val module: Module) {
    @JvmField val pages: MutableList<LayoutPage> = ArrayList()
    @JvmField internal val entries: MutableMap<Setting?, LayoutEntry> = IdentityHashMap()
    @JvmField val noRow: MutableMap<Setting, String> = LinkedHashMap()
    @JvmField val unplanned: MutableList<Setting> = ArrayList()
    @JvmField internal val renamed: MutableMap<Setting, String> = LinkedHashMap()

    fun sectionPage(): LayoutPage = pages[0]

    fun page(key: String?): LayoutPage? = pages.firstOrNull { it.key == key }

    fun stylePage(style: SettingStyle?): LayoutPage? {
        if (style == null) return null
        return pages.firstOrNull { it.style === style || it.tab === style }
    }

    fun tabPages(): List<LayoutPage> = pages.filter { it.tab != null }

    fun tabbed(): Boolean = pages.any { it.tab != null }

    fun firstPage(): LayoutPage = pages.firstOrNull { it.tab != null } ?: pages[0]

    fun entry(setting: Setting?): LayoutEntry? = entries[setting]

    fun allEntries(): List<LayoutEntry> {
        val out = ArrayList<LayoutEntry>()
        for (page in pages) {
            for (group in page.groups) out.addAll(group.entries)
        }
        return out
    }

    fun renamed(): MutableMap<Setting, String> = renamed
}
