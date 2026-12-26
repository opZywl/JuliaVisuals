/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmeticMotionTest {
    private val frame = 1.0 / 60.0

    private fun CosmeticMotion.hold(
        seconds: Double, speed: Double = 0.0, climb: Double = 0.0, ground: Boolean = true,
        flies: Boolean = false, sneaks: Boolean = false, reacts: Boolean = true,
    ): CosmeticMotion {
        var left = seconds
        while (left > 0.0) {
            step(frame, speed, climb, ground, flies, sneaks, 0.0, reacts)
            left -= frame
        }
        return this
    }

    @Test
    fun standingStillKeepsTheIdlePose() {
        val m = CosmeticMotion().hold(5.0)
        assertEquals(CosmeticMotion.IDLE_BEAT, m.beat, 1.0E-6)
        assertEquals(CosmeticMotion.IDLE_OPEN, m.open, 1.0E-6)
        assertEquals(CosmeticMotion.IDLE_SPREAD, m.spread, 1.0E-6)
        assertEquals(0.0, m.run, 1.0E-9)
    }

    @Test
    fun wingsOpenInAFallAndFoldInASneak() {
        val falling = CosmeticMotion().hold(2.0, climb = -14.0, ground = false)
        val sneaking = CosmeticMotion().hold(2.0, sneaks = true)
        assertTrue(falling.spread > CosmeticMotion.IDLE_SPREAD)
        assertTrue(falling.raise > 0.2)
        assertTrue(sneaking.spread < CosmeticMotion.IDLE_SPREAD - 0.3)
        assertEquals(1.0, sneaking.sneak, 0.01)
    }

    @Test
    fun aJumpBeatsHarderThanARun() {
        val running = CosmeticMotion().hold(2.0, speed = 5.6)
        val jumping = CosmeticMotion().hold(1.0).hold(0.25, climb = 7.0, ground = false)
        assertTrue(jumping.beat > running.beat)
    }

    @Test
    fun withoutReactionsMovementChangesNothing() {
        val m = CosmeticMotion().hold(3.0, speed = 8.0, climb = -20.0, ground = false, flies = true, sneaks = true, reacts = false)
        assertEquals(CosmeticMotion.IDLE_BEAT, m.beat, 1.0E-6)
        assertEquals(CosmeticMotion.IDLE_OPEN, m.open, 1.0E-6)
        assertEquals(0.0, m.fly, 1.0E-9)
        assertEquals(0.0, m.sneak, 1.0E-9)
    }

    @Test
    fun everythingStaysInBoundsThroughRoughPlay() {
        val m = CosmeticMotion()
        for (round in 0 until 400) {
            m.hold(
                0.35, speed = (round * 37 % 13).toDouble(), climb = (round * 53 % 49 - 30).toDouble(), ground = round % 3 == 0,
                flies = round % 7 == 0, sneaks = round % 5 == 0,
            )
            assertTrue(m.bob in -0.22..0.22)
            assertTrue(m.run in 0.0..1.35)
            assertTrue(m.beat in 0.0..1.2)
            assertTrue(m.spread in 0.0..1.6)
            assertTrue(m.phase.isFinite())
        }
    }

    @Test
    fun aLongPauseIsNotPlayedBackAtOnce() {
        val m = CosmeticMotion()
        m.step(60.0, 5.6, 0.0, true, false, false, 0.0, true)
        assertTrue(m.phase < 1.0)
        m.step(-3.0, 5.6, 0.0, true, false, false, 0.0, true)
        assertTrue(m.phase >= 0.0)
    }
}
