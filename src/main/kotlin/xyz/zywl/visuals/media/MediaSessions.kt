/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import com.sun.jna.Memory
import com.sun.jna.Pointer
import java.io.ByteArrayOutputStream

internal class MediaSessions(private val com: Com) : Sessions {
    private val manager: Pointer
    private val clock = SongClock()
    private var picked: Pointer? = null
    private var start = 0L

    init {
        val statics = com.factory(MANAGER, MANAGER_STATICS)
        val request = try {
            com.get("RequestAsync", statics, 6)
        } finally {
            com.release(statics)
        }
        manager = com.await("RequestAsync", request, true, WAIT_MS) ?: throw ComFailure("RequestAsync", 0)
    }

    private class Found(val session: Pointer, val app: String, val status: Int)

    override fun read(source: PlayerSource, now: Long): Song? {
        drop()
        val list = com.get("GetSessions", manager, 7)
        val found = ArrayList<Found>()
        try {
            for (i in 0 until Math.min(com.int(list, 7), MOST)) look(list, i)?.let(found::add)
        } finally {
            com.release(list)
        }
        try {
            val current = if (source == PlayerSource.CURRENT) current() else null
            while (true) {
                val at = pick(found, source, current)
                if (at < 0) {
                    clock.forget()
                    return null
                }
                val one = found.removeAt(at)
                picked = one.session
                val last = found.none { it.status == PLAYING }
                val song = named(one, now, last)
                if (song != null || last) return song
                drop()
            }
        } finally {
            for (other in found) com.release(other.session)
        }
    }

    private fun named(found: Found, now: Long, last: Boolean): Song? = try {
        song(found, now)
    } catch (e: ComFailure) {
        if (last || e.code != ComFailure.NOT_READY) throw e
        null
    }

    private fun look(list: Pointer, i: Int): Found? {
        val session = try {
            com.find("GetAt", list, 6, i) ?: return null
        } catch (e: ComFailure) {
            return null
        }
        return try {
            Found(session, com.text(session, 6), status(session))
        } catch (e: ComFailure) {
            com.release(session)
            null
        }
    }

    private fun current(): String? = try {
        com.find("GetCurrentSession", manager, 6)?.let { session ->
            try {
                com.text(session, 6)
            } finally {
                com.release(session)
            }
        }
    } catch (e: ComFailure) {
        null
    }

    private fun status(session: Pointer): Int {
        val info = com.find("GetPlaybackInfo", session, 9) ?: return 0
        try {
            return com.int(info, 7)
        } finally {
            com.release(info)
        }
    }

    private fun song(found: Found, now: Long): Song? {
        val properties = properties(found.session) ?: return null
        val title: String
        val artist: String
        val album: String
        try {
            title = Song.tidy(com.text(properties, 6))
            artist = Song.tidy(com.text(properties, 9)).ifEmpty { Song.tidy(com.text(properties, 8)) }
            album = Song.tidy(com.text(properties, 10))
        } finally {
            com.release(properties)
        }
        if (title.isEmpty() && artist.isEmpty()) return null
        var next = false
        var previous = false
        var seek = false
        var rate = 1.0
        val info = com.find("GetPlaybackInfo", found.session, 9)
        if (info != null) {
            try {
                val controls = com.find("Controls", info, 6)
                if (controls != null) {
                    next = com.flag(controls, 12)
                    previous = com.flag(controls, 13)
                    seek = com.flag(controls, 20)
                    com.release(controls)
                }
                val speed = com.find("PlaybackRate", info, 10)
                if (speed != null) {
                    rate = com.double(speed, 6)
                    com.release(speed)
                }
            } finally {
                com.release(info)
            }
        }
        var end = 0L
        var position = 0L
        var updated = 0L
        val timeline = com.find("GetTimelineProperties", found.session, 8)
        if (timeline != null) {
            start = com.long(timeline, 6) / TICKS
            end = com.long(timeline, 7) / TICKS
            position = com.long(timeline, 10) / TICKS
            updated = com.long(timeline, 11) / TICKS - EPOCH_MS
            com.release(timeline)
        }
        val playing = found.status == PLAYING
        if (rate !in 0.0..4.0) rate = 1.0
        val length = if (end - start in 0L..LONGEST_MS) end - start else 0L
        clock.follow(listOf(found.app, title, artist, album).joinToString("\n"), Math.max(0L, position - start), updated, playing, rate, now)
        return Song(found.app, title, artist, album, playing, length, clock.at, clock.since, rate, next, previous, seek)
    }

    private fun properties(session: Pointer): Pointer? =
        com.await("TryGetMediaPropertiesAsync", com.get("TryGetMediaPropertiesAsync", session, 7), true, WAIT_MS)

    override fun cover(): ByteArray? {
        val properties = properties(picked ?: return null) ?: return null
        val reference = try {
            com.find("Thumbnail", properties, 15)
        } finally {
            com.release(properties)
        } ?: return null
        val open = try {
            com.get("OpenReadAsync", reference, 6)
        } finally {
            com.release(reference)
        }
        val source = com.await("OpenReadAsync", open, true, WAIT_MS) ?: return null
        val stream = try {
            com.made("CreateStreamOverRandomAccessStream", "shcore", "CreateStreamOverRandomAccessStream", source, STREAM)
        } finally {
            com.release(source)
        }
        try {
            val out = ByteArrayOutputStream()
            val block = Memory(BLOCK.toLong())
            val count = Memory(4)
            while (out.size() <= MAX_COVER) {
                count.setInt(0, 0)
                com.check("Read", com.call(stream, 3, block, BLOCK, count))
                val n = count.getInt(0)
                if (n <= 0) return if (out.size() == 0) null else out.toByteArray()
                out.write(block.getByteArray(0, Math.min(n, BLOCK)), 0, Math.min(n, BLOCK))
            }
            return null
        } finally {
            com.release(stream)
        }
    }

    override fun send(command: PlayerCommand, value: Long): Boolean {
        val session = picked ?: return false
        val operation = if (command == PlayerCommand.SEEK) {
            com.get(command.name, session, command.slot, (start + value) * TICKS)
        } else {
            com.get(command.name, session, command.slot)
        }
        com.await(command.name, operation, false, WAIT_MS)
        return true
    }

    private fun drop() {
        com.release(picked)
        picked = null
        start = 0L
    }

    override fun close() {
        drop()
        com.release(manager)
    }

    companion object {
        private const val MANAGER = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager"
        private val MANAGER_STATICS = Com.id("2050c4ee-11a0-57de-aed7-c97c70338245")
        private val STREAM = Com.id("0000000c-0000-0000-C000-000000000046")
        private const val PLAYING = 4
        private const val WAIT_MS = 2500L
        private const val MOST = 24
        private const val TICKS = 10_000L
        private const val EPOCH_MS = 11_644_473_600_000L
        private const val LONGEST_MS = 48L * 60L * 60L * 1000L
        private const val BLOCK = 65536
        private const val MAX_COVER = 12 * 1024 * 1024

        private fun pick(found: List<Found>, source: PlayerSource, current: String?): Int =
            PlayerSource.pick(found.map { it.app }, found.map { it.status == PLAYING }, source, current)
    }
}
