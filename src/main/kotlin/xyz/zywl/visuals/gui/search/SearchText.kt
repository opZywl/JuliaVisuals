/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import java.text.Normalizer
import kotlin.math.abs

/** Search normalization with an offset map back to the original UTF-16 text. */
object SearchText {

    private val synonyms = arrayOf(
        arrayOf("color", "colour"),
        arrayOf("opacity", "alpha", "transparency", "transparent"),
        arrayOf("chroma", "rainbow", "rgb"),
        arrayOf("size", "scale"),
        arrayOf("distance", "range"),
        arrayOf("speed", "fast", "slow")
    )

    @JvmField
    val EMPTY = Folded("", IntArray(0), 0)

    @JvmStatic
    fun fold(text: String?): Folded {
        if (text.isNullOrEmpty()) return EMPTY

        val out = StringBuilder(text.length)
        var offsets = IntArray(text.length * 2 + 2)
        var count = 0
        var space = true

        for (i in text.indices) {
            val c = text[i]
            if (c == '\'' || c == '\u2019') continue
            val base = if (c < '\u0080') null else decompose(c)
            for (k in 0 until (base?.length ?: 1)) {
                val b = base?.get(k) ?: c
                if (isMark(b)) continue
                val letterOrDigit = Character.isLetterOrDigit(b)
                if (!letterOrDigit && space) continue

                if (count + 1 >= offsets.size) offsets = offsets.copyOf(offsets.size * 2)
                out.append(if (letterOrDigit) Character.toLowerCase(b) else ' ')
                offsets[count++] = i
                space = !letterOrDigit
            }
        }

        if (count > 0 && out[count - 1] == ' ') out.setLength(--count)
        return Folded(out.toString(), offsets.copyOf(count), text.length)
    }

    private fun isMark(c: Char): Boolean = when (Character.getType(c)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }

    private fun decompose(c: Char): String = when (c) {
        '\u00df' -> "ss"
        '\u00c6', '\u00e6' -> "ae"
        '\u0152', '\u0153' -> "oe"
        '\u00d8', '\u00f8' -> "o"
        '\u0141', '\u0142' -> "l"
        '\u0110', '\u0111' -> "d"
        else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
    }

    @JvmStatic
    fun alternatives(word: String): Array<String> {
        var alternatives: LinkedHashSet<String>? = null
        for (group in synonyms) {
            if (group.none { it == word || isSynonymPrefix(word, it) }) continue

            val matches = alternatives ?: linkedSetOf(word).also { alternatives = it }
            for (candidate in group) {
                if (!candidate.startsWith(word)) matches.add(candidate)
            }
        }
        return alternatives?.toTypedArray() ?: arrayOf(word)
    }

    private fun isSynonymPrefix(word: String, candidate: String): Boolean =
        word.length >= 4 && word.length >= candidate.length * 0.6f && candidate.startsWith(word)

    @JvmStatic
    fun withinOneTypo(a: String, leftLength: Int, b: String, rightLength: Int): Boolean {
        if (abs(leftLength - rightLength) > 1) return false

        var index = 0
        while (index < leftLength && index < rightLength && a[index] == b[index]) index++
        if (index == leftLength && index == rightLength) return true

        return when {
            leftLength > rightLength -> a.regionMatches(index + 1, b, index, rightLength - index)
            leftLength < rightLength -> b.regionMatches(index + 1, a, index, leftLength - index)
            a.regionMatches(index + 1, b, index + 1, leftLength - index - 1) -> true
            else -> adjacentSwapMatches(a, b, index, leftLength)
        }
    }

    private fun adjacentSwapMatches(a: String, b: String, index: Int, length: Int): Boolean =
        index + 1 < length && a[index] == b[index + 1] && a[index + 1] == b[index] &&
            a.regionMatches(index + 2, b, index + 2, length - index - 2)

    @JvmStatic
    fun typoMatch(typed: String, word: String): Boolean {
        val typedLength = typed.length
        val wordLength = word.length
        if (withinOneTypo(typed, typedLength, word, wordLength)) return true
        return (typedLength - 1..typedLength + 1).any { length ->
            length > 0 && length < wordLength && withinOneTypo(typed, typedLength, word, length)
        }
    }

    @JvmStatic
    fun distance(a: String, b: String, max: Int): Int {
        val leftLength = a.length
        val rightLength = b.length
        if (abs(leftLength - rightLength) > max) return max + 1

        var previousTwo = IntArray(rightLength + 1)
        var previous = IntArray(rightLength + 1) { it }
        var current = IntArray(rightLength + 1)
        for (i in 1..leftLength) {
            current[0] = i
            var best = i
            for (j in 1..rightLength) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                val edit = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
                current[j] = if (transposes(a, b, i, j)) minOf(edit, previousTwo[j - 2] + 1) else edit
                best = minOf(best, current[j])
            }

            if (best > max) return max + 1
            val reusable = previousTwo
            previousTwo = previous
            previous = current
            current = reusable
        }
        return previous[rightLength]
    }

    private fun transposes(a: String, b: String, i: Int, j: Int): Boolean =
        i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]

    class Folded(
        @JvmField val text: String,
        @JvmField val from: IntArray,
        @JvmField val length: Int
    ) {
        @JvmField
        val words: Array<String>

        @JvmField
        val wordStart: IntArray

        init {
            val words = ArrayList<String>()
            val starts = ArrayList<Int>()
            var start = 0
            for (i in 0..text.length) {
                if (i != text.length && text[i] != ' ') continue
                if (i > start) {
                    words.add(text.substring(start, i))
                    starts.add(start)
                }
                start = i + 1
            }
            this.words = words.toTypedArray()
            wordStart = starts.toIntArray()
        }

        fun isEmpty(): Boolean = text.isEmpty()

        fun wordStartAt(index: Int): Boolean = index == 0 || text[index - 1] == ' '

        fun originalStart(start: Int): Int = if (start < from.size) from[start] else length

        fun originalEnd(end: Int): Int = if (end <= 0) 0 else minOf(length, from[end - 1] + 1)
    }
}
