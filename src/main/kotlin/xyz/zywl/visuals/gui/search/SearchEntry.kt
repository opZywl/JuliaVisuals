/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

class SearchEntry(
    @JvmField val kind: Kind?,
    @JvmField val row: Setting?,
    @JvmField val key: Any?,
    label: String?,
    @JvmField val group: String?,
    description: String?,
    @JvmField val owner: SettingStyle?,
    @JvmField val order: Int,
    choices: Array<out String?>?,
    keywords: Array<out String?>?
) {
    @JvmField val label = label.orEmpty()
    @JvmField val description = description.orEmpty()
    @JvmField val choices = choices ?: emptyArray()
    @JvmField val keywords = keywords ?: emptyArray()
    @JvmField val fLabel = SearchText.fold(this.label)
    @JvmField val fGroup = SearchText.fold(group)
    @JvmField val fDesc = SearchText.fold(this.description)
    @JvmField val fChoices = Array(this.choices.size) { SearchText.fold(this.choices[it]) }
    @JvmField val fKeywords = Array(this.keywords.size) { SearchText.fold(this.keywords[it]) }

    fun path(): String = if (group.isNullOrEmpty()) label else "$group \u203a $label"

    override fun toString(): String = "$kind ${path()}"

    enum class Kind {
        SETTING,
        CARD,
        ITEM,
        OPTION,
        BLOCK
    }
}
