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

class PlayerSourceTest {
    private val apps = listOf("Chrome", "Spotify.exe", "VLC.exe")

    private fun pick(source: PlayerSource, chrome: Boolean, spotify: Boolean, vlc: Boolean, current: String? = null): Int =
        PlayerSource.pick(apps, listOf(chrome, spotify, vlc), source, current)

    @Test
    fun spotifyComesFirstWhileItPlays() {
        assertEquals(1, pick(PlayerSource.SPOTIFY_FIRST, true, true, true))
        assertEquals(0, pick(PlayerSource.SPOTIFY_FIRST, true, false, true))
        assertEquals(2, pick(PlayerSource.SPOTIFY_FIRST, false, false, true))
        assertEquals(1, pick(PlayerSource.SPOTIFY_FIRST, false, false, false))
    }

    @Test
    fun onlySpotifyNeverShowsAnotherPlayer() {
        assertEquals(1, pick(PlayerSource.SPOTIFY, true, false, true))
        assertEquals(-1, PlayerSource.pick(listOf("Chrome", "VLC.exe"), listOf(true, true), PlayerSource.SPOTIFY, null))
    }

    @Test
    fun anyPlayerFollowsWindows() {
        assertEquals(2, pick(PlayerSource.CURRENT, true, true, false, "VLC.exe"))
        assertEquals(1, pick(PlayerSource.CURRENT, false, true, true, "gone.exe"))
        assertEquals(0, pick(PlayerSource.CURRENT, false, false, false))
    }

    @Test
    fun noPlayerMeansNoSong() {
        for (source in PlayerSource.values()) assertEquals(-1, PlayerSource.pick(emptyList(), emptyList(), source, null))
    }

    @Test
    fun playersHaveNamesPeopleKnow() {
        assertEquals("Spotify", PlayerNames.label("Spotify.exe"))
        assertEquals("Spotify", PlayerNames.label("SpotifyAB.SpotifyMusic_zpdnekdrzrea0!Spotify"))
        assertEquals("Firefox", PlayerNames.label("308046B0AF4A39CB"))
        assertEquals("Edge", PlayerNames.label("MSEdge"))
        assertEquals("Cider", PlayerNames.label("C:\\Music\\cider.exe"))
        assertEquals("Player", PlayerNames.label(""))
    }

    @Test
    fun aSoundBelongsToItsOwnPlayer() {
        val spotify = "{0.0.0.00000000}.{5b1}|\\Device\\HarddiskVolume3\\Users\\me\\AppData\\Roaming\\Spotify\\Spotify.exe%b{0}"
        val edge = "{0.0.0.00000000}.{5b1}|\\Device\\HarddiskVolume3\\Program Files\\Microsoft\\Edge\\msedge.exe%b{0}"
        val store = "{0.0.0.00000000}.{5b1}|\\Device\\HarddiskVolume3\\Program Files\\WindowsApps\\SpotifyAB.SpotifyMusic_1.2_x64__zpd\\Spotify.exe%b{0}"
        val system = "{0.0.0.00000000}.{5b1}|#%b{A9EF3FD9}"
        assertEquals("spotify.exe", PlayerNames.executable(spotify))
        assertTrue(PlayerNames.plays("Spotify.exe", spotify))
        assertTrue(PlayerNames.plays("SpotifyAB.SpotifyMusic_zpdnekdrzrea0!Spotify", store))
        assertTrue(PlayerNames.plays("MSEdge", edge))
        assertFalse(PlayerNames.plays("Chrome", edge))
        assertFalse(PlayerNames.plays("Spotify.exe", edge))
        assertFalse(PlayerNames.plays("Spotify.exe", system))
        assertTrue(PlayerNames.plays("308046B0AF4A39CB", "C:\\Program Files\\Mozilla Firefox\\firefox.exe"))
        assertTrue(PlayerNames.plays("Spotify.exe", "C:\\Users\\me\\AppData\\Roaming\\Spotify\\Spotify.exe"))
        assertFalse(PlayerNames.plays("Spotify.exe", ""))
    }
}
