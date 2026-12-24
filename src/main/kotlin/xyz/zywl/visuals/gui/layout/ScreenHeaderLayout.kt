package xyz.zywl.visuals.gui.layout

/** Positions the controls only. Action handlers stay in the screen. */
internal class ScreenHeaderLayout {
    @JvmField var moveX = HIDDEN
    @JvmField var resetX = HIDDEN
    @JvmField var testX = HIDDEN
    @JvmField var moveW = 0f
    @JvmField var resetW = 0f
    @JvmField var testW = 0f
    @JvmField var headerIcons = false
    @JvmField var actionsIconOnly = false

    fun place(
        right: Float, leftNeeds: Float, y: Float, button: Float, dense: Boolean,
        moveLabel: Float, resetLabel: Float, testLabel: Float,
        actionLabels: FloatArray, boxes: MutableList<FloatArray>,
    ) {
        for (pass in 0..1) {
            headerIcons = pass == 1
            val icons = dense || headerIcons
            moveW = width(moveLabel, button, icons)
            resetW = width(resetLabel, button, icons)
            testW = width(testLabel, button, icons)
            var edge = right
            moveX = if (moveW > 0f) edge - moveW else HIDDEN
            if (moveW > 0f) edge = moveX - GAP
            resetX = if (resetW > 0f) edge - resetW else HIDDEN
            if (resetW > 0f) edge = resetX - GAP
            testX = if (testW > 0f) edge - testW else HIDDEN
            if (testW > 0f) edge = testX - GAP

            var labelsWidth = 0f
            for (label in actionLabels) labelsWidth += width(label, button, icons) + GAP
            actionsIconOnly = icons || edge - labelsWidth < leftNeeds

            boxes.clear()
            for (index in actionLabels.indices.reversed()) {
                val w = width(actionLabels[index], button, actionsIconOnly)
                boxes.add(0, floatArrayOf(edge - w, y, w, button))
                edge -= w + GAP
            }
            if (edge + GAP >= leftNeeds || dense) return
        }
    }

    companion object {
        const val HIDDEN = -10000f
        private const val GAP = 6f
        private fun width(label: Float, button: Float, icons: Boolean): Float = when {
            label < 0f -> 0f
            icons -> button
            else -> button * 0.55f + GAP + label + 11f
        }
    }
}
