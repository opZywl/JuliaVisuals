/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.Easing
import kotlin.math.max

abstract class EffectInstance protected constructor(
    @JvmField val anchor: Anchor,
    @JvmField val lifecycle: Lifecycle,
    life: Float,
    timeScale: Float,
    @JvmField val seed: Int,
    @JvmField val entityId: Int,
) {
    @JvmField
    val life: Float = max(MIN_SPAN, life)

    @JvmField
    val timeScale: Float = max(MIN_SPAN, timeScale)

    @JvmField
    var age = 0f

    @JvmField
    var lod = false

    open fun start() {
    }

    open fun update(dt: Float) {
        age += dt
    }

    abstract fun render(f: FxFrame)

    open fun isFinished(): Boolean = age >= life

    open fun finished() {
    }

    fun progress(): Float = Easing.clamp01(age / life)

    fun styleTime(): Float = age / timeScale

    fun rand(i: Int): Float = Rng.hash(seed, i)

    fun srand(i: Int): Float = Rng.hash(seed, i) * 2f - 1f

    private companion object {
        private const val MIN_SPAN = 0.05f
    }
}
