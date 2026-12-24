/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

internal class RollingText {
    private val cur = CharArray(MAX)
    private val prev = CharArray(MAX)
    private val t = FloatArray(MAX)
    private val up = BooleanArray(MAX)
    private var len = 0
    private var prevLen = 0
    private var text = ""
    private var number = Double.NaN

    @JvmName("set")
    internal fun set(s: String, value: Double, animate: Boolean) {
        if (s == text) return
        val increase = value.isNaN() || number.isNaN() || value >= number
        val newLen = Math.min(MAX, s.length)
        val span = Math.max(len, newLen)
        for (j in 0 until span) {
            val oldC = if (j < len) cur[j] else NONE
            val newC = if (j < newLen) s[s.length - 1 - j] else NONE
            if (oldC == newC) continue
            prev[j] = oldC
            cur[j] = newC
            t[j] = if (animate && text.isNotEmpty()) 0.0f else 1.0f
            up[j] = increase
        }
        prevLen = len
        len = newLen
        text = s
        number = value
    }

    @JvmName("get")
    internal fun get(): String = text

    @JvmName("update")
    internal fun update(dt: Float) {
        val span = Math.max(len, prevLen)
        var rolling = false
        for (j in 0 until span) {
            if (t[j] < 1.0f) {
                t[j] = Math.min(1.0f, t[j] + dt / ROLL_SECONDS)
                rolling = rolling || t[j] < 1.0f
            }
        }
        if (!rolling) prevLen = len
    }

    @JvmName("width")
    internal fun width(d: IslandDraw, bold: Boolean, size: Float): Float {
        var w = 0.0f
        for (j in 0 until len) w += charWidth(d, bold, size, cur[j])
        return w
    }

    @JvmName("draw")
    internal fun draw(d: IslandDraw, bold: Boolean, size: Float, x: Float, cy: Float, color: Int) {
        drawBlinking(d, bold, size, x, cy, color, 1.0f)
    }

    @JvmName("drawBlinking")
    internal fun drawBlinking(d: IslandDraw, bold: Boolean, size: Float, x: Float, cy: Float, color: Int, colonAlpha: Float) {
        val lh = d.lineHeight(bold, size)
        val top = d.middleTop(bold, size, cy)
        var slotRight = x + width(d, bold, size)
        val span = Math.max(len, prevLen)
        val alpha = color ushr 24
        val rgb = color and 0xFFFFFF
        for (j in 0 until span) {
            val c = cur[j]
            val p = prev[j]
            val w = if (j < len) charWidth(d, bold, size, c) else charWidth(d, bold, size, if (p == NONE) '0' else p)
            val sx = slotRight - w
            val k = t[j]
            if (k >= 1.0f) {
                if (c != NONE) {
                    val cc = if (c == ':' && colonAlpha < 1.0f) ((alpha * colonAlpha).toInt() shl 24) or rgb else color
                    d.glyph(bold, size, c, sx, top, cc)
                }
            } else {
                val e = 1.0f - (1.0f - k) * (1.0f - k) * (1.0f - k)
                val dir = if (up[j]) -1.0f else 1.0f
                if (p != NONE) {
                    val a = (alpha * (1.0f - e)).toInt()
                    val pw = charWidth(d, bold, size, p)
                    d.glyphClipped(bold, size, p, slotRight - pw, top + dir * e * lh * 0.9f, (a shl 24) or rgb, top, top + lh)
                }
                if (c != NONE) {
                    val a = (alpha * e).toInt()
                    d.glyphClipped(bold, size, c, sx, top - dir * (1.0f - e) * lh * 0.9f, (a shl 24) or rgb, top, top + lh)
                }
            }
            slotRight -= w
        }
    }

    @JvmName("isRolling")
    internal fun isRolling(): Boolean {
        val span = Math.max(len, prevLen)
        for (j in 0 until span) {
            if (t[j] < 1.0f) return true
        }
        return false
    }

    private companion object {
        const val MAX = 24
        const val ROLL_SECONDS = 0.24f
        const val NONE = '\u0000'

        fun charWidth(d: IslandDraw, bold: Boolean, size: Float, c: Char): Float =
            if (c in '0'..'9') d.digitWidth(bold, size) else d.charWidth(bold, size, c)
    }
}
