/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.gui.search.SearchIndex
import xyz.zywl.visuals.gui.search.SearchIndexes
import xyz.zywl.visuals.gui.search.SearchQuery
import xyz.zywl.visuals.gui.search.SearchResult
import xyz.zywl.visuals.gui.widget.ScrollBar
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil
import java.util.Locale

@JvmSuppressWildcards
internal class GlobalSearch(private val host: Host, modules: List<Module>) {
    private val modules = SectionCategories.ordered(modules)
    private val bar = ScrollBar()
    private var tip: String? = null
    private var query = ""
    private val found = ArrayList<Found>()
    private var count = 0
    private var selected = 0
    private val hits = ArrayList<Hit>()
    private var lastX = 0.0f
    private var lastY = 0.0f
    private var lastW = 0.0f
    private var lastH = 0.0f
    private var hovered: Any? = null

    fun searching(): Boolean = !SearchQuery.of(query).isEmpty()

    fun resultCount(): Int = count

    fun where(): String {
        val sections = found.count { it.module != null }
        val settings = found.any { it.module == null }
        val summary = if (sections == 0) "" else "$sections " + if (sections == 1) "section" else "sections"
        return if (settings) (if (summary.isEmpty()) "Settings" else "$summary and Settings") else summary
    }

    fun search(text: String) {
        if (text == query) return
        query = text
        found.clear()
        count = 0
        selected = 0
        bar.jumpTo(0.0f)
        val q = SearchQuery.of(text)
        if (q.isEmpty()) return

        val out = ArrayList<SearchResult>()
        for (module in modules) {
            SearchIndexes.of(module).search(q, out)
            addGroup(module.id, module.name, module, out)
        }
        val settings = host.settingsIndex()
        settings.search(q, out)
        addGroup(settings.page, settings.title, null, out)
    }

    private fun addGroup(page: String?, title: String?, module: Module?, out: List<SearchResult>) {
        if (out.isEmpty()) return
        found.add(Found(page, title, module, out.size, out.take(PER_SECTION)))
        count += out.size
    }

    fun render(x: Float, y: Float, w: Float, h: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        lastX = x
        lastY = y
        lastW = w
        lastH = h
        tip = null
        hits.clear()

        val inside = mx >= x - 10.0f && mx < x + w + 10.0f && my >= y && my < y + h
        val hoverX = if (inside) mx else OFFSCREEN
        val hoverY = if (inside) my else OFFSCREEN
        Ui.pushScissor(x - 10.0f, y, w + 20.0f, h)
        val top = y - bar.scroll
        val bottom = if (searching()) drawResults(x, top, w, hoverX, hoverY, accent) else drawEmpty(x, top, w)
        Ui.popScissor()
        bar.update(bottom - top + 8.0f, h, dt)
        bar.draw(x + w + 8.0f, y, h, mx, my, dt, accent)
        val hit = hits.firstOrNull { it.contains(hoverX, hoverY) }
        hovered = hit?.result ?: hit?.found
    }

    fun hoverTarget(): Any? = hovered

    fun bar(): ScrollBar = bar

    private fun drawEmpty(x: Float, y: Float, w: Float): Float {
        val ts = Density.text()
        Ui.textMiddle(Ui.ellipsize("Type to search every section and Settings at once.", ts, w, false), x, y + 14.0f, ts, Theme.TEXT_DIM, false)
        Ui.textMiddle(
            Ui.ellipsize("Pick a match to open its section with the setting highlighted (\u2191/\u2193 and Enter work too).", Density.small(), w, false),
            x, y + 30.0f, Density.small(), Theme.TEXT_MUTED, false
        )
        return y + 44.0f
    }

    private fun drawResults(x: Float, top: Float, w: Float, mx: Float, my: Float, accent: Int): Float {
        if (found.isEmpty()) {
            val display = Ui.ellipsize(query.trim { it <= ' ' }, 9.0f, w * 0.5f, false)
            Ui.textMiddle("No setting in any section matches \u201c$display\u201d", x, top + 14.0f, 9.0f, Theme.TEXT_DIM, false)
            return top + 30.0f
        }

        val rowH = if (Density.compact()) Density.row() + 2.0f else 24.0f
        val textSize = Density.text()
        val small = Density.small()
        var y = top
        var index = 0
        for (group in found) {
            drawHeading(group, x, y, w, small, accent)
            y += Density.header() + 1.0f
            for (result in group.results) {
                val hit = Hit(group, result, x - 6.0f, y, w + 12.0f, rowH)
                val over = hit.contains(mx, my)
                if (over) selected = index
                drawResult(result, x, y, w, rowH, textSize, small, accent, index == selected, over)
                hits.add(hit)
                if (over && tip == null) tip = "Open " + group.title + " and show it there"
                y += rowH
                index++
            }
            if (group.total > group.results.size) {
                drawMore(group, x, y, rowH, mx, my, small, accent)
                y += rowH
            }
            y += 6.0f
        }
        return y
    }

