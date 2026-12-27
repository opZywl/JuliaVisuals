/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import org.junit.Assert.assertEquals
import org.junit.Test

class SongClockTest {
    private val clock = SongClock()

    private fun place(playing: Boolean, now: Long): Long =
        Song("Spotify.exe", "Night Drive", "Julia", "", playing, LENGTH, clock.at, clock.since, 1.0, true, true, true).positionAt(now)

    private fun follow(position: Long, updated: Long, playing: Boolean, now: Long, track: String = "Night Drive") =
        clock.follow(track, position, updated, playing, 1.0, now)

    @Test
    fun aPauseHoldsThePlaceWhenThePlayerSaysNothingNew() {
        follow(0L, T0, true, T0)
        assertEquals(60_000L, place(true, T0 + 60_000L))
        follow(0L, T0, false, T0 + 60_000L)
        assertEquals(60_000L, place(false, T0 + 60_000L))
        follow(0L, T0, false, T0 + 180_000L)
        assertEquals(60_000L, place(false, T0 + 180_000L))
        follow(0L, T0, true, T0 + 180_000L)
        assertEquals(63_000L, place(true, T0 + 183_000L))
    }

    @Test
    fun thePlayersOwnUpdateAlwaysWins() {
        follow(0L, T0, true, T0)
        follow(0L, T0, false, T0 + 60_000L)
        follow(59_500L, T0 + 60_000L, false, T0 + 60_400L)
        assertEquals(59_500L, place(false, T0 + 90_000L))
        follow(120_000L, T0 + 90_000L, true, T0 + 91_000L)
        assertEquals(121_000L, place(true, T0 + 91_000L))
    }

    @Test
    fun aLongVideoKeepsItsPlace() {
        follow(0L, T0, true, T0 + 1_000L)
        for (hour in 1..9) {
            follow(0L, T0, true, T0 + hour * HOUR)
            assertEquals(hour * HOUR, place(true, T0 + hour * HOUR))
        }
    }

    @Test
    fun anUpdateNobodyCanTrustStartsNow() {
        follow(30_000L, 0L, true, T0)
        assertEquals(32_000L, place(true, T0 + 2_000L))
        follow(30_000L, 0L, true, T0 + 2_000L)
        assertEquals(35_000L, place(true, T0 + 5_000L))
        follow(30_000L, T0 - 20L * HOUR, true, T0, "Paper Lanterns")
        assertEquals(30_000L, place(true, T0))
    }

    @Test
    fun aNewTrackStartsOver() {
        follow(0L, T0, true, T0)
        follow(0L, T0, true, T0 + 200_000L, "Paper Lanterns")
        clock.forget()
        follow(5_000L, T0 + 200_000L, true, T0 + 200_000L)
        assertEquals(6_000L, place(true, T0 + 201_000L))
    }

    private companion object {
        const val T0 = 1_800_000_000_000L
        const val HOUR = 3_600_000L
        const val LENGTH = 10L * HOUR
    }
}
