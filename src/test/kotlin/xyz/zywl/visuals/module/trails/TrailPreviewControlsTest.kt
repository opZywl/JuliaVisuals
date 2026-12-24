package xyz.zywl.visuals.module.trails

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailPreviewControlsTest {
    @Test fun alwaysDarkStylesAndInkPencilVariantsKeepTheirContrast() {
        for (type in listOf(TrailStyle.ROSE_PATH, TrailStyle.BRUSHSTROKE, TrailStyle.WRAITH)) {
            assertTrue(TrailPreviewControls.darkBackdrop(type, false, false))
        }
        assertTrue(TrailPreviewControls.darkBackdrop(TrailStyle.DOODLE_LINE, true, false))
        assertFalse(TrailPreviewControls.darkBackdrop(TrailStyle.DOODLE_LINE, false, true))
        assertTrue(TrailPreviewControls.darkBackdrop(TrailStyle.SMOKE, false, true))
        assertFalse(TrailPreviewControls.darkBackdrop(TrailStyle.SMOKE, true, false))
        assertFalse(TrailPreviewControls.darkBackdrop(null, true, true))
        assertFalse(TrailPreviewControls.darkBackdrop(TrailStyle.entries.first { it !in listOf(
            TrailStyle.ROSE_PATH, TrailStyle.BRUSHSTROKE, TrailStyle.WRAITH, TrailStyle.DOODLE_LINE, TrailStyle.SMOKE,
        ) }, true, true))
    }
}
