/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Glass {
    const val RUBY = 0
    const val SAPPHIRE = 1
    const val EMERALD = 2
    const val GOLD = 3
    const val LEAD = 0.028
    const val FRAME_IN = 0.875
    const val BAND_IN = 0.655
    const val BAND_OUT = 0.705
    const val SHAFTS = 6
    const val RING_SEGS = 48
    const val CIRCLE = 0
    const val ARCH = 1
    private const val TWO_PI = PI * 2
    private const val OPAQUE = 0xFF000000.toInt()
    private const val CLIP_CAPACITY = 64

    @JvmField
    val CATHEDRAL_SET = intArrayOf(0xFFC0263F.toInt(), 0xFF2B5CD9.toInt(), 0xFF1F9E6E.toInt(), 0xFFF2C14E.toInt())

    @JvmField
    val RING_COS = DoubleArray(RING_SEGS + 1) { i -> cos(i.toDouble() * TWO_PI / RING_SEGS.toDouble()) }

    @JvmField
    val RING_SIN = DoubleArray(RING_SEGS + 1) { i -> sin(i.toDouble() * TWO_PI / RING_SEGS.toDouble()) }

    private var rose: Cells? = null
    private var mandala: Cells? = null
    private var lancet: Cells? = null
    private val GLASS = KitTextures.Painted("glass") { paintTexture() }

    internal fun warmUp() {
        GLASS.warm()
    }

    @JvmStatic
    fun tinted(glass1: Int, glass2: Int, glass3: Int, out: IntArray) {
        out[0] = glass2
        out[1] = glass1
        out[2] = ColorUtil.lerpOklab(glass1, glass3, 0.5f)
        out[3] = glass3
    }

    private fun edge(e: DoubleArray, theta: Double): Double {
        if (e[1] == 0.0) {
            return e[0]
        }
        var x = (theta - e[3]) / e[2]
        x -= floor(x)
        return e[0] + e[1] * (1.0 - abs(2.0 * x - 1.0)).pow(e[4])
    }

    @JvmStatic
    fun arc(r: Double): DoubleArray = doubleArrayOf(r, 0.0, 1.0, 0.0, 1.0)

    @JvmStatic
    fun pointed(base: Double, amp: Double, periodDeg: Double, phaseDeg: Double, pow: Double): DoubleArray =
        doubleArrayOf(base, amp, Math.toRadians(periodDeg), Math.toRadians(phaseDeg), pow)

    @JvmStatic
    fun ring(b: Builder, n: Int, startDeg: Double, inner: DoubleArray, outer: DoubleArray, colors: IntArray, turns: Boolean, segs: Int) {
        val w = TWO_PI / n.toDouble()
        val start = Math.toRadians(startDeg)
        for (i in 0 until n) {
            val a0 = start + i.toDouble() * w
            val u = DoubleArray((segs + 1) * 2)
            val v = DoubleArray((segs + 1) * 2)
            for (k in 0..segs) {
                val a = a0 + w * k.toDouble() / segs.toDouble()
                val r = edge(inner, a)
                u[k] = cos(a) * r
                v[k] = sin(a) * r
            }
            for (k in 0..segs) {
                val a = a0 + w * (segs - k).toDouble() / segs.toDouble()
                val r = edge(outer, a)
                u[segs + 1 + k] = cos(a) * r
                v[segs + 1 + k] = sin(a) * r
            }
            b.cell(u, v, colors[i % colors.size], turns)
        }
    }

    @JvmStatic
    fun disc(b: Builder, cu: Double, cv: Double, r: Double, color: Int, turns: Boolean) {
        val n = 16
        val u = DoubleArray(n)
        val v = DoubleArray(n)
        for (k in 0 until n) {
            u[k] = cu + cos(k.toDouble() * TWO_PI / n.toDouble()) * r
            v[k] = cv + sin(k.toDouble() * TWO_PI / n.toDouble()) * r
        }
        b.cell(u, v, color, turns)
    }

    @JvmStatic
    fun rose(): Cells = rose ?: Builder().let { b ->
        disc(b, 0.0, 0.0, 0.12, GOLD, true)
        val petals = pointed(0.34, 0.12, 45.0, -22.5, 1.4)
        ring(b, 8, -22.5, arc(0.12), petals, intArrayOf(RUBY, SAPPHIRE), true, 6)
        ring(b, 16, -22.5, petals, arc(BAND_IN), intArrayOf(EMERALD, GOLD), true, 4)
        ring(b, 24, 0.0, arc(BAND_OUT), arc(FRAME_IN), intArrayOf(SAPPHIRE, RUBY, SAPPHIRE, GOLD), false, 2)
        b.build(false)
    }.also { rose = it }

    @JvmStatic
    fun mandala(): Cells = mandala ?: Builder().let { b ->
        disc(b, 0.0, 0.0, 0.1, GOLD, true)
        val a = pointed(0.22, 0.16, 30.0, -15.0, 1.0)
        val bb = pointed(0.46, 0.14, 30.0, 0.0, 1.0)
        ring(b, 12, -15.0, arc(0.1), a, intArrayOf(RUBY, GOLD), true, 4)
        ring(b, 12, 0.0, a, bb, intArrayOf(SAPPHIRE), true, 4)
        ring(b, 24, 0.0, bb, arc(BAND_IN), intArrayOf(EMERALD, GOLD), true, 2)
        ring(b, 36, 0.0, arc(BAND_OUT), arc(FRAME_IN), intArrayOf(RUBY, SAPPHIRE, EMERALD), false, 2)
        b.build(false)
    }.also { mandala = it }

    @JvmStatic
    fun lancet(): Cells = lancet ?: Builder().let { b ->
        lancetWindow(b, -0.13, 0.13, -0.52, 0.22, intArrayOf(SAPPHIRE, RUBY), GOLD)
        lancetWindow(b, -0.42, -0.2, -0.42, 0.12, intArrayOf(EMERALD, GOLD), RUBY)
        lancetWindow(b, 0.2, 0.42, -0.42, 0.12, intArrayOf(EMERALD, GOLD), RUBY)
        disc(b, 0.0, 0.555, 0.06, GOLD, false)
        ring(b, 20, 0.0, arc(BAND_OUT), arc(FRAME_IN), intArrayOf(RUBY, SAPPHIRE, GOLD, SAPPHIRE), true, 2)
        b.build(true)
    }.also { lancet = it }

    @JvmStatic
    fun lancetWindow(b: Builder, x0: Double, x1: Double, y0: Double, yTop: Double, panes: IntArray, archColor: Int) {
        val xm = (x0 + x1) / 2.0
        val rowH = (yTop - y0) / 3.0
        for (r in 0 until 3) {
            val ya = y0 + r.toDouble() * rowH
            val yb = ya + rowH
            b.cell(doubleArrayOf(x0, xm, xm, x0), doubleArrayOf(ya, ya, yb, yb), panes[r % panes.size], false)
            b.cell(doubleArrayOf(xm, x1, x1, xm), doubleArrayOf(ya, ya, yb, yb), panes[(r + 1) % panes.size], false)
        }
        val steps = 6
        val w = x1 - x0
        val u = DoubleArray(steps * 2 + 1)
        val v = DoubleArray(steps * 2 + 1)
        var k = 0
        for (i in 0..steps) {
            val a = Math.toRadians(180.0 - 60.0 * i.toDouble() / steps.toDouble())
            u[k] = x1 + cos(a) * w
            v[k] = yTop + sin(a) * w
            k++
        }
        for (i in 1..steps) {
            val a = Math.toRadians(60.0 - 60.0 * i.toDouble() / steps.toDouble())
            u[k] = x0 + cos(a) * w
            v[k] = yTop + sin(a) * w
            k++
        }
        b.cell(u, v, archColor, false)
    }

    private fun outline(shape: Int): Array<DoubleArray> {
        if (shape == ARCH) {
            val pts = ArrayList<DoubleArray>()
            pts.add(doubleArrayOf(-0.5, -1.0))
            pts.add(doubleArrayOf(0.5, -1.0))
            pts.add(doubleArrayOf(0.5, 0.4))
            for (i in 1..10) {
                val a = Math.toRadians(60.0 * i.toDouble() / 10.0)
                pts.add(doubleArrayOf(-0.5 + cos(a), 0.4 + sin(a)))
            }
            for (i in 1 until 10) {
                val a = Math.toRadians(120.0 + 60.0 * i.toDouble() / 10.0)
                pts.add(doubleArrayOf(0.5 + cos(a), 0.4 + sin(a)))
            }
            pts.add(doubleArrayOf(-0.5, 0.4))
            return arrayOf(DoubleArray(pts.size) { pts[it][0] }, DoubleArray(pts.size) { pts[it][1] })
        }
        return arrayOf(DoubleArray(RING_SEGS) { RING_COS[it] }, DoubleArray(RING_SEGS) { RING_SIN[it] })
    }

    @JvmStatic
    fun outlineOf(shape: Int): Array<DoubleArray> = outline(shape)

    @JvmStatic
    fun outlineArea(shape: Int): Double {
        val o = outline(shape)
        var a = 0.0
        for (i in o[0].indices) {
            val j = (i + 1) % o[0].size
            a += o[0][i] * o[1][j] - o[0][j] * o[1][i]
        }
        return abs(a) * 0.5
    }

    private fun clip(cu: DoubleArray, cv: DoubleArray, nu: DoubleArray, nv: DoubleArray, m: Int, mu: Double, mv: Double, du: Double, dv: Double): Int {
        var k2 = 0
        for (k in 0 until m) {
            val kn = (k + 1) % m
            val a = (cu[k] - mu) * du + (cv[k] - mv) * dv
            val bb = (cu[kn] - mu) * du + (cv[kn] - mv) * dv
            if (a <= 0.0 && k2 < nu.size) {
                nu[k2] = cu[k]
                nv[k2] = cv[k]
                k2++
            }
            if ((a < 0.0) == (bb < 0.0) || k2 >= nu.size) {
                continue
            }
            val t = a / (a - bb)
            nu[k2] = cu[k] + (cu[kn] - cu[k]) * t
            nv[k2] = cv[k] + (cv[kn] - cv[k]) * t
            k2++
        }
        System.arraycopy(nu, 0, cu, 0, k2)
        System.arraycopy(nv, 0, cv, 0, k2)
        return k2
    }

    @JvmStatic
    fun voronoi(n: Int, seed: Long, shape: Int): Cells {
        val r = Random(seed)
        val o = outline(shape)
        val boundU = o[0]
        val boundV = o[1]
        var u0 = Double.MAX_VALUE
        var u1 = -Double.MAX_VALUE
        var v0 = Double.MAX_VALUE
        var v1 = -Double.MAX_VALUE
        for (i in boundU.indices) {
            u0 = min(u0, boundU[i])
            u1 = max(u1, boundU[i])
            v0 = min(v0, boundV[i])
            v1 = max(v1, boundV[i])
        }
        val su = DoubleArray(n)
        val sv = DoubleArray(n)
        for (i in 0 until n) {
            var best = -1.0
            var tries = 0
            while (tries < 40 && (best < 0.0 || tries < 8)) {
                val u = u0 + r.nextDouble() * (u1 - u0)
                val v = v0 + r.nextDouble() * (v1 - v0)
                if (inside(boundU, boundV, u, v)) {
                    var near = Double.MAX_VALUE
                    for (j in 0 until i) {
                        near = min(near, (u - su[j]) * (u - su[j]) + (v - sv[j]) * (v - sv[j]))
                    }
                    if (near > best) {
                        best = near
                        su[i] = u
                        sv[i] = v
                    }
                }
                tries++
            }
        }
        val b = Builder()
        val cu = DoubleArray(CLIP_CAPACITY)
        val cv = DoubleArray(CLIP_CAPACITY)
        val nu = DoubleArray(CLIP_CAPACITY)
        val nv = DoubleArray(CLIP_CAPACITY)
        for (i in 0 until n) {
            var m = boundU.size
            System.arraycopy(boundU, 0, cu, 0, m)
            System.arraycopy(boundV, 0, cv, 0, m)
            var j = 0
            while (j < n && m > 2) {
                if (j != i) {
                    m = clip(cu, cv, nu, nv, m, (su[i] + su[j]) * 0.5, (sv[i] + sv[j]) * 0.5, su[j] - su[i], sv[j] - sv[i])
                }
                j++
            }
            if (m < 3) {
                continue
            }
            b.cell(cu.copyOf(m), cv.copyOf(m), i % 4, false)
        }
        return b.build(false)
    }

    @JvmStatic
    fun periodic(n: Int, seed: Long, tileU: Double, tileV: Double): Cells {
        val r = Random(seed)
        val su = DoubleArray(n)
        val sv = DoubleArray(n)
        for (i in 0 until n) {
            var best = -1.0
            for (tries in 0 until 12) {
                val u = r.nextDouble() * tileU
                val v = r.nextDouble() * tileV
                var near = Double.MAX_VALUE
                for (j in 0 until i) {
                    var du = abs(u - su[j])
                    var dv = abs(v - sv[j])
                    du = min(du, tileU - du)
                    dv = min(dv, tileV - dv)
                    near = min(near, du * du + dv * dv)
                }
                if (near > best) {
                    best = near
                    su[i] = u
                    sv[i] = v
                }
            }
        }
        val polyU = arrayOfNulls<DoubleArray>(n)
        val polyV = arrayOfNulls<DoubleArray>(n)
        val cu = DoubleArray(CLIP_CAPACITY)
        val cv = DoubleArray(CLIP_CAPACITY)
        val nu = DoubleArray(CLIP_CAPACITY)
        val nv = DoubleArray(CLIP_CAPACITY)
        for (i in 0 until n) {
            var m = 4
            cu[0] = su[i] - tileU
            cv[0] = sv[i] - tileV
            cu[1] = su[i] + tileU
            cv[1] = sv[i] - tileV
            cu[2] = su[i] + tileU
            cv[2] = sv[i] + tileV
            cu[3] = su[i] - tileU
            cv[3] = sv[i] + tileV
            var ty = -1
            while (ty <= 1 && m > 2) {
                var tx = -1
                while (tx <= 1 && m > 2) {
                    var j = 0
                    while (j < n && m > 2) {
                        if (!(j == i && tx == 0 && ty == 0)) {
                            val ou = su[j] + tx.toDouble() * tileU
                            val ov = sv[j] + ty.toDouble() * tileV
                            m = clip(cu, cv, nu, nv, m, (su[i] + ou) * 0.5, (sv[i] + ov) * 0.5, ou - su[i], ov - sv[i])
                        }
                        j++
                    }
                    tx++
                }
                ty++
            }
            if (m < 3) {
                continue
            }
            polyU[i] = cu.copyOf(m)
            polyV[i] = cv.copyOf(m)
        }
        val color = IntArray(n) { -1 }
        val b = Builder()
        for (i in 0 until n) {
            val pu = polyU[i] ?: continue
            val pv = polyV[i]!!
            var used = 0
            for (j in 0 until i) {
                val qu = polyU[j]
                if (qu == null || color[j] < 0 || !touches(pu, pv, qu, polyV[j]!!, tileU, tileV)) {
                    continue
                }
                used = used or (1 shl color[j])
            }
            val start = r.nextInt(4)
            var pick = start
            for (k in 0 until 4) {
                val c = (start + k) % 4
                if ((used and (1 shl c)) == 0) {
                    pick = c
                    break
                }
            }
            color[i] = pick
            b.cell(pu, pv, pick, false)
        }
        return b.build(false)
    }

    private fun touches(au: DoubleArray, av: DoubleArray, bu: DoubleArray, bv: DoubleArray, tileU: Double, tileV: Double): Boolean {
        for (ty in -1..1) {
            for (tx in -1..1) {
                var shared = 0
                var a = 0
                while (a < au.size && shared < 2) {
                    for (c in bu.indices) {
                        val du = au[a] - (bu[c] + tx.toDouble() * tileU)
                        val dv = av[a] - (bv[c] + ty.toDouble() * tileV)
                        if (du * du + dv * dv < 1.0E-10) {
                            shared++
                            break
                        }
                    }
                    a++
                }
                if (shared >= 2) {
                    return true
                }
            }
        }
        return false
    }

    private fun inside(pu: DoubleArray, pv: DoubleArray, u: Double, v: Double): Boolean {
        var result = false
        var j = pu.size - 1
        for (i in pu.indices) {
            if ((pv[i] > v) != (pv[j] > v) && u < (pu[j] - pu[i]) * (v - pv[i]) / (pv[j] - pv[i]) + pu[i]) {
                result = !result
            }
            j = i
        }
        return result
    }

    @JvmStatic
    fun glass(p: Pane, u: DoubleArray, v: DoubleArray, n: Int, cu: Double, cv: Double, mid: Int, edge: Int) {
        val tex = texture()
        val cx = p.x(cu, cv)
        val cy = p.y(cu, cv)
        val cz = p.z(cu, cv)
        for (k in 0 until n) {
            val k2 = (k + 1) % n
            Vfx.quadUV(
                tex,
                cx, cy, cz, cu * 1.6, cv * 1.6, mid,
                p.x(u[k], v[k]), p.y(u[k], v[k]), p.z(u[k], v[k]), u[k] * 1.6, v[k] * 1.6, edge,
                p.x(u[k2], v[k2]), p.y(u[k2], v[k2]), p.z(u[k2], v[k2]), u[k2] * 1.6, v[k2] * 1.6, edge,
                p.x(u[k2], v[k2]), p.y(u[k2], v[k2]), p.z(u[k2], v[k2]), u[k2] * 1.6, v[k2] * 1.6, edge,
            )
        }
    }

    private fun flat(p: Pane, col: Int, u0: Double, v0: Double, u1: Double, v1: Double, u2: Double, v2: Double, u3: Double, v3: Double) {
        Vfx.quadUV(
            Textures.WHITE,
            p.x(u0, v0), p.y(u0, v0), p.z(u0, v0), 0.5, 0.5, col,
            p.x(u1, v1), p.y(u1, v1), p.z(u1, v1), 0.5, 0.5, col,
            p.x(u2, v2), p.y(u2, v2), p.z(u2, v2), 0.5, 0.5, col,
            p.x(u3, v3), p.y(u3, v3), p.z(u3, v3), 0.5, 0.5, col,
        )
    }

    @JvmStatic
    fun lead(p: Pane, u: DoubleArray, v: DoubleArray, n: Int, width: Double, col: Int) {
        val hw = width * 0.5
        for (k in 0 until n) {
            val k2 = (k + 1) % n
            var eu = u[k2] - u[k]
            var ev = v[k2] - v[k]
            val el = sqrt(eu * eu + ev * ev)
            if (el < 1.0E-6) {
                continue
            }
            eu /= el
            ev /= el
            val pu = -ev * hw
            val pv = eu * hw
            val u0 = u[k] - eu * hw
            val v0 = v[k] - ev * hw
            val u1 = u[k2] + eu * hw
            val v1 = v[k2] + ev * hw
            flat(p, col, u0 - pu, v0 - pv, u1 - pu, v1 - pv, u1 + pu, v1 + pv, u0 + pu, v0 + pv)
        }
    }

    @JvmStatic
    fun ringLead(p: Pane, r0: Double, r1: Double, col: Int) {
        if ((col ushr 24) == 0) {
            return
        }
        for (i in 0 until RING_SEGS) {
            val c0 = RING_COS[i]
            val s0 = RING_SIN[i]
            val c1 = RING_COS[i + 1]
            val s1 = RING_SIN[i + 1]
            flat(p, col, c0 * r0, s0 * r0, c1 * r0, s1 * r0, c1 * r1, s1 * r1, c0 * r1, s0 * r1)
        }
    }

    @JvmStatic
    fun shard(c: Cells, i: Int, spin: Double, scale: Double, cu: Double, cv: Double, outU: DoubleArray, outV: DoubleArray): Int {
        val from = c.start[i]
        val n = min(c.count[i], outU.size)
        val cs = cos(spin)
        val ss = sin(spin)
        for (k in 0 until n) {
            val ru = c.u[from + k] - c.cu[i]
            val rv = c.v[from + k] - c.cv[i]
            outU[k] = cu + (ru * cs - rv * ss) * scale
            outV[k] = cv + (ru * ss + rv * cs) * scale
        }
        return n
    }

    @JvmStatic
    fun shaft(cam: Camera, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, w0: Double, w1: Double, col: Int) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0
        val vx = cam.posX - (x0 + x1) * 0.5
        val vy = cam.posY - (y0 + y1) * 0.5
        val vz = cam.posZ - (z0 + z1) * 0.5
        var qx = dy * vz - dz * vy
        var qy = dz * vx - dx * vz
        var qz = dx * vy - dy * vx
        val ql = sqrt(qx * qx + qy * qy + qz * qz)
        if (ql < 1.0E-9) {
            return
        }
        qx /= ql
        qy /= ql
        qz /= ql
        val a = w0 * 0.5
        val b = w1 * 0.5
        Vfx.quadUV(
            Textures.RAY,
            x0 - qx * a, y0 - qy * a, z0 - qz * a, 0.0, 0.0, col,
            x0 + qx * a, y0 + qy * a, z0 + qz * a, 1.0, 0.0, col,
            x1 + qx * b, y1 + qy * b, z1 + qz * b, 1.0, 1.0, col,
            x1 - qx * b, y1 - qy * b, z1 - qz * b, 0.0, 1.0, col,
        )
    }

    @JvmStatic
    fun patch(x: Double, y: Double, z: Double, size: Float, col: Int) {
        val h = size.toDouble() * 0.5
        Vfx.quadUV(
            Textures.GLOW,
            x - h, y, z - h, 0.0, 0.0, col,
            x + h, y, z - h, 1.0, 0.0, col,
            x + h, y, z + h, 1.0, 1.0, col,
            x - h, y, z + h, 0.0, 1.0, col,
        )
    }

    @JvmStatic
    fun texture(): Int = GLASS.texture()

    private fun paintTexture(): Array<KitTextures.Image> {
        val size = 256
        val g = FloatArray(size * size)
        val r = Random(399957L)
        for (oct in 0 until 2) {
            val cells = if (oct == 0) 8 else 24
            val amp = if (oct == 0) 0.6f else 0.4f
            val grid = FloatArray(cells * cells) { r.nextFloat() }
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val fx = (x * cells).toFloat() / size.toFloat()
                    val fy = (y * cells).toFloat() / size.toFloat()
                    val x0 = fx.toInt()
                    val y0 = fy.toInt()
                    var tx = fx - x0.toFloat()
                    var ty = fy - y0.toFloat()
                    tx = tx * tx * (3f - 2f * tx)
                    ty = ty * ty * (3f - 2f * ty)
                    val x1 = (x0 + 1) % cells
                    val y1 = (y0 + 1) % cells
                    val a = grid[y0 * cells + x0]
                    val b = grid[y0 * cells + x1]
                    val cc = grid[y1 * cells + x0]
                    val d = grid[y1 * cells + x1]
                    val n = y * size + x
                    g[n] = g[n] + amp * ((a + (b - a) * tx) * (1f - ty) + (cc + (d - cc) * tx) * ty)
                }
            }
        }
        for (k in 0 until 120) {
            val bx = r.nextInt(size)
            val by = r.nextInt(size)
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val n = (by + dy + size) % size * size + (bx + dx + size) % size
                    g[n] = g[n] + if (dx == 0 && dy == 0) 0.5f else 0.2f
                }
            }
        }
        val px = IntArray(size * size)
        for (i in px.indices) {
            val v = Math.round((0.74f + 0.26f * min(1f, g[i])) * 255f)
            px[i] = OPAQUE or (v shl 16) or (v shl 8) or v
        }
        return arrayOf(KitTextures.Image.argb(px, size, size, true, true))
    }

    enum class GlassColors(private val displayName: String, private val description: String) : Displayable {
        CATHEDRAL("Cathedral", "Ruby, sapphire, emerald and gold"),
        TINTED("Tinted", "The three glass colors");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    class Cells {
        lateinit var u: DoubleArray
        lateinit var v: DoubleArray
        lateinit var cu: DoubleArray
        lateinit var cv: DoubleArray
        lateinit var rad: DoubleArray
        lateinit var start: IntArray
        lateinit var count: IntArray
        lateinit var color: IntArray
        lateinit var turns: BooleanArray
        lateinit var shaftCells: IntArray

        @JvmField
        var n = 0

        @JvmField
        var stone = false
    }

    class Builder {
        private val us = ArrayList<DoubleArray>()
        private val vs = ArrayList<DoubleArray>()
        private val colors = ArrayList<Int>()
        private val turns = ArrayList<Boolean>()

        fun cell(u: DoubleArray, v: DoubleArray, color: Int, turn: Boolean) {
            us.add(u)
            vs.add(v)
            colors.add(color)
            turns.add(turn)
        }

        fun build(stone: Boolean): Cells {
            val c = Cells()
            c.n = us.size
            val total = us.sumOf { it.size }
            c.u = DoubleArray(total)
            c.v = DoubleArray(total)
            c.start = IntArray(c.n)
            c.count = IntArray(c.n)
            c.cu = DoubleArray(c.n)
            c.cv = DoubleArray(c.n)
            c.rad = DoubleArray(c.n)
            c.color = IntArray(c.n)
            c.turns = BooleanArray(c.n)
            var at = 0
            for (i in 0 until c.n) {
                val u = us[i]
                val v = vs[i]
                c.start[i] = at
                c.count[i] = u.size
                var su = 0.0
                var sv = 0.0
                for (k in u.indices) {
                    c.u[at + k] = u[k]
                    c.v[at + k] = v[k]
                    su += u[k]
                    sv += v[k]
                }
                c.cu[i] = su / u.size.toDouble()
                c.cv[i] = sv / u.size.toDouble()
                c.rad[i] = sqrt(c.cu[i] * c.cu[i] + c.cv[i] * c.cv[i])
                c.color[i] = colors[i]
                c.turns[i] = turns[i]
                at += u.size
            }
            c.stone = stone
            c.shaftCells = IntArray(SHAFTS)
            for (k in 0 until SHAFTS) {
                val want = Math.toRadians(-25.0 + 230.0 * k.toDouble() / 5.0)
                var best = 0
                var bestD = Double.MAX_VALUE
                for (i in 0 until c.n) {
                    if (c.rad[i] < BAND_OUT) {
                        continue
                    }
                    val angle = atan2(c.cv[i], c.cu[i])
                    val d = abs(atan2(sin(angle - want), cos(angle - want)))
                    if (d < bestD) {
                        bestD = d
                        best = i
                    }
                }
                c.shaftCells[k] = best
            }
            return c
        }
    }

    class Pane {
        @JvmField
        var ox = 0.0

        @JvmField
        var oy = 0.0

        @JvmField
        var oz = 0.0

        @JvmField
        var rx = 0.0

        @JvmField
        var ry = 0.0

        @JvmField
        var rz = 0.0

        @JvmField
        var ux = 0.0

        @JvmField
        var uy = 0.0

        @JvmField
        var uz = 0.0

        @JvmField
        var nx = 0.0

        @JvmField
        var ny = 0.0

        @JvmField
        var nz = 0.0

        @JvmField
        var scale = 1.0

        @JvmField
        var offX = 0.0

        @JvmField
        var offY = 0.0

        @JvmField
        var offZ = 0.0

        private var ground: Terrain.HeightField? = null
        private var viewX = 0.0
        private var viewY = 0.0
        private var viewZ = 0.0
        private var lift = 0.0

        fun onGround(ground: Terrain.HeightField?, viewX: Double, viewY: Double, viewZ: Double, lift: Double) {
            this.ground = ground
            this.viewX = viewX
            this.viewY = viewY
            this.viewZ = viewZ
            this.lift = lift
        }

        fun x(u: Double, v: Double): Double = ox + rx * u * scale + ux * v * scale + offX

        fun y(u: Double, v: Double): Double {
            val field = ground
            if (field != null) {
                val h = field.at(x(u, v) + viewX, z(u, v) + viewZ)
                return (if (h.isNaN()) oy + viewY else h) - viewY + lift + offY
            }
            return oy + ry * u * scale + uy * v * scale + offY
        }

        fun z(u: Double, v: Double): Double = oz + rz * u * scale + uz * v * scale + offZ
    }
}
