/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics.wings

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.module.cosmetics.art.ArtBatch
import xyz.zywl.visuals.module.cosmetics.art.Solid
import xyz.zywl.visuals.module.cosmetics.art.Space

internal class MembraneRig(private val shape: Shape) {
    private val jx = DoubleArray(3)
    private val jy = DoubleArray(3)
    private val px = DoubleArray((ACROSS + 1) * (DOWN + 1))
    private val py = DoubleArray(px.size)
    private val pz = DoubleArray(px.size)
    private var spread = 1.0
    private var tipX = 0.0
    private var tipY = 0.0

    class Finger(val open: Double, val shut: Double, val length: Double, val bow: Double)

    class Shape(
        val upper: Double,
        val fore: Double,
        val a1: Double,
        val a2: Double,
        val shut1: Double,
        val shut2: Double,
        val hipX: Double,
        val hipY: Double,
        val scallop: Double,
        val billow: Double,
        val fingers: Array<Finger>,
    )

    val panels: Int
        get() = shape.fingers.size

    fun pose(spread: Double) {
        val k = spread.coerceIn(0.0, 1.2)
        this.spread = k
        jx[0] = 0.0
        jy[0] = 0.0
        val a1 = Math.toRadians(shape.shut1 + (shape.a1 - shape.shut1) * k)
        val a2 = Math.toRadians(shape.shut2 + (shape.a2 - shape.shut2) * k)
        jx[1] = cos(a1) * shape.upper
        jy[1] = sin(a1) * shape.upper
        jx[2] = jx[1] + cos(a2) * shape.fore
        jy[2] = jy[1] + sin(a2) * shape.fore
    }

    fun wristX(): Double = jx[2]

    fun wristY(): Double = jy[2]

    fun fingerAngle(i: Int): Double {
        val f = shape.fingers[i]
        return Math.toRadians(f.shut + (f.open - f.shut) * spread)
    }

    private fun finger(i: Int, t: Double) {
        val f = shape.fingers[i]
        val a = fingerAngle(i)
        val bend = f.bow * t
        val l = f.length * t * (0.86 + 0.14 * minOf(1.0, spread))
        tipX = jx[2] + cos(a + bend * 0.5) * l
        tipY = jy[2] + sin(a + bend * 0.5) * l
    }

    private fun arm(t: Double) {
        val u = t.coerceIn(0.0, 1.0)
        val a = (1.0 - u) * (1.0 - u)
        val b = 2.0 * u * (1.0 - u)
        val c = u * u
        val mx = jx[1] * 2.0 - (jx[0] + jx[2]) * 0.5
        val my = jy[1] * 2.0 - (jy[0] + jy[2]) * 0.5
        tipX = a * jx[0] + b * mx + c * jx[2]
        tipY = a * jy[0] + b * my + c * jy[2]
    }

    fun membrane(s: Space, panel: Int, billow: Double, color: Int, deep: Int) {
        val last = panel == shape.fingers.size - 1
        for (r in 0..DOWN) {
            val v0 = r.toDouble() / DOWN
            for (c in 0..ACROSS) {
                val u = c.toDouble() / ACROSS
                val v = v0 * (1.0 - shape.scallop * 4.0 * u * (1.0 - u) * v0)
                val i = r * (ACROSS + 1) + c
                if (last) {
                    arm(1.0 - u)
                    val ax = tipX
                    val ay = tipY
                    finger(panel, 1.0)
                    val ex = tipX + (shape.hipX - tipX) * u
                    val ey = tipY + (shape.hipY - tipY) * u
                    finger(panel, v0)
                    val w = 1.0 - u
                    val lx = ax + (ex - ax) * v
                    val ly = ay + (ey - ay) * v
                    val fx = tipX - (jx[2] + (endX(panel) - jx[2]) * v0)
                    val fy = tipY - (jy[2] + (endY(panel) - jy[2]) * v0)
                    px[i] = lx + fx * w
                    py[i] = ly + fy * w
                } else {
                    finger(panel, v)
                    val ax = tipX
                    val ay = tipY
                    finger(panel + 1, v)
                    px[i] = ax + (tipX - ax) * u
                    py[i] = ay + (tipY - ay) * u
                }
                pz[i] = -(shape.billow + billow) * sin(PI * u) * sin(PI * 0.5 * minOf(1.0, v0 * 1.5))
            }
        }
        var first = -1
        for (r in 0..DOWN) {
            for (c in 0..ACROSS) {
                val i = r * (ACROSS + 1) + c
                val l = r * (ACROSS + 1) + max(0, c - 1)
                val q = r * (ACROSS + 1) + minOf(ACROSS, c + 1)
                val u = max(0, r - 1) * (ACROSS + 1) + c
                val d = minOf(DOWN, r + 1) * (ACROSS + 1) + c
                val ax = px[q] - px[l]
                val ay = py[q] - py[l]
                val az = pz[q] - pz[l]
                val bx = px[d] - px[u]
                val by = py[d] - py[u]
                val bz = pz[d] - pz[u]
                var nx = ay * bz - az * by
                var ny = az * bx - ax * bz
                var nz = ax * by - ay * bx
                val nl = sqrt(nx * nx + ny * ny + nz * nz)
                if (nl < 1.0E-9) {
                    nx = 0.0
                    ny = 0.0
                    nz = 1.0
                } else {
                    val k = (if (nz < 0.0) -1.0 else 1.0) / nl
                    nx *= k
                    ny *= k
                    nz *= k
                }
                s.map(px[i], py[i], pz[i], nx, ny, nz)
                val t = r.toDouble() / DOWN
                val at = ArtBatch.vertex(s, c.toDouble() / ACROSS, t, if (t < 0.12) deep else color)
                if (first < 0) first = at
            }
        }
        ArtBatch.grid(first, ACROSS + 1, DOWN + 1)
    }

