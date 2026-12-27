/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import java.util.Arrays

internal class SongReader(private val paint: (ByteArray) -> Cover?) {
    @Volatile
    var song: Song? = null
        private set

    @Volatile
    var cover: Cover? = null
        private set

    @Volatile
    var settled = false
        private set

    private var art: ByteArray? = null
    private var changedAt = 0L
    private var tryAt = NEVER
    private var tries = 0
    private var failures = 0
    private var answered = false
    private var misses = 0

    fun poll(from: Sessions, source: PlayerSource, now: Long): Long {
        val read = try {
            from.read(source, now)
        } catch (e: ComFailure) {
            if (++misses < MISSES) return POLL_MS
            if (e.code != ComFailure.NOT_READY) throw e
            null
        }
        misses = 0
        if (read == null || !read.sameTrack(song)) change(read, now)
        song = read
        if (read != null && now >= tryAt) look(from, now)
        return (tryAt - now).coerceIn(SHORTEST_MS, POLL_MS)
    }

    fun forget() {
        misses = 0
        change(null, 0L)
        song = null
    }

    private fun change(read: Song?, now: Long) {
        changedAt = now
        tryAt = if (read == null) NEVER else now
        tries = 0
        failures = 0
        answered = false
        settled = false
        if (read == null) {
            art = null
            cover = null
        }
    }

    private fun look(from: Sessions, now: Long) {
        val bytes = try {
            from.cover()
        } catch (e: ComFailure) {
            val again = ++failures <= RETRIES
            tryAt = if (again) now + RETRY_MS else NEVER
            if (!again && !answered) show(null)
            return
        }
        answered = true
        if (!Arrays.equals(bytes, art)) show(bytes)
        tryAt = if (++tries < TRIES_MS.size) changedAt + TRIES_MS[tries] else NEVER
    }

    private fun show(bytes: ByteArray?) {
        art = bytes
        cover = bytes?.let(paint)
        settled = bytes != null
    }

    private companion object {
        const val POLL_MS = 400L
        const val SHORTEST_MS = 20L
        const val RETRY_MS = 1000L
        const val RETRIES = 3
        const val MISSES = 5
        const val NEVER = Long.MAX_VALUE
        val TRIES_MS = longArrayOf(0L, 350L, 900L, 1800L, 3500L)
    }
}
