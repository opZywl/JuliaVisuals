/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

/** Per-screen targets, reused between frames; all dimensions are in logical UI units. */
internal class ScreenPanelGeometry {
    var targetX = 0f
        private set
    var width = 0f
        private set
    var height = 0f
        private set
    var shiftY = 0f
        private set

    fun update(viewWidth: Float, viewHeight: Float, wantedWidth: Float, wantedHeight: Float,
               full: Boolean, docked: Boolean, offsetX: Float, offsetY: Float) {
        val margin = if (full) 12f else 20f
        val roomWidth = Math.max(400f, viewWidth - margin * 2f)
        val roomHeight = Math.max(240f, viewHeight - margin * 2f)
        width = if (full) roomWidth else Math.min(Math.max(400f, wantedWidth), roomWidth)
        height = if (full) roomHeight else Math.min(Math.max(240f, wantedHeight), roomHeight)
        if (docked) {
            width = Math.min(width, Math.max(540f, viewWidth * 0.56f))
            targetX = margin
        } else {
            targetX = (viewWidth - width) / 2f
        }
        shiftY = 0f
        if (!full && !docked) {
            val centeredY = (viewHeight - height) / 2f
            targetX = clampOrigin(targetX + offsetX, viewWidth - width)
            shiftY = clampOrigin(centeredY + offsetY, viewHeight - height) - centeredY
        }
    }

    private fun clampOrigin(position: Float, extent: Float): Float =
        Math.max(0f, Math.min(Math.max(0f, extent), position))

    companion object {
        @JvmStatic
        fun nextZoomStep(current: Int, direction: Int, steps: IntArray): Int {
            if (direction > 0) {
                for (value in steps) if (value > current) return value
            } else {
                for (i in steps.indices.reversed()) if (steps[i] < current) return steps[i]
            }
            return current
        }
    }
}
