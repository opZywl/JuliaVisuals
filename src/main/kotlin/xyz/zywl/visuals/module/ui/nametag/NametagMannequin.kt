/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

/** Menu-only scene. All coordinates and toggles describe synthetic preview figures. */
internal class NametagMannequin {
    var behind = false
        private set
    private var sneak = false
    private var score = false
    private var distance = 0

    var labelScale = 0.0f
        private set
    var labelPx = 0.0f
        private set
    var figureHeight = 0.0f
        private set
    var figureWidth = 0.0f
        private set
    var groundY = 0.0f
        private set
    private var left = 0.0f
    private var width = 0.0f

    fun layout(x: Float, y: Float, width: Float, height: Float, menuPx: Float) {
        left = x
        this.width = width
        labelScale = Math.min((height - 18.0f) / 50.0f, width / 300.0f) * DISTANCES[distance]
        labelPx = labelScale * menuPx
        groundY = y + height - 10.0f
        figureHeight = 24.0f * labelScale
        figureWidth = figureHeight * 0.42f
    }

    fun center(index: Int): Float = left + width * (0.18f + 0.32f * index)

    fun labelBottom(index: Int): Float {
        val bottom = groundY - figureHeight - figureWidth * 0.95f - 4.0f
        return if (sneaking(index)) bottom + 9.0f * labelScale else bottom
    }

    fun sneaking(index: Int): Boolean = sneak && index == SECOND_FIGURE

    fun showsScore(index: Int): Boolean = score && index == SECOND_FIGURE && !sneaking(index)

    fun distanceLabel(): String? = when (distance) {
        0 -> null
        1 -> "Middle distance"
        else -> "Far away"
    }

    fun active(test: Int): Boolean = when (test) {
        0 -> behind
        1 -> sneak
        2 -> distance > 0
        3 -> score
        else -> false
    }

    fun toggle(test: Int) {
        when (test) {
            0 -> behind = !behind
            1 -> sneak = !sneak
            2 -> distance = (distance + 1) % DISTANCES.size
            3 -> score = !score
        }
    }

    private companion object {
        const val SECOND_FIGURE = 1
        val DISTANCES = floatArrayOf(1.0f, 0.62f, 0.38f)
    }
}
