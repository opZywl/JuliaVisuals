/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxMotionTest {
    private val here = doubleArrayOf(0.0, 64.0, 0.0, 1.0, 65.0, 1.0)
    private val next = doubleArrayOf(1.0, 64.0, 0.0, 2.0, 64.5, 1.0)
    private val away = doubleArrayOf(30.0, 64.0, 0.0, 31.0, 65.0, 1.0)

    private fun blockKey(x: Int, y: Int, z: Int): Long =
        (x.toLong() and 0x3FFFFFF shl 38) or (y.toLong() and 0xFFF shl 26) or (z.toLong() and 0x3FFFFFF)

    private fun BoxMotion.run(seconds: Float, target: DoubleArray?, key: Long, between: BoxMotion.Between = BoxMotion.Between.SLIDE) {
        val steps = Math.round(seconds * 120.0f)
        for (i in 0 until steps) step(1.0f / 120.0f, target, key, between, 0.12f)
    }

    @Test
    fun theFirstBlockGetsItsOutlineInPlace() {
        val m = BoxMotion()
        m.step(0.01f, here, 1L, BoxMotion.Between.SLIDE, 0.12f)
        assertEquals(here.toList(), m.box.toList())
        assertTrue(m.alpha in 0.01f..0.2f)
        m.run(0.4f, here, 1L)
        assertEquals(1.0f, m.alpha, 0.0f)
        assertEquals(1.0f, m.grown, 0.0f)
    }

    @Test
    fun slidingPassesBetweenTheBlocksAndEndsExactlyOnTheNext() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L)
        m.run(0.03f, next, 2L)
        assertTrue(m.box[0] in 0.2..0.95)
        assertTrue(m.box[4] in 64.52..64.95)
        assertEquals(1.0f, m.alpha, 0.0f)
        m.run(0.4f, next, 2L)
        assertEquals(next.toList(), m.box.toList())
    }

    @Test
    fun slidingLooksTheSameAtAnyFrameRate() {
        val slow = BoxMotion()
        val fast = BoxMotion()
        slow.run(0.4f, here, 1L)
        fast.run(0.4f, here, 1L)
        for (i in 0 until 2) slow.step(0.02f, next, 2L, BoxMotion.Between.SLIDE, 0.12f)
        for (i in 0 until 20) fast.step(0.002f, next, 2L, BoxMotion.Between.SLIDE, 0.12f)
        assertEquals(slow.box[0], fast.box[0], 1.0E-4)
    }

    @Test
    fun farBlocksAreNotReachedBySliding() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L)
        m.step(0.01f, away, 2L, BoxMotion.Between.SLIDE, 0.12f)
        assertEquals(away.toList(), m.box.toList())
        assertTrue(m.alpha < 0.2f)
    }

    @Test
    fun fadingLeavesTheOldOutlineBehindForAMoment() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L, BoxMotion.Between.FADE)
        m.step(0.01f, next, 2L, BoxMotion.Between.FADE, 0.12f)
        assertEquals(1, m.leaving.size)
        assertEquals(here.toList(), m.leaving[0].box.toList())
        assertEquals(next.toList(), m.box.toList())
        m.run(0.4f, next, 2L, BoxMotion.Between.FADE)
        assertTrue(m.leaving.isEmpty())
        assertEquals(1.0f, m.alpha, 0.0f)
    }

    @Test
    fun aLeavingOutlineKeepsItsPattern() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L, BoxMotion.Between.FADE)
        val before = m.seed
        m.step(0.01f, next, 2L, BoxMotion.Between.FADE, 0.12f)
        assertEquals(before, m.leaving[0].seed, 0.0f)
        assertTrue(m.seed != before)
        m.step(0.01f, next, 2L, BoxMotion.Between.SLIDE, 0.12f)
        assertEquals(0.0f, m.seed, 0.0f)
    }

    @Test
    fun aLeavingOutlineKeepsItsBreakingProgress() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L, BoxMotion.Between.FADE)
        m.broken = 0.6f
        m.step(0.01f, next, 2L, BoxMotion.Between.FADE, 0.12f)
        assertEquals(0.6f, m.leaving[0].broken, 0.0f)
    }

    @Test
    fun neighboursInEveryDirectionGetTheirOwnPattern() {
        val m = BoxMotion()
        val rows = listOf<(Int) -> Long>({ blockKey(it, 64, 10) }, { blockKey(10, it + 60, 10) }, { blockKey(10, 64, it) })
        for (row in rows) {
            val seeds = (0 until 40).map {
                m.step(0.01f, here, row(it), BoxMotion.Between.JUMP, 0.12f)
                m.seed
            }
            assertTrue(seeds.toSet().size > 30)
            for (i in 1 until seeds.size) assertTrue(seeds[i] != seeds[i - 1])
        }
    }

    @Test
    fun fastFlicksNeverPileUpOldOutlines() {
        val m = BoxMotion()
        for (i in 0 until 60) {
            val b = doubleArrayOf(i % 5.0, 64.0, 0.0, i % 5.0 + 1.0, 65.0, 1.0)
            m.step(0.016f, b, i.toLong(), BoxMotion.Between.FADE, 0.12f)
            assertTrue(m.leaving.size <= 5)
        }
    }

    @Test
    fun jumpingIsThereAtOnceAndKeepsItsStrength() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L, BoxMotion.Between.JUMP)
        m.step(0.01f, next, 2L, BoxMotion.Between.JUMP, 0.12f)
        assertEquals(next.toList(), m.box.toList())
        assertEquals(1.0f, m.alpha, 0.0f)
    }

    @Test
    fun lookingAwayFadesItOutWhereItWas() {
        val m = BoxMotion()
        m.run(0.4f, here, 1L)
        m.step(0.05f, null, 0L, BoxMotion.Between.SLIDE, 0.12f)
        assertTrue(m.isVisible)
        assertEquals(here.toList(), m.box.toList())
        m.run(0.4f, null, 0L)
        assertFalse(m.isVisible)
        assertEquals(0.0f, m.grown, 0.0f)
    }
}
