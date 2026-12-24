/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import java.util.IdentityHashMap
import java.util.LinkedHashMap
import java.util.function.Predicate
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

object SectionLayouts {
    private val layouts = IdentityHashMap<Module, SectionLayout>()
    private val entries = IdentityHashMap<Setting?, LayoutEntry>()

    @JvmStatic
    fun of(module: Module): SectionLayout {
        layouts[module]?.let { return it }
        val started = System.nanoTime()
        val layout = build(module)
        layouts[module] = layout
        entries.putAll(layout.entries)
        if (layout.unplanned.isNotEmpty()) {
            Core.LOG.warn(
                "Menu layout of {}: {} settings are not in its plan (shown under Advanced)",
                module.id, layout.unplanned.size
            )
        }
        Core.LOG.debug("Menu layout of {} made in {} ms", module.id, (System.nanoTime() - started) / 1000000L)
        return layout
    }

    @JvmStatic
    fun fresh(module: Module): SectionLayout = build(module)

    @JvmStatic
    fun entryOf(setting: Setting?): LayoutEntry? = entries[setting]

    @JvmStatic
    fun groupOf(setting: Setting?): String? = entries[setting]?.let { it.group!!.path() }

    @JvmStatic
    fun build(module: Module): SectionLayout {
        val plan = Plans.of(module.id) ?: declaredPlan(module)
        val layout = SectionLayout(module)
        val all = module.settings.filter { it !== module.enabledSetting }
        val eligible = IdentityHashMap<Setting, Boolean>()
        val byId = ArrayList<Plan.Pattern>()
        collectById(plan.main, byId)
        for (sub in plan.subs) collectById(sub, byId)
        for (setting in all) {
            if (setting.showInMenu() || byId.any { it.matches(setting) }) eligible[setting] = true
        }

        val found = Dependencies.find(all, Predicate { setting -> plan.notSwitches.any { it.matches(setting) } })
        for (option in plan.options) {
            val pattern = Plan.Pattern(option[0]!!)
            val switch = all.lastOrNull { it.id == option[1] } ?: continue
            for (setting in all) {
                if (setting !== switch && pattern.matches(setting)) found[setting] = switch
            }
        }
        val parentOf = IdentityHashMap<Setting, Setting>()
        val childrenOf = IdentityHashMap<Setting, MutableList<Setting>>()
        for (setting in all) {
            val parent = found[setting] ?: continue
            if (!eligible.containsKey(setting) || !eligible.containsKey(parent) ||
                plan.stylePage != null && setting.owner != null && parent.owner == null
            ) continue
            parentOf[setting] = parent
            childrenOf.getOrPut(parent) { ArrayList() }.add(setting)
        }

        val section = LayoutPage("", module.name, null, null, null, module.description)
        section.headerless = plan.headerless
        layout.pages.add(section)
        val rules = ArrayList<Rule>()
        val byKey = LinkedHashMap<String, LayoutPage>()
        addGroups(plan.main, section, null, false, rules)
        for (planPage in plan.subs) {
            val tab = if (planPage.tab) module.tabs?.byId(planPage.key) else null
            if (planPage.tab && tab == null) {
                Core.LOG.warn("Menu layout of {}: no mini section '{}' for its tab", module.id, planPage.key)
            }
            val parent = planPage.parent?.let { byKey[it.key] } ?: section
            val page = LayoutPage(planPage.key, planPage.title!!, parent, null, null, planPage.description, tab)
            page.headerless = planPage.headerless
            layout.pages.add(page)
            byKey[planPage.key] = page
            val tabPage = page.tabPage()
            addGroups(planPage, page, tabPage?.tab, tabPage != null, rules)
        }
        val stylePlan = plan.stylePage
        if (stylePlan != null) {
            for (style in styles(all)) {
                val page = LayoutPage(
                    "style:" + style.styleName(), style.styleName(), section, style, styleSwitch(all, style), null
                )
                layout.pages.add(page)
                addGroups(stylePlan, page, style, true, rules)
            }
        }

        val sortedRules = ArrayList(rules)
        sortedRules.sortWith { a, b ->
            if (a.pattern.catchAll() != b.pattern.catchAll()) {
                if (a.pattern.catchAll()) 1 else -1
            } else {
                a.pattern.seq - b.pattern.seq
            }
        }
        val placed = IdentityHashMap<Setting, Boolean>()
        for (rule in sortedRules) {
            if (rule.pattern.kind == Plan.Pattern.Kind.LINK) continue
            for (setting in all) {
                if (placed.containsKey(setting) || !eligible.containsKey(setting) ||
                    parentOf.containsKey(setting) || !setting.showInMenu() && !rule.pattern.byId() ||
                    (if (rule.styleScoped) setting.owner !== rule.style else stylePlan != null && setting.owner != null)
                ) continue
                if (!rule.pattern.matches(setting)) continue
                rule.matched.add(setting)
                placed[setting] = true
            }
        }
        for (setting in all) {
            if (!eligible.containsKey(setting) || parentOf.containsKey(setting) || placed.containsKey(setting)) continue
            layout.unplanned.add(setting)
            placed[setting] = true
        }
        for (page in layout.pages) {
            for (group in page.groups) {
                for (rule in rules) {
                    if (rule.group !== group) continue
                    if (rule.pattern.kind == Plan.Pattern.Kind.LINK) {
                        val key = rule.pattern.a ?: continue
                        val target = byKey[key] ?: continue
                        add(group, LayoutEntry(null, target, 0, null))
                        continue
                    }
                    for (setting in rule.matched) addTree(layout, group, setting, 0, null, childrenOf)
                }
            }
        }
        for (setting in layout.unplanned) {
            var page = section
            for (candidate in layout.pages) {
                if (candidate.tab != null && candidate.tab === setting.owner) page = candidate
            }
            addTree(layout, advancedOf(page), setting, 0, null, childrenOf)
        }

        pruneEmpty(layout)
        settingsWithoutRows(module, layout, plan, all)
        return layout
    }

