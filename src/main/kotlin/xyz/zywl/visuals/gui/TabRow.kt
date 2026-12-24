/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.IdentityHashMap
import kotlin.math.exp
import xyz.zywl.visuals.gui.layout.LayoutPage
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class TabRow {
    @JvmField var x = 0.0f
    @JvmField var y = 0.0f
    @JvmField var w = 0.0f
    @JvmField var h = 0.0f
    @JvmField var mode = FULL
    @JvmField var forcedMode = -1
    @JvmField val boxes: MutableList<Box> = ArrayList()
    @JvmField val overflow: MutableList<LayoutPage> = ArrayList()
    @JvmField var moreX = OFFSCREEN
    @JvmField var moreW = 0.0f

    private var litX = Float.NaN
    private var litW = 0.0f
    private var litFor: LayoutPage? = null
    private var moreHover = 0.0f
    private val animation = IdentityHashMap<LayoutPage, FloatArray>()

    fun text(): Float = when {
        Density.dense() -> 7.4f
        Density.compact() -> 8.0f
        else -> 8.6f
    }

    private fun icon(): Float = h * 0.48f

    private fun dotR(): Float = if (Density.dense()) 2.2f else 2.6f

    private fun pad(): Float = when {
        Density.dense() -> 5.5f
        Density.compact() -> 6.5f
        else -> 8.0f
    }

    private fun tabW(page: LayoutPage, labelW: Float, countW: Float): Float {
        val dot = page.tab!!.switch != null
        val pad = if (labelW < 0.0f) pad() * 0.75f else pad()
        val label = if (labelW < 0.0f) 0.0f else ICON_GAP + labelW
        val dotWidth = if (dot) DOT_GAP + dotR() * 2.0f else 0.0f
        return Math.max(pad + icon() + label + countW + dotWidth + pad, h)
    }

    private fun countW(count: Int): Float =
        if (count < 0) 0.0f else 5.0f + Math.max(h * 0.62f, Ui.width(count.toString(), 7.0f) + 7.0f)

    @JvmSuppressWildcards
    fun layout(tabs: List<LayoutPage>, open: LayoutPage?, counts: IntArray?, x: Float, y: Float, w: Float, h: Float) {
        this.x = x
        this.y = y
        this.w = w
        this.h = h
        boxes.clear()
        overflow.clear()
        moreX = OFFSCREEN
        if (tabs.isEmpty()) return

        val ts = text()
        val label = FloatArray(tabs.size)
        val countWidths = FloatArray(tabs.size)
        for (i in tabs.indices) {
            label[i] = Ui.width(tabs[i].tab!!.name, ts)
            countWidths[i] = countW(counts?.get(i) ?: -1)
        }
        val sumIcons = sum(tabs, label, countWidths, -1.0f, true)
        val want = forcedMode
        val minLabel = Ui.width("Abcd…", ts)
        var room = w
        if (want == MORE) {
            room = Math.min(room, sumIcons * 0.55f)
        } else if (want == SHORT) {
            room = Math.min(room, (sum(tabs, label, countWidths, Float.MAX_VALUE, true) +
                sum(tabs, label, countWidths, minLabel, true)) / 2.0f)
        }

        var maxLabel = Float.MAX_VALUE
        var utilityIcon = false
        if (want == FULL || want < 0 && sum(tabs, label, countWidths, Float.MAX_VALUE, false) <= room) {
            mode = FULL
        } else if (want < 0 && sum(tabs, label, countWidths, Float.MAX_VALUE, true) <= room) {
            mode = FULL
            utilityIcon = true
        } else if (want == SHORT || want < 0 && sum(tabs, label, countWidths, minLabel, true) <= room) {
            mode = SHORT
            utilityIcon = true
            maxLabel = shortenedLabel(tabs, label, countWidths, room, minLabel)
        } else {
            mode = if (want == ICONS || want < 0 && sumIcons <= room) ICONS else MORE
        }

        val moreRoom = if (mode == MORE) h + 6.0f + GAP else 0.0f
        var cx = x
        var openPlaced = false
        val openIndex = if (open != null) tabs.indexOf(open) else -1
        for ((i, page) in tabs.withIndex()) {
            val lw = when {
                utilityIcon && utility(page, i) -> -1.0f
                mode == FULL -> label[i]
                mode == SHORT -> Math.min(label[i], maxLabel)
                else -> -1.0f
            }
            val tw = tabW(page, lw, countWidths[i])
            val div = if (utility(page, i)) DIVIDER else 0.0f
            val last = i == tabs.lastIndex
            if (mode == MORE) {
                var reserve = 0.0f
                if (!openPlaced && open != null && page !== open && openIndex > i) {
                    reserve = tabW(open, -1.0f, countWidths[openIndex]) + GAP
                }
                val fits = cx + div + tw + (if (last) 0.0f else moreRoom) + reserve <= x + room + 0.01f
                if (!fits && page !== open) {
                    overflow.add(page)
                    continue
                }
            }
            val tab = page.tab!!
            val box = Box(page)
            cx += div
            box.x = cx
            box.w = tw
            box.label = when {
                lw < 0.0f -> null
                lw < label[i] - 0.5f -> Ui.ellipsize(tab.name, ts, lw, false)
                else -> tab.name
            }
            if (tab.switch != null) {
                box.dotX = cx + tw - (if (lw < 0.0f) pad() * 0.75f else pad()) - dotR()
            }
            boxes.add(box)
            if (page === open) openPlaced = true
            cx += tw + GAP
        }
        if (overflow.isNotEmpty()) {
            moreW = h + 6.0f
            moreX = cx
        }
    }

    private fun sum(
        tabs: List<LayoutPage>, label: FloatArray, countWidths: FloatArray, maxLabel: Float, utilityIcon: Boolean,
    ): Float {
        var sum = GAP * (tabs.size - 1)
        for ((i, page) in tabs.withIndex()) {
            val utility = utility(page, i)
            if (utility) sum += DIVIDER
            val lw = if (maxLabel < 0.0f || utilityIcon && utility) -1.0f else Math.min(label[i], maxLabel)
            sum += tabW(page, lw, countWidths[i])
        }
        return sum
    }

    private fun shortenedLabel(tabs: List<LayoutPage>, label: FloatArray, countWidths: FloatArray, room: Float, minLabel: Float): Float {
        var lo = minLabel
        var hi = 0.0f
        for (width in label) hi = Math.max(hi, width)
        repeat(18) {
            val mid = (lo + hi) / 2.0f
            if (sum(tabs, label, countWidths, mid, true) <= room) lo = mid else hi = mid
        }
        return lo
    }

    private fun anim(page: LayoutPage): FloatArray = animation.getOrPut(page) { floatArrayOf(0.0f, -1.0f, 0.0f) }

    @JvmSuppressWildcards
    fun draw(open: LayoutPage?, counts: IntArray?, tabs: List<LayoutPage>, sectionOn: Boolean,
             mx: Float, my: Float, free: Boolean, dt: Float, accent: Int) {
        val ts = text()
        val ic = icon()
        val radius = dotR()
        val openBox = boxes.lastOrNull { it.page === open }
        if (openBox != null) {
            val previous = litFor
            if (litX.isNaN() || previous == null || !tabs.contains(previous)) {
                litX = openBox.x
                litW = openBox.w
            } else {
                val k = 1.0f - exp((-dt * 18.0f).toDouble()).toFloat()
                litX += (openBox.x - litX) * k
                litW += (openBox.w - litW) * k
            }
            litFor = open
            Ui.roundRect(litX, y, litW, h, h / 2.0f, Theme.ACCENT_SOFT)
            Ui.accentOutline(litX, y, litW, h, h / 2.0f, 1.0f, accent)
        }
        for (box in boxes) {
            val page = box.page
            val tab = page.tab!!
            val i = tabs.indexOf(page)
            val count = if (counts == null || i < 0) -1 else counts[i]
            val a = anim(page)
            val over = free && mx >= box.x && mx < box.x + box.w && my >= y && my < y + h
            val overDot = over && onDot(box, mx, my)
            a[0] = Easing.approach(a[0], if (over && !overDot) 1.0f else 0.0f, 16.0f, dt)
            val switch = tab.switch
            val on = if (switch != null && switch.get()) 1.0f else 0.0f
            a[1] = if (a[1] < 0.0f) on else Easing.approach(a[1], on, 14.0f, dt)
            a[2] = Easing.approach(a[2], if (overDot) 1.0f else 0.0f, 18.0f, dt)
            val isOpen = page === open
            if (tab.dividerBefore() && i > 0) {
                Ui.rect(box.x - 4.5f - 0.4f, y + h * 0.2f, 0.8f, h * 0.6f, Theme.DIVIDER)
            }
            Ui.registerControl(box.x, y, box.w, h, "tab ${tab.name}")
            Ui.pushAlpha(if (count == 0) 0.42f else 1.0f)
            if (!isOpen) {
                Ui.surface(box.x, y, box.w, h, h / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, a[0]))
            }
            val tc = if (isOpen) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, a[0])
            val label = box.label
            val pad = if (label == null) pad() * 0.75f else pad()
            val ix = if (label == null && switch == null) box.x + (box.w - ic) / 2.0f else box.x + pad
            IslandIcons.draw(tab.icon, ix, y + (h - ic) / 2.0f, ic, if (isOpen) accent else tc)
            var tx = ix + ic + ICON_GAP
            if (label != null) {
                Ui.textMiddle(label, tx, y + h / 2.0f, ts, tc, isOpen)
                tx += Ui.width(label, ts)
            } else {
                tx -= ICON_GAP
            }
            if (count >= 0) {
                val value = count.toString()
                val pw = Math.max(h * 0.62f, Ui.width(value, 7.0f) + 7.0f)
                val ph = h * 0.62f
                val px = tx + 5.0f
                Ui.roundRect(px, y + (h - ph) / 2.0f, pw, ph, ph / 2.0f,
                    if (count > 0) Theme.ACCENT_SOFT else Theme.SURFACE_HOVER)
                Ui.textMiddle(value, px + (pw - Ui.width(value, 7.0f)) / 2.0f, y + h / 2.0f, 7.0f,
                    if (count > 0) Theme.TEXT else Theme.TEXT_MUTED, false)
            }
            if (!box.dotX.isNaN()) dot(box.dotX, y + h / 2.0f, radius, a[1], a[2], accent, sectionOn)
            Ui.popAlpha()
        }
        if (moreX > -5000.0f) {
            val over = free && mx >= moreX && mx < moreX + moreW && my >= y && my < y + h
            moreHover = Easing.approach(moreHover, if (over) 1.0f else 0.0f, 16.0f, dt)
            val anyOpen = open != null && overflow.contains(open)
            Ui.registerControl(moreX, y, moreW, h, "tabs ⋯")
            if (anyOpen) {
                Ui.roundRect(moreX, y, moreW, h, h / 2.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(moreX, y, moreW, h, h / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(moreX, y, moreW, h, h / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, moreHover))
            }
            val color = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, moreHover)
            for (i in -1..1) Ui.circle(moreX + moreW / 2.0f + i * 3.6f, y + h / 2.0f, 1.2f, color)
        }
    }

    fun onDot(box: Box, mx: Float, my: Float): Boolean {
        if (box.dotX.isNaN()) return false
        val half = Math.max(6.0f, dotR() + 3.5f)
        return Math.abs(mx - box.dotX) <= half && Math.abs(my - (y + h / 2.0f)) <= Math.max(half, h / 2.0f)
    }

    fun at(mx: Float, my: Float): Box? {
        if (my < y || my >= y + h) return null
        return boxes.firstOrNull { mx >= it.x && mx < it.x + it.w }
    }

    fun onMore(mx: Float, my: Float): Boolean =
        moreX > -5000.0f && mx >= moreX && mx < moreX + moreW && my >= y && my < y + h

    fun contains(mx: Float, my: Float): Boolean = my >= y && my < y + h && mx >= x && mx < x + w

    @JvmSuppressWildcards
    fun tooltip(mx: Float, my: Float, counts: IntArray?, tabs: List<LayoutPage>): String? {
        if (onMore(mx, my)) return "${overflow.size} more " + (if (overflow.size == 1) "tab" else "tabs")
        val box = at(mx, my) ?: return null
        val tab = box.page.tab!!
        val switch = tab.switch
        if (onDot(box, mx, my)) return "Turn ${tab.name}" + (if (switch!!.get()) " off" else " on")
        val i = tabs.indexOf(box.page)
        val count = when {
            counts == null || i < 0 -> ""
            counts[i] == 0 -> " (no matches)"
            counts[i] == 1 -> " (1 match)"
            else -> " (${counts[i]} matches)"
        }
        val state = if (switch == null) "" else if (switch.get()) ": on" else ": off"
        return if (box.label != tab.name || count.isNotEmpty()) tab.name + state + count else null
    }

    fun hoverTarget(mx: Float, my: Float): Any? {
        if (onMore(mx, my)) return "tabs ⋯"
        val box = at(mx, my) ?: return null
        return if (onDot(box, mx, my)) anim(box.page) else box.page
    }

    fun reset() {
        litX = Float.NaN
        litFor = null
        animation.clear()
    }

    class Box(@JvmField val page: LayoutPage) {
        @JvmField var x = 0.0f
        @JvmField var w = 0.0f
        @JvmField var label: String? = null
        @JvmField var dotX = Float.NaN
    }

    companion object {
        const val FULL = 0
        const val SHORT = 1
        const val ICONS = 2
        const val MORE = 3

        private const val OFFSCREEN = -10000.0f
        private const val GAP = 4.0f
        private const val DIVIDER = 9.0f
        private const val ICON_GAP = 4.0f
        private const val DOT_GAP = 5.0f

        @JvmStatic
        fun height(): Float = when {
            Density.dense() -> 17.0f
            Density.compact() -> 20.0f
            else -> 24.0f
        }

        private fun utility(page: LayoutPage, index: Int): Boolean = page.tab!!.dividerBefore() && index > 0

        @JvmStatic
        fun dot(cx: Float, cy: Float, radius: Float, on: Float, hover: Float, accent: Int, sectionOn: Boolean) {
            Ui.pushAlpha(if (sectionOn) 1.0f else 0.5f)
            if (hover > 0.01f) {
                val ring = ColorUtil.lerp(Theme.TEXT_DIM, accent, on)
                Ui.circle(cx, cy, radius + 3.0f * hover, ColorUtil.withAlpha(ring, 0.16f * hover))
                Ui.outline(cx - radius - 3.0f, cy - radius - 3.0f, (radius + 3.0f) * 2.0f,
                    (radius + 3.0f) * 2.0f, radius + 3.0f, 0.8f, ColorUtil.withAlpha(ring, 0.7f * hover))
            }
            if (on > 0.01f) Ui.glow(cx, cy, radius * 5.0f, ColorUtil.withAlpha(accent, 0.4f * on))
            Ui.circle(cx, cy, radius, ColorUtil.lerp(Theme.TEXT_DIM, accent, on))
            Ui.popAlpha()
        }
    }
}
