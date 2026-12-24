/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.lwjgl.input.Keyboard
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.gui.MenuIcons
import xyz.zywl.visuals.gui.MenuPrefs
import xyz.zywl.visuals.gui.SectionCategories
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.layout.LayoutPage
import xyz.zywl.visuals.gui.layout.SectionLayout
import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.gui.layout.Slot
import xyz.zywl.visuals.gui.widget.StartingLookWidget
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.ambience.AmbienceModule
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Choices
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.EnumChoices
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.NoteSetting
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingDefaults
import xyz.zywl.visuals.setting.SettingProbe
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting
import java.awt.image.BufferedImage
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

internal class WebSchema {
    val problems: MutableList<String> = ArrayList()
    val icons: MutableMap<String, Any?> = LinkedHashMap()
    private var islandIcons: Map<IslandIcons.Icon, BufferedImage>? = null
    var sectionCount = 0
    var styleCount = 0
    var settingCount = 0
    var ruleCount = 0

    fun build(): JsonObject {
        val core = Core.instance!!
        val root = JsonObject()
        root.addProperty("schemaVersion", SCHEMA_VERSION)
        root.addProperty("modVersion", Core.VERSION)
        val modules = core.modules.modules
        val categories = JsonArray()
        val sections = JsonArray()
        for (category in SectionCategories.NAMES) {
            val members = SectionCategories.`in`(category, modules)
            if (members.isEmpty()) {
                continue
            }
            val c = JsonObject()
            c.addProperty("id", WebValues.id(category))
            c.addProperty("label", category)
            val ids = JsonArray()
            for (m in members) {
                try {
                    sections.add(section(m))
                    ids.add(JsonPrimitive(WebKeys.section(m)))
                    sectionCount++
                } catch (e: RuntimeException) {
                    problems.add(m.name + ": not exported (" + e + ")")
                    Core.LOG.warn("Website export: {} failed", m.name, e)
                }
            }
            c.add("sectionIds", ids)
            categories.add(c)
        }
        root.add("categories", categories)
        root.add("sections", sections)
        root.add("settingsPage", settingsPage())
        val special = JsonObject()
        special.addProperty("guiTheme", WebKeys.GENERAL + "theme")
        special.addProperty("viewTheme", WebKeys.GENERAL + MenuPrefs.VIEW_THEME.id)
        special.addProperty("guiScale", WebKeys.GENERAL + MenuPrefs.GUI_SCALE.id)
        special.addProperty("globalColor", WebKeys.GENERAL + "globalColor")
        special.addProperty("soundTheme", WebKeys.GENERAL + core.sounds.theme.id)
        special.addProperty("muteSounds", WebKeys.GENERAL + core.sounds.mute.id)
        special.addProperty("reduceFlashing", WebKeys.GENERAL + "reduceFlashing")
        special.addProperty("sidebarStyle", WebKeys.GENERAL + MenuPrefs.SIDEBAR.id)
        root.add("specialKeys", special)
        root.add("themes", themes())
        return root
    }

    private fun section(m: Module): JsonObject {
        val s = JsonObject()
        s.addProperty("id", WebKeys.section(m))
        s.addProperty("label", m.name)
        s.addProperty("icon", sectionIcon(m))
        s.addProperty("description", m.description)
        s.addProperty("enabledKey", WebKeys.key(m, m.enabledSetting))
        s.addProperty("enabledByDefault", m.enabledSetting.default)
        s.add("headerActions", headerActions(m))
        val layout = SectionLayouts.fresh(m)
        val own = Owner(m, null, m.name)
        own.skip.add(m.enabledSetting)
        findStyles(own, m.settings)
        if (layout.tabbed()) {
            val tabs = JsonArray()
            for (page in layout.tabPages()) {
                tabs.add(tab(m, layout, page))
            }
            s.add("tabs", tabs)
            if (!layout.sectionPage().groups.isEmpty()) {
                problems.add(m.name + ": its own page has groups besides its tabs; the website shows only the tabs")
            }
        } else {
            val done = LinkedHashSet<LayoutPage>()
            addPage(own, layout, layout.sectionPage(), null, done)
            for (page in layout.pages) {
                if (page.style == null) {
                    continue
                }
                page.styleSwitch?.let { own.skip.add(it) }
                addGroups(own, page, null, true)
                done.add(page)
            }
            addUnlinked(own, layout, null, done)
            s.add("groups", own.finishedGroups())
            looks(own)?.let { s.add("startingLooks", it) }
        }
        if (own.styles.size() > 0) {
            s.add("styles", own.styles)
            s.add("stylePicker", own.stylePicker)
        }
        return s
    }