    private fun drawHeading(group: Found, x: Float, y: Float, w: Float, small: Float, accent: Int) {
        val hy = y + Density.header() / 2.0f
        val module = group.module
        if (module != null) {
            MenuIcons.section(module.id, x + 6.0f, hy, 10.0f, accent)
        } else {
            ZywlScreen.gear(x + 6.0f, hy, 3.6f, accent, 0.0f)
        }

        val head = group.title!!.uppercase(Locale.ROOT)
        val headerSize = Density.headerText()
        Ui.textMiddle(head, x + 16.0f, hy, headerSize, Theme.TEXT_DIM, true)
        val matchCount = group.total.toString() + if (group.total == 1) " match" else " matches"
        val nx = x + 16.0f + Ui.widthBold(head, headerSize) + 8.0f
        Ui.textMiddle(matchCount, nx, hy, small, Theme.TEXT_MUTED, false)
        val lx = nx + Ui.width(matchCount, small) + 8.0f
        Ui.rect(lx, hy, maxOf(0.0f, x + w - lx), 0.6f, Theme.DIVIDER)
    }

    private fun drawResult(
        result: SearchResult, x: Float, y: Float, w: Float, h: Float,
        textSize: Float, small: Float, accent: Int, selected: Boolean, over: Boolean
    ) {
        if (selected) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, h - 2.0f, 6.0f, if (over) Theme.ACCENT_SOFT else Theme.ACCENT_FAINT)
            Ui.roundRect(x - 6.0f, y + 5.0f, 2.2f, h - 10.0f, 1.1f, accent)
        }

        val entry = result.entry
        val cy = y + h / 2.0f
        val label = Ui.ellipsize(entry.label, textSize, w * 0.45f, true)
        Ui.textMiddle(label, x + 4.0f, cy, textSize, Theme.TEXT, true)
        var path = entry.group.orEmpty()
        val owner = entry.owner
        if (owner != null && !owner.isShown() && !owner.isMultiple()) {
            path = owner.styleName() + if (path.isEmpty()) "" else " \u203a $path"
        }
        val px = x + 4.0f + Ui.widthBold(label, textSize) + 10.0f
        Ui.textMiddle(Ui.ellipsize(path, small, x + w - 16.0f - px, false), px, cy, small, Theme.TEXT_MUTED, false)
        MenuIcons.jump(x + w - 6.0f, cy, ColorUtil.lerp(Theme.TEXT_MUTED, accent, if (selected) 1.0f else 0.3f))
    }

    private fun drawMore(group: Found, x: Float, y: Float, h: Float, mx: Float, my: Float, small: Float, accent: Int) {
        val more = "+" + (group.total - group.results.size) + " more in " + group.title
        val hit = Hit(group, null, x, y, Ui.width(more, small) + 8.0f, h)
        val over = hit.contains(mx, my)
        Ui.textMiddle(more, x + 4.0f, y + h / 2.0f, small, ColorUtil.lerp(Theme.TEXT_MUTED, accent, if (over) 1.0f else 0.3f), false)
        hits.add(hit)
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!(button == 0 && mx >= lastX - 10.0f && mx < lastX + lastW + 10.0f && my >= lastY && my < lastY + lastH)) return false
        val hit = hits.firstOrNull { it.contains(mx, my) }
        if (hit != null) host.reveal(hit.found.page, query, hit.result)
        return true
    }

    fun wheel(wheel: Int) {
        bar.wheel(wheel)
    }

    fun key(keyCode: Int): Boolean {
        if (!searching()) return false
        if (keyCode == 208 || keyCode == 200) {
            val total = found.sumOf { it.results.size }
            if (total > 0) selected = (selected + if (keyCode == 208) 1 else -1).coerceIn(0, total - 1)
            return true
        }
        if (keyCode == 28 || keyCode == 156) {
            var index = 0
            for (group in found) {
                for (result in group.results) {
                    if (index++ != selected) continue
                    host.reveal(group.page, query, result)
                    return true
                }
            }
            return true
        }
        return false
    }

    fun tooltip(): String? = tip

    fun describeForTest(): List<String> = found.map { group ->
        buildString {
            append(group.title!!).append(" ").append(group.total).append(":")
            for (result in group.results) append(" ").append(result.entry.label).append(";")
        }
    }

    fun resultForTest(page: String?): FloatArray? {
        val hit = hits.firstOrNull { it.result != null && it.found.page == page } ?: return null
        return floatArrayOf(hit.x + hit.w / 2.0f, hit.y + hit.h / 2.0f)
    }

    interface Host {
        fun reveal(page: String?, query: String, result: SearchResult?)

        fun settingsIndex(): SearchIndex
    }

    private class Found(val page: String?, val title: String?, val module: Module?, val total: Int, val results: List<SearchResult>)

    private class Hit(val found: Found, val result: SearchResult?, val x: Float, val y: Float, val w: Float, val h: Float) {
        fun contains(mx: Float, my: Float): Boolean = mx >= x && mx < x + w && my >= y && my < y + h
    }

    private companion object {
        const val PER_SECTION = 4
        const val OFFSCREEN = -10000.0f
    }
}
