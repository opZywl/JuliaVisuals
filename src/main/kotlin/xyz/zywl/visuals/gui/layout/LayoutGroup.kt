/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.setting.Setting

class LayoutGroup internal constructor(
    @JvmField val slot: Slot,
    @JvmField val title: String
) {
    @JvmField
    val entries: MutableList<LayoutEntry> = ArrayList()

    @JvmField
    internal var page: LayoutPage? = null

    fun page(): LayoutPage? = page

    fun collapsedByDefault(): Boolean = slot == Slot.ADVANCED

    fun showsCount(): Boolean = slot == Slot.ADVANCED

    fun path(): String {
        val current = page!!
        val up = current.path() ?: return title
        return if (slot == Slot.MAIN || current.groups.size == 1) up else "$up › $title"
    }

    fun hasHeader(): Boolean {
        val current = page!!
        return !current.headerless && (current.isSection() || current.groups.size > 1)
    }

    fun foldKey(moduleId: String?): String {
        val key = page!!.key
        return "$moduleId:${if (key.isEmpty()) "" else "$key:"}$title"
    }

    fun members(): List<Setting> {
        val out = ArrayList<Setting>()
        for (entry in entries) {
            val setting = entry.setting
            if (setting != null) {
                out.add(setting)
            } else {
                out.addAll(entry.link!!.settings())
            }
        }
        return out
    }

    override fun toString(): String = "$title$entries"
}
