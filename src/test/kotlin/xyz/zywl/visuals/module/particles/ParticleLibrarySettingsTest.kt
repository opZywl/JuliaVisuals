package xyz.zywl.visuals.module.particles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticleLibrarySettingsTest {
    @Test fun imageScaleKeepsItsMetadataAndEvaluatesVisibilityLazily() {
        var showImage = false
        val crit = ParticleLibrarySettings.imageScale("crit.imageScale", "Crit Image Scale", "Images") { showImage }
        val sharp = ParticleLibrarySettings.imageScale("sharp.imageScale", "Sharpness Image Scale", "Images") { !showImage }
        assertEquals("crit.imageScale", crit.id)
        assertEquals("sharp.imageScale", sharp.id)
        assertEquals("Images", crit.group)
        assertEquals("\u00d7", crit.unit)
        assertEquals(0.25, crit.min, 0.0)
        assertEquals(4.0, crit.max, 0.0)
        assertEquals(1.0, crit.get(), 0.0)
        assertEquals(0.05, crit.step, 0.0)
        assertFalse(crit.isVisible)
        assertTrue(sharp.isVisible)
        showImage = true
        assertTrue(crit.isVisible)
        assertFalse(sharp.isVisible)
    }

    @Test fun squareChoicesKeepTheirProcessingMode() {
        assertSame(ImageProcessor.Square.STRETCH, ParticleLibrarySettings.square(ParticlesModule.SquareMode.STRETCH))
        assertSame(ImageProcessor.Square.FIT, ParticleLibrarySettings.square(ParticlesModule.SquareMode.FIT))
        assertSame(ImageProcessor.Square.CROP, ParticleLibrarySettings.square(ParticlesModule.SquareMode.CROP))
    }
}
