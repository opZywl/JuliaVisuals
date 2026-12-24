package xyz.zywl.visuals.gui.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import xyz.zywl.visuals.setting.SliderSetting

class VisualStartingLooksTest {
    @Test fun readsCurrentSlidersLazilyAndDoesNotCache() {
        val slider = SliderSetting("size", "Size", "Test size", 0.0, 10.0, 4.0, 0.1)
        var calls = 0
        var current = emptyList<SliderSetting>()
        val looks = VisualStartingLooks.trails { ++calls; current }
        assertEquals(0, calls)
        assertSame(current, looks.targets())
        current = listOf(slider)
        assertSame(current, looks.targets())
        assertEquals(2, calls)
    }

    @Test fun keepsExistingInterpolationAndPresetDefaults() {
        val slider = SliderSetting("size", "Size", "Test size", 0.0, 10.0, 4.0, 0.1)
        val looks = listOf(VisualStartingLooks.trails { listOf(slider) }, VisualStartingLooks.aura { listOf(slider) })
        for (look in looks) {
            val original = slider.get()
            for (i in -1..3) assertEquals(StartingLookWidget.value(slider, i), look.value(slider, i), 0.0)
            assertEquals(original, slider.get(), 0.0)
            assertFalse(look.withPage())
        }
    }

    @Test fun keepsDistinctLabelsAndTooltipFallback() {
        val trails = VisualStartingLooks.trails { emptyList() }
        assertEquals("style", trails.after())
        assertEquals("A starting point for the picked style's size, length, strength and motion; colors are never changed", trails.rowTooltip())
        assertEquals("Thinner, shorter, softer: the style's size, length, strength and motion a third of the way down (colors stay as they are)", trails.tooltip(0))
        assertEquals("The style's size, length, strength and motion at their defaults (colors stay as they are)", trails.tooltip(1))
        assertEquals("Bigger, longer, brighter: the style's size, length, strength and motion a third of the way up (colors stay as they are)", trails.tooltip(2))
        assertEquals(trails.tooltip(2), trails.tooltip(-1))
        val aura = VisualStartingLooks.aura { emptyList() }
        assertEquals("effect", aura.after())
        assertEquals("A starting point for the picked style's size, strength, density and motion; colors, range and times are never changed", aura.rowTooltip())
        assertEquals("Smaller, softer, calmer: the style's size, strength, density and motion a third of the way down (colors stay as they are)", aura.tooltip(0))
        assertEquals("The style's size, strength, density and motion at their defaults (colors stay as they are)", aura.tooltip(1))
        assertEquals("Bigger, stronger, livelier: the style's size, strength, density and motion a third of the way up (colors stay as they are)", aura.tooltip(2))
        assertEquals(aura.tooltip(2), aura.tooltip(-1))
    }
}
