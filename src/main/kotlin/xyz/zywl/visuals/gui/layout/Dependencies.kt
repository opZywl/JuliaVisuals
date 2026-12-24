/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import java.util.IdentityHashMap
import java.util.function.Predicate
import kotlin.math.abs
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingProbe

internal object Dependencies {
    private const val MAX_OPTIONS = 16
    private const val PAIR_REACH = 16

    @JvmStatic
    @JvmSuppressWildcards
    fun find(settings: List<Setting>, notSwitch: Predicate<Setting>): MutableMap<Setting, Setting> {
        val index = IdentityHashMap<Setting, Int>()
        val conditional = ArrayList<Setting>()
        val switches = ArrayList<Setting>()
        for ((i, setting) in settings.withIndex()) {
            index[setting] = i
            if (setting.hasCondition()) conditional.add(setting)
            val trials = if (notSwitch.test(setting)) null else SettingProbe.trials(setting)
            if (!trials.isNullOrEmpty()) switches.add(setting)
        }

        val switchesOf = IdentityHashMap<Setting, MutableList<Setting>>()
        for (switch in switches) {
            val trials = SettingProbe.trials(switch)
            val watch = ArrayList<Setting>()
            for (candidate in conditional) {
                if (candidate === switch || switch.owner != null && switch.owner !== candidate.owner) continue
                watch.add(candidate)
            }
            if (watch.isEmpty()) continue

            val base = BooleanArray(watch.size) { visible(watch[it]) }
            val changed = BooleanArray(watch.size)
            val was = SettingProbe.current(switch)
            try {
                for (trial in trials!!) {
                    SettingProbe.set(switch, trial)
                    for (i in base.indices) {
                        if (!changed[i] && visible(watch[i]) != base[i]) changed[i] = true
                    }
                }
            } finally {
                SettingProbe.set(switch, was)
            }
            for (i in changed.indices) {
                if (changed[i]) switchesOf.getOrPut(watch[i]) { ArrayList() }.add(switch)
            }
        }

        val byPair = IdentityHashMap<Setting, Boolean>()
        for (setting in conditional) {
            if (switchesOf.containsKey(setting)) continue
            val pair = pair(setting, switches, index) ?: continue
            switchesOf[setting] = arrayListOf(pair[0], pair[1])
            byPair[setting] = true
        }

        val parents = IdentityHashMap<Setting, Setting>()
        val excluded = IdentityHashMap<Setting, Boolean>()
        for (round in 0 until 64) {
            parents.clear()
            for ((child, candidates) in switchesOf) {
                val childIndex = index.getValue(child)
                val outer = byPair.containsKey(child)
                var best: Setting? = null
                var bestScore = Int.MAX_VALUE
                for (candidate in candidates) {
                    if (excluded.containsKey(candidate)) continue
                    val candidateIndex = index.getValue(candidate)
                    val sameStyle = candidate.owner === child.owner
                    if (sameStyle && candidateIndex > childIndex) continue
                    val distance = if (outer) candidateIndex else childIndex - candidateIndex
                    val score = (if (candidate.showInMenu()) 0 else 1000000) +
                        (if (sameStyle) distance else 500000 + abs(childIndex - candidateIndex))
                    if (score >= bestScore) continue
                    bestScore = score
                    best = candidate
                }
                if (best != null) parents[child] = best
            }

            val counts = IdentityHashMap<Setting, Int>()
            for (parent in parents.values) counts[parent] = (counts[parent] ?: 0) + 1
            var needsAnotherRound = false
            for ((parent, count) in counts) {
                if (count <= MAX_OPTIONS) continue
                excluded[parent] = true
                needsAnotherRound = true
            }
            if (!needsAnotherRound) break
        }
        return parents
    }

    private fun pair(child: Setting, switches: List<Setting>, index: Map<Setting, Int>): Array<Setting>? {
        val childIndex = index.getValue(child)
        val near = ArrayList<Setting>()
        for (candidate in switches) {
            if (candidate === child || candidate.owner != null && candidate.owner !== child.owner ||
                candidate.owner === child.owner && index.getValue(candidate) > childIndex
            ) continue
            near.add(candidate)
        }
        near.sortWith { left, right ->
            abs(index.getValue(left) - childIndex) - abs(index.getValue(right) - childIndex)
        }
        val nearest = if (near.size > PAIR_REACH) near.subList(0, PAIR_REACH) else near
        val base = visible(child)
        for (i in nearest.indices) {
            val a = nearest[i]
            val trialsA = SettingProbe.trials(a)
            val wasA = SettingProbe.current(a)
            for (j in i + 1 until nearest.size) {
                val b = nearest[j]
                val trialsB = SettingProbe.trials(b)
                val wasB = SettingProbe.current(b)
                try {
                    for (valueA in trialsA!!) {
                        SettingProbe.set(a, valueA)
                        for (valueB in trialsB!!) {
                            SettingProbe.set(b, valueB)
                            if (visible(child) != base) return arrayOf(a, b)
                        }
                        SettingProbe.set(b, wasB)
                    }
                } finally {
                    SettingProbe.set(b, wasB)
                    SettingProbe.set(a, wasA)
                }
            }
        }
        return null
    }

    private fun visible(setting: Setting): Boolean =
        try {
            setting.isVisibleIgnoringStyle
        } catch (_: RuntimeException) {
            false
        }
}
