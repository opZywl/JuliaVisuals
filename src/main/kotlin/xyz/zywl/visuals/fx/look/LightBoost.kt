/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.look

object LightBoost {
    @Volatile
    private var amount = 0.0f

    @JvmStatic
    fun set(a: Float) {
        amount = Math.max(0.0f, Math.min(1.0f, a))
    }

    @JvmStatic
    fun amount(): Float = amount

    @JvmStatic
    fun lift(light: Float): Float {
        val a = amount
        return if (a <= 0.0f) light else light + (1.0f - light) * a
    }
}
