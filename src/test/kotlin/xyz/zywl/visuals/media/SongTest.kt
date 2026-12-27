/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTest {
    private fun song(
        title: String = "Night Drive", artist: String = "Julia", playing: Boolean = true, length: Long = 225_000L, at: Long = 60_000L, rate: Double = 1.0
    ) = Song("Spotify.exe", title, artist, "", playing, length, at, MEASURED, rate, true, true, true)

    @Test
    fun theClockReadsLikeAPlayer() {
        assertEquals("0:00", Song.clock(0L))
        assertEquals("0:09", Song.clock(9_999L))
        assertEquals("1:23", Song.clock(83_000L))
        assertEquals("1:02:03", Song.clock(3_723_000L))
        assertEquals("0:00", Song.clock(-5_000L))
    }

    @Test
    fun thePlaceMovesOnlyWhileTheSongPlays() {
        assertEquals(63_000L, song().positionAt(MEASURED + 3_000L))
        assertEquals(66_000L, song(rate = 2.0).positionAt(MEASURED + 3_000L))
        assertEquals(60_000L, song(playing = false).positionAt(MEASURED + 3_000L))
    }

    @Test
    fun thePlaceNeverLeavesTheSong() {
        assertEquals(225_000L, song().positionAt(MEASURED + 900_000L))
        assertEquals(60_000L, song().positionAt(MEASURED - 9_000L))
        assertEquals(1.0f, song().progressAt(MEASURED + 900_000L), 0.0f)
        assertEquals(0.0f, song(length = 0L).progressAt(MEASURED + 900_000L), 0.0f)
        assertFalse(song(length = 0L).hasTime())
    }

    @Test
    fun onlyTheTrackItselfMakesANewSong() {
        assertTrue(song().sameTrack(song(playing = false, at = 0L)))
        assertFalse(song().sameTrack(song(title = "Paper Lanterns")))
        assertFalse(song().sameTrack(song(artist = "Somebody Else")))
        assertFalse(song().sameTrack(null))
    }

    @Test
    fun textTheFontCannotDrawIsLeftOut() {
        assertEquals("Night Drive", Song.tidy("  Night\u200b \t\n Drive \uD83D\uDE80\ufe0f "))
        assertEquals("\u591c\u306b\u99c6\u3051\u308b", Song.tidy("\u591c\u306b\u99c6\u3051\u308b"))
        assertEquals("", Song.tidy("\u200f \u202e"))
        assertEquals("\u0647\u200c\u0647", Song.tidy("\u0647\u200c\u0647\u200d"))
    }

    private companion object {
        const val MEASURED = 1_800_000_000_000L
    }
}
