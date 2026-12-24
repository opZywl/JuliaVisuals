/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.chat

import java.util.regex.Pattern
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.util.EnumChatFormatting
import net.minecraft.util.IChatComponent
import xyz.zywl.visuals.hud.HudFont

internal object ChatWrap {
    @JvmField
    val MOD: Measure = object : Measure {
        override fun width(formatted: String?): Float = HudFont.width(formatted)

        override fun fit(formatted: String?, room: Float): Int = HudFont.trimToWidth(formatted!!, room).length
    }

    @JvmField
    val VANILLA: Measure = object : Measure {
        override fun width(formatted: String?): Float = font().getStringWidth(formatted).toFloat()

        override fun fit(formatted: String?, room: Float): Int =
            font().trimStringToWidth(formatted, Math.floor((room + 0.001f).toDouble()).toInt()).length
    }

    private val NEWLINES = Pattern.compile("\n")

    private fun font(): FontRenderer = Minecraft.getMinecraft().fontRendererObj

    @JvmStatic
    fun wrap(message: IChatComponent, maxWidth: Float, m: Measure, colors: Boolean): MutableList<Line> {
        val out = ArrayList<Line>()
        var line = Builder()
        var wrapped = false
        val limit = Math.max(8.0f, maxWidth)
        for (part in message) {
            val raw = part.unformattedTextForChat
            if (raw.isEmpty()) continue
            val style = if (colors) part.chatStyle.formattingCode else ""
            val chunks = NEWLINES.split(raw, -1)
            chunksLoop@ for (c in chunks.indices) {
                if (c > 0) {
                    out.add(line.build())
                    line = Builder()
                    wrapped = false
                }
                var text = if (colors) chunks[c] else EnumChatFormatting.getTextWithoutFormattingCodes(chunks[c])
                var prefix = style
                while (text.isNotEmpty()) {
                    if (line.width == 0.0f && wrapped) {
                        var spaces = 0
                        while (spaces < text.length && text[spaces] == ' ') spaces++
                        text = text.substring(spaces)
                        if (text.isEmpty()) continue@chunksLoop
                    }
                    val full = prefix + text
                    val room = limit - line.width
                    val fw = m.width(full)
                    if (fw <= room + 0.001f) {
                        line.add(part, full, fw)
                        continue@chunksLoop
                    }
                    val fit = Math.min(Math.max(0, m.fit(full, room) - prefix.length), text.length)
                    val space = text.lastIndexOf(' ', fit)
                    var head: String? = null
                    var tail: String? = null
                    if (fit < text.length && text[fit] == ' ') {
                        head = text.substring(0, fit)
                        tail = text.substring(fit + 1)
                    } else if (space > 0) {
                        head = text.substring(0, space)
                        tail = text.substring(space + 1)
                    }
                    if (head != null && line.width == 0.0f && m.width(prefix + head) <= 0.0f) {
                        head = null
                    }
                    if (head == null && line.width > 0.0f) {
                        out.add(line.build())
                        line = Builder()
                        wrapped = true
                        continue
                    }
                    if (head == null) {
                        var cut = Math.max(1, fit)
                        if (cut < text.length && text[cut - 1] == '§') {
                            cut = if (cut > 1) cut - 1 else Math.min(text.length, cut + 1)
                        }
                        head = text.substring(0, cut)
                        tail = text.substring(cut)
                    }
                    val headFull = prefix + head
                    line.add(part, headFull, m.width(headFull))
                    out.add(line.build())
                    line = Builder()
                    wrapped = true
                    prefix = FontRenderer.getFormatFromString(headFull)
                    text = tail!!
                }
            }
        }
        if (line.width > 0.0f || out.isEmpty() || line.text.isNotEmpty()) {
            out.add(line.build())
        }
        return out
    }

    interface Measure {
        fun width(formatted: String?): Float

        fun fit(formatted: String?, room: Float): Int
    }

    class Line internal constructor(
        @JvmField val text: String,
        @JvmField val width: Float,
        @JvmField val parts: Array<IChatComponent>,
        @JvmField val x0: FloatArray,
        @JvmField val x1: FloatArray
    ) {
        fun partAt(x: Float): IChatComponent? {
            for (i in parts.indices) {
                if (x >= x0[i] && x < x1[i]) return parts[i]
            }
            return null
        }
    }

    private class Builder {
        val text = StringBuilder()
        private val parts = ArrayList<IChatComponent>()
        private val spans = ArrayList<FloatArray>()
        var width = 0.0f

        fun add(part: IChatComponent, formatted: String, w: Float) {
            if (formatted.isEmpty()) return
            text.append(formatted).append("§r")
            if (w > 0.0f) {
                parts.add(part)
                spans.add(floatArrayOf(width, width + w))
            }
            width += w
        }

        fun build(): Line {
            val x0 = FloatArray(parts.size)
            val x1 = FloatArray(parts.size)
            for (i in parts.indices) {
                x0[i] = spans[i][0]
                x1[i] = spans[i][1]
            }
            return Line(text.toString(), width, parts.toTypedArray(), x0, x1)
        }
    }
}
