/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.NoteSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

object SettingsMap {
    @JvmStatic
    @JvmSuppressWildcards
    @Throws(IOException::class)
    fun write(modules: List<Module>, out: File): MutableList<String> {
        val problems = ArrayList<String>()
        val body = StringBuilder()
        val table = StringBuilder()
        table.append("| Section | Before | Rows | In the page header | Kept by a control | After |\n")
        table.append("|---|---:|---:|---:|---:|---:|\n")
        var before = 0
        var rows = 0
        var header = 0
        var data = 0
        for (module in modules) {
            val layout = SectionLayouts.of(module)
            val b = module.settings.size
            val r = layout.entries.size
            val h = 1
            val d = layout.noRow.size - 1
            before += b
            rows += r
            header += h
            data += d
            if (r + h + d != b) {
                problems.add("${module.id}: $b settings before, ${r + h + d} after")
            }
            for (setting in layout.unplanned) {
                problems.add("${module.id}: ${setting.id} is not in the plan")
            }
            checkGroups(module, layout, problems)
            table.append("| ").append(module.name).append(" | ").append(b).append(" | ").append(r)
                .append(" | ").append(h).append(" | ").append(d).append(" | ").append(r + h + d).append(" |\n")
            section(module, layout, body)
        }
        table.append("| **All** | **").append(before).append("** | ").append(rows).append(" | ").append(header)
            .append(" | ").append(data).append(" | **").append(rows + header + data).append("** |\n")
        val sb = StringBuilder()
        sb.append("# Settings map\n\n")
        sb.append("How the menu shows every section's settings (since 1.25.0). Made from the menu's layout tables ")
            .append("(`gui/layout/Plans.java`) by `gradlew runDevClient -Pselftest=layout`; do not edit by hand.\n\n")
        sb.append("Every page uses the same order: **Main** (the style picker) · **Colors** · **Size & strength** · **Motion** · ")
            .append("**When it shows** · **Style options** (the selected style's own) · the section's **feature groups** · **Extras** · ")
            .append("**Advanced** (folded at first, with a count). Inside a group the most used come first, and a switch's options ")
            .append("follow it, indented (written here as `Switch (+ Option, Option)`). Big features open as their own sub-page (›).\n\n")
        sb.append("Only the menu changed: setting ids, configs, presets and codes are exactly as before, and the search finds every ")
            .append("setting (by its new name and its old one).\n\n")
        sb.append("## Counts\n\n").append(table).append('\n')
        sb.append("*Before*: the section's settings. *Rows*: settings with their own row in the menu. *In the page header*: the ")
            .append("section's on/off. *Kept by a control*: data with no row of its own (the order of the WaterMark's modules, ")
            .append("Move HUD's positions, each Ambience style's on/off on its card...).\n\n")
        sb.append(body)
        Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8).use { it.write(sb.toString()) }
        return problems
    }

    private fun checkGroups(module: Module, layout: SectionLayout, problems: MutableList<String>) {
        for (page in layout.pages) {
            val styles = LinkedHashSet<SettingStyle?>()
            for (group in page.groups) {
                for (entry in group.entries) entry.setting?.owner?.let { styles.add(it) }
            }
            if (styles.isEmpty()) styles.add(null)
            for (style in styles) {
                val count = page.groups.count { group ->
                    group.entries.any { entry ->
                        val owner = entry.setting?.owner
                        owner == null || owner === style
                    }
                }
                if (count <= 8) continue
                val detail = if (style != null) " (${style.styleName()})" else ""
                problems.add("${module.id} $page$detail: $count groups")
            }
        }
    }

    private fun section(module: Module, layout: SectionLayout, sb: StringBuilder) {
        val before = module.settings.size
        sb.append("## ").append(module.name).append("\n\n")
        sb.append("**").append(before).append(" settings before, ").append(layout.entries.size + layout.noRow.size)
            .append(" after** (").append(layout.entries.size).append(" rows, ").append(layout.noRow.size)
            .append(" without a row of their own).\n\n")
        val styleCount = module.settings.mapNotNull { it.owner }.toCollection(LinkedHashSet()).size
        if (layout.tabbed()) {
            sb.append("Tabs: ")
            for ((i, page) in layout.tabPages().withIndex()) {
                sb.append(if (i == 0) "" else " · ").append(page.title).append(" (").append(page.count()).append(')')
            }
            sb.append(".\n\n")
        }
        for (page in layout.pages) {
            if (page.style != null || layout.tabbed() && page.isSection()) continue
            val parent = page.parent
            val heading = when {
                page.isSection() -> "Section page"
                page.isTab() -> "Tab: ${page.title} (${page.count()} settings)"
                parent != null && parent.isTab() -> "Sub-page: ${page.title} (from the ${parent.title} tab)"
                else -> "Sub-page: ${page.title}"
            }
            sb.append("### ").append(heading).append("\n\n")
            if (!page.isSection() && page.description != null) sb.append(page.description).append("\n\n")
            groups(page, styleCount, sb)
        }

        val stylePages = layout.pages.filter { it.style != null }
        if (stylePages.isNotEmpty()) {
            sb.append("### Each style's page (opened from its card)\n\n")
            val byGroup = LinkedHashMap<String, MutableList<String>>()
            for (page in stylePages) {
                for (group in page.groups) {
                    byGroup.getOrPut(group.title) { ArrayList() }.add(page.title + ": " + join(group.entries))
                }
            }
            for ((name, lines) in byGroup) {
                sb.append("- **").append(name).append("**\n")
                for (line in lines) sb.append("  - ").append(line).append('\n')
            }
            sb.append('\n')
        }

        changes(module, layout, sb)
        sb.append("**Without a row of their own**\n\n")
        val why = LinkedHashMap<String, MutableList<String>>()
        for ((setting, reason) in layout.noRow) {
            why.getOrPut(reason) { ArrayList() }.add("`${setting.id}`")
        }
        for ((reason, ids) in why) sb.append("- ").append(capitalize(reason)).append(": ").append(joinShort(ids)).append('\n')
        sb.append('\n')
    }

    private fun groups(page: LayoutPage, styleCount: Int, sb: StringBuilder) {
        for ((number, group) in page.groups.withIndex()) {
            val settings = group.entries.count { it.setting != null }
            sb.append(number + 1).append(". **").append(group.title).append("**")
                .append(if (group.collapsedByDefault()) " (folded at first)" else "").append(": ")

            val own = LinkedHashMap<SettingStyle, MutableList<LayoutEntry>>()
            val knobCount = LinkedHashMap<String, Int>()
            for (entry in group.entries) {
                val setting = entry.setting ?: continue
                if (setting.owner == null || entry.depth != 0) continue
                val key = Plan.knob(setting) + "|" + setting.label
                knobCount[key] = (knobCount[key] ?: 0) + 1
            }
            val listed = LinkedHashSet<String>()
            val parts = ArrayList<String>()
            for ((i, entry) in group.entries.withIndex()) {
                if (entry.depth > 0) continue
                val link = entry.link
                if (link != null) {
                    parts.add("${link.title} › (sub-page, ${link.count()} settings)")
                    continue
                }
                val setting = entry.setting!!
                val owner = setting.owner
                val key = Plan.knob(setting) + "|" + setting.label
                val count = if (owner == null) 1 else knobCount.getValue(key)
                val common = owner != null && count > 1 && count * 2 >= styleCount &&
                    (styleCount > 6 || !owner.isMultiple())
                if (owner != null && !common) {
                    own.getOrPut(owner) { ArrayList() }.add(entry)
                    continue
                }
                if (owner != null) {
                    if (!listed.add(key)) continue
                    val detail = if (count == styleCount) " (every ${owner.kind()})" else " ($count ${owner.kinds()})"
                    parts.add(describe(group, i) + detail)
                } else {
                    parts.add(describe(group, i))
                }
            }
            var commonCount = 0
            val perStyle = LinkedHashMap<SettingStyle, Int>()
            for (entry in group.entries) {
                val setting = entry.setting ?: continue
                val owner = setting.owner
                if (owner == null) {
                    commonCount++
                } else {
                    perStyle[owner] = (perStyle[owner] ?: 0) + 1
                }
            }
            val most = perStyle.values.maxOrNull() ?: 0
            sb.append(settings).append(if (settings == 1) " setting" else " settings")
            if (commonCount + most != settings) {
                sb.append(", up to ").append(commonCount + most).append(" at a time")
            }
            sb.append('\n')
            if (parts.isNotEmpty()) sb.append("   - ").append(joinParts(parts)).append('\n')
            for ((style, entries) in own) {
                val mine = entries.map { describe(group, group.entries.indexOf(it)) }
                sb.append("   - ").append(style.styleName()).append(": ").append(joinParts(mine)).append('\n')
            }
        }
        sb.append('\n')
    }

    private fun describe(group: LayoutGroup, index: Int): String {
        val entry = group.entries[index]
        val sb = StringBuilder(name(entry.setting!!))
        val options = ArrayList<String>()
        for (i in index + 1 until group.entries.size) {
            val depth = group.entries[i].depth
            if (depth <= entry.depth) break
            if (depth == entry.depth + 1) options.add(describe(group, i))
        }
        if (options.isNotEmpty()) sb.append(" (+ ").append(join(options, ", ")).append(')')
        return sb.toString()
    }

    private fun name(setting: Setting): String {
        var label = setting.label
        if (label.isEmpty()) label = if (setting is NoteSetting) "(a tip)" else setting.id
        if (setting is ModeSetting<*> && setting.style == ModeSetting.Style.CARDS) label += " (cards)"
        return label
    }

    private fun join(entries: List<LayoutEntry>): String {
        val group = entries.firstOrNull()?.group
        val parts = ArrayList<String>()
        for ((i, entry) in entries.withIndex()) {
            if (entry.depth != 0) continue
            parts.add(if (entry.setting != null) describe(group!!, i) else entry.link!!.title + " ›")
        }
        return joinParts(parts)
    }

    private fun joinParts(parts: List<String>): String = join(parts, " · ")

    private fun join(parts: List<String>, separator: String): String = buildString {
        for (part in parts) {
            if (isNotEmpty()) append(separator)
            append(part)
        }
    }

    private fun joinShort(ids: List<String>): String =
        if (ids.size <= 8) join(ids, ", ") else join(ids.subList(0, 6), ", ") + " and " + (ids.size - 6) + " more"

    private fun capitalize(text: String): String =
        if (text.isEmpty()) text else Character.toUpperCase(text[0]) + text.substring(1)

    private fun changes(module: Module, layout: SectionLayout, sb: StringBuilder) {
        val moves = LinkedHashMap<String, LinkedHashSet<String>>()
        val toAdvanced = ArrayList<String>()
        for (setting in module.settings) {
            val entry = layout.entries[setting] ?: continue
            val group = entry.group!!
            val page = entry.page()!!
            var old = setting.group.let { if (it.isNullOrEmpty()) "(no group)" else it }
            val owner = setting.owner
            if (owner != null && old == owner.styleName()) {
                old = "Each ${owner.kind()}'s own group"
            }
            val now = (if (page.isSection() || page.style != null) "" else page.title + " › ") + group.title
            if (!old.equals(group.title, ignoreCase = true)) {
                moves.getOrPut(old) { LinkedHashSet() }.add(now)
            }
            if (group.slot == Slot.ADVANCED && !old.equals("Advanced", ignoreCase = true) && entry.depth == 0) {
                toAdvanced.add(setting.label)
            }
        }
        sb.append("**Merged and moved**\n\n")
        if (moves.isEmpty()) sb.append("- Nothing: the groups stayed as they were.\n")
        for ((old, moved) in moves) {
            sb.append("- ").append(old).append(" → ").append(join(moved.toList(), ", ")).append('\n')
        }
        sb.append('\n')
        if (toAdvanced.isNotEmpty()) {
            sb.append("**Moved to Advanced**: ").append(join(toAdvanced.distinct(), ", ")).append("\n\n")
        }
        if (layout.renamed.isNotEmpty()) {
            val names = LinkedHashSet<String>()
            for ((setting, before) in layout.renamed) names.add("“$before” → “${setting.label}”")
            sb.append("**Renamed** (the search still finds the old name): ").append(join(names.toList(), ", ")).append("\n\n")
        }
    }
}
