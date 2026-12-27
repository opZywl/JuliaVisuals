/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

class Song(
    @JvmField val app: String,
    @JvmField val title: String,
    @JvmField val artist: String,
    @JvmField val album: String,
    @JvmField val playing: Boolean,
    @JvmField val lengthMs: Long,
    private val positionMs: Long,
    private val measuredAt: Long,
    private val rate: Double,
    @JvmField val canSkip: Boolean,
    @JvmField val canGoBack: Boolean,
    @JvmField val canSeek: Boolean
) {
    @JvmField val player: String = PlayerNames.label(app)

    fun sameTrack(other: Song?): Boolean =
        other != null && other.title == title && other.artist == artist && other.album == album && other.app == app

    fun hasTime(): Boolean = lengthMs > 0L

    fun positionAt(now: Long): Long {
        val moved = if (playing) ((now - measuredAt).coerceIn(0L, MAX_DRIFT) * rate).toLong() else 0L
        val at = Math.max(0L, positionMs + moved)
        return if (hasTime()) Math.min(at, lengthMs) else at
    }

    fun progressAt(now: Long): Float = if (hasTime()) positionAt(now).toFloat() / lengthMs else 0.0f

    companion object {
        private const val MAX_DRIFT = 48L * 60L * 60L * 1000L

        @JvmStatic
        fun clock(ms: Long): String {
            val total = Math.max(0L, ms) / 1000L
            val hours = total / 3600L
            val minutes = total / 60L % 60L
            val seconds = (total % 60L).toString().padStart(2, '0')
            return if (hours > 0L) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
        }

        @JvmStatic
        fun tidy(text: String): String {
            val out = StringBuilder(text.length)
            for (c in text) {
                if (Character.isSurrogate(c) || c == '\u200b' || c in '\u200d'..'\u200f' || c in '\u202a'..'\u202e' || c == '\ufeff' || c == '\ufe0f') continue
                val space = c.isWhitespace() || Character.isISOControl(c)
                if (!space) out.append(c) else if (out.isNotEmpty() && out[out.length - 1] != ' ') out.append(' ')
            }
            return out.toString().trim()
        }
    }
}
