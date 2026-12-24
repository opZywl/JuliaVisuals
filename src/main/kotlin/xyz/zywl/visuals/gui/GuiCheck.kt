/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import com.google.gson.JsonElement
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.watermark.IslandCheck
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.Easing

class GuiCheck private constructor() {
    private val configs = ArrayList<Array<String>>()
    private val pages = ArrayList<Page>()
    private var config = -1
    private var pageIndex = 0
    private var wait = 0
    private var scroll = 0.0f
    private var measureNext = false
    private var states = 0
    private var frames = 0
    private val found = LinkedHashMap<String, Found>()
    private var started = 0L
    private var savedDensity: Density.Mode? = null
    private var savedScale = 0
    private var savedPanelW = 0
    private var savedPanelH = 0
    private var savedAuto = false
    private var savedFull = false
    private var savedSidebar: MenuPrefs.SidebarStyle? = null
    private var savedMemory: JsonElement? = null
    private var savedUiTab: String? = null

    init {
        for (density in DENSITIES) {
            for (scale in SCALES) {
                configs.add(arrayOf(density.name, scale.toString(), "large", "FULL"))
                configs.add(arrayOf(density.name, scale.toString(), "small", "FULL"))
            }
        }
        configs.add(arrayOf("COMPACT", "100", "large", "HIDDEN"))
        configs.add(arrayOf("COMFORTABLE", "125", "small", "HIDDEN"))
    }

    private fun start() {
        started = System.currentTimeMillis()
        savedDensity = MenuPrefs.VIEW_THEME.get()
        savedScale = MenuPrefs.GUI_SCALE.getInt()
        savedAuto = MenuPrefs.GUI_SCALE_AUTO.get()
        savedPanelW = MenuPrefs.PANEL_W.getInt()
        savedPanelH = MenuPrefs.PANEL_H.getInt()
        savedFull = MenuPrefs.FULL_SCREEN.get()
        savedSidebar = MenuPrefs.SIDEBAR.get()
        savedMemory = MenuMemory.snapshot()
        savedUiTab = Core.instance!!.ui!!.currentTabId()
        buildPages()
        Easing.instant = true
        Core.LOG.info("GUI check: {} configurations x {} pages", configs.size, pages.size)
        Core.chat("GUI check: going through ${configs.size} configurations of ${pages.size} pages (Esc stops it)…")
    }

    private fun buildPages() {
        for (module in SectionCategories.ordered(Core.instance!!.modules.modules)) {
            val weapons = module.id == "weapons"
            val layout = SectionLayouts.of(module)
            for (page in layout.pages) {
                if (layout.tabbed() && page.isSection()) continue
                val sub = if (page.isSection()) null else page.key
                if (weapons && page.isSection()) {
                    for (tab in WEAPON_TABS) pages.add(Page(module, null, tab + COMPARE, false, null))
                    for (tab in WEAPON_TABS) pages.add(Page(module, null, tab, false, null))
                    pages.add(Page(module, null, null, true, null))
                    continue
                }
                pages.add(Page(module, sub, null, false, null))
                if ((page.isSection() && module.id == "watermark") || (page.isTab() && module.id == "ui")) {
                    pages.add(Page(module, sub, null, true, null))
                }
            }
            if (!layout.tabbed()) continue
            for (mode in 1..3) {
                pages.add(Page(module, layout.firstPage().key, null, false, null, mode))
            }
        }
        pages.add(Page(null, null, null, false, "#settings"))
        pages.add(Page(null, null, null, false, "#presets"))
        pages.add(Page(null, null, null, false, "#search"))
    }

    private fun state(): String {
        val c = configs[Math.max(0, config)]
        return "${c[0]} ${c[1]}% ${c[2]} panel, ${c[3]} sidebar"
    }

    fun beforeFrame(screen: ZywlScreen): Boolean {
        frames++
        if (wait > 0) {
            wait--
            return wait == 0 && measureNext
        }
        if (config < 0) {
            nextConfig(screen)
            return false
        }
        val extent = screen.checkScroll()
        val max = extent[0]
        val view = extent[1]
        if (scroll < max - 0.5f) {
            scroll = Math.min(max, scroll + Math.max(40.0f, view * 0.8f))
            screen.checkScrollTo(scroll)
            wait = SCROLL_FRAMES
            measureNext = true
            return false
        }
        pageIndex++
        if (pageIndex >= pages.size) {
            pageIndex = 0
            if (config + 1 >= configs.size) {
                finish(screen, true)
                return false
            }
            nextConfig(screen)
            return false
        }
        showPage(screen)
        return false
    }

    private fun nextConfig(screen: ZywlScreen) {
        config++
        val c = configs[config]
        MenuPrefs.VIEW_THEME.set(Density.Mode.valueOf(c[0]))
        MenuPrefs.GUI_SCALE.set(c[1].toInt().toDouble())
        MenuPrefs.GUI_SCALE_AUTO.set(false)
        MenuPrefs.SIDEBAR.set(MenuPrefs.SidebarStyle.valueOf(c[3]))
        if (c[2] == "small") {
            MenuPrefs.FULL_SCREEN.set(false)
            MenuPrefs.PANEL_W.set(1.0)
            MenuPrefs.PANEL_H.set(1.0)
        } else {
            MenuPrefs.FULL_SCREEN.set(true)
        }
        pageIndex = 0
        showPage(screen)
        wait = CONFIG_FRAMES
    }

