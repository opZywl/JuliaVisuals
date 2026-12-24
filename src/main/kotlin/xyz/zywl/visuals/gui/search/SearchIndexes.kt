/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.EnumSetSetting
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ItemListSetting
import xyz.zywl.visuals.setting.ItemRulesSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

object SearchIndexes {
    private val modules = HashMap<Module, Built>()

    @JvmStatic
    fun isBuilt(module: Module): Boolean = modules[module]?.index != null

    @JvmStatic
    fun of(module: Module): SearchIndex {
        val built = modules.getOrPut(module) { collectLists(module) }
        var version = 17
        for (list in built.lists.values) version = version * 31 + list.searchVersion()

        val cached = built.index
        if (cached != null && cached.version == version) return cached

        val index = build(module, built.lists)
        built.index = index
        index.version = version
        return index
    }

    private fun collectLists(module: Module): Built = Built().apply {
        for (setting in module.settings) {
            if (setting === module.enabledSetting || !setting.showInMenu()) continue
            if (setting !is HasWidget && setting !is ItemListSetting && setting !is ItemRulesSetting) continue
            val widget = ZywlScreen.createWidget(module, setting)
            if (widget is SearchList) lists[setting] = widget
        }
    }

    private fun build(module: Module, lists: Map<Setting, SearchList>): SearchIndex {
        val index = SearchIndex(module.id, module.name)
        for (entry in SectionLayouts.of(module).allEntries()) {
            val setting = entry.setting ?: continue
            if (!setting.isSearched) continue

            val owner = setting.owner
            val shown = checkNotNull(entry.group()).path()
            val group = if (owner != null) owner.searchGroup(shown) else shown
            val cards = (setting as? ModeSetting<*>)?.takeIf { it.style == ModeSetting.Style.CARDS }
            index.add(
                SearchEntry.Kind.SETTING, setting, null, setting.label, group, setting.description, owner,
                if (cards == null) choices(setting) else null, keywords(setting)
            )

            if (cards != null) {
                val path = join(group, setting.label)
                for (value in cards.values) {
                    index.add(
                        SearchEntry.Kind.CARD, setting, value, ModeSetting.displayName(value), path,
                        ModeSetting.description(value), owner, null, cardWords(value)
                    )
                }
            }

            val list = lists[setting] ?: continue
            addListEntries(index, list, setting, join(group, setting.label), owner)
        }
        return index
    }

    private fun addListEntries(index: SearchIndex, list: SearchList, setting: Setting, path: String, owner: SettingStyle?) {
        val names = HashMap<Any?, String?>()
        list.searchItems(object : SearchList.Items {
            override fun item(key: Any?, name: String?, description: String?, vararg keywords: String?) {
                names[key] = name
                index.add(SearchEntry.Kind.ITEM, setting, key, name, path, description, owner, null, keywords)
            }

            override fun option(itemKey: Any?, option: Setting) {
                val item = names[itemKey]
                index.add(
                    SearchEntry.Kind.OPTION, setting, option, option.label,
                    if (item == null) path else "$path \u203a $item", option.description, owner,
                    choices(option), keywords(option)
                )
            }
        })
    }

    private fun cardWords(value: Enum<*>): Array<String>? {
        if (value !is Displayable) return null
        val tag = value.tag()
        val words = value.keywords()
        if (words.isNullOrEmpty()) return tag?.let { arrayOf(it) }
        return if (tag == null) words.copyOf() else words + tag
    }

    private fun keywords(setting: Setting): Array<String> {
        val keywords = setting.keywords
        return if (setting.label == setting.name || setting.name.isEmpty()) keywords else keywords + setting.name
    }

    private fun join(group: String?, name: String): String =
        if (group.isNullOrEmpty() || group.equals(name, ignoreCase = true)) name else "$group \u203a $name"

    @JvmStatic
    fun choices(setting: Setting): Array<String>? = when (setting) {
        is ModeSetting<*> -> Array(setting.values.size) { ModeSetting.displayName(setting.values[it]) }
        is EnumSetSetting<*> -> {
            val values = setting.values()
            Array(values.size) { ModeSetting.displayName(values[it]) }
        }
        is ColorSetting -> {
            val modes = ColorSetting.Mode.values()
            Array(modes.size) { modes[it].displayName() }
        }
        else -> null
    }

    private class Built {
        var index: SearchIndex? = null
        val lists = LinkedHashMap<Setting, SearchList>()
    }
}