    private fun endX(i: Int): Double {
        val keepX = tipX
        val keepY = tipY
        finger(i, 1.0)
        val out = tipX
        tipX = keepX
        tipY = keepY
        return out
    }

    private fun endY(i: Int): Double {
        val keepX = tipX
        val keepY = tipY
        finger(i, 1.0)
        val out = tipY
        tipX = keepX
        tipY = keepY
        return out
    }

    fun armBones(s: Space, thick: Double, knob: Double, color: Int, joint: Int, glint: Float) {
        val n = 13
        for (i in 0 until n) {
            val t = i / (n - 1.0)
            arm(t)
            val swell = knob * (bump(t, 0.0, 0.09) + bump(t, 0.5, 0.07) + bump(t, 1.0, 0.08))
            Solid.point(i, tipX, tipY, 0.0, thick * (1.0 - 0.42 * t) + swell, if (swell > knob * 0.4) joint else color)
        }
        Solid.tube(s, n, 8, false, 1.0, false, glint)
    }

    fun fingerBones(s: Space, thick: Double, knob: Double, color: Int, tip: Int, glint: Float) {
        for (f in shape.fingers.indices) {
            val n = 12
            for (i in 0 until n) {
                val t = i / (n - 1.0)
                finger(f, t * 1.015)
                val swell = knob * (bump(t, 0.0, 0.05) + 0.8 * bump(t, 0.42, 0.035) + 0.5 * bump(t, 0.74, 0.03))
                Solid.point(i, tipX, tipY, 0.0, max(0.002, thick * (1.0 - 0.86 * t)) + swell, if (t > 0.86) tip else color)
            }
            Solid.tube(s, n, 6, false, 1.0, false, glint)
        }
    }

    fun claw(s: Space, x: Double, y: Double, angle: Double, length: Double, thick: Double, hook: Double, color: Int, tip: Int, glint: Float) {
        val n = 8
        var cx = x
        var cy = y
        for (i in 0 until n) {
            val t = i / (n - 1.0)
            val a = angle + hook * t
            if (i > 0) {
                cx += cos(a) * length / (n - 1)
                cy += sin(a) * length / (n - 1)
            }
            Solid.point(i, cx, cy, 0.0, max(0.0015, thick * (1.0 - t * t * 0.96)), if (t > 0.45) tip else color)
        }
        Solid.tube(s, n, 7, false, 1.0, false, glint)
    }

    fun spike(s: Space, along: Double, length: Double, thick: Double, color: Int) {
        arm(along - 0.02)
        val ax = tipX
        val ay = tipY
        arm(along + 0.02)
        val lean = Math.atan2(tipY - ay, tipX - ax)
        arm(along)
        claw(s, tipX, tipY, lean + 1.75, length, thick, 0.35, color, color, 0.2f)
    }

    fun scales(s: Space, thick: Double, dark: Int, light: Int) {
        val n = 22
        for (i in 0 until n) {
            val t = 0.03 + 0.92 * i / n
            arm(t)
            val x = tipX
            val y = tipY
            arm(t + 0.05)
            val a = Math.atan2(tipY - y, tipX - x)
            val r = thick * (1.0 - 0.42 * t)
            for (k in -1..1) {
                val off = k * r * 0.72 + (if (i % 2 == 0) 0.0 else r * 0.30)
                for (side in intArrayOf(1, -1)) {
                    val z = side * r * (1.02 - 0.30 * k * k)
                    val px = x - sin(a) * off
                    val py = y + cos(a) * off
                    Solid.flat(
                        s,
                        px - sin(a) * r * 0.42, py + cos(a) * r * 0.42, z,
                        px + sin(a) * r * 0.42, py - cos(a) * r * 0.42, z,
                        px + cos(a) * r * 1.15 + sin(a) * r * 0.10, py + sin(a) * r * 1.15 - cos(a) * r * 0.10, z + side * r * 0.30,
                        px + cos(a) * r * 1.15 - sin(a) * r * 0.10, py + sin(a) * r * 1.15 + cos(a) * r * 0.10, z + side * r * 0.30,
                        side.toDouble(), dark, light, 0.15f,
                    )
                }
            }
        }
    }

    fun tip(i: Int, out: DoubleArray) {
        finger(i, 1.0)
        out[0] = tipX
        out[1] = tipY
    }

    private fun bump(t: Double, at: Double, wide: Double): Double {
        val d = (t - at) / wide
        return Math.exp(-d * d)
    }

    companion object {
        const val ACROSS = 7
        const val DOWN = 10
    }
}
