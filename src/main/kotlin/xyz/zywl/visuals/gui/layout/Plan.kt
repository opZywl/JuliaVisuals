/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Setting

internal class Plan {
    @JvmField val main = PlanPage(this, "", null, null)
    @JvmField val subs: MutableList<PlanPage> = ArrayList()
    @JvmField var stylePage: PlanPage? = null
    @JvmField val labels: MutableList<Array<String?>> = ArrayList()
    @JvmField val data: MutableList<Array<String?>> = ArrayList()
    @JvmField val notSwitches: MutableList<Pattern> = ArrayList()
    @JvmField val options: MutableList<Array<String?>> = ArrayList()
    @JvmField var headerless = false
    @JvmField var sequence = 0

    fun headerless(): Plan = apply { headerless = true }

    fun notSwitch(pattern: String): Plan = apply { notSwitches.add(Pattern(pattern)) }

    fun option(optionPattern: String, switchId: String?): Plan = apply {
        options.add(arrayOf(optionPattern, switchId))
    }

    fun sub(key: String, title: String?, description: String?): PlanPage {
        val page = PlanPage(this, key, title, description)
        subs.add(page)
        return page
    }

    fun sub(key: String, title: String?, description: String?, tab: PlanPage?): PlanPage =
        sub(key, title, description).also { it.parent = tab }

    fun tab(key: String, title: String?, description: String?): PlanPage =
        sub(key, title, description).also { it.tab = true }

    fun stylePages(): PlanPage {
        val page = PlanPage(this, "style", null, null)
        stylePage = page
        return page
    }

    fun label(pattern: String, label: String?): Plan = apply { labels.add(arrayOf(pattern, label)) }

    fun data(pattern: String, reason: String?): Plan = apply { data.add(arrayOf(pattern, reason)) }

    class PlanPage(
        @JvmField val plan: Plan,
        @JvmField val key: String,
        @JvmField val title: String?,
        @JvmField val description: String?
    ) {
        @JvmField val groups: MutableList<PlanGroup> = ArrayList()
        @JvmField var tab = false
        @JvmField var parent: PlanPage? = null
        @JvmField var headerless = false

        fun headerless(): PlanPage = apply { headerless = true }

        fun main(): PlanGroup = group(Slot.MAIN, null)

        fun colors(): PlanGroup = group(Slot.COLORS, null)

        fun size(): PlanGroup = group(Slot.SIZE, null)

        fun motion(): PlanGroup = group(Slot.MOTION, null)

        fun `when`(): PlanGroup = group(Slot.WHEN, null)

        fun options(): PlanGroup = group(Slot.OPTIONS, null)

        fun feature(title: String?): PlanGroup = group(Slot.FEATURE, title)

        fun extras(): PlanGroup = group(Slot.EXTRAS, null)

        fun advanced(): PlanGroup = group(Slot.ADVANCED, null)

        private fun group(slot: Slot, title: String?): PlanGroup {
            val resolvedTitle = title ?: slot.title
            for (group in groups) {
                if (group.slot == slot && group.title!!.equals(resolvedTitle)) return group
            }
            val group = PlanGroup(this, slot, resolvedTitle)
            groups.add(group)
            return group
        }
    }

    class PlanGroup(
        @JvmField val page: PlanPage,
        @JvmField val slot: Slot,
        @JvmField val title: String?
    ) {
        @JvmField val patterns: MutableList<Pattern> = ArrayList()

        fun add(vararg specs: String): PlanGroup = apply {
            for (spec in specs) patterns.add(Pattern(spec, page.plan.sequence++, this))
        }
    }

    class Pattern(
        @JvmField val spec: String,
        @JvmField val seq: Int,
        @JvmField val target: PlanGroup?
    ) {
        constructor(spec: String) : this(spec, 0, null)

        @JvmField val kind: Kind
        @JvmField val a: String?
        @JvmField val group: String?

        init {
            var declaredGroup: String? = null
            when {
                spec.startsWith(">") -> {
                    kind = Kind.LINK
                    a = spec.substring(1)
                }
                spec == "*" -> {
                    kind = Kind.REST_OF_STYLES
                    a = null
                }
                spec == "**" -> {
                    kind = Kind.REST
                    a = null
                }
                spec == "*:color" -> {
                    kind = Kind.STYLE_COLORS
                    a = null
                }
                spec.startsWith("@") -> {
                    kind = Kind.DECLARED_GROUP
                    a = spec.substring(1)
                }
                spec.startsWith("*.") -> {
                    kind = Kind.KNOB
                    val at = spec.indexOf('@')
                    a = if (at < 0) spec.substring(2) else spec.substring(2, at)
                    declaredGroup = if (at < 0) null else spec.substring(at + 1)
                }
                spec.endsWith(".*") -> {
                    kind = Kind.PREFIX
                    a = spec.substring(0, spec.length - 1)
                }
                else -> {
                    kind = Kind.ID
                    a = spec
                }
            }
            group = declaredGroup
        }

        fun catchAll(): Boolean = kind == Kind.REST_OF_STYLES || kind == Kind.REST

        fun byId(): Boolean = kind == Kind.ID || kind == Kind.PREFIX

        fun matches(setting: Setting): Boolean = when (kind) {
            Kind.REST_OF_STYLES -> setting.owner != null
            Kind.REST -> true
            Kind.STYLE_COLORS -> setting.owner != null && setting is ColorSetting
            Kind.DECLARED_GROUP -> a == setting.group
            Kind.KNOB -> setting.owner != null && a == knob(setting) && (group == null || group == setting.group)
            Kind.PREFIX -> setting.id.startsWith(a!!)
            Kind.ID -> setting.id == a
            Kind.LINK -> false
        }

        override fun toString(): String = spec

        enum class Kind {
            LINK,
            REST_OF_STYLES,
            REST,
            STYLE_COLORS,
            DECLARED_GROUP,
            KNOB,
            PREFIX,
            ID
        }
    }

    companion object {
        @JvmStatic
        fun knob(setting: Setting): String {
            val id = setting.id
            val dot = id.indexOf('.')
            return if (dot < 0) id else id.substring(dot + 1)
        }
    }
}
