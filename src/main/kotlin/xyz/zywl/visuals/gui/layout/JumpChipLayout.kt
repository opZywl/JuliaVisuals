/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

/** Layout for the current page's section shortcuts. Widths are already measured in UI units. */
internal class JumpChipLayout private constructor(
    val padding: Float,
    val widthCap: Float,
    val visibleCount: Int,
    val hasOverflow: Boolean,
    val overflowX: Float,
    val overflowWidth: Float,
) {
    companion object {
        private const val GAP = 4.0f
        private const val HIDDEN = -10000.0f

        @JvmStatic
        fun measure(textWidths: FloatArray, initialPadding: Float, x: Float,
                    collapseX: Float, rowHeight: Float): JumpChipLayout {
            if (textWidths.isEmpty()) {
                return JumpChipLayout(initialPadding, Float.MAX_VALUE, 0, false, HIDDEN, 0f)
            }
            val available = collapseX - 10f - x
            var padding = initialPadding
            var total = fullWidth(textWidths, padding)
            if (total - GAP > available) {
                padding = 4f
                total = fullWidth(textWidths, padding)
            }
            val cap = if (total - GAP > available) {
                Math.max(18f, (available + GAP) / textWidths.size.toFloat() - GAP)
            } else Float.MAX_VALUE
            var sum = 0f
            for (width in textWidths) sum += Math.min(cap, width + padding * 2f) + GAP
            if (!(sum - GAP > collapseX - 6f - x)) {
                return JumpChipLayout(padding, cap, textWidths.size, false, HIDDEN, 0f)
            }

            val moreWidth = rowHeight + 6f
            val room = collapseX - 6f - moreWidth - GAP - x
            var used = 0f
            var fit = 0
            while (fit < textWidths.size) {
                val width = Math.min(cap, textWidths[fit] + padding * 2f)
                if (!(used + width <= room)) break
                used += width + GAP
                fit++
            }
            return JumpChipLayout(padding, cap, fit, true, x + used, moreWidth)
        }

        private fun fullWidth(textWidths: FloatArray, padding: Float): Float {
            var sum = 0f
            for (width in textWidths) sum += width + padding * 2f + GAP
            return sum
        }
    }
}
