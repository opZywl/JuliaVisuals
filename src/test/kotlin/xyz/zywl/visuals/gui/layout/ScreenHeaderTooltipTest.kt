package xyz.zywl.visuals.gui.layout

import org.junit.Assert.*
import org.junit.Test

class ScreenHeaderTooltipTest {
    @Test fun wideHeaderKeepsLabelsInVisualOrder() {
        val layout = ScreenHeaderLayout()
        val boxes = ArrayList<FloatArray>()
        layout.place(500f, 100f, 5f, 20f, false, 30f, 40f, -1f, floatArrayOf(50f, 25f), boxes)
        assertFalse(layout.headerIcons)
        assertFalse(layout.actionsIconOnly)
        assertEquals(58f, layout.moveW, 0f)
        assertEquals(68f, layout.resetW, 0f)
        assertEquals(ScreenHeaderLayout.HIDDEN, layout.testX, 0f)
        assertArrayEquals(floatArrayOf(225f, 5f, 78f, 20f), boxes[0], 0f)
        assertArrayEquals(floatArrayOf(309f, 5f, 53f, 20f), boxes[1], 0f)
    }

    @Test fun compressesActionsBeforeCompressingBuiltInControls() {
        val layout = ScreenHeaderLayout()
        val boxes = ArrayList<FloatArray>()
        val labels = floatArrayOf(50f, 25f)
        layout.place(320f, 100f, 5f, 20f, false, 30f, 40f, -1f, labels, boxes)
        assertFalse(layout.headerIcons)
        assertTrue(layout.actionsIconOnly)
        assertEquals(58f, layout.moveW, 0f)
        assertEquals(20f, boxes[0][2], 0f)

        layout.place(210f, 100f, 5f, 20f, false, 30f, 40f, -1f, labels, boxes)
        assertTrue(layout.headerIcons)
        assertTrue(layout.actionsIconOnly)
        assertEquals(20f, layout.moveW, 0f)
        assertEquals(2, boxes.size)
    }

    @Test fun denseHeaderUsesOneIconPassEvenIfSpaceIsTight() {
        val layout = ScreenHeaderLayout()
        val boxes = ArrayList<FloatArray>()
        layout.place(120f, 100f, 5f, 16f, true, -1f, 0f, -1f, floatArrayOf(0f), boxes)
        assertFalse(layout.headerIcons)
        assertTrue(layout.actionsIconOnly)
        assertEquals(16f, layout.resetW, 0f)
        assertEquals(16f, boxes.single()[2], 0f)
        layout.place(120f, 100f, 5f, 16f, true, -1f, -1f, -1f, floatArrayOf(), boxes)
        assertTrue(boxes.isEmpty())
    }

    @Test fun tooltipWaitsForHoverAndResetsOnChangeOrHide() {
        val tip = ScreenTooltip()
        tip.update("Move HUD", 1f)
        assertFalse(tip.ready())
        tip.update("Move HUD", .44f)
        assertFalse(tip.ready())
        tip.update("Move HUD", .02f)
        assertTrue(tip.ready())
        tip.update("Reset", 1f)
        assertFalse(tip.ready())
        tip.update(null, 1f)
        assertNull(tip.text)
        assertEquals(0f, tip.elapsed, 0f)
    }

    @Test fun tooltipUsesRightMarginAndFlipsAboveCursorNearBottom() {
        assertEquals(22f, ScreenTooltip.positionX(10f, 300f, 80f), 0f)
        assertEquals(214f, ScreenTooltip.positionX(280f, 300f, 80f), 0f)
        assertEquals(26f, ScreenTooltip.positionY(10f, 250f, 0f), 0f)
        assertEquals(182f, ScreenTooltip.positionY(210f, 250f, 4f), 0f)
    }
}
