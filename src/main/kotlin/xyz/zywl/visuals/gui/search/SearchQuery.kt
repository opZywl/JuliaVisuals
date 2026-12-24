/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

class SearchQuery private constructor(@JvmField val raw: String) {
    @JvmField
    val folded = SearchText.fold(raw).text

    @JvmField
    val words = if (folded.isEmpty()) emptyArray() else folded.split(' ').toTypedArray()

    @JvmField
    val alternatives = Array(words.size) { index -> SearchText.alternatives(words[index]) }

    fun isEmpty(): Boolean = words.isEmpty()

    companion object {
        const val MAX_LENGTH = 64

        @JvmStatic
        fun of(raw: String?): SearchQuery = SearchQuery(raw.orEmpty())
    }
}