    private fun tab(m: Module, layout: SectionLayout, page: LayoutPage): JsonObject {
        val mini = checkNotNull(page.tab) { "Expected a tab layout page" }
        val own = Owner(m, mini, m.name + " › " + page.title)
        own.skip.add(m.enabledSetting)
        val id = slug(mini.name)
        val t = JsonObject()
        t.addProperty("id", id)
        t.addProperty("label", mini.name)
        val icon = WebKeys.section(m) + "-" + id + ".png"
        t.addProperty("icon", icon)
        icons[icon] = island(mini.icon)
        val switch = mini.switch
        if (switch != null) {
            own.skip.add(switch)
            t.addProperty("enabledKey", WebKeys.key(m, switch))
            t.addProperty("enabledByDefault", switch.default)
        }
        findStyles(own, m.settings.filter { it.owner === mini })
        val done = LinkedHashSet<LayoutPage>()
        addPage(own, layout, page, null, done)
        addUnlinked(own, layout, page, done)
        t.add("groups", own.finishedGroups())
        if (own.styles.size() > 0) {
            t.add("styles", own.styles)
            t.add("stylePicker", own.stylePicker)
        }
        return t
    }

    private fun headerActions(m: Module): JsonArray {
        val out = JsonArray()
        out.add(action("reset-section", "Reset section", "reset.png", false))
        icons["reset.png"] = IconExport.Painter { size -> MenuIcons.reset(size / 2f, size / 2f, size * 0.34f, -1) }
        if (m.hasTestAction()) {
            out.add(action("test", m.testLabel, "test.png", true))
            icons["test.png"] = island(IslandIcons.Icon.PLAY)
        }
        if (m.hasMoveHud()) {
            out.add(action("move-hud", "Move HUD", "move-hud.png", true))
            icons["move-hud.png"] = IconExport.Painter { size -> MenuIcons.move(size / 2f, size / 2f, size * 0.78f, -1) }
        }
        for (a in m.headerActions()) {
            val icon = a.icon.name.lowercase(Locale.ROOT) + ".png"
            icons[icon] = island(a.icon)
            out.add(action(slug(a.label), a.label, icon, true))
        }
        return out
    }

    private fun sectionIcon(m: Module): String {
        val file = WebKeys.section(m) + ".png"
        icons[file] = IconExport.Painter { size -> MenuIcons.section(m.id, size / 2f, size / 2f, size * 0.8f, -1) }
        return file
    }

    private fun island(icon: IslandIcons.Icon): BufferedImage? {
        val images = islandIcons ?: IslandIcons.images().also { islandIcons = it }
        return images[icon]
    }

    private fun findStyles(o: Owner, settings: List<Setting>) {
        val m = o.module
        if (o.tab == null && m is WeaponsModule) {
            for (d in m.cardWeapons()) {
                o.style(WebValues.id(d.id), d.name, d.category.displayName, d.description)
            }
            val key = WebKeys.section(m) + ".card"
            o.pickerKey = key
            o.stylePicker = picker(key, "vanilla", null)
            for (s in settings) {
                if (s.id == "cards") {
                    o.skip.add(s)
                }
            }
            return
        }
        val pick = WebStyles.picker(m, o.tab, settings) ?: return
        for (constant in pick.values) {
            val tag = (constant as? Displayable)?.tag()
            o.style(WebValues.id(constant.name), ModeSetting.displayName(constant), tag, ModeSetting.description(constant))
        }
        val key = WebKeys.key(m, pick)
        o.picker = pick
        o.pickerKey = key
        o.skip.add(pick)
        val def = defaultChoice(pick)
        var combinable: JsonObject? = null
        if (m is TrailsModule || m is AmbienceModule) {
            val on = JsonArray()
            for (c in pick.values) {
                val sw = styleSwitch(m, c)
                if (sw == null) {
                    problems.add(o.path + ": no on/off switch for " + c.name)
                    continue
                }
                o.skip.add(sw)
                if (sw.default) {
                    on.add(JsonPrimitive(WebValues.id(c.name)))
                }
            }
            combinable = JsonObject()
            combinable.addProperty("max", if (m is TrailsModule) MAX_TRAILS else pick.values.size)
            combinable.addProperty("activeKey", WebKeys.section(m) + "." + WebKeys.ACTIVE)
            combinable.add("defaultActive", on)
        }
        o.stylePicker = picker(key, def, combinable)
        if (m is AmbienceModule) {
            for (setting in settings) {
                if (setting.id == "styles") {
                    o.skip.add(setting)
                }
            }
        }
    }

