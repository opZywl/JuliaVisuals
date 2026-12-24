/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import java.util.Arrays
import kotlin.math.min

class CostMeter {
    private val times = FloatArray(SAMPLES)
    private val sorted = FloatArray(SAMPLES)
    private var n = 0
    private var next = 0

    fun add(nanos: Long) {
        times[next] = nanos.toFloat() / 1_000_000f
        next = (next + 1) % times.size
        n = min(n + 1, times.size)
    }

    fun describe(): String {
        if (n == 0) {
            return "-"
        }
        System.arraycopy(times, 0, sorted, 0, n)
        Arrays.sort(sorted, 0, n)
        return String.format("%.3f ms (90%%: %.3f)", sorted[n / 2], sorted[min(n - 1, (n * 0.9f).toInt())])
    }

    fun reset() {
        n = 0
        next = 0
    }

    private companion object {
        private const val SAMPLES = 120
    }
}
