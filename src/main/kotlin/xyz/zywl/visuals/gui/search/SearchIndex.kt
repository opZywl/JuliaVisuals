/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.search

import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle

class SearchIndex(@JvmField val page: String?, @JvmField val title: String?) {
    private val entries = ArrayList<SearchEntry>()

    @JvmField
    var version = 0

    fun entries(): MutableList<SearchEntry> = entries

    fun add(
        kind: SearchEntry.Kind?,
        row: Setting?,
        key: Any?,
        label: String?,
        group: String?,
        description: String?,
        owner: SettingStyle?,
        choices: Array<out String?>?,
        keywords: Array<out String?>?
    ): SearchEntry {
        return SearchEntry(kind, row, key, label, group, description, owner, entries.size, choices, keywords)
            .also { entries.add(it) }
    }

    fun search(query: SearchQuery, out: MutableList<SearchResult>): MutableList<SearchResult> {
        out.clear()
        if (query.isEmpty()) return out
        for (i in entries.indices) {
            match(entries[i], query)?.let { out.add(it) }
        }
        out.sortWith(BY_TIER)
        return out
    }

    fun count(query: SearchQuery): Int =
        if (query.isEmpty()) 0 else entries.count { match(it, query) != null }

    fun didYouMean(query: SearchQuery): String? {
        if (query.isEmpty()) return null
        val max = maxOf(2, query.folded.length / 3)
        var best: String? = null
        var bestDistance = max + 1

        for (entry in entries) {
            if (entry.fLabel.isEmpty()) continue
            var distance = SearchText.distance(query.folded, entry.fLabel.text, max)
            if (query.words.size == 1) {
                for (word in entry.fLabel.words) {
                    distance = minOf(distance, SearchText.distance(query.folded, word, max))
                }
            }
            if (distance < bestDistance) {
                bestDistance = distance
                best = entry.label
            }
        }
        return best
    }

    companion object {
        private val BY_TIER = compareBy<SearchResult> { it.tier }.thenBy { it.entry.order }

        @JvmStatic
        fun match(entry: SearchEntry, query: SearchQuery): SearchResult? = EntryMatch(entry, query).result()

        @JvmStatic
        fun snippet(text: String, start: Int, end: Int, range: IntArray): String {
            var from = maxOf(0, start - 26)
            var to = minOf(text.length, end + 42)
            if (from > 0) {
                val space = text.indexOf(' ', from)
                if (space in 0 until start) from = space + 1
            }
            if (to < text.length) {
                val space = text.lastIndexOf(' ', to)
                if (space > end) to = space
            }

            val prefix = if (from > 0) "\u2026" else ""
            var cut = to
            while (cut > from && text[cut - 1] == ' ') cut--
            val shift = prefix.length - from
            range[0] = start + shift
            range[1] = end + shift
            return prefix + text.substring(from, cut) + if (to < text.length) "\u2026" else ""
        }
    }

    private class EntryMatch(private val entry: SearchEntry, private val query: SearchQuery) {
        private val label = IntArray(query.words.size * 2)
        private var labelCount = 0
        private var groupStart = -1
        private var groupEnd = -1
        private var allLabel = true
        private var allLabelOrGroup = true
        private var typo = false
        private var allWordStarts = true
        private var snippet: String? = null
        private var snippetStart = 0
        private var snippetEnd = 0
        private var choice: String? = null
        private var choiceStart = 0
        private var choiceEnd = 0

        fun result(): SearchResult? {
            for (index in query.words.indices) {
                if (!matchWord(index)) return null
            }

            val ranges = if (labelCount == 0) IntArray(0) else merge(label, labelCount)
            return SearchResult(
                entry, tier(), ranges, groupStart, groupEnd,
                if (allLabelOrGroup) null else snippet, snippetStart, snippetEnd,
                choice, choiceStart, choiceEnd
            )
        }

        private fun matchWord(index: Int): Boolean {
            val alternatives = query.alternatives[index]
            val labelHit = find(entry.fLabel, alternatives)
            if (labelHit >= 0L) {
                if (!entry.fLabel.wordStartAt(start(labelHit))) allWordStarts = false
                saveLabel(labelHit)
                return true
            }
            allLabel = false

            val groupHit = find(entry.fGroup, alternatives)
            if (groupHit >= 0L) {
                saveGroup(groupHit)
                return true
            }
            allLabelOrGroup = false

            if (matchDetails(false) { find(it, alternatives) }) return true
            val word = query.words[index]
            if (word.length < 4 || !matchTypo(word)) return false
            typo = true
            return true
        }

        private fun matchTypo(word: String): Boolean {
            val labelHit = findTypo(entry.fLabel, word)
            if (labelHit >= 0L) {
                saveLabel(labelHit)
                return true
            }
            val groupHit = findTypo(entry.fGroup, word)
            if (groupHit >= 0L) {
                saveGroup(groupHit)
                return true
            }
            return matchDetails(true) { findTypo(it, word) }
        }