    private fun addPage(o: Owner, layout: SectionLayout, page: LayoutPage, prefix: String?, done: MutableSet<LayoutPage>) {
        if (!done.add(page)) {
            return
        }
        for (sub in addGroups(o, page, prefix, false)) {
            addPage(o, layout, sub, subTitle(o, sub), done)
        }
    }

    private fun addUnlinked(o: Owner, layout: SectionLayout, tab: LayoutPage?, done: MutableSet<LayoutPage>) {
        for (page in layout.pages) {
            if (page.parent == null || page.style != null || page.tab != null || page in done || page.tabPage() !== tab) {
                continue
            }
            problems.add(o.path + ": the page " + page.title + " is not opened by a row; its groups follow the others")
            addPage(o, layout, page, subTitle(o, page), done)
        }
    }

    private fun subTitle(o: Owner, sub: LayoutPage): String {
        val path = checkNotNull(sub.path()) { "Expected a non-root layout page" }
        if (o.tab != null) {
            val tab = sub.tabPage()
            if (tab != null && path.startsWith(tab.title + " › ")) {
                return path.substring(tab.title.length + 3)
            }
        }
        return path
    }

    private fun addGroups(o: Owner, page: LayoutPage, prefix: String?, merge: Boolean): List<LayoutPage> {
        val links = ArrayList<LayoutPage>()
        for (g in page.groups) {
            val label = when {
                prefix == null -> g.title
                g.slot == Slot.MAIN || page.groups.size == 1 -> prefix
                else -> prefix + " › " + g.title
            }
            val groupKind = if (prefix == null) kind(g.slot) else "feature"
            val group = o.group(label, groupKind, merge || prefix != null)
            val rows = group.getAsJsonArray("settings")
            val made = IdentityHashMap<Setting, JsonObject>()
            for (e in g.entries) {
                if (e.link != null) {
                    links.add(e.link)
                    continue
                }
                val setting = checkNotNull(e.setting) { "Expected a setting row" }
                val row = setting(o, setting) ?: continue
                made[setting] = row
                o.exported.add(setting)
                if (prefix == null && (g.slot == Slot.SIZE || g.slot == Slot.MOTION) && setting is SliderSetting) {
                    o.lookSliders.add(setting)
                }
                val parentSetting = e.parent
                val parent = if (parentSetting == null) null else made[parentSetting]
                if (parentSetting != null && parent != null) {
                    rule(setting, parentSetting, parent.get("key").asString)?.let { addRule(row, it) }
                }
                if (parent != null && WebValues.TOGGLE == parent.get("type").asString) {
                    if (!parent.has("children")) {
                        parent.add("children", JsonArray())
                    }
                    parent.getAsJsonArray("children").add(row)
                    continue
                }
                rows.add(row)
            }
        }
        return links
    }

    private fun setting(o: Owner, s: Setting): JsonObject? {
        if (s in o.skip || s is NoteSetting || s is WidgetSetting) {
            return null
        }
        val style = o.styleOf(s)
        if ("" == style) {
            val owner = s.owner!!.styleName()
            o.unknownStyles[owner] = (o.unknownStyles[owner] ?: 0) + 1
            return null
        }
        val row = row(o.module, s) ?: return null
        val pickerKey = o.pickerKey
        if (style != null && pickerKey != null) {
            val r = JsonObject()
            r.addProperty("key", pickerKey)
            r.addProperty("equals", style)
            addRule(row, r)
        } else if (style == null && o.picker != null && s.hasCondition()) {
            styleRule(o, s)?.let { addRule(row, it) }
        }
        return row
    }

