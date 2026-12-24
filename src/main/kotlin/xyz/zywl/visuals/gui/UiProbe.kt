/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale

object UiProbe {
    private var recording = false
    private var inert = 0
    private var basePx = 0.0f
    private val items = ArrayList<Item>()

    @JvmField
    var overlay = false

    @JvmStatic
    fun begin() {
        items.clear()
        inert = 0
        basePx = Ui.px
        recording = true
    }

    @JvmStatic
    fun end() {
        recording = false
        inert = 0
    }

    @JvmStatic
    fun recording(): Boolean = recording

    @JvmStatic
    fun pushInert() {
        inert++
    }

    @JvmStatic
    fun popInert() {
        if (inert > 0) inert--
    }

    @JvmStatic
    fun items(): MutableList<Item> = items

    @JvmStatic
    fun add(x: Float, y: Float, w: Float, h: Float, label: String?, text: Boolean) {
        if (!recording || inert > 0 || Ui.px != basePx || w <= 0.5f || h <= 0.5f || Ui.alpha() < 0.5f) return
        val clip = Ui.currentClip()
        if (clip == null) {
            items.add(Item(x, y, w, h, label ?: "", text))
            return
        }
        val x1 = Math.max(x, clip[0])
        val y1 = Math.max(y, clip[1])
        val x2 = Math.min(x + w, clip[0] + clip[2])
        val y2 = Math.min(y + h, clip[1] + clip[3])
        if (x2 - x1 <= 0.5f || y2 - y1 <= 0.5f) return
        items.add(Item(x1, y1, x2 - x1, y2 - y1, label ?: "", text))
    }

    @JvmStatic
    @JvmSuppressWildcards
    fun overlaps(items: List<Item>): MutableList<Overlap> {
        val out = ArrayList<Overlap>()
        for (i in items.indices) {
            val a = items[i]
            for (j in i + 1 until items.size) {
                val b = items[j]
                val area = a.overlapArea(b)
                if (area < 1.0f) continue
                if (a.text && b.text) {
                    if (a.label == b.label && Math.abs(a.x - b.x) < 2.0f && Math.abs(a.y - b.y) < 2.0f) continue
                } else if (!a.text && !b.text) {
                    if (a.contains(b, 0.5f) || b.contains(a, 0.5f)) continue
                } else {
                    val text = if (a.text) a else b
                    val control = if (a.text) b else a
                    if (control.contains(text, 1.0f) || text.contains(control, 0.5f)) continue
                }
                out.add(Overlap(a, b, area))
            }
        }
        return out
    }

    @JvmStatic
    fun drawOverlay() {
        val bad = overlaps(items)
        val red = Collections.newSetFromMap(IdentityHashMap<Item, Boolean>())
        for (overlap in bad) {
            red.add(overlap.a)
            red.add(overlap.b)
        }
        for (item in items) {
            val flagged = item in red
            val color = if (flagged) -53200 else if (item.text) 1883291903 else -1606353024
            Ui.outline(item.x, item.y, item.w, item.h, 0.0f, if (flagged) 1.0f else 0.5f, color)
        }
        if (bad.isNotEmpty()) {
            val caption = if (bad.size == 1) " overlap" else " overlaps"
            Ui.textMiddle("${bad.size}$caption", 6.0f, 8.0f, 8.0f, -44976, true)
        }
    }

    class Item internal constructor(
        @JvmField val x: Float,
        @JvmField val y: Float,
        @JvmField val w: Float,
        @JvmField val h: Float,
        @JvmField val label: String,
        @JvmField val text: Boolean
    ) {
        fun contains(other: Item, slack: Float): Boolean =
            other.x >= x - slack && other.y >= y - slack &&
                other.x + other.w <= x + w + slack && other.y + other.h <= y + h + slack

        fun overlapArea(other: Item): Float {
            val ix = Math.min(x + w, other.x + other.w) - Math.max(x, other.x)
            val iy = Math.min(y + h, other.y + other.h) - Math.max(y, other.y)
            return if (ix > 0.0f && iy > 0.0f) ix * iy else 0.0f
        }

        override fun toString(): String =
            String.format(Locale.ROOT, "%s '%s' at %.1f,%.1f %.1fx%.1f", if (text) "text" else "control", label, x, y, w, h)
    }

    class Overlap internal constructor(
        @JvmField val a: Item,
        @JvmField val b: Item,
        @JvmField val area: Float
    ) {
        override fun toString(): String = String.format(Locale.ROOT, "%s overlaps %s (%.1f units²)", a, b, area)
    }
}
