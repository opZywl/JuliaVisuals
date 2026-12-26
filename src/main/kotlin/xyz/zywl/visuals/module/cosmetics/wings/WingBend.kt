/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import xyz.zywl.visuals.module.cosmetics.art.Space

internal class WingBend : Space() {
    private val along = DoubleArray(STEPS + 1)
    private val back = DoubleArray(STEPS + 1)
    private val turnCos = DoubleArray(STEPS + 1)
    private val turnSin = DoubleArray(STEPS + 1)
    private var side = 1.0
    private var size = 1.0
    private var rollCos = 1.0
    private var rollSin = 0.0
    private var tiltCos = 1.0
    private var tiltSin = 0.0
    private var rootX = 0.0
    private var rootY = 0.0
    private var rootZ = 0.0

    fun pose(side: Double, size: Double, open: Double, beat: Double, phase: Double, lag: Double, curl: Double, roll: Double, tilt: Double): WingBend {
        this.side = side
        this.size = size
        rollCos = cos(roll)
        rollSin = sin(roll)
        tiltCos = cos(tilt)
        tiltSin = sin(tilt)
        var x = 0.0
        var z = 0.0
        val step = SPAN / STEPS
        for (i in 0..STEPS) {
            val s = i * step
            val a = open + curl * s + beat * sin(phase - lag * s) * (0.45 + 0.55 * min(1.0, s / 0.7))
            val c = cos(a)
            val d = sin(a)
            turnCos[i] = c
            turnSin[i] = d
            along[i] = x
            back[i] = z
            x += c * step
            z += d * step
        }
        return this
    }

    fun root(x: Double, y: Double, z: Double): WingBend {
        rootX = x
        rootY = y
        rootZ = z
        return this
    }

    override fun map(px: Double, py: Double, pz: Double, mx: Double, my: Double, mz: Double) {
        val sx = px * size
        val sy = py * size
        val sz = pz * size
        val s = sx * rollCos - sy * rollSin
        val up = sx * rollSin + sy * rollCos
        val rx = mx * rollCos - my * rollSin
        val ry = mx * rollSin + my * rollCos
        val f = (s / SPAN * STEPS).coerceIn(0.0, STEPS - 0.0001)
        val i = f.toInt()
        val k = f - i
        val c = turnCos[i] + (turnCos[i + 1] - turnCos[i]) * k
        val d = turnSin[i] + (turnSin[i + 1] - turnSin[i]) * k
        var ax = along[i] + (along[i + 1] - along[i]) * k
        var az = back[i] + (back[i + 1] - back[i]) * k
        val beyond = s - s.coerceIn(0.0, SPAN)
        ax += c * beyond
        az += d * beyond
        val ox = ax - d * sz
        val oz = az + c * sz
        x = side * (rootX + ox)
        y = rootY + up * tiltCos - oz * tiltSin
        z = rootZ + up * tiltSin + oz * tiltCos
        val qx = rx * c - mz * d
        val qz = rx * d + mz * c
        nx = side * qx
        ny = ry * tiltCos - qz * tiltSin
        nz = ry * tiltSin + qz * tiltCos
    }

    private companion object {
        const val STEPS = 40
        const val SPAN = 2.4
    }
}