    private fun row(m: Module?, s: Setting): JsonObject? {
        val row = JsonObject()
        val label = s.label
        row.addProperty("key", WebKeys.key(m, s))
        row.addProperty("label", if (label.isEmpty()) s.id else label)
        val tooltip = s.description.trim { it <= ' ' }
        if (tooltip.isNotEmpty()) {
            row.addProperty("tooltip", tooltip)
        }
        if (s.keywords.isNotEmpty()) {
            val k = JsonArray()
            for (w in s.keywords) {
                k.add(JsonPrimitive(w))
            }
            row.add("keywords", k)
        }
        if (s is KeyBindSetting) {
            row.addProperty("type", "keybind")
            row.addProperty("default", keyName(s.binding()?.keyCodeDefault ?: 0))
            settingCount++
            return row
        }
        row.addProperty("type", WebValues.type(s))
        val def = WebValues.toWeb(s, SettingDefaults.get(s) ?: s.toJson())
        if (def == null || def.isJsonNull) {
            problems.add((m?.name ?: "Settings") + " › " + row.get("label").asString + ": no default value")
            return null
        }
        row.add("default", def)
        when (s) {
            is SliderSetting -> {
                row.addProperty("min", WebValues.number(s.min))
                row.addProperty("max", WebValues.number(s.max))
                row.addProperty("step", WebValues.number(s.step))
                val unit = if (s.isClock) "min" else s.unit.trim { it <= ' ' }
                if (unit.isNotEmpty()) {
                    row.addProperty("unit", unit)
                }
            }
            is ModeSetting<*> -> row.add("options", options(s.values))
            is EnumChoices -> row.add("options", options(s.choices()))
            is Choices -> {
                val options = JsonArray()
                for (c in s.choices()) {
                    options.add(option(c[0], c[1]))
                }
                row.add("options", options)
            }
            is PresetSetting -> {
                val options = JsonArray()
                for (chip in WebValues.builtIn(s)) {
                    options.add(option(WebValues.id(chip.id), chip.name))
                }
                options.add(option("custom", "Custom"))
                row.add("options", options)
            }
            is ColorSetting -> {
                val modes = JsonArray()
                for (mode in ColorSetting.Mode.values()) {
                    if (mode == ColorSetting.Mode.GLOBAL && !s.allowsGlobal()) {
                        continue
                    }
                    modes.add(JsonPrimitive(mode.name.lowercase(Locale.ROOT)))
                }
                row.add("colorModes", modes)
            }
        }
        settingCount++
        return row
    }

    private fun looks(o: Owner): JsonArray? {
        val m = o.module
        val values = LinkedHashMap<SliderSetting, DoubleArray>()
        val own = m.startingLooks()
        if (own == null || own.withPage()) {
            for (s in o.lookSliders) {
                if (StartingLookWidget.notAStrength(s)) {
                    continue
                }
                values[s] = DoubleArray(LOOKS.size) { look -> StartingLookWidget.value(s, look) }
            }
        }
        if (own != null) {
            val pick = o.picker as? ModeSetting<*>
            val was = if (pick == null) null else SettingProbe.current(pick)
            try {
                val styles: Array<out Enum<*>?> = pick?.values ?: arrayOfNulls<Enum<*>>(1)
                for (style in styles) {
                    if (pick != null && style != null) {
                        SettingProbe.set(pick, style)
                    }
                    for (t in own.targets()) {
                        if (t !in o.exported || values.containsKey(t)) {
                            continue
                        }
                        values[t] = DoubleArray(LOOKS.size) { look -> own.value(t, look) }
                    }
                }
            } finally {
                if (pick != null) {
                    SettingProbe.set(pick, was)
                }
            }
        }
        if (values.isEmpty()) {
            return null
        }
        val out = JsonArray()
        for (look in LOOKS.indices) {
            val set = JsonObject()
            for ((slider, v) in values) {
                set.addProperty(WebKeys.key(m, slider), WebValues.number(snap(slider, v[look])))
            }
            val l = JsonObject()
            l.addProperty("look", LOOKS[look])
            l.add("values", set)
            out.add(l)
        }
        return out
    }

