package xyz.zywl.visuals.gui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JumpChipLayoutTest {
    @Test fun itKeepsDensityPaddingWhenEveryShortcutFits() {
        val result = JumpChipLayout.measure(floatArrayOf(20f, 40f, 52f), 7f, 20f, 250f, 16f)
        assertEquals(7f, result.padding, 0f)
        assertEquals(Float.MAX_VALUE, result.widthCap, 0f)
        assertEquals(3, result.visibleCount)
        assertFalse(result.hasOverflow)
        assertEquals(-10000f, result.overflowX, 0f)
    }

    @Test fun itCompactsPaddingBeforeCappingWidths() {
        val labels = floatArrayOf(50f, 30f, 20f)
        val compacted = JumpChipLayout.measure(labels, 9f, 10f, 156f, 14f)
        assertEquals(4f, compacted.padding, 0f)
        assertEquals(Float.MAX_VALUE, compacted.widthCap, 0f)
        assertFalse(compacted.hasOverflow)
        val capped = JumpChipLayout.measure(labels, 9f, 10f, 144f, 14f)
        assertEquals(128f / 3f - 4f, capped.widthCap, 0f)
        assertEquals(3, capped.visibleCount)
        assertFalse(capped.hasOverflow)
    }

    @Test fun itReservesTheEllipsisAndShowsOnlyAContiguousPrefix() {
        val result = JumpChipLayout.measure(FloatArray(10) { 80f }, 6f, 20f, 104f, 14f)
        assertEquals(18f, result.widthCap, 0f)
        assertEquals(2, result.visibleCount)
        assertTrue(result.hasOverflow)
        assertEquals(64f, result.overflowX, 0f)
        assertEquals(20f, result.overflowWidth, 0f)
    }

    @Test fun itSupportsOnlyTheEllipsisWhenNoChipFits() {
        val result = JumpChipLayout.measure(FloatArray(8) { 80f }, 7f, 20f, 50f, 14f)
        assertEquals(0, result.visibleCount)
        assertTrue(result.hasOverflow)
        assertEquals(20f, result.overflowX, 0f)
    }
}
