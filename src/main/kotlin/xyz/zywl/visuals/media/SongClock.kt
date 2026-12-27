/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

internal class SongClock {
    private var track = ""
    private var position = 0L
    private var updated = 0L
    private var playing = false
    private var rate = 1.0

    var at = 0L
        private set

    var since = 0L
        private set

    fun follow(track: String, position: Long, updated: Long, playing: Boolean, rate: Double, now: Long) {
        if (track != this.track || position != this.position || updated != this.updated) {
            at = position
            since = if (updated in now - OLDEST_MS..now) updated else now
        } else if (playing != this.playing || rate != this.rate) {
            if (this.playing) at += ((now - since).coerceAtLeast(0L) * this.rate).toLong()
            since = now
        }
        this.track = track
        this.position = position
        this.updated = updated
        this.playing = playing
        this.rate = rate
    }

    fun forget() {
        track = ""
    }

    private companion object {
        const val OLDEST_MS = 6L * 60L * 60L * 1000L
    }
}