    private fun addRule(row: JsonObject, rule: JsonObject) {
        if (!row.has("dependsOn")) {
            row.add("dependsOn", JsonArray())
        }
        row.getAsJsonArray("dependsOn").add(rule)
        ruleCount++
    }

    private fun settingsPage(): JsonObject {
        val core = Core.instance!!
        val sounds = core.sounds
        val page = JsonObject()
        page.addProperty("id", "settings")
        page.addProperty("label", "Settings")
        page.addProperty("icon", "settings.png")
        icons["settings.png"] = island(IslandIcons.Icon.GEAR)
        page.addProperty("description", "Global color, menu key, view theme and the look of this menu.")
        page.addProperty("enabledKey", "settings.enabled")
        page.addProperty("enabledByDefault", true)
        val groups = JsonArray()
        val color = JsonArray()
        add(color, row(null, core.globalColor))
        groups.add(settingsGroup("global-color", "Global Color", color))
        val key = JsonArray()
        val k = JsonObject()
        k.addProperty("key", "settings.menuKey")
        k.addProperty("label", "Menu Key")
        k.addProperty("tooltip", "The key that opens this menu (also in Options › Controls).")
        k.addProperty("type", "keybind")
        k.addProperty("default", keyName(Keybinds.openMenu?.keyCodeDefault ?: Keyboard.KEY_RSHIFT))
        key.add(k)
        settingCount++
        groups.add(settingsGroup("menu-key", "Menu Key", key))
        val ui = JsonArray()
        add(ui, row(null, MenuPrefs.VIEW_THEME))
        add(ui, row(null, MenuPrefs.SIDEBAR))
        ui.add(guiScale())
        add(ui, row(null, MenuPrefs.FULL_SCREEN))
        groups.add(settingsGroup("interface", "Interface", ui))
        val access = JsonArray()
        add(access, row(null, core.reduceFlashing))
        groups.add(settingsGroup("accessibility", "Accessibility", access))
        val sound = JsonArray()
        val made = IdentityHashMap<Setting, JsonObject>()
        for (s in sounds.all()) {
            if (s is NoteSetting || !s.isSaved) {
                continue
            }
            val row = row(null, s) ?: continue
            made[s] = row
            val parent = if (s !== sounds.gui && s.hasCondition()) made[sounds.gui] else null
            val rule = if (parent == null) null else rule(s, sounds.gui, parent.get("key").asString)
            if (parent != null && rule != null) {
                addRule(row, rule)
                if (!parent.has("children")) {
                    parent.add("children", JsonArray())
                }
                parent.getAsJsonArray("children").add(row)
                continue
            }
            sound.add(row)
        }
        groups.add(settingsGroup("sounds", "Sounds", sound))
        val theme = JsonArray()
        add(theme, row(null, core.theme))
        groups.add(settingsGroup("theme", "Theme", theme))
        page.add("groups", groups)
        return page
    }

    private fun guiScale(): JsonObject {
        val row = JsonObject()
        row.addProperty("key", WebKeys.GENERAL + MenuPrefs.GUI_SCALE.id)
        row.addProperty("label", "GUI Scale")
        row.addProperty("tooltip", MenuPrefs.GUI_SCALE.description)
        row.addProperty("type", WebValues.CHOICE)
        row.addProperty("default", if (MenuPrefs.GUI_SCALE_AUTO.default) "auto" else MenuPrefs.GUI_SCALE.default.toInt().toString())
        val options = JsonArray()
        options.add(option("auto", "Auto"))
        for (step in MenuPrefs.SCALE_STEPS) {
            options.add(option(step.toString(), "$step%"))
        }
        row.add("options", options)
        settingCount++
        return row
    }

