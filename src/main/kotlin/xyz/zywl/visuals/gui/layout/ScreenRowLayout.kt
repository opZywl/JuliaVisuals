package xyz.zywl.visuals.gui.layout

import java.util.function.IntPredicate
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.widget.HeaderWidget
import xyz.zywl.visuals.gui.widget.Widget

/** Local settings geometry; keeps visibility and drawing in the owning screen. */
internal class ScreenRowLayout(
    private val widgets: List<Widget>,
    private val headers: List<HeaderWidget?>,
    private val depths: List<Int>,
    private val shows: IntPredicate,
    private val packable: IntPredicate,
    private val painter: Painter,
) {
    fun interface Painter {
        fun draw(index: Int, x: Float, y: Float, width: Float, dt: Float)
    }

    fun draw(from: Int, to: Int, x: Float, startY: Float, width: Float, dt: Float): Float {
        val gap = Density.gap()
        val compact = Density.compact()
        var y = startY
        var i = from
        while (i < to) {
            val widget = widgets[i]
            if (widget.appear <= 0.003f) {
                i++
                continue
            }
            val indent = depths[i] * GUTTER
            if (compact && packable.test(i)) {
                val run = ArrayList<Int>()
                val next = scan(i, to, { !(widgets[it].appear <= 0.003f) }) { run.add(it) }
                val available = width - indent
                val per = Density.togglesPerRow(available).coerceAtLeast(1)
                val cell = (available - (per - 1) * GUTTER) / per
                var row = 0
                while (row < run.size) {
                    val count = minOf(per, run.size - row)
                    var height = 0f
                    var appear = 0f
                    for (col in 0 until count) {
                        val member = widgets[run[row + col]]
                        height = maxOf(height, member.height() * member.appear)
                        appear = maxOf(appear, member.appear)
                    }
                    for (col in 0 until count) {
                        painter.draw(run[row + col], x + indent + col * (cell + GUTTER), y, cell, dt)
                    }
                    y += height + gap * appear
                    row += per
                }
                i = next
            } else {
                val height = widget.height() * widget.appear
                painter.draw(i, x + indent, y, width - indent, dt)
                y += height + gap * widget.appear
                i++
            }
        }
        return y
    }

    fun measure(from: Int, to: Int, width: Float): Float {
        val gap = Density.gap()
        var y = 0f
        var i = from
        while (i < to) {
            if (!shows.test(i)) {
                i++
                continue
            }
            val indent = depths[i] * GUTTER
            if (Density.compact() && packable.test(i)) {
                var count = 0
                var height = 0f
                val next = scan(i, to, { shows.test(it) }) {
                    count++
                    height = maxOf(height, widgets[it].height())
                }
                val per = Density.togglesPerRow(width - indent).coerceAtLeast(1)
                y += ((count + per - 1) / per) * (height + gap)
                i = next
            } else {
                val widget = widgets[i]
                widget.w = width - indent
                y += widget.height() + gap
                i++
            }
        }
        return y
    }

    private inline fun scan(first: Int, until: Int, visible: (Int) -> Boolean, visit: (Int) -> Unit): Int {
        val depth = depths[first]
        val header = headers[first]
        var i = first
        while (i < until) {
            if (visible(i)) {
                if (!packable.test(i) || depths[i] != depth || headers[i] !== header) break
                visit(i)
            }
            i++
        }
        return i
    }

    companion object {
        private const val GUTTER = 14f

        /** Returns the first minimum, keeping equal-height layouts deterministic. */
        @JvmStatic
        fun balancedIndex(heights: FloatArray): Int {
            require(heights.size >= 2)
            var total = 0f
            for (height in heights) total += height
            var firstColumn = 0f
            var best = Float.MAX_VALUE
            var index = 1
            for (i in 1 until heights.size) {
                firstColumn += heights[i - 1]
                val worst = maxOf(firstColumn, total - firstColumn)
                if (worst < best) {
                    best = worst
                    index = i
                }
            }
            return index
        }
    }
}
