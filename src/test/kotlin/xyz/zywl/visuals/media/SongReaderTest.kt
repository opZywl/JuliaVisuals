/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SongReaderTest {
    private class Fake : Sessions {
        var playing: String? = "Night Drive"
        var broken = false
        var nameless = false
        var art: ByteArray? = byteArrayOf(1)
        var blind = false
        var looks = 0

        override fun read(source: PlayerSource, now: Long): Song? {
            if (broken) throw ComFailure("GetPlaybackInfo", -2147023174)
            if (nameless) throw ComFailure("TryGetMediaPropertiesAsync", ComFailure.NOT_READY)
            return playing?.let { Song("Spotify.exe", it, "Julia", "", true, 225_000L, 0L, now, 1.0, true, true, true) }
        }

        override fun cover(): ByteArray? {
            looks++
            if (blind) throw ComFailure("OpenReadAsync", -1)
            return art
        }

        override fun send(command: PlayerCommand, value: Long): Boolean = true

        override fun close() {}
    }

    private val player = Fake()
    private val reader = SongReader { Cover.of(BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB)) }
    private var now = 1_800_000_000_000L

    private fun play(ms: Long) {
        val until = now + ms
        while (now < until) now += reader.poll(player, PlayerSource.SPOTIFY_FIRST, now)
    }

    @Test
    fun aFailureThatPassesKeepsTheSong() {
        play(5_000L)
        val song = reader.song
        player.broken = true
        repeat(4) { now += reader.poll(player, PlayerSource.SPOTIFY_FIRST, now) }
        assertSame(song, reader.song)
        assertNotNull(reader.cover)
        player.broken = false
        play(1_000L)
        assertEquals("Night Drive", reader.song!!.title)
    }

    @Test
    fun aPlayerThatStaysBrokenIsReported() {
        play(1_000L)
        player.broken = true
        try {
            repeat(5) { reader.poll(player, PlayerSource.SPOTIFY_FIRST, now) }
            fail()
        } catch (e: ComFailure) {
            assertEquals(-2147023174, e.code)
        }
        reader.forget()
        assertNull(reader.song)
        assertNull(reader.cover)
    }

    @Test
    fun aPlayerThatNamesNothingShowsNoSongAndStaysConnected() {
        play(5_000L)
        val song = reader.song
        player.nameless = true
        play(1_000L)
        assertSame(song, reader.song)
        play(60_000L)
        assertNull(reader.song)
        assertNull(reader.cover)
        player.nameless = false
        play(1_000L)
        assertEquals("Night Drive", reader.song!!.title)
        assertNotNull(reader.cover)
    }

    @Test
    fun aLateFailureLeavesTheCoverAlone() {
        play(100L)
        val cover = reader.cover
        assertNotNull(cover)
        assertTrue(reader.settled)
        player.blind = true
        play(20_000L)
        assertSame(cover, reader.cover)
        assertTrue(player.looks < 9)
    }

    @Test
    fun theOldCoverDoesNotStayOnANewSong() {
        play(5_000L)
        player.playing = "Paper Lanterns"
        player.blind = true
        play(1_000L)
        assertFalse(reader.settled)
        play(9_000L)
        assertNull(reader.cover)
        assertEquals("Paper Lanterns", reader.song!!.title)
    }

    @Test
    fun aCoverThatComesLateIsFound() {
        play(5_000L)
        val first = reader.cover
        player.playing = "Paper Lanterns"
        play(1_000L)
        assertSame(first, reader.cover)
        assertFalse(reader.settled)
        player.art = byteArrayOf(2)
        play(3_000L)
        assertTrue(reader.settled)
        val looks = player.looks
        play(60_000L)
        assertEquals(looks, player.looks)
    }

    @Test
    fun nothingPlaysAndNothingStays() {
        play(5_000L)
        player.playing = null
        play(1_000L)
        assertNull(reader.song)
        assertNull(reader.cover)
    }
}