    private fun pruneEmpty(layout: SectionLayout) {
        var changed: Boolean
        do {
            changed = false
            for (page in layout.pages) {
                for (i in page.groups.indices.reversed()) {
                    val group = page.groups[i]
                    for (entryIndex in group.entries.indices.reversed()) {
                        val link = group.entries[entryIndex].link
                        if (link == null || link.groups.isNotEmpty()) continue
                        group.entries.removeAt(entryIndex)
                        changed = true
                    }
                    if (group.entries.isNotEmpty()) continue
                    page.groups.removeAt(i)
                    changed = true
                }
            }
            for (i in layout.pages.lastIndex downTo 1) {
                if (layout.pages[i].groups.isNotEmpty()) continue
                layout.pages.removeAt(i)
                changed = true
            }
        } while (changed)
    }

    private fun settingsWithoutRows(module: Module, layout: SectionLayout, plan: Plan, all: List<Setting>) {
        for (setting in all) {
            val label = plan.labels.firstOrNull { Plan.Pattern(it[0]!!).matches(setting) } ?: continue
            val title = label[1]!!
            if (title != setting.name) layout.renamed[setting] = setting.name
            setting.label = title
        }
        layout.noRow[module.enabledSetting] = "the section's on/off switch, in the page's header"
        for (setting in all) {
            if (layout.entries.containsKey(setting)) continue
            val reason = plan.data.firstOrNull { Plan.Pattern(it[0]!!).matches(setting) }?.get(1)
            layout.noRow[setting] = reason ?: "kept by the section's own controls"
        }
    }

    private fun collectById(page: Plan.PlanPage, out: MutableList<Plan.Pattern>) {
        for (group in page.groups) {
            for (pattern in group.patterns) {
                if (pattern.byId()) out.add(pattern)
            }
        }
    }

    private fun addGroups(
        planPage: Plan.PlanPage, page: LayoutPage, style: SettingStyle?, styleScoped: Boolean, rules: MutableList<Rule>,
    ) {
        for (planGroup in planPage.groups) {
            val group = LayoutGroup(planGroup.slot, planGroup.title!!)
            group.page = page
            page.groups.add(group)
            for (pattern in planGroup.patterns) rules.add(Rule(pattern, group, style, styleScoped))
        }
    }

    private fun advancedOf(page: LayoutPage): LayoutGroup =
        page.groups.firstOrNull { it.slot == Slot.ADVANCED }
            ?: LayoutGroup(Slot.ADVANCED, Slot.ADVANCED.title!!).also {
                it.page = page
                page.groups.add(it)
            }

    private fun add(group: LayoutGroup, entry: LayoutEntry) {
        entry.group = group
        group.entries.add(entry)
    }

    private fun addTree(
        layout: SectionLayout, group: LayoutGroup, setting: Setting, depth: Int, parent: Setting?,
        childrenOf: Map<Setting, List<Setting>>,
    ) {
        if (layout.entries.containsKey(setting)) return
        val entry = LayoutEntry(setting, null, depth, parent)
        add(group, entry)
        layout.entries[setting] = entry
        for (child in childrenOf[setting].orEmpty()) {
            addTree(layout, group, child, minOf(depth + 1, 2), setting, childrenOf)
        }
    }

    private fun styles(all: List<Setting>): List<SettingStyle> {
        val out = ArrayList<SettingStyle>()
        for (setting in all) {
            val owner = setting.owner ?: continue
            if (!out.contains(owner)) out.add(owner)
        }
        return out
    }

    private fun styleSwitch(all: List<Setting>, style: SettingStyle): BooleanSetting? {
        val setting = all.firstOrNull { it.owner === style } ?: return null
        val dot = setting.id.indexOf('.')
        if (dot <= 0) return null
        val id = setting.id.substring(0, dot) + ".on"
        return all.firstOrNull { it.id == id && it is BooleanSetting } as? BooleanSetting
    }

    private fun declaredPlan(module: Module): Plan {
        val plan = Plan()
        val main = plan.main.main()
        val groups = ArrayList<String>()
        for (setting in module.settings) {
            val group = setting.group ?: continue
            if (!groups.contains(group)) groups.add(group)
        }
        for (group in groups) plan.main.feature(group).add("@$group")
        main.add("**")
        return plan
    }

    private class Rule(
        val pattern: Plan.Pattern, val group: LayoutGroup, val style: SettingStyle?, val styleScoped: Boolean,
    ) {
        val matched = ArrayList<Setting>()
    }
}
