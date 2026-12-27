/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.trail

import xyz.zywl.visuals.setting.Displayable
import kotlin.math.cos
import kotlin.math.sin

enum class TrailAnchor(private val title: String, private val description: String) : Displayable {
    FEET("Feet", "At the feet"),
    BOTH_FEET("Both feet", "One trail from each foot"),
    WAIST("Waist", "At the hips"),
    BACK("Back", "Just behind the back"),
    HEAD("Head", "At the head"),
    HANDS("Hands", "One trail from each hand");

    override fun displayName(): String = title

    override fun description(): String = description

    fun sides(p: TrailPose): Int = if (!p.point && (this == BOTH_FEET || this == HANDS)) 2 else 1

    fun place(p: TrailPose, side: Int, out: DoubleArray) {
        if (p.point) {
            out[0] = p.x
            out[1] = p.y
            out[2] = p.z
            return
        }
        val yaw = Math.toRadians(p.bodyYaw.toDouble())
        val fx = -sin(yaw)
        val fz = cos(yaw)
        val rx = -fz
        val rz = fx
        val r = side == 1
        var right = 0.0
        var my: Double
        var mz = 0.0
        when (this) {
            FEET -> {
                out[0] = p.x
                out[1] = p.y + 0.06
                out[2] = p.z
                return
            }
            BOTH_FEET -> {
                val b = p.legAngle(r).toDouble()
                right = if (r) 1.9 else -1.9
                my = (if (p.sneaking) 9.0 else 12.0) + 11.0 * cos(b)
                mz = (if (p.sneaking) 4.0 else 0.0) + 11.0 * sin(b)
            }
            HANDS -> {
                val a = p.armAngle(r).toDouble()
                right = if (r) 6.0 else -6.0
                my = 2.0 + 10.0 * cos(a)
                mz = 10.0 * sin(a)
            }
            WAIST -> my = 9.5
            BACK -> {
                my = 2.7
                mz = 4.8
            }
            HEAD -> my = if (p.sneaking) -3.0 else -4.0
        }
        if (p.sneaking && (this == WAIST || this == BACK)) {
            val c = cos(SNEAK_LEAN)
            val s = sin(SNEAK_LEAN)
            val ny = my * c - mz * s
            val nz = my * s + mz * c
            my = ny
            mz = nz
        }
        var up = (24.0 - my) * PX
        if (p.sneaking) {
            up -= 0.1875 + (if (p.other) 0.125 else 0.0)
        }
        val fwd = -mz * PX
        val across = right * PX
        out[0] = p.x + fx * fwd + rx * across
        out[1] = p.y + up
        out[2] = p.z + fz * fwd + rz * across
    }

    private companion object {
        private const val PX = 0.05859375
        private const val SNEAK_LEAN = 0.5
    }
}
