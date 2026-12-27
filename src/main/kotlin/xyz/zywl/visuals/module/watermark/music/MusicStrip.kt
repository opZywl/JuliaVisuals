/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.media.Song
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.module.watermark.RollingText
import xyz.zywl.visuals.render.ColorUtil

internal class MusicStrip(private val o: MusicItem, private val view: MusicView) {
    private val line = SongLine()
    private val clock = RollingText()
    private var art: MusicArt? = null
    private var most = Float.MAX_VALUE

    private fun size(s: IslandStyle): Float = s.font * 1.30f

    private fun room(s: IslandStyle): Float = Math.min(most, o.room.getFloat() * s.font / 13.0f)

    private fun tail(s: IslandStyle): Float = if (o.tail.get() && !o.look.get().hasBars()) size(s) * 0.92f else 0.0f

    fun frame(dt: Float, s: IslandStyle, rolling: Boolean) {
        val song = view.song
        if (song != null) {
            val parts = SongLine.parts(song, o.text.get())
            line.set(parts.first, parts.second)
            val at = song.positionAt(System.currentTimeMillis())
            clock.set(time(song, at), if (o.time.get() == MusicTime.LEFT) -at.toDouble() else at.toDouble(), rolling)
        }
        clock.update(dt)
        line.update(dt, room(s), s.font, o.scroll.get())
    }

    private fun time(song: Song, at: Long): String = when {
        !song.hasTime() || o.time.get() == MusicTime.OFF -> ""
        o.time.get() == MusicTime.ELAPSED -> Song.clock(at)
        o.time.get() == MusicTime.LEFT -> "-" + Song.clock(song.lengthMs - at)
        else -> Song.clock(at) + " / " + Song.clock(song.lengthMs)
    }

    private fun clockW(d: IslandDraw, s: IslandStyle): Float {
        val text = clock.get()
        if (text.isEmpty()) return 0.0f
        val digits = text.count { it in '0'..'9' }
        return digits * d.digitWidth(false, s.small) + d.width(false, s.small, text.filterNot { it in '0'..'9' })
    }

    fun measure(d: IslandDraw, s: IslandStyle): Float {
        var w = size(s) * o.look.get().wide
        val words = line.width(d, false, s.font, room(s))
        if (words > 0.0f) w += s.gap * 1.3f + words
        val bars = tail(s)
        if (bars > 0.0f) w += s.gap * 1.3f + bars
        val time = clockW(d, s)
        if (time > 0.0f) w += s.gap * 1.5f + time
        return w
    }

    fun squeeze(d: IslandDraw, s: IslandStyle, whole: Float) {
        most = Float.MAX_VALUE
        val others = measure(d, s) - line.width(d, false, s.font, room(s))
        most = Math.max(s.font * 2.0f, whole - others)
    }

    fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        val art = art ?: MusicArt(d, view).also { art = it }
        val w = measure(d, s)
        view.colors.set(o.color.get(), s, x, w, ClientClock.seconds())
        val song = view.song
        if (song != null && song.hasTime()) drawProgress(d, s, x, cy, w, song.progressAt(System.currentTimeMillis()))
        val size = size(s)
        val look = o.look.get()
        art.draw(look, x, cy, size)
        var cursor = x + size * look.wide + s.gap * 1.3f
        val room = room(s)
        val words = line.width(d, false, s.font, room)
        val awake = 0.62f + 0.38f * view.motion.playing
        if (words > 0.0f) {
            line.draw(d, false, s.font, cursor, cy, words, o.scroll.get(), ColorUtil.mulAlpha(s.text, awake), ColorUtil.mulAlpha(s.dim, awake))
            cursor += words + s.gap * 1.3f
        }
        val bars = tail(s)
        if (bars > 0.0f) {
            art.voice(cursor, cy, bars, size * 0.74f)
            cursor += bars + s.gap * 1.3f
        }
        if (clock.get().isNotEmpty()) clock.draw(d, false, s.small, cursor + s.gap * 0.2f, cy, s.dim)
    }

    private fun drawProgress(d: IslandDraw, s: IslandStyle, x: Float, cy: Float, w: Float, at: Float) {
        val colors = view.colors
        when (o.progress.get()) {
            MusicProgress.OFF -> Unit
            MusicProgress.LINE -> {
                val h = Math.max(1.0f, s.font * 0.115f)
                val y = cy + s.height / 2.0f - h - s.font * 0.17f
                d.roundRect(x, y, w, h, h / 2.0f, ColorUtil.withAlpha(s.text, 0.13f))
                d.roundRect(x, y, Math.max(h, w * at), h, h / 2.0f, colors.at(0.0f))
            }
            MusicProgress.FILL -> {
                val h = s.height - 6.0f
                val pad = s.pad * 0.5f
                d.roundRect(x - pad, cy - h / 2.0f, Math.max(h * 0.5f, (w + pad * 2.0f) * at), h, h * 0.28f, ColorUtil.withAlpha(colors.at(0.0f), 0.20f))
            }
        }
    }
}
