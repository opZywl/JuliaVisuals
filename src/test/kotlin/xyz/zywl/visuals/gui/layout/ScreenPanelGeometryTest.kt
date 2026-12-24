package xyz.zywl.visuals.gui.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenPanelGeometryTest {
    @Test fun theMovablePanelClampsInsideTheView() {
        val p = ScreenPanelGeometry()
        p.update(1000f, 800f, 720f, 450f, false, false, 5000f, -5000f)
        assertEquals(280f, p.targetX, 0f)
        assertEquals(-175f, p.shiftY, 0f)
        assertEquals(720f, p.width, 0f)
        assertEquals(450f, p.height, 0f)
    }

    @Test fun dockingAndFullscreenDiscardPreviousOffsets() {
        val p = ScreenPanelGeometry()
        p.update(1000f, 800f, 720f, 450f, false, false, 22f, 33f)
        p.update(1000f, 800f, 720f, 450f, false, true, 10f, 10f)
        assertEquals(20f, p.targetX, 0f)
        assertEquals(560f, p.width, 0f)
        assertEquals(0f, p.shiftY, 0f)

        p.update(1000f, 800f, 1f, 1f, true, false, -1f, 2f)
        assertEquals(12f, p.targetX, 0f)
        assertEquals(976f, p.width, 0f)
        assertEquals(776f, p.height, 0f)
        assertEquals(0f, p.shiftY, 0f)
    }

    @Test fun aTinyViewportKeepsTheMinimumPanelSize() {
        val p = ScreenPanelGeometry()
        p.update(300f, 200f, 900f, 800f, false, false, 0f, 0f)
        assertEquals(400f, p.width, 0f)
        assertEquals(240f, p.height, 0f)
        assertEquals(0f, p.targetX, 0f)
        assertEquals(20f, p.shiftY, 0f)
    }

    @Test fun steppingSkipsTheCurrentStopAndDoesNotWrapAtAnEndpoint() {
        val stops = intArrayOf(75, 90, 100, 110, 125)
        assertEquals(110, ScreenPanelGeometry.nextZoomStep(100, 1, stops))
        assertEquals(100, ScreenPanelGeometry.nextZoomStep(102, -1, stops))
        assertEquals(125, ScreenPanelGeometry.nextZoomStep(125, 1, stops))
        assertEquals(75, ScreenPanelGeometry.nextZoomStep(75, -1, stops))
    }
}
