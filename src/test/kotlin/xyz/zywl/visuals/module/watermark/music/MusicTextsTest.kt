/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.media.Song

class MusicTextsTest {
    private fun song(title: String, artist: String) = Song("Spotify.exe", title, artist, "", true, 225_000L, 0L, 0L, 1.0, true, true, true)

    private fun shown(title: String, artist: String, kind: MusicText): String =
        SongLine.parts(song(title, artist), kind).let { it.first + it.second }

    @Test
    fun theTitleComesWithWhatWasAskedFor() {
        assertEquals("Night Drive", shown("Night Drive", "Julia", MusicText.TITLE))
        assertEquals("Night Drive  \u00b7  Julia", shown("Night Drive", "Julia", MusicText.TITLE_ARTIST).replace(Regex("\\s*\u00b7\\s*"), "  \u00b7  "))
        assertEquals("Julia  \u00b7  Night Drive", shown("Night Drive", "Julia", MusicText.ARTIST_TITLE).replace(Regex("\\s*\u00b7\\s*"), "  \u00b7  "))
        assertEquals("", shown("Night Drive", "Julia", MusicText.NOTHING))
    }

    @Test
    fun aMissingNameLeavesNoLooseDot() {
        for (kind in arrayOf(MusicText.TITLE, MusicText.TITLE_ARTIST, MusicText.ARTIST_TITLE)) {
            assertEquals("Night Drive", shown("Night Drive", "", kind))
            assertEquals("Julia", shown("", "Julia", kind))
        }
        assertEquals("Night Drive", MusicItem.label(song("Night Drive", "")))
        assertEquals("Julia", MusicItem.label(song("", "Julia")))
        assertEquals("Spotify", MusicItem.label(song("", "")))
    }

    @Test
    fun everyLookHasItsOwnShortNameAndLine() {
        val looks = MusicLook.values()
        assertEquals(12, looks.size)
        assertEquals(looks.size, looks.map { it.displayName() }.toSet().size)
        for (look in looks) {
            assertTrue("${look.name} is too long for its card", look.displayName().length <= 12 && look.description().length <= 28)
            assertTrue("${look.name} has no room", look.wide in 0.9f..1.6f)
        }
    }

    @Test
    fun theExampleSongIsMadeUpAndKeepsPlaying() {
        val first = ExampleSong.song(1_800_000_000_000L)
        assertEquals("Night Drive", first.title)
        assertEquals("Julia", first.artist)
        assertTrue(first.playing && first.hasTime())
        assertTrue(first.sameTrack(ExampleSong.song(1_800_000_600_000L)))
    }
}
