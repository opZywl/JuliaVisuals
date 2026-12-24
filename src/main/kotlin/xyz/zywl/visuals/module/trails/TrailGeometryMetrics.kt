/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.fx.trail.TrailShape
import java.util.Locale

/** Diagnostics for geometry that the local trail renderer already drew. */
internal class TrailGeometryMetrics {
    var drawnPoints = 0
        private set
    var longestSegment = 0f
        private set
    var headGap = 0f
        private set
    private var lowest = 0.0
    private var highest = 0.0
    private val longest = FloatArray(7)

    fun resetFrame() {
        drawnPoints = 0
        longestSegment = 0f
        headGap = 0f
        lowest = Double.MAX_VALUE
        highest = -Double.MAX_VALUE
        // Preserve the last description until a nonzero segment is seen, as in the original.
    }

    fun measure(shape: TrailShape) {
        for (run in 0 until shape.runs) {
            val start = shape.runStart[run]
            val end = shape.runEnd[run]
            drawnPoints += end - start
            for (i in start until end) {
                lowest = Math.min(lowest, shape.y[i])
                highest = Math.max(highest, shape.y[i])
                if (i == start) continue
                val dx = shape.x[i] - shape.x[i - 1]
                val dy = shape.y[i] - shape.y[i - 1]
                val dz = shape.z[i] - shape.z[i - 1]
                val distance = Math.sqrt(dx * dx + dy * dy + dz * dz).toFloat()
                if (!(distance > longestSegment)) continue
                longestSegment = distance
                longest[0] = run.toFloat()
                longest[1] = shape.runs.toFloat()
                longest[2] = (i - start).toFloat()
                longest[3] = (end - start).toFloat()
                longest[4] = shape.along[i]
                longest[5] = shape.age[i]
                longest[6] = shape.age[i - 1]
            }
        }
    }

    fun measureHeadGap(dx: Double, dy: Double, dz: Double) {
        headGap = Math.max(headGap, Math.sqrt(dx * dx + dy * dy + dz * dz).toFloat())
    }

    fun height(): Float = if (highest >= lowest) (highest - lowest).toFloat() else 0f

    fun longestWhere(): String = String.format(
        Locale.ROOT, "run %d of %d, point %d of %d, %.2f blocks from the head, ages %.2f and %.2f s",
        longest[0].toInt() + 1, longest[1].toInt(), longest[2].toInt(), longest[3].toInt(),
        longest[4], longest[5], longest[6],
    )
}