        private inline fun matchDetails(useWholeKeyword: Boolean, findHit: (SearchText.Folded) -> Long): Boolean {
            for (i in entry.fChoices.indices) {
                val folded = entry.fChoices[i]
                val hit = findHit(folded)
                if (hit < 0L) continue
                if (choice == null) {
                    choice = entry.choices[i]
                    choiceStart = folded.originalStart(start(hit))
                    choiceEnd = folded.originalEnd(start(hit) + length(hit))
                }
                return true
            }

            val descriptionHit = findHit(entry.fDesc)
            if (descriptionHit >= 0L) {
                if (snippet == null) saveDescription(descriptionHit)
                return true
            }

            for (i in entry.fKeywords.indices) {
                val folded = entry.fKeywords[i]
                val hit = findHit(folded)
                if (hit < 0L) continue
                if (snippet == null) {
                    val text = "Also: " + entry.keywords[i]
                    snippet = text
                    snippetStart = if (useWholeKeyword) 6 else 6 + folded.originalStart(start(hit))
                    snippetEnd = if (useWholeKeyword) text.length else 6 + folded.originalEnd(start(hit) + length(hit))
                }
                return true
            }
            return false
        }

        private fun saveLabel(hit: Long) {
            label[labelCount++] = entry.fLabel.originalStart(start(hit))
            label[labelCount++] = entry.fLabel.originalEnd(start(hit) + length(hit))
        }

        private fun saveGroup(hit: Long) {
            if (groupStart >= 0) return
            groupStart = entry.fGroup.originalStart(start(hit))
            groupEnd = entry.fGroup.originalEnd(start(hit) + length(hit))
        }

        private fun saveDescription(hit: Long) {
            val range = IntArray(2)
            snippet = SearchIndex.snippet(
                entry.description, entry.fDesc.originalStart(start(hit)),
                entry.fDesc.originalEnd(start(hit) + length(hit)), range
            )
            snippetStart = range[0]
            snippetEnd = range[1]
        }

        private fun tier(): Int {
            if (typo) return SearchResult.TYPO
            if (!allLabel) return if (allLabelOrGroup) SearchResult.GROUP else SearchResult.OTHER

            val text = entry.fLabel.text
            val alternatives = if (query.words.size == 1) query.alternatives[0] else emptyArray()
            return when {
                text == query.folded || alternatives.any { text == it } -> SearchResult.EXACT
                text.startsWith(query.folded) || alternatives.any { text.startsWith(it) } -> SearchResult.STARTS
                allWordStarts -> SearchResult.WORD_START
                else -> SearchResult.CONTAINS
            }
        }
    }
}

private fun find(folded: SearchText.Folded, alternatives: Array<String>): Long {
    if (folded.isEmpty()) return -1L

    var best = -1L
    for (alternative in alternatives) {
        var from = 0
        while (from <= folded.text.length - alternative.length) {
            val index = folded.text.indexOf(alternative, from)
            if (index < 0) break
            if (folded.wordStartAt(index)) return pack(index, alternative.length)
            if (best < 0L) best = pack(index, alternative.length)
            from = index + 1
        }
    }
    return best
}

private fun findTypo(folded: SearchText.Folded, typed: String): Long {
    for (i in folded.words.indices) {
        val word = folded.words[i]
        if (word.length >= 3 && SearchText.typoMatch(typed, word)) return pack(folded.wordStart[i], word.length)
    }
    return -1L
}

private fun pack(start: Int, length: Int): Long = (start.toLong() shl 32) or length.toLong()

private fun start(hit: Long): Int = (hit ushr 32).toInt()

private fun length(hit: Long): Int = hit.toInt()

private fun merge(ranges: IntArray, count: Int): IntArray {
    val pairs = count / 2
    for (i in 1 until pairs) {
        var j = i
        while (j > 0 && ranges[j * 2] < ranges[(j - 1) * 2]) {
            val start = ranges[j * 2]
            val end = ranges[j * 2 + 1]
            ranges[j * 2] = ranges[(j - 1) * 2]
            ranges[j * 2 + 1] = ranges[(j - 1) * 2 + 1]
            ranges[(j - 1) * 2] = start
            ranges[(j - 1) * 2 + 1] = end
            j--
        }
    }

    val merged = IntArray(count)
    var length = 0
    for (i in 0 until pairs) {
        val start = ranges[i * 2]
        val end = ranges[i * 2 + 1]
        if (length > 0 && start <= merged[length - 1]) {
            merged[length - 1] = maxOf(merged[length - 1], end)
        } else {
            merged[length++] = start
            merged[length++] = end
        }
    }
    return merged.copyOf(length)
}
