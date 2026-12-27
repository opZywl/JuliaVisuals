/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.setting.Displayable

enum class MusicLook(private val label: String, private val details: String, @JvmField internal val wide: Float) : Displayable {
    BARS("Equalizer", "Bars that jump with the song", 1.20f),
    VOICE("Voice", "Thin bars from the middle", 1.24f),
    WAVE("Wave", "Two lines that flow with it", 1.55f),
    LED("LED", "Lights of an old stereo", 0.98f),
    COVER("Cover", "The album cover", 1.06f),
    VINYL("Vinyl", "A record that spins", 1.10f),
    PULSE("Pulse", "A round cover with rings", 1.16f),
    HALO("Halo", "Bars around a round cover", 1.28f),
    CASSETTE("Cassette", "A tape with turning reels", 1.42f),
    NOTES("Notes", "Music notes that float up", 1.10f),
    HEART("Heartbeat", "Beats with the bass", 1.00f),
    CAPYBARA("DJ Capybara", "Nods on every beat", 1.24f);

    override fun displayName(): String = label

    override fun description(): String = details

    internal fun hasBars(): Boolean = this == BARS || this == VOICE || this == LED || this == WAVE
}

enum class MusicColor(private val label: String, private val details: String) : Displayable {
    COVER("Cover", "The two strongest colors of the album cover, new with every song"),
    ACCENT("Accent", "The island's accent"),
    GLOBAL("Global", "The Global Color"),
    RAINBOW("Rainbow", "Every color, slowly moving"),
    TEXT("Text", "The text color");

    override fun displayName(): String = label

    override fun description(): String = details
}

enum class MusicText(private val label: String, private val details: String) : Displayable {
    TITLE("Title", "Night Drive"),
    TITLE_ARTIST("Title \u00b7 Artist", "Night Drive \u00b7 Julia"),
    ARTIST_TITLE("Artist \u00b7 Title", "Julia \u00b7 Night Drive"),
    NOTHING("Nothing", "Only the picture and the time");

    override fun displayName(): String = label

    override fun description(): String = details
}

enum class MusicTime(private val label: String, private val details: String) : Displayable {
    OFF("Off", "No time"),
    ELAPSED("Elapsed", "1:23"),
    LEFT("Left", "-2:22"),
    BOTH("Both", "1:23 / 3:45");

    override fun displayName(): String = label

    override fun description(): String = details
}

enum class MusicProgress(private val label: String, private val details: String) : Displayable {
    OFF("Off", "No progress"),
    LINE("Line", "A thin line under the title"),
    FILL("Fill", "The song's place in the island fills up as it plays");

    override fun displayName(): String = label

    override fun description(): String = details
}

enum class MusicPaused(private val label: String, private val details: String) : Displayable {
    SOON("Hide soon", "Stays for ten seconds, then leaves the island"),
    KEEP("Stay", "Stays in the island while the player is open"),
    HIDE("Hide", "Leaves the island at once");

    override fun displayName(): String = label

    override fun description(): String = details
}

enum class MusicNews(private val label: String, private val details: String) : Displayable {
    CARD("Card", "The island opens for a moment: cover, title, artist and time"),
    MESSAGE("Message", "A short message with the title"),
    OFF("Off", "The title simply changes");

    override fun displayName(): String = label

    override fun description(): String = details
}
