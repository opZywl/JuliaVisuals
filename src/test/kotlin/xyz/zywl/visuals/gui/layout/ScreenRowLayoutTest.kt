package xyz.zywl.visuals.gui.layout

import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.zywl.visuals.gui.widget.Widget

class ScreenRowLayoutTest {
    private class Row(private val fixed: Float, opacity: Float = 1f) : Widget() {
        init { appear = opacity }
        override fun height() = fixed
        override fun render(mx: Float, my: Float, dt: Float, accent: Int) = Unit
    }

    @Test fun keepsCompactRowsTogetherAcrossHiddenRowsButNotAcrossIndentation() {
        val widgets = listOf(Row(12f), Row(1000f, 0.003f), Row(20f, 0.5f), Row(30f))
        val calls = ArrayList<List<Number>>()
        val rows = ScreenRowLayout(widgets, List(4) { null }, listOf(0, 0, 0, 1),
            { it != 1 }, { true }) { i, x, y, w, _ -> calls.add(listOf(i, x, y, w)) }

        assertEquals(52f, rows.measure(0, 4, 240f), 0f)
        assertEquals(49f, rows.draw(0, 4, 10f, 5f, 240f, 0f), 0f)
        assertEquals(listOf(listOf<Number>(0, 10f, 5f, 113f),
            listOf<Number>(2, 137f, 5f, 113f), listOf<Number>(3, 24f, 18f, 226f)), calls)
    }

    @Test fun singleRowsMeasureAfterSettingWidthAndKeepAnimatedSpacing() {
        val widget = Row(20f, 0.5f)
        val rows = ScreenRowLayout(listOf(widget), listOf(null), listOf(2), { true }, { false }) { _, x, _, w, _ ->
            assertEquals(28f, x, 0f)
            assertEquals(172f, w, 0f)
        }
        assertEquals(21f, rows.measure(0, 1, 200f), 0f)
        assertEquals(172f, widget.w, 0f)
        assertEquals(10.5f, rows.draw(0, 1, 0f, 0f, 200f, 0f), 0f)
    }

    @Test fun balancesColumnsAndRetainsTheFirstTie() {
        assertEquals(2, ScreenRowLayout.balancedIndex(floatArrayOf(10f, 30f, 40f)))
        assertEquals(1, ScreenRowLayout.balancedIndex(floatArrayOf(10f, 10f, 10f)))
    }
}
