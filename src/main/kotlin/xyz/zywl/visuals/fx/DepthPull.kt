/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import xyz.zywl.visuals.render.Vfx
import kotlin.math.exp
import kotlin.math.sqrt

object DepthPull {
    private const val KNEE = 0.3
    private const val SOFTNESS = 0.25

    @JvmStatic
    fun distance(f: FxFrame, worldX: Double, worldY: Double, worldZ: Double): Double {
        val cam = Vfx.camera()
        val dx = f.rx(worldX) - cam.posX
        val dy = f.ry(worldY) - cam.posY
        val dz = f.rz(worldZ) - cam.posZ
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    @JvmStatic
    fun factor(rx: Double, ry: Double, rz: Double, limit: Double): Double {
        val cam = Vfx.camera()
        val dx = rx - cam.posX
        val dy = ry - cam.posY
        val dz = rz - cam.posZ
        val d = sqrt(dx * dx + dy * dy + dz * dz)
        val knee = limit - KNEE
        if (limit <= 0.0 || d <= knee || d < 1.0E-6) {
            return 1.0
        }
        return (knee + SOFTNESS * (1.0 - exp(-(d - knee) / SOFTNESS))) / d
    }

    @JvmStatic
    fun apply(offset: Int, n: Int, limit: Double) {
        val cam = Vfx.camera()
        for (i in offset until offset + n) {
            val k = factor(Vfx.X[i], Vfx.Y[i], Vfx.Z[i], limit)
            if (k == 1.0) {
                continue
            }
            Vfx.X[i] = cam.posX + (Vfx.X[i] - cam.posX) * k
            Vfx.Y[i] = cam.posY + (Vfx.Y[i] - cam.posY) * k
            Vfx.Z[i] = cam.posZ + (Vfx.Z[i] - cam.posZ) * k
            Vfx.W[i] = Vfx.W[i] * k.toFloat()
        }
    }
}
