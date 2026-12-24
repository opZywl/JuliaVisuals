/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import net.minecraft.client.gui.FontRenderer
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.render.ColorUtil

object MyName {
    @JvmStatic
    fun plain(formatted: String): String {
        val sb = StringBuilder(formatted.length)
        var i = 0
        while (i < formatted.length) {
            val c = formatted[i]
            if (c == '\u00a7' && i + 1 < formatted.length) {
                i += 2
                continue
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    @JvmStatic
    @JvmName("ownColors")
    internal fun ownColors(formatted: String, base: Int): IntArray {
        val out = IntArray(formatted.length)
        var n = 0
        var color = base and 0xFFFFFF
        var i = 0
        while (i < formatted.length) {
            val c = formatted[i]
            if (c == '\u00a7' && i + 1 < formatted.length) {
                val code = Character.toLowerCase(formatted[i + 1])
                val index = "0123456789abcdef".indexOf(code)
                if (index >= 0) {
                    color = HudFont.COLORS[index]
                } else if (code == 'r') {
                    color = base and 0xFFFFFF
                }
                i += 2
                continue
            }
            out[n++] = color
            i++
        }
        return out.copyOf(n)
    }

    @JvmStatic
    @JvmName("tint")
    internal fun tint(e: NametagElement, plain: String, name: String?, time: Double, own: IntArray?): IntArray? {
        if (name.isNullOrEmpty()) return null
        var at = plain.indexOf(name)
        if (at < 0) return null
        val out = IntArray(plain.length)
        val n = name.length
        var any = false
        while (at >= 0) {
            for (k in 0 until n) {
                val t = if (n == 1) 0.5f else k.toFloat() / (n - 1).toFloat()
                var c = e.nameColorAt(t, time)
                val shine = e.shimmerAt(t, time)
                if (c == 0) {
                    if (shine <= 0.0f) continue
                    c = if (own != null && at + k < own.size) own[at + k] or 0xFF000000.toInt() else -1
                }
                if (shine > 0.0f) c = ColorUtil.lerp(c or 0xFF000000.toInt(), -1, shine)
                out[at + k] = c or 0xFF000000.toInt()
                any = true
            }
            at = plain.indexOf(name, at + n)
        }
        return if (any) out else null
    }

    @JvmStatic
    @JvmName("tintFormatted")
    internal fun tintFormatted(e: NametagElement, formatted: String, name: String?, time: Double, base: Int): IntArray? {
        val plain = plain(formatted)
        if (name == null || plain.indexOf(name) < 0) return null
        return tint(e, plain, name, time, if (e.shimmer.get()) ownColors(formatted, base) else null)
    }

    @JvmStatic
    fun drawVanilla(fr: FontRenderer, formatted: String?, x: Float, y: Float, color: Int, shadow: Boolean, tint: IntArray?) {
        if (tint == null) {
            fr.drawString(formatted, x, y, color, shadow)
            return
        }
        val alpha = color and 0xFF000000.toInt()
        val run = StringBuilder()
        var runX = x
        var activeColor = '\u0000'
        val styles = StringBuilder()
        var glyph = 0
        var i = 0
        val text = formatted!!
        while (i < text.length) {
            val c = text[i]
            if (c == '\u00a7' && i + 1 < text.length) {
                val code = Character.toLowerCase(text[i + 1])
                if ("0123456789abcdef".indexOf(code) >= 0) {
                    activeColor = code
                    styles.setLength(0)
                } else if (code == 'r') {
                    activeColor = '\u0000'
                    styles.setLength(0)
                } else if ("klmno".indexOf(code) >= 0) {
                    styles.append('\u00a7').append(code)
                }
                run.append(c).append(text[i + 1])
                i += 2
                continue
            }
            if (glyph < tint.size && tint[glyph] != 0) {
                if (run.isNotEmpty()) {
                    val s = run.toString()
                    fr.drawString(s, runX, y, color, shadow)
                    runX += fr.getStringWidth(s).toFloat()
                    run.setLength(0)
                }
                val s = styles.toString() + c
                fr.drawString(s, runX, y, alpha or (tint[glyph] and 0xFFFFFF), shadow)
                runX += fr.getStringWidth(s).toFloat()
                if (activeColor != '\u0000') run.append('\u00a7').append(activeColor)
                run.append(styles)
            } else {
                run.append(c)
            }
            glyph++
            i++
        }
        if (run.isNotEmpty()) fr.drawString(run.toString(), runX, y, color, shadow)
    }
}
