/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.physics

import kotlin.math.max
import kotlin.math.min

class PhysicsClock {
    private var acc = 0.0

    fun advance(dt: Double): Int {
        acc += max(0.0, min(MAX_FRAME, dt))
        var n = (acc / STEP).toInt()
        if (n > MAX_STEPS) {
            n = MAX_STEPS
            acc = 0.0
        } else {
            acc -= n.toDouble() * STEP
        }
        return n
    }

    fun alpha(): Double = max(0.0, min(1.0, acc / STEP))

    companion object {
        const val STEP = 1.0 / 120.0
        private const val MAX_STEPS = 12
        private const val MAX_FRAME = 0.25
    }
}
