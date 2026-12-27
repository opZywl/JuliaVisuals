/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.media.Song
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.VisualOrder

internal class SongLine {
    private class Words(val main: String, val rest: String) {
        val backward = VisualOrder.startsRight(main)
        val before = if (backward && rest.isNotEmpty()) rest.removePrefix(DOT) + DOT else ""
        var px = 0
        var mainW = 0.0f
        var width = 0.0f
        var fitted: String? = null
        var fittedFor = -1.0f

        fun measure(d: IslandDraw, bold: Boolean, size: Float) {
            val now = d.pixels(size)
            if (now == px) return
            px = now
            fitted = null
            mainW = if (main.isEmpty()) 0.0f else d.width(bold, size, main)
            width = mainW + if (rest.isEmpty()) 0.0f else d.width(false, size, rest)
        }

        fun same(m: String, r: String): Boolean = m == main && r == rest
    }

    private var shown = Words("", "")
    private var gone: Words? = null
    private var change = 1.0f
    private var offset = 0.0f
    private var rest = PAUSE

    fun set(main: String, rest: String) {
        if (shown.same(main, rest)) return
        gone = if (shown.main.isEmpty()) null else shown
        change = if (gone == null) 1.0f else 0.0f
        shown = Words(main, rest)
        offset = 0.0f
        this.rest = PAUSE
    }

    fun forget() {
        shown = Words("", "")
        gone = null
        change = 1.0f
    }

    fun isEmpty(): Boolean = shown.main.isEmpty()

    fun width(d: IslandDraw, bold: Boolean, size: Float, room: Float): Float {
        if (isEmpty()) return 0.0f
        shown.measure(d, bold, size)
        return Math.min(room, shown.width)
    }

    fun update(dt: Float, room: Float, size: Float, scroll: Boolean) {
        if (change < 1.0f) change = Math.min(1.0f, change + dt / CHANGE)
        if (change >= 1.0f) gone = null
        val turn = shown.width + size * GAP
        if (!scroll || shown.width <= room + 0.5f || shown.px == 0) {
            offset = 0.0f
            rest = PAUSE
        } else if (rest > 0.0f) {
            rest -= dt
        } else {
            offset += dt * size * SPEED
            if (offset >= turn) {
                offset = 0.0f
                rest = PAUSE
            }
        }
    }

    fun draw(d: IslandDraw, bold: Boolean, size: Float, x: Float, cy: Float, room: Float, scroll: Boolean, main: Int, side: Int) {
        val base = d.getAlpha()
        val e = Easing.outCubic(change)
        val old = gone
        if (old != null && e < 1.0f) {
            old.measure(d, bold, size)
            d.setAlpha(base * (1.0f - e))
            line(d, old, bold, size, x, cy - e * size * 0.62f, room, false, main, side, 0.0f)
        }
        d.setAlpha(base * e)
        line(d, shown, bold, size, x, cy + (1.0f - e) * size * 0.62f, room, scroll, main, side, offset)
        d.setAlpha(base)
    }

    private fun line(d: IslandDraw, words: Words, bold: Boolean, size: Float, x: Float, cy: Float, room: Float, scroll: Boolean, main: Int, side: Int, moved: Float) {
        if (words.width <= room + 0.5f) {
            words(d, words, bold, size, x, cy, main, side)
        } else if (scroll) {
            val soft = size * 0.75f
            val pixel = 1.0f / d.pixelsPerUnit()
            val at = Math.round(moved / pixel) * pixel
            val still = soft * (1.0f - Math.min(1.0f, at / soft))
            val turn = words.width + size * GAP
            val from = if (words.backward) x + room - words.width + at else x - at
            val again = if (words.backward) from - turn else from + turn
            d.pushWindow(if (words.backward) x else x - still, if (words.backward) x + room + still else x + room, soft)
            words(d, words, bold, size, from, cy, main, side)
            if (again < x + room && again + words.width > x) words(d, words, bold, size, again, cy, main, side)
            d.popWindow()
        } else {
            d.textMiddle(bold, size, fitted(d, words, bold, size, room), x, cy, main)
        }
    }

    private fun words(d: IslandDraw, words: Words, bold: Boolean, size: Float, x: Float, cy: Float, main: Int, side: Int) {
        if (words.before.isNotEmpty()) {
            d.textMiddle(false, size, words.before, x, cy, side)
            d.textMiddle(bold, size, words.main, x + words.width - words.mainW, cy, main)
            return
        }
        d.textMiddle(bold, size, words.main, x, cy, main)
        if (words.rest.isNotEmpty()) d.textMiddle(false, size, words.rest, x + words.mainW, cy, side)
    }

    private fun fitted(d: IslandDraw, words: Words, bold: Boolean, size: Float, room: Float): String {
        words.fitted?.let { if (words.fittedFor == room) return it }
        words.fittedFor = room
        return d.fit(bold, size, words.main + words.rest, room).also { words.fitted = it }
    }

    companion object {
        private const val PAUSE = 2.4f
        private const val SPEED = 2.1f
        private const val GAP = 2.6f
        private const val CHANGE = 0.36f

        fun parts(song: Song, kind: MusicText): Pair<String, String> {
            val title = song.title.ifEmpty { song.artist }
            val artist = if (song.title.isEmpty()) "" else song.artist
            return when (kind) {
                MusicText.NOTHING -> Pair("", "")
                MusicText.TITLE -> Pair(title, "")
                MusicText.TITLE_ARTIST -> Pair(title, if (artist.isEmpty()) "" else DOT + artist)
                MusicText.ARTIST_TITLE -> if (artist.isEmpty()) Pair(title, "") else Pair(artist, DOT + title)
            }
        }

        private const val DOT = "  \u00b7  "
    }
}
