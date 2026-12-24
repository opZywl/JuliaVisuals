/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import kotlin.math.cos
import kotlin.math.sin

object Breeze {
    const val GENTLE = 0.55f

    @JvmStatic
    fun at(x: Double, y: Double, z: Double, preview: Boolean, out: FloatArray): FloatArray {
        if (!preview) {
            val ambience = Core.instance?.ambience
            if (ambience != null && ambience.windAt(x, y, z, out)) {
                return out
            }
        }
        gentle(if (preview) ClientClock.seconds() else GameClock.seconds(), out)
        return out
    }

    @JvmStatic
    fun gentle(out: FloatArray) {
        gentle(GameClock.seconds(), out)
    }

    private fun gentle(t: Double, out: FloatArray) {
        val heading = 0.6 + 0.5 * sin(t * 0.019) + 0.25 * sin(t * 0.053 + 1.3)
        val gust = 1.0 + 0.25 * sin(t * 0.41) * sin(t * 0.17 + 0.7)
        out[0] = (cos(heading) * GENTLE.toDouble() * gust).toFloat()
        out[1] = 0f
        out[2] = (sin(heading) * GENTLE.toDouble() * gust).toFloat()
    }
}
