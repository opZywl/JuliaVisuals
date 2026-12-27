/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillnessTest {
    private fun flyUp(speed: Double, sideways: Double, gravity: Double, dropBack: Double) {
        val still = Stillness()
        var motion = speed
        var side = sideways
        var y = 0.0
        var top = 0.0
        while (y > dropBack || motion > 0.0) {
            val moved = hypot(motion, side)
            y += motion
            top = maxOf(top, y)
            motion = motion * 0.99 - gravity
            side *= 0.99
            assertFalse("stopped at $y of $top", still.rests(moved, motion))
        }
        assertTrue(top > 10.0)
    }

    @Test fun whatFliesStraightUpGoesOnFallingAtTheTop() {
        for (i in 0 until 400) {
            flyUp(1.5 + i * 2.5E-4, 0.0, 0.03, 0.0)
            flyUp(3.0 + i * 2.5E-4, 0.0, 0.05, 0.0)
            flyUp(3.0, i * 5.0E-5, 0.05, 0.0)
        }
    }

    @Test fun anArrowInTheWallRestsAtOnce() {
        val still = Stillness()
        assertFalse(still.rests(2.4, -0.31))
        assertFalse(still.rests(0.8, -0.36))
        assertTrue(still.rests(0.0, -0.36))
    }

    @Test fun whatStandsStillWhileItsMotionChangesRestsAMomentLater() {
        val still = Stillness()
        assertFalse(still.rests(0.8, -0.36))
        assertFalse(still.rests(0.0, -0.41))
        assertFalse(still.rests(0.01, -0.46))
        assertTrue(still.rests(0.0, -0.51))
        assertFalse(still.rests(0.5, -0.56))
        assertTrue(abs(Stillness.STILL) < 0.03)
    }
}
