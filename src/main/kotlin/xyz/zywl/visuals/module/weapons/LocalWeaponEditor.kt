/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.setting.SettingStyle

/** Menu-only model selection and first-person preview editor lifetime. */
internal class LocalWeaponEditor(private val library: WeaponLibrary) {
    private var selectedId = "vanilla"
    private var editingEnabled = false
    private var lastEditorSeen = 0L

    fun select(id: String?) {
        if (id != null && library.get(id) != null) selectedId = id
    }

    fun selected(): String = selectedId

    fun selectedDef(): WeaponDef = library.get(selectedId) ?: library.vanilla()

    fun owner(id: String, name: String): SettingStyle = object : SettingStyle {
        override fun styleName() = name

        override fun isShown(): Boolean = id == settingsId()

        override fun isActive(): Boolean = isShown()

        override fun isMultiple() = false

        override fun show() {
            val wanted = if (id == "imported") library.imported().firstOrNull()?.id ?: selectedId else id
            select(wanted)
        }

        override fun kind() = "weapon"

        override fun kinds() = "weapons"

        override fun searchGroup(group: String?): String = if (group == null) name else "$name \u203a $group"

        override fun foundElsewhereByNameOnly() = true
    }

    private fun settingsId(): String =
        if (library.get(selectedId)?.isImported() == true) "imported" else selectedId

    fun cardWeapons(): List<WeaponDef> = ArrayList<WeaponDef>().apply {
        add(library.vanilla())
        addAll(bundledWeapons())
    }

    fun bundledWeapons(): List<WeaponDef> = library.all().filterNot { it.isVanilla() || it.isImported() }

    fun countIn(category: WeaponDef.Category?): Int = library.all().count { it.category == category }

    fun editing(now: Long): Boolean = editingEnabled && now - lastEditorSeen < EDITOR_WINDOW_NANOS

    fun setEditing(on: Boolean, now: Long) {
        editingEnabled = on
        lastEditorSeen = now
    }

    fun editorShown(now: Long) {
        if (editingEnabled && now - lastEditorSeen > EDITOR_WINDOW_NANOS) editingEnabled = false
        lastEditorSeen = now
    }

    private companion object {
        const val EDITOR_WINDOW_NANOS = 500000000L
    }
}