    private fun showPage(screen: ZywlScreen) {
        screen.checkShow(pages[pageIndex])
        scroll = 0.0f
        screen.checkScrollTo(0.0f)
        wait = Math.max(wait, PAGE_FRAMES)
        measureNext = true
    }

    @JvmSuppressWildcards
    fun measured(@Suppress("UNUSED_PARAMETER") screen: ZywlScreen, items: List<UiProbe.Item>) {
        measureNext = false
        states++
        val page = pages[pageIndex]
        for (overlap in UiProbe.overlaps(ArrayList(items))) {
            val key = "${page.name()}|${overlap.a.label}|${overlap.b.label}"
            val previous = found[key]
            if (previous != null) {
                previous.times++
                continue
            }
            found[key] = Found(page.name(), "${state()}, scrolled ${Math.round(scroll)}", overlap.toString())
        }
    }

    fun abort(screen: ZywlScreen) {
        finish(screen, false)
    }

    private fun finish(screen: ZywlScreen, done: Boolean) {
        running = null
        Easing.instant = false
        MenuPrefs.VIEW_THEME.set(savedDensity)
        MenuPrefs.GUI_SCALE.set(savedScale.toDouble())
        MenuPrefs.GUI_SCALE_AUTO.set(savedAuto)
        MenuPrefs.PANEL_W.set(savedPanelW.toDouble())
        MenuPrefs.PANEL_H.set(savedPanelH.toDouble())
        MenuPrefs.FULL_SCREEN.set(savedFull)
        MenuPrefs.SIDEBAR.set(savedSidebar)
        MenuMemory.restore(savedMemory)
        val core = Core.instance!!
        savedUiTab?.let { core.ui!!.selectForTest(it) }
        (core.modules.get("weapons") as? WeaponsModule)?.compareForTest(false, -1.0f)
        screen.checkDone()
        val summary = String.format(
            Locale.ROOT, "GUI check %s: %d overlap%s in %d states (%d configurations, %d pages, %d frames, %.0f s)",
            if (done) "done" else "stopped", found.size, if (found.size == 1) "" else "s", states,
            Math.min(configs.size, config + 1), pages.size, frames, (System.currentTimeMillis() - started).toDouble() / 1000.0
        )
        val out = File(core.dataDir, "logs/gui-check.txt")
        val report = StringBuilder(summary).append('\n')
        for (entry in found.values) {
            report.append('\n').append(entry.page).append("  (").append(entry.state)
            if (entry.times > 1) report.append(", ").append(entry.times).append(" times")
            report.append(")\n  ").append(entry.what).append('\n')
        }
        try {
            out.parentFile.mkdirs()
            Files.write(out.toPath(), report.toString().toByteArray(StandardCharsets.UTF_8))
        } catch (e: IOException) {
            Core.LOG.warn("GUI check: could not write {}", out, e)
        }
        Core.LOG.info(summary)
        for (entry in found.values) {
            Core.LOG.info("GUI check: {} ({}): {}", entry.page, entry.state, entry.what)
        }
        Core.chat(summary + if (found.isEmpty()) "." else ": see .zywl/visuals/logs/gui-check.txt")
        lastSummary = summary
        lastCount = found.size
        if (done && IslandCheck.start(summary, found.size)) {
            screen.closeForCheck()
        } else if (done) {
            Core.LOG.info("GUI check: the island's part skipped (it needs a world and the WaterMark on)")
        }
    }

    class Page @JvmOverloads constructor(
        @JvmField val module: Module?,
        @JvmField val sub: String?,
        @JvmField val weaponTab: String?,
        @JvmField val previewsFolded: Boolean,
        @JvmField val special: String?,
        @JvmField val tabMode: Int = -1
    ) {
        fun name(): String {
            if (special != null) return special
            val name = StringBuilder(module!!.name)
            if (!sub.isNullOrEmpty()) name.append(" › ").append(sub)
            if (weaponTab != null) name.append(" [preview ").append(weaponTab).append(']')
            if (previewsFolded) name.append(" [previews folded]")
            if (tabMode >= 0) {
                name.append(
                    when (tabMode) {
                        1 -> " [tabs: short names]"
                        2 -> " [tabs: icons]"
                        else -> " [tabs: ⋯]"
                    }
                )
            }
            return name.toString()
        }
    }

    private class Found(val page: String, val state: String, val what: String) {
        var times = 1
    }

    companion object {
        const val COMPARE = "+compare"
        private val DENSITIES = arrayOf(Density.Mode.COMFORTABLE, Density.Mode.COMPACT, Density.Mode.DENSE)
        private val SCALES = intArrayOf(75, 100, 125, 150, 200)
        private val WEAPON_TABS = arrayOf("FIRST_PERSON", "THIRD_PERSON", "MODEL")
        private const val CONFIG_FRAMES = 14
        private const val PAGE_FRAMES = 5
        private const val SCROLL_FRAMES = 2
        private var pending: GuiCheck? = null

        @JvmField var running: GuiCheck? = null
        @JvmField var lastSummary: String? = null
        @JvmField var lastCount = -1

        @JvmStatic
        fun request() {
            pending = GuiCheck()
            Core.instance!!.openMenuNextTick()
        }

        @JvmStatic
        fun attach(@Suppress("UNUSED_PARAMETER") screen: ZywlScreen) {
            val next = pending ?: return
            running = next
            pending = null
            next.start()
        }

        @JvmStatic
        fun islandDone(summary: String?, count: Int) {
            lastSummary = summary
            lastCount = count
        }

        @JvmStatic
        fun isRunning(): Boolean = running != null || IslandCheck.isRunning()
    }
}
