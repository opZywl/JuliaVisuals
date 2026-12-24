package xyz.zywl.visuals.module.ui.crosshair

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkerGlyphMathTest {
    @Test
    fun fadeHoldsUntilTheLastFortyFivePercentAndThenDeclines() {
        assertEquals(1.0f, MarkerGlyphMath.fade(0.0f, false), 0.0f)
        assertEquals(1.0f, MarkerGlyphMath.fade(0.55f, false), 0.0f)
        assertEquals(0.5f, MarkerGlyphMath.fade(0.775f, false), 1e-6f)
        assertEquals(0.0f, MarkerGlyphMath.fade(1.0f, false), 0.0f)
        assertEquals(0.0f, MarkerGlyphMath.fade(2.0f, false), 0.0f)
    }

    @Test
    fun calmFadeScalesOnlyTheAlpha() {
        assertEquals(0.65f, MarkerGlyphMath.fade(0.55f, true), 0.0f)
        assertEquals(0.325f, MarkerGlyphMath.fade(0.775f, true), 1e-6f)
        assertEquals(0.0f, MarkerGlyphMath.fade(1.0f, true), 0.0f)
    }

    @Test
    fun cubicEasingClampsProgressAndKeepsItsMidpoint() {
        assertEquals(0.0f, MarkerGlyphMath.easeOut(-1.0f), 0.0f)
        assertEquals(0.0f, MarkerGlyphMath.easeOut(0.0f), 0.0f)
        assertEquals(0.875f, MarkerGlyphMath.easeOut(0.5f), 0.0f)
        assertEquals(1.0f, MarkerGlyphMath.easeOut(1.0f), 0.0f)
        assertEquals(1.0f, MarkerGlyphMath.easeOut(2.0f), 0.0f)
    }

    @Test
    fun nonFiniteInputsKeepJavaMathSemantics() {
        assertTrue(MarkerGlyphMath.fade(Float.NaN, false).isNaN())
        assertTrue(MarkerGlyphMath.easeOut(Float.NaN).isNaN())
        assertEquals(0.0f, MarkerGlyphMath.fade(Float.POSITIVE_INFINITY, false), 0.0f)
        assertEquals(1.0f, MarkerGlyphMath.fade(Float.NEGATIVE_INFINITY, false), 0.0f)
    }
}
