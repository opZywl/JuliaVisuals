/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import xyz.zywl.visuals.setting.Displayable

internal class BoxMotion {
    enum class Between(private val label: String, private val about: String) : Displayable {
        SLIDE("Slide", "The outline glides over and changes its shape"),
        FADE("Fade", "One fades out while the next draws itself in"),
        JUMP("Jump", "It is on the next block at once, like in vanilla"),
        ;

        override fun displayName(): String = label

        override fun description(): String = about
    }

    class Ghost {
        @JvmField val box = DoubleArray(SIDES)
        @JvmField var alpha = 0.0f
        @JvmField var seed = 0.0f
        @JvmField var broken = 0.0f
    }

    @JvmField val box = DoubleArray(SIDES)
    @JvmField val leaving = ArrayList<Ghost>()
    @JvmField var alpha = 0.0f
    @JvmField var grown = 0.0f
    @JvmField var seed = 0.0f
    @JvmField var broken = 0.0f
    private var key = 0L
    private var held = false

    val isVisible: Boolean
        get() = alpha > 0.0f || leaving.isNotEmpty()

    fun clear() {
        alpha = 0.0f
        grown = 0.0f
        held = false
        leaving.clear()
    }

    fun drop() {
        alpha = 0.0f
        grown = 0.0f
        held = false
    }

    fun step(dt: Float, target: DoubleArray?, newKey: Long, between: Between, seconds: Float) {
        fadeGhosts(dt)
        if (target == null) {
            held = false
            alpha = max(0.0f, alpha - dt / FADE_OUT)
            if (alpha <= 0.0f) grown = 0.0f
            return
        }
        val moved = newKey != key || !held
        key = newKey
        if (alpha <= 0.0f || far(target)) {
            copy(target)
            alpha = 0.0f
            grown = 0.0f
        } else if (moved && between == Between.FADE && !same(target)) {
            leave()
            copy(target)
            alpha = 0.0f
            grown = 0.0f
        } else if (between == Between.SLIDE) {
            val k = 1.0 - exp(-SETTLED * dt / max(0.01f, seconds))
            for (i in 0 until SIDES) {
                val left = target[i] - box[i]
                box[i] = if (abs(left) < CLOSE) target[i] else box[i] + left * k
            }
        } else {
            copy(target)
        }
        held = true
        seed = if (between == Between.SLIDE) 0.0f else seedOf(newKey)
        alpha = min(1.0f, alpha + dt / FADE_IN)
        grown = min(1.0f, grown + dt / DRAW_IN)
    }

    private fun leave() {
        if (leaving.size >= GHOSTS) leaving.removeAt(0)
        val ghost = Ghost()
        System.arraycopy(box, 0, ghost.box, 0, SIDES)
        ghost.alpha = alpha
        ghost.seed = seed
        ghost.broken = broken
        leaving.add(ghost)
    }

    private fun fadeGhosts(dt: Float) {
        for (i in leaving.indices.reversed()) {
            val ghost = leaving[i]
            ghost.alpha -= dt / FADE_OUT
            if (ghost.alpha <= 0.0f) leaving.removeAt(i)
        }
    }

    private fun copy(target: DoubleArray) {
        System.arraycopy(target, 0, box, 0, SIDES)
    }

    private fun same(target: DoubleArray): Boolean {
        for (i in 0 until SIDES) if (abs(target[i] - box[i]) > CLOSE) return false
        return true
    }

    private fun far(target: DoubleArray): Boolean {
        for (i in 0 until SIDES) if (abs(target[i] - box[i]) > LEAP) return true
        return false
    }

    companion object {
        const val SIDES = 6
        const val FADE_IN = 0.10f
        const val FADE_OUT = 0.18f
        const val DRAW_IN = 0.24f
        private const val SETTLED = 4.6f
        private const val CLOSE = 5.0E-4
        private const val LEAP = 6.5
        private const val GHOSTS = 5
        private const val SPREAD = -7046029254386353131L

        private fun seedOf(key: Long): Float = (((key * SPREAD) ushr 44) and 1023L).toFloat() * 0.13f
    }
}
