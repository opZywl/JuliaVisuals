/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

internal object PlayerNames {
    private const val FIREFOX = "308046b0af4a39cb"
    private val KNOWN = listOf(
        Known("Spotify", "spotify"),
        Known("YouTube Music", "youtube-music", "youtube music", "youtubemusic"),
        Known("Apple Music", "applemusic"),
        Known("iTunes", "itunes"),
        Known("TIDAL", "tidal"),
        Known("Deezer", "deezer"),
        Known("SoundCloud", "soundcloud"),
        Known("Amazon Music", "amazonmusic", "amazon music"),
        Known("VLC", "vlc"),
        Known("foobar2000", "foobar2000"),
        Known("AIMP", "aimp"),
        Known("MusicBee", "musicbee"),
        Known("Winamp", "winamp"),
        Known("Media Player", "zunemusic", "microsoft.media.player", "wmplayer"),
        Known("Edge", "msedge", "microsoftedge"),
        Known("Brave", "brave"),
        Known("Opera", "opera"),
        Known("Vivaldi", "vivaldi"),
        Known("Firefox", "firefox", FIREFOX),
        Known("Chrome", "chrome")
    )

    private class Known(val label: String, vararg val words: String)

    private fun known(text: String): Known? {
        val low = text.lowercase(java.util.Locale.ROOT)
        return KNOWN.firstOrNull { k -> k.words.any { it in low } }
    }

    @JvmStatic
    fun isSpotify(app: String): Boolean = "spotify" in app.lowercase(java.util.Locale.ROOT)

    @JvmStatic
    fun label(app: String): String {
        known(app)?.let { return it.label }
        val last = app.substringAfterLast('\\').substringAfterLast('/').substringAfterLast('!')
        val name = last.removeSuffix(".exe").removeSuffix(".EXE").substringBefore('_').substringAfterLast('.').trim()
        return if (name.isEmpty()) "Player" else name.replaceFirstChar { it.uppercaseChar() }
    }

    @JvmStatic
    fun executable(session: String): String =
        session.substringBefore("%b").substringAfterLast('|').substringAfterLast('\\').lowercase(java.util.Locale.ROOT)

    @JvmStatic
    fun plays(app: String, session: String): Boolean {
        val exe = executable(session)
        if (!exe.endsWith(".exe")) return false
        val id = app.lowercase(java.util.Locale.ROOT)
        if (id == exe || id.endsWith("\\$exe")) return true
        val mine = known(app)
        if (mine != null && mine === known(exe)) return true
        val family = id.substringBefore('!').substringBefore('_')
        return '.' in family && !family.endsWith(".exe") && "\\$family" in session.lowercase(java.util.Locale.ROOT)
    }
}
