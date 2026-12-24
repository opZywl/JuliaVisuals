package xyz.zywl.visuals.gui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenScaleMathTest {
    @Test
    fun automaticScaleTakesTheTighterDimensionAndKeepsItsOwnFloor() {
        assertEquals(2.0f, ScreenScaleMath.autoPx(1800, 1160), 0.0f)
        assertEquals(1.0f, ScreenScaleMath.autoPx(900, 1160), 0.0f)
        assertEquals(1.0f, ScreenScaleMath.autoPx(1800, 580), 0.0f)
        assertEquals(0.75f, ScreenScaleMath.autoPx(360, 232), 0.0f)
    }

    @Test
    fun percentRoundTripsInAWindowWithRoom() {
        for (percent in listOf(75, 100, 150)) {
            val wanted = ScreenScaleMath.manualPx(percent.toFloat())
            val actual = ScreenScaleMath.clampPx(1920, 1080, wanted)
            assertEquals(wanted, actual, 0.0f)
            assertEquals(percent, ScreenScaleMath.scalePercent(actual))
        }
    }

    @Test
    fun smallWindowsCapTheDisplayedPercentage() {
        val wanted = ScreenScaleMath.manualPx(200.0f)
        val widthLimited = ScreenScaleMath.clampPx(550, 900, wanted)
        val heightLimited = ScreenScaleMath.clampPx(1920, 350, wanted)
        assertEquals(1.25f, widthLimited, 0.0f)
        assertEquals(widthLimited, heightLimited, 0.0f)
        assertEquals(67, ScreenScaleMath.scalePercent(widthLimited))
        assertEquals(0.5f, ScreenScaleMath.clampPx(176, 112, wanted), 0.0f)
    }

    @Test
    fun matchesJavaMathAtNonFiniteInputs() {
        assertTrue(ScreenScaleMath.clampPx(1920, 1080, Float.NaN).isNaN())
        assertEquals(0, ScreenScaleMath.scalePercent(Float.NaN))
        assertEquals(0.5f, ScreenScaleMath.clampPx(1920, 1080, Float.NEGATIVE_INFINITY), 0.0f)
    }
}