    private fun themes(): JsonArray {
        val out = JsonArray()
        val accent = Theme.readableAccent(defaultAccent())
        val before = Core.instance!!.theme.get()
        val beforeAccent = Theme.ACCENT
        try {
            for (style in Theme.Style.values()) {
                Theme.apply(style, accent)
                val panel = over(Theme.PANEL, if (Theme.LIGHT) WHITE else BLACK)
                val t = JsonObject()
                t.addProperty("accent", WebValues.rgba(Theme.ACCENT))
                t.addProperty("accentHover", WebValues.rgba(Theme.ACCENT_HOVER))
                t.addProperty("accentSoft", WebValues.rgba(Theme.ACCENT_SOFT))
                t.addProperty("text", WebValues.rgba(Theme.TEXT))
                t.addProperty("textDim", WebValues.rgba(Theme.TEXT_DIM))
                t.addProperty("background", WebValues.rgba(over(Theme.SIDEBAR, panel)))
                t.addProperty("panel", WebValues.rgba(panel))
                t.addProperty("border", WebValues.rgba(Theme.PANEL_BORDER))
                t.addProperty("on", WebValues.rgba(Theme.ACCENT))
                t.addProperty("off", WebValues.rgba(over(Theme.TRACK, panel)))
                t.addProperty("textMuted", WebValues.rgba(Theme.TEXT_MUTED))
                t.addProperty("accentSoftHover", WebValues.rgba(Theme.ACCENT_SOFT_HOVER))
                t.addProperty("accentFaint", WebValues.rgba(Theme.ACCENT_FAINT))
                t.addProperty("accentSelection", WebValues.rgba(Theme.ACCENT_SELECTION))
                t.addProperty("accentLine", WebValues.rgba(Theme.ACCENT_LINE))
                t.addProperty("statusOn", WebValues.rgba(STATUS_ON))
                t.addProperty("danger", WebValues.rgba(Theme.DANGER))
                t.addProperty("knob", WebValues.rgba(Theme.KNOB))
                t.addProperty("sidebar", WebValues.rgba(Theme.SIDEBAR))
                t.addProperty("surface", WebValues.rgba(Theme.SURFACE))
                t.addProperty("surfaceHover", WebValues.rgba(Theme.SURFACE_HOVER))
                t.addProperty("track", WebValues.rgba(Theme.TRACK))
                t.addProperty("divider", WebValues.rgba(Theme.DIVIDER))
                t.addProperty("pill", WebValues.rgba(Theme.PILL))
                t.addProperty("scrollTrack", WebValues.rgba(Theme.SCROLL_TRACK))
                t.addProperty("outline", WebValues.rgba(Theme.OUTLINE))
                t.addProperty("outlineHover", WebValues.rgba(Theme.OUTLINE_HOVER))
                t.addProperty("tooltip", WebValues.rgba(Theme.TOOLTIP))
                t.addProperty("tooltipBorder", WebValues.rgba(Theme.TOOLTIP_BORDER))
                t.addProperty("panelSheen", WebValues.rgba(Theme.PANEL_SHEEN))
                t.addProperty("shadow", WebValues.rgba(Theme.SHADOW))
                t.addProperty("previewStage", WebValues.rgba(Theme.PREVIEW_STAGE))
                if (Theme.GLASS) {
                    t.addProperty("glassTint", WebValues.rgba(Theme.GLASS_TINT))
                    t.addProperty("glassRim", WebValues.rgba(Theme.GLASS_RIM))
                }
                val theme = JsonObject()
                theme.addProperty("id", WebValues.id(style.name))
                theme.addProperty("label", style.displayName())
                theme.add("tokens", t)
                out.add(theme)
            }
        } finally {
            Theme.apply(before, beforeAccent)
        }
        return out
    }

