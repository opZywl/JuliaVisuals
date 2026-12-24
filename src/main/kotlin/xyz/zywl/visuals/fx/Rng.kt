/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import kotlin.math.min

class Rng {
    private var state = 1

    fun seed(seed: Int): Rng {
        state = mix(seed)
        if (state == 0) {
            state = FALLBACK_STATE
        }
        return this
    }

    fun seed(a: Int, b: Int): Rng = seed(a * GOLDEN + b * MURMUR_1)

    fun nextInt(): Int {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        return x
    }

    fun next(): Float = (nextInt() ushr 8).toFloat() / UNIT

    fun range(min: Float, max: Float): Float = min + (max - min) * next()

    fun signed(): Float = next() * 2f - 1f

    fun nextInt(bound: Int): Int = min(bound - 1, (next() * bound.toFloat()).toInt())

    fun between(min: Int, max: Int): Int = min + nextInt(max - min + 1)

    companion object {
        internal const val GOLDEN = 0x9E3779B1.toInt()
        internal const val MURMUR_1 = 0x85EBCA6B.toInt()
        private const val MURMUR_2 = 0xC2B2AE35.toInt()
        internal const val PRIME_A = 0x27D4EB2D
        internal const val PRIME_B = 0x165667B1
        private const val FALLBACK_STATE = 0x6D2B79F5
        private const val UNIT = 16777216f

        @JvmStatic
        fun mix(value: Int): Int {
            var h = value
            h = h xor (h ushr 16)
            h *= MURMUR_1
            h = h xor (h ushr 13)
            h *= MURMUR_2
            h = h xor (h ushr 16)
            return h
        }

        @JvmStatic
        fun hash(a: Int, b: Int): Float = (mix((a * PRIME_A) xor ((b + PRIME_B) * GOLDEN)) ushr 8).toFloat() / UNIT
    }
}
