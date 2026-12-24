/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object PreviewBackdrop {
    const val SLATE_TOP = 0xFF3A414C.toInt()
    const val SLATE_BOTTOM = 0xFF2A3038.toInt()
    const val GRID = 8
    private const val TOP = 0xFF10141B.toInt()
    private val BOTTOM = ColorUtil.shade(TOP, 0.44f)
    private val EDGE = ColorUtil.lerp(0xFF1A1F27.toInt(), -1, 0.1f)
    private val LIFT = floatArrayOf(9.0f, 11.0f, 14.0f)
    private val SLATE_LIFT = floatArrayOf(12.0f, 13.0f, 15.0f)
    private val CORNERS = arrayOfNulls<IntArray>(2)

    @JvmStatic
    fun corners(slate: Boolean): IntArray {
        val k = if (slate) 1 else 0
        return CORNERS[k] ?: IntArray((GRID + 1) * (GRID + 1)).also { c ->
            for (j in 0..GRID) {
                for (i in 0..GRID) {
                    c[j * (GRID + 1) + i] = color(-1.0f + 2.0f * i.toFloat() / GRID.toFloat(), -1.0f + 2.0f * j.toFloat() / GRID.toFloat(), slate)
                }
            }
            CORNERS[k] = c
        }
    }

    @JvmStatic
    fun color(x: Float, y: Float, slate: Boolean): Int {
        val top = if (slate) SLATE_TOP else TOP
        val bottom = if (slate) SLATE_BOTTOM else BOTTOM
        val c = ColorUtil.lerp(bottom, top, max(0.0f, min(1.0f, (y + 1.0f) * 0.5f)))
        val r = sqrt((x * x + (y - 0.1f) * (y - 0.1f) * 0.9f).toDouble()).toFloat()
        val k = 1.0f - smooth(0.05f, 1.25f, r)
        val lift = if (slate) SLATE_LIFT else LIFT
        val red = min(255, ((c shr 16) and 0xFF) + Math.round(lift[0] * k))
        val green = min(255, ((c shr 8) and 0xFF) + Math.round(lift[1] * k))
        val blue = min(255, (c and 0xFF) + Math.round(lift[2] * k))
        return 0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue
    }

    @JvmStatic
    fun groundEdge(): Int = EDGE

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = max(0.0f, min(1.0f, (x - a) / (b - a)))
        return t * t * (3.0f - 2.0f * t)
    }
}
