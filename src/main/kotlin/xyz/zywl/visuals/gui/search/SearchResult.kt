/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

class SearchResult(
    @JvmField val entry: SearchEntry,
    @JvmField val tier: Int,
    @JvmField val label: IntArray,
    @JvmField val groupStart: Int,
    @JvmField val groupEnd: Int,
    @JvmField val snippet: String?,
    @JvmField val snippetStart: Int,
    @JvmField val snippetEnd: Int,
    @JvmField val choice: String?,
    @JvmField val choiceStart: Int,
    @JvmField val choiceEnd: Int
) {
    override fun toString(): String = entry.path() + " ($tier)"

    companion object {
        const val EXACT = 1
        const val STARTS = 2
        const val WORD_START = 3
        const val CONTAINS = 4
        const val GROUP = 5
        const val OTHER = 6
        const val TYPO = 7
    }
}
