/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

internal object PersianForms {
    private const val BOTH = "\u067e\u0679\u0686\u06a4\u06a9\u06ad\u06af\u06be\u06c1\u06cc"
    private const val BOTH_FORMS = "\ufb56\ufb66\ufb7a\ufb6a\ufb8e\ufbd3\ufb92\ufbaa\ufba6\ufbfc"
    private const val AFTER = "\u0688\u0691\u0698\u06ba\u06c6\u06d2"
    private const val AFTER_FORMS = "\ufb88\ufb8c\ufb8a\ufb9e\ufbd9\ufbae"
    private const val ALONE = "\u0621\u0622\u0623\u0624\u0625\u0627\u0629\u062f\u0630\u0631\u0632\u0648\u0649$AFTER"

    fun join(text: String, shaped: String): String {
        if (text.none { it in BOTH || it in AFTER }) return shaped
        val out = StringBuilder(shaped)
        var from = 0
        for (i in out.indices) {
            val c = out[i]
            if (c in BOTH || c in AFTER) {
                from = text.indexOf(c, from)
                if (from < 0) return shaped
                out[i] = form(text, from)
                from++
            }
        }
        return out.toString()
    }

    private fun form(text: String, at: Int): Char {
        val c = text[at]
        val joinsBefore = neighbour(text, at, -1).let { it != NONE && it !in ALONE }
        val both = BOTH.indexOf(c)
        if (both < 0) return AFTER_FORMS[AFTER.indexOf(c)] + if (joinsBefore) 1 else 0
        val joinsAfter = neighbour(text, at, 1).let { it != NONE && it != HAMZA }
        return BOTH_FORMS[both] + if (joinsBefore && joinsAfter) 3 else if (joinsAfter) 2 else if (joinsBefore) 1 else 0
    }

    private fun neighbour(text: String, at: Int, step: Int): Char {
        var i = at + step
        while (i in text.indices && isMark(text[i])) i += step
        return if (i in text.indices && isLetter(text[i])) text[i] else NONE
    }

    private fun isMark(c: Char): Boolean = c in '\u064b'..'\u065f' || c == '\u0670' || c in '\u0610'..'\u061a' || c in '\u06d6'..'\u06dc'

    private fun isLetter(c: Char): Boolean = c in '\u0620'..'\u064a' || c in '\u0671'..'\u06d3' || c == '\u0640'

    private const val NONE = '\u0000'
    private const val HAMZA = '\u0621'
}
