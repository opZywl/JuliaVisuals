/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.min

internal class Burst(from: DoubleArray, private val seed: Float) {
    private val box = from.copyOf()
    private var age = 0.0f

    fun step(dt: Float): Boolean {
        age += dt
        return age < SECONDS
    }

    fun place(look: OutlineLook, viewX: Double, viewY: Double, viewZ: Double) {
        val t = min(1.0f, age / SECONDS)
        val left = 1.0f - t
        val wider = GROWTH * (1.0 - left * left * left)
        look.place(
            box[0] - wider - viewX, box[1] - wider - viewY, box[2] - wider - viewZ,
            box[3] + wider - viewX, box[4] + wider - viewY, box[5] + wider - viewZ,
        )
        look.opacity *= left * left
        look.burst = left
        look.grown = 1.0f
        look.seed = seed
    }

    private companion object {
        const val SECONDS = 0.42f
        const val GROWTH = 0.16
    }
}
