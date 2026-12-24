/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NametagMannequinTest {
    @Test fun previewControlTogglesAndCyclesAreIndependent() {
        val scene = NametagMannequin()
        for (i in 0..3) assertFalse(scene.active(i))
        assertNull(scene.distanceLabel())

        scene.toggle(3)
        assertTrue(scene.showsScore(1))
        assertFalse(scene.showsScore(0))
        scene.toggle(1)
        assertTrue(scene.sneaking(1))
        assertFalse(scene.sneaking(2))
        assertTrue(scene.active(3))
        assertFalse(scene.showsScore(1))
        scene.toggle(1)
        assertTrue(scene.showsScore(1))
        scene.toggle(0)
        assertTrue(scene.behind)
        scene.toggle(0)
        assertFalse(scene.behind)
        scene.toggle(2)
        assertEquals("Middle distance", scene.distanceLabel())
        scene.toggle(2)
        assertEquals("Far away", scene.distanceLabel())
        scene.toggle(2)
        assertFalse(scene.active(2))
        assertNull(scene.distanceLabel())
    }

    @Test fun mannequinGeometryMatchesTheOldMenuAtEveryDistance() {
        val scene = NametagMannequin()
        val scaleFactors = floatArrayOf(1.0f, 0.62f, 0.38f)
        for (sneak in booleanArrayOf(false, true)) {
            if (sneak) scene.toggle(1)
            for (factor in scaleFactors) {
                for (w in floatArrayOf(80.0f, 284.625f, 354.5f, 1024.0f)) {
                    val x = 17.875f
                    val y = 19.25f
                    val h = 120.0f
                    val px = 1.25f
                    val u = Math.min((h - 18.0f) / 50.0f, w / 300.0f) * factor
                    val fy = y + h - 10.0f
                    val fh = 24.0f * u
                    val fw = fh * 0.42f
                    scene.layout(x, y, w, h, px)
                    exact(fy, scene.groundY)
                    exact(fh, scene.figureHeight)
                    exact(fw, scene.figureWidth)
                    exact(u, scene.labelScale)
                    exact(u * px, scene.labelPx)
                    for (i in 0..2) {
                        exact(x + w * (0.18f + 0.32f * i), scene.center(i))
                        var bottom = fy - fh - fw * 0.95f - 4.0f
                        if (sneak && i == 1) bottom += 9.0f * u
                        exact(bottom, scene.labelBottom(i))
                    }
                }
                scene.toggle(2)
            }
        }
    }

    private fun exact(expected: Float, actual: Float) = assertEquals(expected.toRawBits(), actual.toRawBits())
}
