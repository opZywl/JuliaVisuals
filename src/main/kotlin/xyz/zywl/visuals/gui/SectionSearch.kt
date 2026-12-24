/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.gui.search.SearchEntry
import xyz.zywl.visuals.gui.search.SearchIndex
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.search.SearchQuery
import xyz.zywl.visuals.gui.search.SearchResult
import xyz.zywl.visuals.gui.widget.ScrollBar
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@JvmSuppressWildcards
internal class SectionSearch(
    private val host: Host,
    private val page: String?,
    private val pageTitle: String?,
    private var index: SearchIndex,
    private val widgets: Map<Setting, Widget>?
) {
    private val results = ArrayList<SearchResult>()
    private val rows = ArrayList<Row>()
    private val others = ArrayList<Other>()
    private var otherCount = 0
    private var othersDue = 0L
    private var othersOpen = false
    private var didYouMean: String? = null
    private var didHover = 0.0f
    private var text = ""
    private var query = SearchQuery.of("")
    private var stateSignature = 0

    @JvmField
    val bar = ScrollBar()

    private var selectedKey: Any? = null
    private var pulseKey: Any? = null
    private var pulseStart = 0L

    @JvmField
    var pressed: Widget? = null

    private var lastSearchMicros = 0.0f
    private var lastX = 0.0f
    private var lastW = 0.0f
    private var viewTop = 0.0f

    fun text(): String = text

    fun isActive(): Boolean = !query.isEmpty()

    fun resultCount(): Int = results.size

    fun results(): List<SearchResult> = results

    fun revealTab(tab: String?): Boolean {
        for (row in rows) {
            val title = row.title ?: continue
            if (row.kind != Row.TITLE || row.leaving || (title != tab && !title.startsWith("$tab "))) continue
            bar.target = maxOf(0.0f, minOf(bar.max(), row.y - viewTop + bar.scroll))
            return true
        }
        return false
    }

    fun lastSearchMicrosForTest(): Float = lastSearchMicros

    fun otherCountForTest(): Int = otherCount

    fun othersForTest(): List<Other> = others

    fun didYouMeanForTest(): String? = didYouMean

    fun rowsForTest(): List<String> = rows.filterNot { it.leaving }.map { row ->
        when (row.kind) {
            Row.TITLE -> "#" + row.title
            Row.STYLE -> "@" + row.title
            Row.WIDGET -> row.result!!.entry.label + (row.filter?.let { " " + it.size + " shown" } ?: "")
            Row.OTHER -> row.other!!.let { ">" + it.index.title + " \u203a " + it.result.entry.path() }
            Row.MORE -> "+more"
            else -> "!empty"
        }
    }

    fun update(newText: String, newIndex: SearchIndex) {
        if (newText != text || newIndex !== index) {
            val sameQuery = newIndex !== index && newText == text
            val hadResults = !query.isEmpty() && results.isNotEmpty()
            text = newText
            index = newIndex
            query = SearchQuery.of(text)

            val start = System.nanoTime()
            index.search(query, results)
            lastSearchMicros = (System.nanoTime() - start).toFloat() / 1000.0f
            if (!sameQuery && hadResults && !query.isEmpty() && results.isEmpty()) ModSounds.noResults()

            didYouMean = if (results.isEmpty()) index.didYouMean(query)?.takeUnless { SearchQuery.of(it).isEmpty() } else null
            if (!sameQuery) {
                bar.jumpTo(0.0f)
                selectedKey = null
                othersOpen = false
            }
            others.clear()
            otherCount = 0
            othersDue = if (query.isEmpty()) 0L else System.nanoTime() + OTHERS_DELAY_NANOS
            regroup()
        } else if (othersDue != 0L && System.nanoTime() >= othersDue) {
            othersDue = 0L
            searchOthers()
            regroup()
        } else if (!query.isEmpty() && signature() != stateSignature) {
            regroup()
        }
    }

    private fun signature(): Int {
        var signature = 1
        for (result in results) {
            val owner = result.entry.owner ?: continue
            signature = signature * 31 + (if (owner.isShown()) 1 else 0) + (if (owner.isActive()) 2 else 0)
        }
        return signature
    }

    private fun searchOthers() {
        others.clear()
        otherCount = 0
        val found = ArrayList<SearchResult>()
        val all = ArrayList<Other>()
        for (other in host.otherIndexes()) {
            other.search(query, found)
            for (result in found) {
                if (!canShowElsewhere(result)) continue
                otherCount++
                all.add(Other(other, result))
            }
        }
        all.sortBy { it.result.tier }
        others.addAll(all.take(MAX_OTHERS))
    }

    private fun canShowElsewhere(result: SearchResult): Boolean {
        val owner = result.entry.owner ?: return true
        if (owner.isShown() || !owner.foundElsewhereByNameOnly()) return true
        if (result.entry.row?.isFoundAnywhere == true) return true
        return result.groupStart >= 0 && result.groupStart < owner.styleName().length
    }

    private fun regroup() {
        stateSignature = signature()
        val old = HashMap<Any, Row>()
        for (row in rows) {
            if (!row.leaving) old[row.key] = row
        }

        val fresh = ArrayList<Row>()
        appendWidgetGroups(fresh, old)
        appendOtherRows(fresh, old)

        for (row in fresh) {
            if (row.kind != Row.WIDGET) continue
            val previous = old[row.key]
            row.appear = previous?.appear ?: 0.0f
            if (previous != null) {
                row.hover = previous.hover
                row.jump = previous.jump
            }
        }

        val kept = fresh.mapTo(HashSet()) { it.key }
        for (i in rows.indices) {
            val row = rows[i]
            if (row.key !in kept && row.appear > 0.01f) {
                row.leaving = true
                fresh.add(minOf(i, fresh.size), row)
            }
        }
        rows.clear()
        rows.addAll(fresh)
        applyFilters()
        if (selectedKey == null || rows.none { it.key == selectedKey && it.selectable() }) {
            selectedKey = rows.firstOrNull(Row::selectable)?.key
        }
    }

    private fun appendWidgetGroups(fresh: MutableList<Row>, old: Map<Any, Row>) {
        val byWidget = IdentityHashMap<Widget, Row>()
        val groups = LinkedHashMap<String, MutableList<Row>>()
        val otherStyles = LinkedHashMap<SettingStyle, MutableList<Row>>()
        val groupRanges = HashMap<String, IntArray>()
        for (result in results) {
            val entry = result.entry
            val setting = entry.row ?: continue
            val widget = widgets?.get(setting) ?: continue
            val row = byWidget[widget] ?: Row(Row.WIDGET, widget).also { created ->
                created.widget = widget
                created.result = result
                byWidget[widget] = created
                addToGroup(created, result, setting, groups, otherStyles, groupRanges)
                if (entry.kind == SearchEntry.Kind.SETTING) setWidgetSnippet(created, result, setting)
            }

            row.all.add(result)
            if (entry.kind == SearchEntry.Kind.SETTING) {
                row.whole = true
            } else {
                val key = entry.key
                if (key != null) {
                    val filter = row.filter ?: HashSet<Any>().also { row.filter = it }
                    filter.add(key)
                }
            }
        }

        for ((name, group) in groups) {
            if (name.isNotEmpty()) fresh.add(title(name, old).also { it.titleRanges = groupRanges[name] })
            fresh.addAll(group)
        }
        if (otherStyles.isNotEmpty()) {
            fresh.add(title("Other " + otherStyles.keys.first().kinds(), old))
            for ((style, group) in otherStyles) {
                fresh.add(carry(Row(Row.STYLE, style), old).also {
                    it.style = style
                    it.title = style.styleName()
                })
                fresh.addAll(group)
            }
        }
    }

    private fun addToGroup(
        row: Row, result: SearchResult, setting: Setting, groups: MutableMap<String, MutableList<Row>>,
        otherStyles: MutableMap<SettingStyle, MutableList<Row>>, groupRanges: MutableMap<String, IntArray>
    ) {
        val entry = result.entry
        val owner = entry.owner
        if (owner != null && !owner.isMultiple() && !owner.isShown()) {
            otherStyles.getOrPut(owner) { ArrayList() }.add(row)
            return
        }

        var group = SectionLayouts.groupOf(setting) ?: setting.group.orEmpty()
        if (owner != null && owner.isMultiple() && entry.group != null) group = entry.group
        val title = if (owner != null && owner.isMultiple() && !owner.isActive()) "$group (off)" else group
        groups.getOrPut(title) { ArrayList() }.add(row)
        if (result.groupStart >= 0 && group == entry.group && title !in groupRanges) {
            groupRanges[title] = intArrayOf(result.groupStart, result.groupEnd)
        }
    }

    private fun setWidgetSnippet(row: Row, result: SearchResult, setting: Setting) {
        when {
            result.snippet != null -> {
                row.snippet = result.snippet
                row.snipA = result.snippetStart
                row.snipB = result.snippetEnd
            }
            result.choice != null -> {
                row.snippet = "Choice: " + result.choice
                row.snipA = 8 + result.choiceStart
                row.snipB = 8 + result.choiceEnd
            }
            !setting.isVisibleIgnoringStyle -> {
                val parent = SectionLayouts.entryOf(setting)?.parent
                row.snippet = if (parent == null) HIDDEN_NOTE else "Shown once \u201c" + parent.label + "\u201d is on"
            }
            else -> {
                val parent = SectionLayouts.entryOf(setting)?.parent
                if (parent != null) row.snippet = "Under \u201c" + parent.label + "\u201d"
            }
        }
    }

    private fun appendOtherRows(fresh: MutableList<Row>, old: Map<Any, Row>) {
        if (query.isEmpty()) return
        if (results.isEmpty()) {
            fresh.add(carry(Row(Row.EMPTY, "empty"), old))
            if (others.isNotEmpty()) {
                fresh.add(title("Found in other sections", old))
                for (other in others) fresh.add(otherRow(other, old))
            }
        } else if (otherCount > 0) {
            fresh.add(carry(Row(Row.MORE, "more"), old))
            if (othersOpen) {
                for (other in others) fresh.add(otherRow(other, old))
            }
        }
    }

    private fun title(text: String, old: Map<Any, Row>): Row =
        carry(Row(Row.TITLE, "t:$text"), old).also { it.title = text }

    private fun otherRow(other: Other, old: Map<Any, Row>): Row =
        carry(Row(Row.OTHER, "o:" + other.index.page + "#" + other.result.entry.order), old).also { it.other = other }

    private fun applyFilters() {
        for (row in rows) {
            if (row.kind != Row.WIDGET || row.leaving) continue
            val list = row.widget as? SearchList ?: continue
            list.searchFilter(if (row.whole) null else row.filter)
        }
    }

    fun clearFilters() {
        for (widget in widgets?.values.orEmpty()) {
            if (widget is SearchList) widget.searchFilter(null)
        }
    }

    fun drawPage(
        x: Float, y: Float, w: Float, h: Float, mx: Float, my: Float,
        mouseFree: Boolean, active: Widget?, dt: Float, accent: Int
    ) {
        val mouseIn = mouseFree && mx >= x - 8.0f && mx < x + w + 8.0f && my >= y && my < y + h
        val hover = mouseIn || active != null
        Ui.pushScissor(x - 10.0f, y, w + 20.0f, h)
        val content = drawRows(
            x, y - bar.scroll, w, y, y + h,
            if (hover) mx else OFFSCREEN, if (hover) my else OFFSCREEN, active, dt, accent
        )
        Ui.popScissor()
        bar.update(content + 10.0f, h, dt)
        bar.draw(x + w + 8.0f, y, h, if (active == null) mx else OFFSCREEN, my, dt, accent)
    }

    fun drawRows(
        x: Float, top: Float, w: Float, clipTop: Float, clipBottom: Float,
        mx: Float, my: Float, active: Widget?, dt: Float, accent: Int
    ): Float {
        lastX = x
        lastW = w
        viewTop = clipTop
        var y = top
        val blocked = host.blocked()
        val now = ClientClock.nanos()
        var index = 0
        while (index < rows.size) {
            val row = rows[index]
            val target = if (row.leaving) 0.0f else 1.0f
            row.appear = if (row.appear < 0.0f) target else Easing.approach(row.appear, target, 14.0f, dt)
            if (row.leaving && row.appear <= 0.003f) {
                rows.removeAt(index)
                continue
            }
            val h = height(row, w) * Easing.outCubic(Easing.clamp01(row.appear))
            row.y = y
            row.h = h
            if (h > 0.5f && y + h > clipTop - 2.0f && y < clipBottom + 2.0f) {
                val clipY = maxOf(y, clipTop)
                Ui.pushScissor(x - 10.0f, clipY, w + 20.0f, minOf(y + h, clipBottom) - clipY)
                Ui.pushAlpha(row.appear * row.appear)
                drawRow(row, x + (1.0f - row.appear) * 10.0f, y, w, mx, my, active, blocked, dt, accent, now)
                Ui.popAlpha()
                Ui.popScissor()
            }
            y += h
            index++
        }
        return y - top
    }

    private fun height(row: Row, w: Float): Float = when (row.kind) {
        Row.TITLE, Row.STYLE -> titleH()
        Row.WIDGET -> {
            val widget = row.widget!!
            widget.w = w - JUMP_W
            widget.height() + (if (row.snippet != null) snippetH() else 0.0f) + 4.0f
        }
        Row.EMPTY -> if (didYouMean != null) 48.0f else 32.0f
        else -> linkH()
    }

    private fun drawRow(
        row: Row, x: Float, y: Float, w: Float, mx: Float, my: Float, active: Widget?,
        blocked: Boolean, dt: Float, accent: Int, now: Long
    ) {
        when (row.kind) {
            Row.TITLE -> drawTitle(row, x, y, w, accent)
            Row.STYLE -> drawStyle(row, x, y, w, mx, my, dt, accent)
            Row.EMPTY -> drawEmpty(x, y, w, mx, my, dt, accent)
            Row.MORE -> drawMore(row, x, y, w, mx, my, dt, accent)
            Row.OTHER -> drawOther(row, x, y, w, mx, my, dt, accent)
            else -> drawWidget(row, x, y, w, mx, my, active, blocked, dt, accent, now)
        }
    }

    private fun drawWidget(
        row: Row, x: Float, y: Float, w: Float, mx: Float, my: Float, active: Widget?,
        blocked: Boolean, dt: Float, accent: Int, now: Long
    ) {
        val widget = row.widget!!
        val selected = row.key == selectedKey
        val pulsing = row.key == pulseKey && now - pulseStart < 1_500_000_000L
        val widgetHeight = widget.height()
        if (selected || pulsing) {
            var alpha = if (selected) 0.1f else 0.0f
            if (pulsing) {
                val t = (now - pulseStart).toFloat() / 1.0E9f
                alpha = maxOf(alpha, (0.14f + 0.12f * sin(t.toDouble() * 9.0).toFloat()) * (1.0f - Easing.smoothstep(0.9f, 1.5f, t)))
            }
            if (alpha > 0.001f) {
                val fill = if (pulsing) ColorUtil.withAlpha(Theme.ACCENT_SOFT_HOVER, minOf(1.0f, alpha / 0.26f)) else Theme.ACCENT_FAINT
                Ui.roundRect(x - 6.0f, y, w + 12.0f, widgetHeight + (if (row.snippet != null) snippetH() else 0.0f) + 2.0f, 8.0f, fill)
            }
            Ui.roundRect(x - 6.0f, y + 5.0f, 2.2f, maxOf(4.0f, widgetHeight - 10.0f), 1.1f, if (selected) Theme.ACCENT else Theme.ACCENT_LINE)
        }

        widget.x = x
        widget.y = y
        widget.w = w - JUMP_W
        widget.appear = 1.0f
        val disabled = blocked || unavailable(row) != null
        Ui.pushAlpha(if (widget !== active && disabled) 0.4f else 1.0f)
        widget.render(if (disabled) OFFSCREEN else mx, if (disabled) OFFSCREEN else my, dt, accent)
        Ui.popAlpha()
        row.snippet?.let { drawSnippet(it, x, y + widgetHeight + 1.0f, w - JUMP_W) }

        val jx = x + w - 10.0f
        val jy = y + minOf(14.0f, widgetHeight / 2.0f)
        val overJump = abs(mx - jx) <= 8.0f && abs(my - jy) <= 8.0f
        row.jump = Easing.approach(row.jump, if (overJump) 1.0f else 0.0f, 18.0f, dt)
        val overRow = mx >= x - 6.0f && mx < x + w + 6.0f && my >= y && my < y + widgetHeight
        row.hover = Easing.approach(row.hover, if (overRow) 1.0f else 0.0f, 16.0f, dt)
        val strength = maxOf(0.35f, row.hover, maxOf(if (selected) 1.0f else 0.0f, row.jump))
        if (row.jump > 0.01f) Ui.circle(jx, jy, 8.0f, ColorUtil.withAlpha(accent, 0.18f * row.jump))
        arrow(jx, jy, ColorUtil.withAlpha(ColorUtil.lerp(Theme.TEXT_MUTED, accent, maxOf(row.jump, if (selected) 0.6f else 0.0f)), strength))
    }

    private fun drawTitle(row: Row, x: Float, y: Float, w: Float, accent: Int) {
        val ty = y + titleH() / 2.0f - 2.0f
        val size = Density.headerText()
        Ui.glow(x + 3.0f, ty + 0.5f, 14.0f, ColorUtil.withAlpha(accent, 0.35f))
        Ui.circle(x + 3.0f, ty + 0.5f, 2.2f * size / 8.2f, accent or OPAQUE)
        val title = row.title!!.uppercase(Locale.ROOT)
        Ui.textMiddle(title, x + 11.0f, ty, size, Theme.TEXT_DIM, true)
        val width = Ui.widthBold(title, size)
        Ui.rect(x + 17.0f + width, ty, maxOf(0.0f, w - 17.0f - width), 0.6f, Theme.DIVIDER)
    }

    private fun useX(row: Row, x: Float, w: Float): Float = x + w - Ui.width(use(row), 8.0f) - 18.0f

    private fun drawStyle(row: Row, x: Float, y: Float, w: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val ty = y + titleH() / 2.0f
        val title = row.title
        Ui.rect(x + 2.0f, ty, 5.0f, 0.8f, Theme.ACCENT_LINE)
        Ui.textMiddle(title, x + 12.0f, ty, 9.2f, Theme.TEXT, true)
        val ux = useX(row, x, w)
        val uw = x + w - ux
        val uh = minOf(17.0f, titleH() - 2.0f)
        val uy = ty - uh / 2.0f
        val over = mx >= ux && mx < ux + uw && my >= uy && my < uy + uh
        row.use = Easing.approach(row.use, if (over) 1.0f else 0.0f, 16.0f, dt)
        Ui.registerControl(ux, uy, uw, uh, "use style $title")
        Ui.roundRect(ux, uy, uw, uh, uh / 2.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, row.use))
        Ui.accentOutline(ux, uy, uw, uh, uh / 2.0f, 1.0f, if (row.use > 0.5f) Theme.ACCENT_HOVER else accent)
        Ui.textMiddle(use(row), ux + 9.0f, ty, 8.0f, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.4f + 0.6f * row.use), false)
        val titleWidth = Ui.widthBold(title, 9.2f)
        Ui.rect(x + 18.0f + titleWidth, ty, maxOf(0.0f, ux - 8.0f - (x + 18.0f + titleWidth)), 0.6f, Theme.DIVIDER)
    }

    private fun drawEmpty(x: Float, y: Float, w: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val query = Ui.ellipsize(text.trim { it <= ' ' }, 9.4f, w * 0.6f, false)
        Ui.textMiddle("No options match \u201c$query\u201d", x, y + 12.0f, 9.4f, Theme.TEXT, false)
        val suggestion = didYouMean ?: return

        val lead = "Did you mean "
        val dx = x + Ui.width(lead, 8.6f)
        val dy = y + 31.0f
        val dw = Ui.widthHeavy(suggestion, 8.6f)
        val over = mx >= dx - 2.0f && mx < dx + dw + 2.0f && my >= dy - 8.0f && my < dy + 8.0f
        didHover = Easing.approach(didHover, if (over) 1.0f else 0.0f, 16.0f, dt)
        Ui.textMiddle(lead, x, dy, 8.6f, Theme.TEXT_DIM, false)
        Ui.textMiddleHeavy(suggestion, dx, dy, 8.6f, accent or OPAQUE)
        Ui.rect(dx, dy + 5.5f, dw, 0.7f, ColorUtil.lerp(Theme.ACCENT_LINE, Theme.ACCENT, didHover))
        Ui.textMiddle("?", dx + dw + 1.0f, dy, 8.6f, Theme.TEXT_DIM, false)
    }

    private fun drawMore(row: Row, x: Float, y: Float, w: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val height = linkH()
        val over = mx >= x - 6.0f && mx < x + w + 6.0f && my >= y && my < y + height
        row.hover = Easing.approach(row.hover, if (over) 1.0f else 0.0f, 16.0f, dt)
        if (row.hover > 0.01f) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, height - 2.0f, 7.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, row.hover))
        }
        val text = "Also in other sections ($otherCount)"
        Ui.textMiddle(text, x, y + height / 2.0f, 8.2f, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.3f + 0.5f * row.hover), false)
        val cx = x + Ui.width(text, 8.2f) + 8.0f
        val cy = y + height / 2.0f
        for (i in -2..2) {
            val k = abs(i) / 2.0f
            val px = if (othersOpen) cx + i * 1.1f else cx + (1.0f - k) * 2.0f - 1.0f
            val py = if (othersOpen) cy + (1.0f - k) * 2.0f - 1.0f else cy + i * 1.1f
            Ui.circle(px, py, 0.65f, Theme.TEXT_MUTED)
        }
    }

    private fun drawOther(row: Row, x: Float, y: Float, w: Float, mx: Float, my: Float, dt: Float, accent: Int) {
        val height = linkH()
        val selected = row.key == selectedKey
        val over = mx >= x - 6.0f && mx < x + w + 6.0f && my >= y && my < y + height
        row.hover = Easing.approach(row.hover, if (over) 1.0f else 0.0f, 16.0f, dt)
        val bg = maxOf(row.hover, if (selected) 0.8f else 0.0f)
        if (bg > 0.01f) {
            Ui.roundRect(x - 6.0f, y + 1.0f, w + 12.0f, height - 2.0f, 7.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, bg))
        }
        if (selected) Ui.roundRect(x - 6.0f, y + 6.0f, 2.2f, height - 12.0f, 1.1f, accent)

        val other = row.other!!
        val section = other.index.title
        val cy = y + height / 2.0f
        Ui.textMiddle(section, x + 4.0f, cy, 8.6f, Theme.TEXT_DIM, true)
        val sx = x + 4.0f + Ui.widthBold(section, 8.6f)
        val path = " \u203a " + other.result.entry.path()
        Ui.textMiddle(Ui.ellipsize(path, 8.6f, w - (sx - x) - JUMP_W, false), sx, cy, 8.6f, Theme.TEXT, false)
        arrow(x + w - 10.0f, cy, ColorUtil.withAlpha(ColorUtil.lerp(Theme.TEXT_MUTED, accent, bg), 0.45f + 0.55f * bg))
    }

    fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        pressed = null
        val blocked = host.blocked()
        for (row in rows) {
            if (row.leaving || row.appear < 0.5f || my < row.y || my >= row.y + row.h) continue
            return when (row.kind) {
                Row.WIDGET -> pressWidget(row, mx, my, button, blocked)
                Row.STYLE -> {
                    if (button == 0 && onUse(row, mx, my)) {
                        row.style!!.show()
                        true
                    } else false
                }
                Row.OTHER -> {
                    if (button == 0) openOther(row.other!!)
                    true
                }
                Row.MORE -> {
                    if (button == 0) {
                        othersOpen = !othersOpen
                        regroup()
                    }
                    true
                }
                Row.EMPTY -> {
                    if (button == 0 && my >= row.y + 22.0f) didYouMean?.let(host::setQuery)
                    true
                }
                else -> false
            }
        }
        return false
    }

    private fun pressWidget(row: Row, mx: Float, my: Float, button: Int, blocked: Boolean): Boolean {
        val widget = row.widget!!
        if (button == 0 && isJumpHit(row, widget, mx, my)) {
            host.reveal(row.result!!, widget)
            return true
        }
        if (blocked || unavailable(row) != null) {
            if (button == 0) ModSounds.gui(Sfx.ERROR)
            return true
        }

        selectedKey = row.key
        if (!widget.mouseDown(mx, my, button)) return false
        pressed = widget
        return true
    }

    private fun isJumpHit(row: Row, widget: Widget, mx: Float, my: Float): Boolean {
        val jx = widget.x + widget.w + 10.0f
        val jy = row.y + minOf(14.0f, widget.height() / 2.0f)
        return abs(mx - jx) <= 8.0f && abs(my - jy) <= 8.0f
    }

    private fun onUse(row: Row, mx: Float, my: Float): Boolean {
        val height = minOf(17.0f, titleH() - 2.0f)
        val x = useX(row, lastX, lastW)
        val width = lastX + lastW - x
        val y = row.y + titleH() / 2.0f - height / 2.0f
        return mx >= x && mx < x + width && my >= y && my < y + height
    }

    fun key(keyCode: Int): Boolean {
        if (keyCode == 208 || keyCode == 200) {
            moveSelection(keyCode == 208)
            return true
        }
        if (keyCode == 28 || keyCode == 156) {
            val row = rows.firstOrNull { it.selectable() && it.key == selectedKey }
            if (row != null) {
                if (row.kind == Row.WIDGET) host.reveal(row.result!!, row.widget!!)
                else openOther(row.other!!)
            }
            return true
        }
        return false
    }

    private fun moveSelection(down: Boolean) {
        val selectable = ArrayList<Row>()
        var at = -1
        for (row in rows) {
            if (!row.selectable()) continue
            if (row.key == selectedKey) at = selectable.size
            selectable.add(row)
        }
        if (selectable.isEmpty()) return
        val next = if (at < 0) {
            if (down) 0 else selectable.lastIndex
        } else {
            (at + if (down) 1 else -1).coerceIn(0, selectable.lastIndex)
        }
        val row = selectable[next]
        selectedKey = row.key
        val top = row.y + bar.scroll - viewTop
        bar.reveal(maxOf(0.0f, top - 26.0f), row.h + 30.0f)
    }

    private fun openOther(other: Other) {
        host.openOther(other.index.page, text, other.result.entry)
    }

    fun highlight(entry: SearchEntry?) {
        for (row in rows) {
            if (row.kind != Row.WIDGET || row.leaving || row.all.none { it.entry === entry }) continue
            selectedKey = row.key
            pulseKey = row.key
            pulseStart = ClientClock.nanos()
            return
        }
    }

    fun widgetForTest(label: String?): Widget? {
        for (row in rows) {
            if (row.kind == Row.WIDGET && !row.leaving && row.all.any { it.entry.label.equals(label, ignoreCase = true) }) return row.widget
        }
        return null
    }

    fun widgetForTest(setting: Setting?): Widget? {
        val widget = if (setting == null) null else widgets?.get(setting)
        if (widget == null) return null
        return if (rows.any { it.kind == Row.WIDGET && !it.leaving && it.widget === widget }) widget else null
    }

    fun useStyleForTest(style: String?): Boolean {
        val row = rows.firstOrNull { it.kind == Row.STYLE && !it.leaving && it.title.equals(style, ignoreCase = true) } ?: return false
        row.style!!.show()
        return true
    }

    fun openOtherForTest(index: Int): Boolean {
        var n = 0
        for (row in rows) {
            if (row.kind != Row.OTHER || row.leaving || n++ != index) continue
            openOther(row.other!!)
            return true
        }
        return false
    }

    fun openOtherForTest(page: String?): Boolean {
        val row = rows.firstOrNull { it.kind == Row.OTHER && !it.leaving && it.other!!.index.page == page } ?: return false
        openOther(row.other!!)
        return true
    }

    fun tooltip(mx: Float, my: Float): String? {
        for (row in rows) {
            if (row.leaving || row.appear < 0.5f || my < row.y || my >= row.y + row.h) continue
            return when (row.kind) {
                Row.WIDGET -> widgetTooltip(row, mx, my)
                Row.STYLE -> if (onUse(row, mx, my)) {
                    val style = row.style!!
                    "Makes " + style.styleName() + " the selected " + style.kind()
                } else null
                Row.OTHER -> "Open " + row.other!!.index.title + " and show it there"
                Row.MORE -> if (othersOpen) "Hide the matches of the other sections" else "Show the best matches of the other sections"
                else -> null
            }
        }
        return null
    }

    private fun widgetTooltip(row: Row, mx: Float, my: Float): String? {
        val widget = row.widget!!
        if (isJumpHit(row, widget, mx, my)) {
            val owner = row.result!!.entry.owner
            return if (owner != null && !owner.isShown() && !owner.isMultiple()) {
                "Use " + owner.styleName() + " and show this option in the section"
            } else "Show in the section (Enter)"
        }
        return unavailable(row) ?: widget.tooltip(mx, my)
    }

    interface Host {
        fun reveal(result: SearchResult, widget: Widget)

        fun openOther(page: String?, query: String, entry: SearchEntry)

        fun setQuery(text: String)

        fun blocked(): Boolean

        fun otherIndexes(): List<SearchIndex>
    }

    class Other(@JvmField val index: SearchIndex, @JvmField val result: SearchResult)

    private class Row(val kind: Int, val key: Any) {
        var title: String? = null
        var titleRanges: IntArray? = null
        var style: SettingStyle? = null
        var widget: Widget? = null
        var result: SearchResult? = null
        val all = ArrayList<SearchResult>()
        var filter: MutableSet<Any>? = null
        var whole = false
        var snippet: String? = null
        var snipA = 0
        var snipB = 0
        var other: Other? = null
        var appear = -1.0f
        var hover = 0.0f
        var jump = 0.0f
        var use = 0.0f
        var leaving = false
        var y = 0.0f
        var h = 0.0f

        fun selectable(): Boolean = !leaving && (kind == WIDGET || kind == OTHER)

        companion object {
            const val TITLE = 0
            const val STYLE = 1
            const val WIDGET = 2
            const val EMPTY = 3
            const val OTHER = 4
            const val MORE = 5
        }
    }

    companion object {
        const val JUMP_W = 20.0f
        private const val HIDDEN_NOTE = "Shown in the section once the option it belongs to is on"
        private const val OFFSCREEN = -10000.0f
        private const val MAX_OTHERS = 5
        private const val OTHERS_DELAY_NANOS = 110_000_000L
        private const val OPAQUE = 0xFF000000.toInt()

        private fun titleH(): Float = Density.header()

        private fun linkH(): Float = if (Density.compact()) Density.row() + 2.0f else 22.0f

        private fun snippetH(): Float = if (Density.compact()) 11.0f else 13.0f

        private fun carry(row: Row, old: Map<Any, Row>): Row {
            val previous = old[row.key]
            row.appear = previous?.appear ?: 0.0f
            if (previous != null) {
                row.hover = previous.hover
                row.use = previous.use
            }
            return row
        }

        private fun use(row: Row): String = "Use this " + (row.style?.kind() ?: "style")

        private fun unavailable(row: Row): String? = row.result?.entry?.row?.unavailableReason()

        private fun arrow(cx: Float, cy: Float, color: Int) {
            for (i in 0..6) {
                val t = i / 6.0f
                Ui.circle(cx - 3.2f + t * 6.4f, cy + 3.2f - t * 6.4f, 0.7f, color)
            }
            for (i in 1..4) {
                val t = i * 0.9f
                Ui.circle(cx + 3.2f - t, cy - 3.2f, 0.7f, color)
                Ui.circle(cx + 3.2f, cy - 3.2f + t, 0.7f, color)
            }
        }

        private fun drawSnippet(text: String, x: Float, y: Float, w: Float) {
            val size = if (Density.compact()) 7.2f else 7.8f
            Ui.text(Ui.ellipsize(text, size, w, false), x, y, size, Theme.TEXT_MUTED)
        }
    }
}
