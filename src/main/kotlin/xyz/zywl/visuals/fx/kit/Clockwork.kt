/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.fx.look.KeepVisible
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.MeshBatch
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Line2D
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object Clockwork {
    private const val TWO_PI = PI * 2
    const val SEGMENTS = 48
    const val BETWEEN_TICKS = 0.06544984694978735
    private const val KITE_POINTS = 16
    private const val OPAQUE = 0xFF000000.toInt()

    @JvmField
    val COS = DoubleArray(SEGMENTS) { i -> cos(i.toDouble() * TWO_PI / SEGMENTS.toDouble()) }

    @JvmField
    val SIN = DoubleArray(SEGMENTS) { i -> sin(i.toDouble() * TWO_PI / SEGMENTS.toDouble()) }

    private val KITE_COS = DoubleArray(KITE_POINTS) { i -> cos(i.toDouble() * TWO_PI / KITE_POINTS.toDouble()) }
    private val KITE_SIN = DoubleArray(KITE_POINTS) { i -> sin(i.toDouble() * TWO_PI / KITE_POINTS.toDouble()) }
    private val RING_OUT = 1.0 / sqrt(1.36)
    private val RING_ACROSS = 0.6 / sqrt(1.36)
    private val GEAR_OUT = 1.0 / sqrt(1.25)
    private val GEAR_ALONG = 0.5 / sqrt(1.25)
    private val HAND_ALONG = doubleArrayOf(1.0, 0.12, -0.22, -0.22, 0.12)
    private val HAND_ACROSS = doubleArrayOf(0.0, -1.0, -0.7, 0.7, 1.0)
    private val E = DoubleArray(6)
    private val TOOTH = doubleArrayOf(0.0, 0.18, 0.47, 0.65)
    private val TOOTH_MID = (TOOTH[1] + TOOTH[2]) * 0.5
    private val NUMERALS = KitTextures.Painted("clock numerals") { paintNumerals() }

    @JvmStatic
    fun ratchet(t: Double, period: Double, step: Double, smooth: Boolean): Double {
        if (smooth) {
            return t / period * step
        }
        val n = floor(t / period)
        val f = (t - n * period) / period
        val e = if (f < 0.2) Easing.outBack((f / 0.2).toFloat(), 2.2f).toDouble() else 1.0
        return (n + e) * step
    }

    @JvmStatic
    fun meshed(driverTurn: Double, driverTeeth: Int, teeth: Int, towards: Double): Double {
        val pitch = TWO_PI / teeth.toDouble()
        return -driverTurn * driverTeeth.toDouble() / teeth.toDouble() +
            towards * (1.0 + driverTeeth.toDouble() / teeth.toDouble()) + PI - (2.0 * TOOTH_MID + 0.5) * pitch
    }

    @JvmStatic
    fun angleOf(ax: Double, ay: Double, az: Double, dx: Double, dy: Double, dz: Double): Double {
        across(ax, ay, az, E)
        return atan2(dx * E[3] + dy * E[4] + dz * E[5], dx * E[0] + dy * E[1] + dz * E[2])
    }

    @JvmStatic
    fun module(r: Double, teeth: Int): Double = r / (teeth.toDouble() * 0.5 + 1.0)

    @JvmStatic
    fun tipRadius(m: Double, teeth: Int): Double = m * (teeth.toDouble() * 0.5 + 1.0)

    @JvmStatic
    fun meshDistance(m: Double, teeth1: Int, teeth2: Int): Double = m * ((teeth1 + teeth2).toDouble() * 0.5 + 0.3)

    @JvmStatic
    fun band(cx: Double, cy: Double, cz: Double, ux: Double, uy: Double, uz: Double, vx: Double, vy: Double, vz: Double, nx: Double, ny: Double, nz: Double, r: Double, width: Double, thick: Double, colors: IntArray, face: Int) {
        val hw = width * 0.5
        val ht = thick * 0.5
        val qx = nx * ht
        val qy = ny * ht
        val qz = nz * ht
        val mx = nx * RING_ACROSS
        val my = ny * RING_ACROSS
        val mz = nz * RING_ACROSS
        val base = MeshBatch.stage(SEGMENTS * 4)
        for (i in 0 until SEGMENTS) {
            val rx = ux * COS[i] + vx * SIN[i]
            val ry = uy * COS[i] + vy * SIN[i]
            val rz = uz * COS[i] + vz * SIN[i]
            val px = cx + rx * r
            val py = cy + ry * r
            val pz = cz + rz * r
            val col = colors[i]
            val ox = rx * hw
            val oy = ry * hw
            val oz = rz * hw
            val sx = rx * RING_OUT
            val sy = ry * RING_OUT
            val sz = rz * RING_OUT
            val o = base + i * 4
            MeshBatch.vertex(o, px + ox + qx, py + oy + qy, pz + oz + qz, sx + mx, sy + my, sz + mz, col, 0f)
            MeshBatch.vertex(o + 1, px + ox - qx, py + oy - qy, pz + oz - qz, sx - mx, sy - my, sz - mz, col, 0f)
            MeshBatch.vertex(o + 2, px - ox - qx, py - oy - qy, pz - oz - qz, -sx - mx, -sy - my, -sz - mz, col, 0f)
            MeshBatch.vertex(o + 3, px - ox + qx, py - oy + qy, pz - oz + qz, -sx + mx, -sy + my, -sz + mz, col, 0f)
        }
        val front = face > 0
        for (i in 0 until SEGMENTS) {
            val a = base + i * 4
            val b = base + (i + 1) % SEGMENTS * 4
            MeshBatch.quad(a, b, b + 1, a + 1)
            MeshBatch.quad(a + 2, b + 2, b + 3, a + 3)
            if (front) {
                MeshBatch.quad(a + 3, b + 3, b, a)
            } else {
                MeshBatch.quad(a + 1, b + 1, b + 2, a + 2)
            }
        }
    }

    @JvmStatic
    fun ticks(cx: Double, cy: Double, cz: Double, ux: Double, uy: Double, uz: Double, vx: Double, vy: Double, vz: Double, ox: Double, oy: Double, oz: Double, r: Double, width: Double, spin: Double, color: Int, keep: KeepVisible?) {
        val cs = cos(spin)
        val ss = sin(spin)
        val out = width * 0.48
        for (i in 0 until SEGMENTS) {
            val c = cs * COS[i] - ss * SIN[i]
            val s = ss * COS[i] + cs * SIN[i]
            val rx = ux * c + vx * s
            val ry = uy * c + vy * s
            val rz = uz * c + vz * s
            val major = (i and 3) == 0
            val hw = width * if (major) 0.035 else 0.0225
            val tx = (-ux * s + vx * c) * hw
            val ty = (-uy * s + vy * c) * hw
            val tz = (-uz * s + vz * c) * hw
            val inner = width * if (major) 0.42 else 0.15
            val mx = cx + rx * r + ox
            val my = cy + ry * r + oy
            val mz = cz + rz * r + oz
            val col = if (keep == null) color else faded(color, keep.solid(mx, my, mz))
            val x0 = mx - rx * inner
            val y0 = my - ry * inner
            val z0 = mz - rz * inner
            val x1 = mx + rx * out
            val y1 = my + ry * out
            val z1 = mz + rz * out
            Vfx.quadUV(
                Textures.WHITE,
                x0 - tx, y0 - ty, z0 - tz, 0.5, 0.5, col,
                x1 - tx, y1 - ty, z1 - tz, 0.5, 0.5, col,
                x1 + tx, y1 + ty, z1 + tz, 0.5, 0.5, col,
                x0 + tx, y0 + ty, z0 + tz, 0.5, 0.5, col,
            )
        }
    }

    @JvmStatic
    fun glyphs(cx: Double, cy: Double, cz: Double, ux: Double, uy: Double, uz: Double, vx: Double, vy: Double, vz: Double, ox: Double, oy: Double, oz: Double, r: Double, width: Double, spin: Double, offset: Double, face: Int, roman: Boolean, color: Int, keep: KeepVisible?) {
        val tex = if (roman) numerals() else Textures.STAR
        val cs = cos(spin + offset)
        val ss = sin(spin + offset)
        val s = width * 0.42
        val w = if (roman) s * 1.6 else s
        for (i in 0 until SEGMENTS step 4) {
            val c = cs * COS[i] - ss * SIN[i]
            val sn = ss * COS[i] + cs * SIN[i]
            val rx = ux * c + vx * sn
            val ry = uy * c + vy * sn
            val rz = uz * c + vz * sn
            val tx = -ux * sn + vx * c
            val ty = -uy * sn + vy * c
            val tz = -uz * sn + vz * c
            val px = cx + rx * r + ox
            val py = cy + ry * r + oy
            val pz = cz + rz * r + oz
            val col = if (keep == null) color else faded(color, keep.solid(px, py, pz))
            val numeral = i / 4
            val u0 = if (roman) numeral.toFloat() / 12f else 0f
            val u1 = if (roman) (numeral + 1).toFloat() / 12f else 1f
            val ax = tx * w * face.toDouble()
            val ay = ty * w * face.toDouble()
            val az = tz * w * face.toDouble()
            val bx = rx * s
            val by = ry * s
            val bz = rz * s
            Vfx.quadUV(
                tex,
                px - ax - bx, py - ay - by, pz - az - bz, u0.toDouble(), 1.0, col,
                px + ax - bx, py + ay - by, pz + az - bz, u1.toDouble(), 1.0, col,
                px + ax + bx, py + ay + by, pz + az + bz, u1.toDouble(), 0.0, col,
                px - ax + bx, py - ay + by, pz - az + bz, u0.toDouble(), 0.0, col,
            )
        }
    }

    private fun faded(color: Int, k: Float): Int =
        if (k >= 0.999f) color else (Math.round((color ushr 24).toFloat() * k) shl 24) or (color and 0xFFFFFF)

    @JvmStatic
    fun numerals(): Int = NUMERALS.texture()

    private fun paintNumerals(): Array<KitTextures.Image> {
        val cell = 128
        val w = cell * 12
        val img = BufferedImage(w, cell, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.color = Color.WHITE
        val numerals = arrayOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
        for (i in 0 until 12) {
            drawNumeral(g, numerals[i], i * cell, cell)
        }
        g.dispose()
        val px = img.getRGB(0, 0, w, cell, null, 0, w)
        for (i in px.indices) {
            px[i] = (px[i] and OPAQUE) or 0xFFFFFF
        }
        return arrayOf(KitTextures.Image.argb(px, w, cell, true, false))
    }

    private fun drawNumeral(g: Graphics2D, s: String, x0: Int, cell: Int) {
        val gap = cell.toDouble() * 0.05
        val iW = cell.toDouble() * 0.13
        val vW = cell.toDouble() * 0.3
        val xW = cell.toDouble() * 0.3
        var letterW = 0.0
        for (ch in s) {
            letterW += (if (ch == 'I') iW else if (ch == 'V') vW else xW) + gap
        }
        letterW -= gap
        val scale = min(1.0, cell.toDouble() * 0.9 / letterW)
        var x = x0.toDouble() + (cell.toDouble() - letterW * scale) / 2.0
        val top = cell.toDouble() * 0.2
        val bottom = cell.toDouble() * 0.8
        g.stroke = BasicStroke((cell.toDouble() * 0.075 * scale).toFloat(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        for (ch in s) {
            val w = (if (ch == 'I') iW else if (ch == 'V') vW else xW) * scale
            val mid = x + w / 2.0
            when (ch) {
                'I' -> {
                    g.draw(Line2D.Double(mid, top, mid, bottom))
                    g.draw(Line2D.Double(mid - w * 0.5, top, mid + w * 0.5, top))
                    g.draw(Line2D.Double(mid - w * 0.5, bottom, mid + w * 0.5, bottom))
                }
                'V' -> {
                    g.draw(Line2D.Double(x, top, mid, bottom))
                    g.draw(Line2D.Double(x + w, top, mid, bottom))
                }
                else -> {
                    g.draw(Line2D.Double(x, top, x + w, bottom))
                    g.draw(Line2D.Double(x + w, top, x, bottom))
                }
            }
            x += w + gap * scale
        }
    }

    @JvmStatic
    fun hand(px: Double, py: Double, pz: Double, nx: Double, ny: Double, nz: Double, dx: Double, dy: Double, dz: Double, length: Double, width: Double, thick: Double, col: Int, glint: Float) {
        across(nx, ny, nz, E)
        val ex = E[0]
        val ey = E[1]
        val ez = E[2]
        val fx = E[3]
        val fy = E[4]
        val fz = E[5]
        val wx = ny * dz - nz * dy
        val wy = nz * dx - nx * dz
        val wz = nx * dy - ny * dx
        val n = HAND_ALONG.size
        val ht = thick * 0.5
        val hw = width * 0.5
        val base = MeshBatch.stage(n * 2 + n * 4)
        for (i in 0 until n) {
            val a = HAND_ALONG[i] * length
            val b = HAND_ACROSS[i] * hw
            val x = px + dx * a + wx * b
            val y = py + dy * a + wy * b
            val z = pz + dz * a + wz * b
            MeshBatch.vertex(base + i, x + nx * ht, y + ny * ht, z + nz * ht, nx, ny, nz, col, glint)
            MeshBatch.vertex(base + n + i, x - nx * ht, y - ny * ht, z - nz * ht, -nx, -ny, -nz, col, glint)
        }
        for (i in 1 until n - 1) {
            MeshBatch.tri(base, base + i, base + i + 1)
            MeshBatch.tri(base + n, base + n + i, base + n + i + 1)
        }
        val side = base + n * 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val b1 = HAND_ACROSS[j] * hw
            val b0 = HAND_ACROSS[i] * hw
            val oa = -(b1 - b0)
            val a1 = HAND_ALONG[j] * length
            val a0 = HAND_ALONG[i] * length
            val ob = a1 - a0
            var ol = sqrt(oa * oa + ob * ob)
            if (ol < 1.0E-9) {
                ol = 1.0
            }
            val onx = (dx * oa + wx * ob) / ol
            val ony = (dy * oa + wy * ob) / ol
            val onz = (dz * oa + wz * ob) / ol
            val x0 = px + dx * a0 + wx * b0
            val y0 = py + dy * a0 + wy * b0
            val z0 = pz + dz * a0 + wz * b0
            val x1 = px + dx * a1 + wx * b1
            val y1 = py + dy * a1 + wy * b1
            val z1 = pz + dz * a1 + wz * b1
            val o = side + i * 4
            MeshBatch.vertex(o, x0 + nx * ht, y0 + ny * ht, z0 + nz * ht, onx, ony, onz, col, glint)
            MeshBatch.vertex(o + 1, x1 + nx * ht, y1 + ny * ht, z1 + nz * ht, onx, ony, onz, col, glint)
            MeshBatch.vertex(o + 2, x1 - nx * ht, y1 - ny * ht, z1 - nz * ht, onx, ony, onz, col, glint)
            MeshBatch.vertex(o + 3, x0 - nx * ht, y0 - ny * ht, z0 - nz * ht, onx, ony, onz, col, glint)
            MeshBatch.quad(o, o + 1, o + 2, o + 3)
        }
        ring(px + nx * ht, py + ny * ht, pz + nz * ht, nx, ny, nz, ex, ey, ez, fx, fy, fz, 0.0, width * 0.62, thick * 1.2, 12, col, glint)
    }

    @JvmStatic
    fun across(ax: Double, ay: Double, az: Double, out: DoubleArray) {
        var ex: Double
        var ey: Double
        var ez: Double
        if (abs(ay) < 0.9) {
            ex = -az
            ey = 0.0
            ez = ax
        } else {
            ex = 0.0
            ey = az
            ez = -ay
        }
        val el = sqrt(ex * ex + ey * ey + ez * ez)
        ex /= el
        ey /= el
        ez /= el
        out[0] = ex
        out[1] = ey
        out[2] = ez
        out[3] = ay * ez - az * ey
        out[4] = az * ex - ax * ez
        out[5] = ax * ey - ay * ex
    }

    internal fun warmUp() {
        NUMERALS.warm()
    }

    @JvmStatic
    fun kiteGear(px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, r: Double, t: Double, turn: Double, col: Int) {
        across(ax, ay, az, E)
        val ex = E[0]
        val ey = E[1]
        val ez = E[2]
        val fx = E[3]
        val fy = E[4]
        val fz = E[5]
        val n = KITE_POINTS
        val base = MeshBatch.stage(n * 2 + 2)
        val ht = t * 0.5
        val hx = ax * ht
        val hy = ay * ht
        val hz = az * ht
        val lx = ax * GEAR_ALONG
        val ly = ay * GEAR_ALONG
        val lz = az * GEAR_ALONG
        val ct = cos(turn)
        val st = sin(turn)
        for (i in 0 until n) {
            val c = ct * KITE_COS[i] - st * KITE_SIN[i]
            val s = st * KITE_COS[i] + ct * KITE_SIN[i]
            val rr = if ((i and 1) == 0) r else r * 0.78
            val dx = ex * c + fx * s
            val dy = ey * c + fy * s
            val dz = ez * c + fz * s
            val qx = px + dx * rr
            val qy = py + dy * rr
            val qz = pz + dz * rr
            val sx = dx * GEAR_OUT
            val sy = dy * GEAR_OUT
            val sz = dz * GEAR_OUT
            MeshBatch.vertex(base + i, qx + hx, qy + hy, qz + hz, sx + lx, sy + ly, sz + lz, col, 0f)
            MeshBatch.vertex(base + n + i, qx - hx, qy - hy, qz - hz, sx - lx, sy - ly, sz - lz, col, 0f)
        }
        val top = base + n * 2
        val bottom = top + 1
        MeshBatch.vertex(top, px + hx, py + hy, pz + hz, ax, ay, az, col, 0f)
        MeshBatch.vertex(bottom, px - hx, py - hy, pz - hz, -ax, -ay, -az, col, 0f)
        for (i in 0 until n step 2) {
            val before = base + (i + n - 1) % n
            val tip = base + i
            val after = base + i + 1
            MeshBatch.quad(top, before, tip, after)
            MeshBatch.quad(bottom, before + n, tip + n, after + n)
        }
        for (i in 0 until n) {
            val j = (i + 1) % n
            MeshBatch.quad(base + i, base + j, base + n + j, base + n + i)
        }
    }

    @JvmStatic
    fun gear(px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, r: Double, t: Double, turn: Double, teeth: Int, spokes: Int, col: Int, glint: Float) {
        val count = max(6, min(32, teeth))
        across(ax, ay, az, E)
        val ex = E[0]
        val ey = E[1]
        val ez = E[2]
        val fx = E[3]
        val fy = E[4]
        val fz = E[5]
        val ht = t * 0.5
        val depth = 2.2 * module(r, count)
        val root = r - depth
        val hub = r * 0.22
        val bore = r * 0.08
        val rim = max(hub, root - max(r * 0.1, depth * 0.6))
        val pts = count * 4
        val base = MeshBatch.stage(pts * 2 * 2)
        val ct = cos(turn)
        val st = sin(turn)
        for (i in 0 until count) {
            val a0 = TWO_PI * i.toDouble() / count.toDouble()
            for (k in 0 until 4) {
                val a = a0 + TWO_PI / count.toDouble() * TOOTH[k]
                val c = cos(a)
                val s = sin(a)
                val rc = ct * c - st * s
                val rs = st * c + ct * s
                val dx = ex * rc + fx * rs
                val dy = ey * rc + fy * rs
                val dz = ez * rc + fz * rs
                val rr = if (k == 1 || k == 2) r else root
                val o = base + (i * 4 + k)
                MeshBatch.vertex(o, px + dx * rr + ax * ht, py + dy * rr + ay * ht, pz + dz * rr + az * ht, dx * 0.6 + ax * 0.8, dy * 0.6 + ay * 0.8, dz * 0.6 + az * 0.8, col, glint)
                MeshBatch.vertex(o + pts, px + dx * rr - ax * ht, py + dy * rr - ay * ht, pz + dz * rr - az * ht, dx * 0.6 - ax * 0.8, dy * 0.6 - ay * 0.8, dz * 0.6 - az * 0.8, col, glint)
                MeshBatch.vertex(o + pts * 2, px + dx * rim + ax * ht, py + dy * rim + ay * ht, pz + dz * rim + az * ht, ax, ay, az, col, glint)
                MeshBatch.vertex(o + pts * 3, px + dx * rim - ax * ht, py + dy * rim - ay * ht, pz + dz * rim - az * ht, -ax, -ay, -az, col, glint)
            }
        }
        for (i in 0 until pts) {
            val j = (i + 1) % pts
            MeshBatch.quad(base + i, base + j, base + pts + j, base + pts + i)
            MeshBatch.quad(base + i, base + j, base + pts * 2 + j, base + pts * 2 + i)
            MeshBatch.quad(base + pts + i, base + pts + j, base + pts * 3 + j, base + pts * 3 + i)
            MeshBatch.quad(base + pts * 2 + i, base + pts * 2 + j, base + pts * 3 + j, base + pts * 3 + i)
        }
        ring(px, py, pz, ax, ay, az, ex, ey, ez, fx, fy, fz, bore, hub, t * 1.25, 12, col, glint)
        if (rim <= hub * 1.05) {
            return
        }
        if (spokes <= 0) {
            ring(px, py, pz, ax, ay, az, ex, ey, ez, fx, fy, fz, hub * 0.95, rim * 1.02, t * 0.55, 24, col, glint)
            return
        }
        val sw = r * 0.09
        for (k in 0 until spokes) {
            val a = turn + TWO_PI * k.toDouble() / spokes.toDouble()
            val c = cos(a)
            val s = sin(a)
            val dx = ex * c + fx * s
            val dy = ey * c + fy * s
            val dz = ez * c + fz * s
            val wx = ex * -s + fx * c
            val wy = ey * -s + fy * c
            val wz = ez * -s + fz * c
            val mid = (hub + rim) * 0.5
            val half = (rim - hub) * 0.5 + sw * 0.4
            Chains.box(px + dx * mid, py + dy * mid, pz + dz * mid, dx, dy, dz, wx, wy, wz, ax, ay, az, half, sw * 0.5, ht * 0.7, col, glint)
        }
    }

    @JvmStatic
    fun ring(px: Double, py: Double, pz: Double, ax: Double, ay: Double, az: Double, ex: Double, ey: Double, ez: Double, fx: Double, fy: Double, fz: Double, inner: Double, outer: Double, t: Double, segs: Int, col: Int, glint: Float) {
        val ht = t * 0.5
        val base = MeshBatch.stage(segs * 4)
        for (i in 0 until segs) {
            val a = TWO_PI * i.toDouble() / segs.toDouble()
            val c = cos(a)
            val s = sin(a)
            val dx = ex * c + fx * s
            val dy = ey * c + fy * s
            val dz = ez * c + fz * s
            val o = base + i * 4
            MeshBatch.vertex(o, px + dx * outer + ax * ht, py + dy * outer + ay * ht, pz + dz * outer + az * ht, dx * 0.5 + ax * 0.85, dy * 0.5 + ay * 0.85, dz * 0.5 + az * 0.85, col, glint)
            MeshBatch.vertex(o + 1, px + dx * outer - ax * ht, py + dy * outer - ay * ht, pz + dz * outer - az * ht, dx * 0.5 - ax * 0.85, dy * 0.5 - ay * 0.85, dz * 0.5 - az * 0.85, col, glint)
            MeshBatch.vertex(o + 2, px + dx * inner - ax * ht, py + dy * inner - ay * ht, pz + dz * inner - az * ht, -dx * 0.5 - ax * 0.85, -dy * 0.5 - ay * 0.85, -dz * 0.5 - az * 0.85, col, glint)
            MeshBatch.vertex(o + 3, px + dx * inner + ax * ht, py + dy * inner + ay * ht, pz + dz * inner + az * ht, -dx * 0.5 + ax * 0.85, -dy * 0.5 + ay * 0.85, -dz * 0.5 + az * 0.85, col, glint)
        }
        for (i in 0 until segs) {
            val a = base + i * 4
            val b = base + (i + 1) % segs * 4
            MeshBatch.quad(a, b, b + 1, a + 1)
            MeshBatch.quad(a + 1, b + 1, b + 2, a + 2)
            MeshBatch.quad(a + 2, b + 2, b + 3, a + 3)
            MeshBatch.quad(a + 3, b + 3, b, a)
        }
    }

    @JvmStatic
    fun spring(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, radius: Double, wire: Double, coils: Int, col: Int, glint: Float) {
        var ax = x1 - x0
        var ay = y1 - y0
        var az = z1 - z0
        val len = sqrt(ax * ax + ay * ay + az * az)
        if (len < 1.0E-6) {
            return
        }
        ax /= len
        ay /= len
        az /= len
        across(ax, ay, az, E)
        val ex = E[0]
        val ey = E[1]
        val ez = E[2]
        val fx = E[3]
        val fy = E[4]
        val fz = E[5]
        val steps = max(8, coils * 10)
        val sides = 5
        val base = MeshBatch.stage((steps + 1) * sides)
        for (i in 0..steps) {
            val u = i.toDouble() / steps.toDouble()
            val a = u * coils.toDouble() * TWO_PI
            val c = cos(a)
            val s = sin(a)
            val ox = ex * c + fx * s
            val oy = ey * c + fy * s
            val oz = ez * c + fz * s
            val cx = x0 + ax * len * u + ox * radius
            val cy = y0 + ay * len * u + oy * radius
            val cz = z0 + az * len * u + oz * radius
            for (j in 0 until sides) {
                val p = TWO_PI * j.toDouble() / sides.toDouble()
                val cp = cos(p)
                val sp = sin(p)
                val nx = ox * cp + ax * sp
                val ny = oy * cp + ay * sp
                val nz = oz * cp + az * sp
                MeshBatch.vertex(base + i * sides + j, cx + nx * wire, cy + ny * wire, cz + nz * wire, nx, ny, nz, col, glint)
            }
        }
        for (i in 0 until steps) {
            for (j in 0 until sides) {
                val j2 = (j + 1) % sides
                MeshBatch.quad(base + i * sides + j, base + (i + 1) * sides + j, base + (i + 1) * sides + j2, base + i * sides + j2)
            }
        }
    }
}
