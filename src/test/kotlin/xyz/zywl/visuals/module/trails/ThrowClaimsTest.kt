/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrowClaimsTest {
    private val claims = ThrowClaims()

    private fun stand(ticks: Int, kind: Int = NOTHING, used: Boolean = false, x: Double = 0.0, yaw: Float = 0.0f) {
        repeat(ticks) { claims.tick(x, EYES, 0.0, yaw, kind, if (used) 1 else 0) }
    }

    private fun claim(kind: Int = PEARL, x: Double = 0.1, window: Int = 6, heading: Float = Float.NaN): Boolean =
        claims.claim(kind, x, EYES - 0.1, 0.0, 1.0, window, heading)

    @Test fun aThrowIsMineOnceForEachUse() {
        stand(5, PEARL)
        stand(1, PEARL, used = true)
        stand(3, PEARL)
        assertTrue(claim())
        assertFalse(claim())
    }

    @Test fun severalThrowsInOneTickAreAllMine() {
        stand(3, SNOWBALL)
        claims.tick(0.0, EYES, 0.0, 0.0f, SNOWBALL, 3)
        stand(2, SNOWBALL)
        repeat(3) { assertTrue(claim(SNOWBALL)) }
        assertFalse(claim(SNOWBALL))
    }

    @Test fun nothingIsMineWithoutAUse() {
        stand(20, PEARL)
        assertFalse(claim())
    }

    @Test fun anotherKindIsNotMine() {
        stand(1, SNOWBALL, used = true)
        assertFalse(claim(PEARL))
        assertTrue(claim(SNOWBALL))
    }

    @Test fun theLastItemOfTheStackStillCounts() {
        stand(4, PEARL)
        stand(1, NOTHING, used = true)
        stand(2, NOTHING)
        assertTrue(claim())
    }

    @Test fun aUseOlderThanTheDelayDoesNotCount() {
        stand(1, PEARL, used = true)
        stand(12, PEARL)
        assertFalse(claim(window = 6))
        assertTrue(claim(window = 12))
    }

    @Test fun aThrowFromElsewhereIsNotMine() {
        stand(1, PEARL, used = true)
        assertFalse(claim(x = 1.6))
        assertTrue(claim(x = 0.8))
    }

    @Test fun runningAwayWhileTheServerAnswersKeepsTheThrow() {
        for (i in 0 until 12) claims.tick(i * 0.35, EYES, 0.0, 0.0f, PEARL, if (i == 4) 1 else 0)
        assertFalse(claim(x = 9 * 0.35))
        assertTrue(claim(x = 4 * 0.35, window = 10))
    }

    @Test fun aNeighborsThrowGoesAnotherWay() {
        stand(1, PEARL, used = true, yaw = 10.0f)
        assertFalse(claim(heading = 90.0f))
        assertTrue(claim(heading = 20.0f))
    }

    @Test fun aFlickCountsWithTheAimBeforeIt() {
        stand(1, PEARL, yaw = 0.0f)
        stand(1, PEARL, used = true, yaw = 170.0f)
        assertTrue(claim(heading = 3.0f))
    }

    @Test fun quickThrowsAreMatchedInOrder() {
        for (i in 0 until 12) claims.tick(i * 2.0, EYES, 0.0, 0.0f, SNOWBALL, if (i % 4 == 0) 1 else 0)
        assertTrue(claim(SNOWBALL, x = 0.0, window = 20))
        assertTrue(claim(SNOWBALL, x = 8.0, window = 20))
        assertTrue(claim(SNOWBALL, x = 16.0, window = 20))
        assertFalse(claim(SNOWBALL, x = 16.0, window = 20))
    }

    @Test fun memoryIsBoundedAndCanBeCleared() {
        stand(1, PEARL, used = true)
        stand(ThrowClaims.SIZE * 3, PEARL)
        assertFalse(claim(window = 500))
        stand(1, PEARL, used = true)
        claims.clear()
        assertFalse(claim())
    }

    @Test fun anglesWrapAround() {
        assertEquals(20.0f, ThrowClaims.apart(-170.0f, 170.0f), 1.0E-4f)
        assertEquals(0.0f, ThrowClaims.apart(720.0f, 0.0f), 1.0E-4f)
        assertEquals(180.0f, ThrowClaims.apart(90.0f, -90.0f), 1.0E-4f)
    }

    private companion object {
        const val EYES = 1.62
        const val NOTHING = -1
        const val PEARL = 1
        const val SNOWBALL = 2
    }
}
