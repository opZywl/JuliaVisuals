/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import com.ibm.icu.text.ArabicShaping
import com.ibm.icu.text.Bidi

object VisualOrder {
    private const val MOST = 64
    private const val SHAPE = 8
    private const val MIRROR = 2
    private const val LEFT_FIRST = 126

    private val known = object : LinkedHashMap<String, String>(MOST, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean = size > MOST
    }

    @JvmStatic
    fun of(text: CharSequence): CharSequence {
        if (!turns(text)) return text
        val key = text.toString()
        return known[key] ?: order(key).also { known[key] = it }
    }

    @JvmStatic
    fun startsRight(text: CharSequence): Boolean {
        for (i in text.indices) {
            when (Character.getDirectionality(text[i])) {
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            }
        }
        return false
    }

    private fun turns(text: CharSequence): Boolean {
        for (i in text.indices) {
            val c = text[i]
            if (c >= '\u0590' && (c <= '\u08ff' || c in '\ufb1d'..'\ufdff' || c in '\ufe70'..'\ufefe')) return true
        }
        return false
    }

    private fun order(text: String): String = try {
        Turner.turn(text)
    } catch (e: Exception) {
        text
    } catch (e: LinkageError) {
        text
    }

    private object Turner {
        fun turn(text: String): String {
            var from = 0
            var to = text.length
            while (from < to && outer(text[from])) from++
            while (to > from && outer(text[to - 1])) to--
            val inner = text.substring(from, to).filterNot { it.isSurrogate() }
            val line = Bidi(PersianForms.join(inner, ArabicShaping(SHAPE).shape(inner)), LEFT_FIRST)
            line.setReorderingMode(0)
            return text.substring(0, from) + line.writeReordered(MIRROR) + text.substring(to)
        }

        private fun outer(c: Char): Boolean = c == ' ' || c == '\u00b7'
    }
}