    private inner class Owner(val module: Module, val tab: MiniSection?, val path: String) {
        val styles = JsonArray()
        val styleIds = LinkedHashSet<String>()
        val styleByName = LinkedHashMap<String, String>()
        var picker: Setting? = null
        var pickerKey: String? = null
        var stylePicker: JsonObject? = null
        val groups = ArrayList<JsonObject>()
        val groupByLabel = LinkedHashMap<String, JsonObject>()
        val groupIds = LinkedHashSet<String>()
        val skip: MutableSet<Setting> = Collections.newSetFromMap(IdentityHashMap())
        val unknownStyles = LinkedHashMap<String, Int>()
        val exported: MutableSet<Setting> = Collections.newSetFromMap(IdentityHashMap())
        val lookSliders = ArrayList<SliderSetting>()

        fun style(id: String, label: String, tag: String?, description: String?) {
            if (!styleIds.add(id)) {
                problems.add("$path: two styles are called $id")
                return
            }
            val s = JsonObject()
            s.addProperty("id", id)
            s.addProperty("label", label)
            val shownTag = tag?.trim { it <= ' ' }
            if (!shownTag.isNullOrEmpty() && !"NEW".equals(shownTag, ignoreCase = true)) {
                s.addProperty("tag", shownTag)
            }
            s.addProperty("description", description ?: "")
            styles.add(s)
            styleByName[label] = id
            styleCount++
        }

        fun styleOf(s: Setting): String? {
            val o = s.owner
            if (o == null || o === tab || o is MiniSection || styleIds.isEmpty()) {
                return null
            }
            styleByName[o.styleName()]?.let { return it }
            val dot = s.id.indexOf('.')
            val prefix = if (dot > 0) WebValues.id(s.id.substring(0, dot)) else null
            return if (prefix != null && prefix in styleIds) prefix else ""
        }

        fun group(label: String, kind: String, merge: Boolean): JsonObject {
            if (merge) {
                groupByLabel[label]?.let { return it }
            }
            val base = slug(label)
            var id = if (base.isEmpty()) "group" else base
            var n = 2
            while (!groupIds.add(id)) {
                id = "$base-$n"
                n++
            }
            val g = JsonObject()
            g.addProperty("id", id)
            g.addProperty("label", label)
            g.addProperty("kind", kind)
            g.addProperty("scope", "section")
            g.add("settings", JsonArray())
            groups.add(g)
            groupByLabel.putIfAbsent(label, g)
            return g
        }

        fun finishedGroups(): JsonArray {
            for ((style, count) in unknownStyles) {
                problems.add("$path: $count settings of \"$style\" left out (the website has no card for it)")
            }
            unknownStyles.clear()
            val out = JsonArray()
            for (g in groups) {
                if (g.getAsJsonArray("settings").size() > 0) {
                    out.add(g)
                }
            }
            return out
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val ICON = 128
        private const val MAX_TRAILS = 3
        private const val DEFAULT_ACCENT = 0xFF8B7CFF.toInt()
        private const val STATUS_ON = 0xFF3DDC84.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLACK = 0xFF000000.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private val LOOKS = arrayOf("subtle", "balanced", "intense")
        private val NOT_SLUG = Regex("[^a-z0-9]+")
        private val EDGE_DASHES = Regex("^-+|-+\$")

        @JvmStatic
        fun styleSwitch(m: Module, style: Enum<*>): BooleanSetting? {
            val byId = style.name.lowercase(Locale.ROOT) + ".on"
            val name = ModeSetting.displayName(style)
            for (s in m.settings) {
                if (s is BooleanSetting && s.id.endsWith(".on") && (s.id == byId || s.name == name)) {
                    return s
                }
            }
            return null
        }

        @JvmStatic
        fun slug(label: String): String = label.lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("+", " ")
            .replace(NOT_SLUG, "-")
            .replace(EDGE_DASHES, "")

        private fun action(id: String, label: String, icon: String, inGameOnly: Boolean): JsonObject {
            val a = JsonObject()
            a.addProperty("id", id)
            a.addProperty("label", label)
            a.addProperty("icon", icon)
            if (inGameOnly) {
                a.addProperty("inGameOnly", true)
            }
            return a
        }

        private fun picker(key: String, def: String?, combinable: JsonObject?): JsonObject {
            val p = JsonObject()
            p.addProperty("key", key)
            if (def != null) {
                p.addProperty("default", def)
            }
            if (combinable != null) {
                p.add("combinable", combinable)
            }
            return p
        }

        private fun defaultChoice(s: ModeSetting<*>): String {
            val web = WebValues.toWeb(s, SettingDefaults.get(s) ?: s.toJson())
            return if (web == null) WebValues.id(s.default.name) else web.asString
        }

        private fun kind(slot: Slot): String = when (slot) {
            Slot.MAIN -> "main"
            Slot.COLORS -> "colors"
            Slot.SIZE -> "size"
            Slot.MOTION -> "motion"
            Slot.WHEN -> "when"
            Slot.OPTIONS -> "styleOptions"
            Slot.EXTRAS -> "extras"
            Slot.ADVANCED -> "advanced"
            else -> "feature"
        }

        private fun option(value: String, label: String): JsonObject {
            val o = JsonObject()
            o.addProperty("value", value)
            o.addProperty("label", label)
            return o
        }

        private fun options(constants: Array<out Enum<*>>): JsonArray {
            val options = JsonArray()
            for (c in constants) {
                options.add(option(WebValues.id(c.name), ModeSetting.displayName(c)))
            }
            return options
        }

        private fun keyName(code: Int): String {
            if (code <= 0) {
                return "NONE"
            }
            val name = Keyboard.getKeyName(code)
            return if (name.isNullOrEmpty()) "NONE" else name
        }

        private fun snap(s: SliderSetting, value: Double): Double {
            val v = max(s.min, min(s.max, value))
            val steps = Math.round((v - s.min) / s.step).toDouble()
            val decimals = max(0, BigDecimal.valueOf(s.step).stripTrailingZeros().scale())
            val snapped = BigDecimal.valueOf(s.min + steps * s.step).setScale(decimals, RoundingMode.HALF_UP).toDouble()
            return max(s.min, min(s.max, snapped))
        }

        private fun rule(s: Setting, parent: Setting, parentKey: String): JsonObject? {
            val trials = SettingProbe.trials(parent)
            if (trials == null || parent is ColorSetting) {
                return null
            }
            val was = SettingProbe.current(parent)
            val values = ArrayList<Any?>()
            values.add(was)
            values.addAll(trials)
            val shown = ArrayList<Any?>()
            val hidden = ArrayList<Any?>()
            try {
                for (value in values) {
                    SettingProbe.set(parent, value)
                    (if (visible(s)) shown else hidden).add(value)
                }
            } finally {
                SettingProbe.set(parent, was)
            }
            if (shown.isEmpty() || hidden.isEmpty()) {
                return null
            }
            val r = JsonObject()
            r.addProperty("key", parentKey)
            when (parent) {
                is BooleanSetting -> {
                    if (!shown.contains(true)) {
                        r.addProperty("equals", false)
                    }
                    return r
                }
                is ModeSetting<*> -> {
                    if (shown.size == 1) {
                        r.addProperty("equals", WebValues.id((shown[0] as Enum<*>).name))
                    } else {
                        val oneOf = JsonArray()
                        for (v in shown) {
                            oneOf.add(JsonPrimitive(WebValues.id((v as Enum<*>).name)))
                        }
                        r.add("oneOf", oneOf)
                    }
                    return r
                }
                is SliderSetting -> if (hidden.size == 1) {
                    r.addProperty("notEquals", WebValues.number(hidden[0] as Double))
                    return r
                }
            }
            return null
        }

        private fun styleRule(o: WebSchema.Owner, s: Setting): JsonObject? {
            val pick = o.picker as? ModeSetting<*> ?: return null
            val was = SettingProbe.current(pick)
            val shown = JsonArray()
            var count = 0
            try {
                for (c in pick.values) {
                    SettingProbe.set(pick, c)
                    if (!visible(s)) {
                        continue
                    }
                    shown.add(JsonPrimitive(WebValues.id(c.name)))
                    count++
                }
            } finally {
                SettingProbe.set(pick, was)
            }
            if (count == 0 || count == pick.values.size) {
                return null
            }
            val r = JsonObject()
            r.addProperty("key", o.pickerKey)
            r.add("oneOf", shown)
            return r
        }

        private fun visible(s: Setting): Boolean = try {
            s.isVisibleIgnoringStyle
        } catch (e: RuntimeException) {
            false
        }

        private fun add(rows: JsonArray, row: JsonObject?) {
            if (row != null) {
                rows.add(row)
            }
        }

        private fun settingsGroup(id: String, label: String, settings: JsonArray): JsonObject {
            val g = JsonObject()
            g.addProperty("id", id)
            g.addProperty("label", label)
            g.addProperty("kind", "feature")
            g.addProperty("scope", "section")
            g.add("settings", settings)
            return g
        }

        private fun defaultAccent(): Int {
            val d = SettingDefaults.get(Core.instance!!.globalColor)
            if (d != null && d.isJsonObject && d.asJsonObject.has("a")) {
                return ColorUtil.parseHex(d.asJsonObject.get("a").asString, DEFAULT_ACCENT)
            }
            return DEFAULT_ACCENT
        }

        private fun over(top: Int, base: Int): Int {
            val a = ColorUtil.alpha(top) / 255f
            return ColorUtil.lerp(base or OPAQUE, top or OPAQUE, a) or OPAQUE
        }
    }
}
