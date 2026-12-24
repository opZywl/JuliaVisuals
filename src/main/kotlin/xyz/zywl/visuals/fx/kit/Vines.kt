/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.material.MeshBatch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class Vines(capacity: Int) {
    @JvmField
    val px = DoubleArray(capacity)

    @JvmField
    val py = DoubleArray(capacity)

    @JvmField
    val pz = DoubleArray(capacity)

    @JvmField
    val tx = DoubleArray(capacity)

    @JvmField
    val ty = DoubleArray(capacity)

    @JvmField
    val tz = DoubleArray(capacity)

    @JvmField
    val nx = DoubleArray(capacity)

    @JvmField
    val ny = DoubleArray(capacity)

    @JvmField
    val nz = DoubleArray(capacity)

    @JvmField
    val bx = DoubleArray(capacity)

    @JvmField
    val by = DoubleArray(capacity)

    @JvmField
    val bz = DoubleArray(capacity)

    @JvmField
    val rad = DoubleArray(capacity)

    @JvmField
    val col = IntArray(capacity)

    @JvmField
    val keep = FloatArray(capacity) { 1f }

    private val rowCos = DoubleArray(3)
    private val rowSin = DoubleArray(3)

    private fun storeFrame(p: Int, dx: Double, dy: Double, dz: Double, ex: Double, ey: Double, ez: Double) {
        tx[p] = dx
        ty[p] = dy
        tz[p] = dz
        nx[p] = ex
        ny[p] = ey
        nz[p] = ez
        bx[p] = dy * ez - dz * ey
        by[p] = dz * ex - dx * ez
        bz[p] = dx * ey - dy * ex
    }

    fun frames(at: Int, n: Int, closed: Boolean, refX: Double, refZ: Double) {
        for (j in 0 until n) {
            val a = at + if (j > 0) j - 1 else if (closed) n - 1 else 0
            val b = at + if (j < n - 1) j + 1 else if (closed) 0 else n - 1
            val p = at + j
            var dx = px[b] - px[a]
            var dy = py[b] - py[a]
            var dz = pz[b] - pz[a]
            var l = sqrt(dx * dx + dy * dy + dz * dz)
            if (l < 1.0E-9) {
                dx = 0.0
                dy = 1.0
                dz = 0.0
                l = 1.0
            }
            dx /= l
            dy /= l
            dz /= l
            var ox = px[p] - refX
            var oz = pz[p] - refZ
            var ol = sqrt(ox * ox + oz * oz)
            if (ol < 1.0E-6) {
                ox = 1.0
                oz = 0.0
                ol = 1.0
            }
            ox /= ol
            oz /= ol
            val d2 = ox * dx + oz * dz
            var ex = ox - dx * d2
            var ey = -dy * d2
            var ez = oz - dz * d2
            var el = sqrt(ex * ex + ey * ey + ez * ez)
            if (el < 1.0E-6) {
                ex = 0.0
                ey = 1.0
                ez = 0.0
                el = 1.0
            }
            storeFrame(p, dx, dy, dz, ex / el, ey / el, ez / el)
        }
    }

    fun groundFrames(at: Int, n: Int) {
        for (j in 0 until n) {
            val a = at + if (j > 0) j - 1 else 0
            val b = at + if (j < n - 1) j + 1 else n - 1
            val p = at + j
            var dx = px[b] - px[a]
            var dy = py[b] - py[a]
            var dz = pz[b] - pz[a]
            var l = sqrt(dx * dx + dy * dy + dz * dz)
            if (l < 1.0E-9) {
                dx = 1.0
                dy = 0.0
                dz = 0.0
                l = 1.0
            }
            dx /= l
            dy /= l
            dz /= l
            var ex = -dx * dy
            var ey = 1.0 - dy * dy
            var ez = -dz * dy
            var el = sqrt(ex * ex + ey * ey + ez * ez)
            if (el < 1.0E-6) {
                ex = 1.0
                ey = 0.0
                ez = 0.0
                el = 1.0
            }
            storeFrame(p, dx, dy, dz, ex / el, ey / el, ez / el)
        }
    }

    fun followGround(at: Int, n: Int, ground: Surface, ox: Double, oy: Double, oz: Double, lift: Double): Int {
        for (j in 0 until n) {
            val i = at + j
            val gy = ground.at(px[i] + ox, py[i] + oy, pz[i] + oz)
            if (gy.isNaN()) {
                return j
            }
            py[i] = gy - oy + rad[i] + lift
        }
        return n
    }

    @JvmOverloads
    fun tube(at: Int, n: Int, closed: Boolean, cam: Camera, alpha: Float, coarse: Boolean = false) {
        val sides = if (coarse) COARSE_SIDES else SIDES
        val cs = if (coarse) COARSE_COS else SIDE_COS
        val sn = if (coarse) COARSE_SIN else SIDE_SIN
        val mc = if (coarse) COARSE_MID_COS else MID_COS
        val ms = if (coarse) COARSE_MID_SIN else MID_SIN
        val midLength = if (coarse) COARSE_MID_LENGTH else MID_LENGTH
        val base = MeshBatch.stage(n * sides)
        for (j in 0 until n) {
            val p = at + j
            val r = rad[p]
            val cc = col[p]
            val a = alpha * ((cc ushr 24).toFloat() / 255f) * keep[p]
            val vc = (Math.round(255f * Easing.clamp01(a)) shl 24) or (cc and 0xFFFFFF)
            val o = base + j * sides
            for (k in 0 until sides) {
                val dx = nx[p] * cs[k] + bx[p] * sn[k]
                val dy = ny[p] * cs[k] + by[p] * sn[k]
                val dz = nz[p] * cs[k] + bz[p] * sn[k]
                MeshBatch.vertex(o + k, px[p] + dx * r, py[p] + dy * r, pz[p] + dz * r, dx, dy, dz, vc, 0f)
            }
        }
        val sections = if (closed) n else n - 1
        for (j in 0 until sections) {
            val p = at + j
            val j2 = if (j + 1 < n) j + 1 else 0
            val vx = cam.posX - px[p]
            val vy = cam.posY - py[p]
            val vz = cam.posZ - pz[p]
            val far = FAR_SIDE * midLength * sqrt(vx * vx + vy * vy + vz * vz)
            val vn = vx * nx[p] + vy * ny[p] + vz * nz[p]
            val vb = vx * bx[p] + vy * by[p] + vz * bz[p]
            val o = base + j * sides
            val o2 = base + j2 * sides
            for (k in 0 until sides) {
                if (vn * mc[k] + vb * ms[k] < far) {
                    continue
                }
                val k2 = (k + 1) % sides
                MeshBatch.quad(o + k, o + k2, o2 + k2, o2 + k)
            }
        }
    }

    fun thorn(at: Int, n: Int, f: Double, around: Double, len: Double, tipColor: Int, wither: Double, alpha: Float) {
        val j = max(0, min(n - 2, f.toInt()))
        val p = at + j
        val q = at + j + 1
        val w = f - j.toDouble()
        val r = rad[p] + (rad[q] - rad[p]) * w
        if (r <= 1.0E-4) {
            return
        }
        val ox = px[p] + (px[q] - px[p]) * w
        val oy = py[p] + (py[q] - py[p]) * w
        val oz = pz[p] + (pz[q] - pz[p]) * w
        val ca = cos(around)
        val sa = sin(around)
        val dx = nx[p] * ca + bx[p] * sa
        val dy = ny[p] * ca + by[p] * sa
        val dz = nz[p] * ca + bz[p] * sa
        var ax = dx * 0.85 - tx[p] * 0.5
        var ay = dy * 0.85 - ty[p] * 0.5
        var az = dz * 0.85 - tz[p] * 0.5
        val al = sqrt(ax * ax + ay * ay + az * az)
        ax /= al
        ay /= al
        az /= al
        val br = r * 0.62
        var ux = ay * tz[p] - az * ty[p]
        var uy = az * tx[p] - ax * tz[p]
        var uz = ax * ty[p] - ay * tx[p]
        val ul = sqrt(ux * ux + uy * uy + uz * uz)
        if (ul < 1.0E-6) {
            return
        }
        ux /= ul
        uy /= ul
        uz /= ul
        val vx = ay * uz - az * uy
        val vy = az * ux - ax * uz
        val vz = ax * uy - ay * ux
        val bxp = ox + dx * r * 0.7
        val byp = oy + dy * r * 0.7
        val bzp = oz + dz * r * 0.7
        val a = alpha * (keep[p] + (keep[q] - keep[p]) * w.toFloat())
        val barkColor = col[p]
        val baseC = (Math.round(255f * Easing.clamp01(a * ((barkColor ushr 24).toFloat() / 255f))) shl 24) or (barkColor and 0xFFFFFF)
        val tipC = (baseC and OPAQUE) or (ColorUtil.lerp(tipColor, WITHERED, (0.5 * wither).toFloat()) and 0xFFFFFF)
        val base = MeshBatch.stage(4)
        for (e in 0 until 3) {
            val cx = ux * THORN_COS[e] + vx * THORN_SIN[e]
            val cy = uy * THORN_COS[e] + vy * THORN_SIN[e]
            val cz = uz * THORN_COS[e] + vz * THORN_SIN[e]
            MeshBatch.vertex(base + e, bxp + cx * br, byp + cy * br, bzp + cz * br, cx * 0.9 + ax * 0.44, cy * 0.9 + ay * 0.44, cz * 0.9 + az * 0.44, baseC, 0f)
        }
        MeshBatch.vertex(base + 3, bxp + ax * len, byp + ay * len, bzp + az * len, ax, ay, az, tipC, 0f)
        MeshBatch.tri(base, base + 1, base + 3)
        MeshBatch.tri(base + 1, base + 2, base + 3)
        MeshBatch.tri(base + 2, base, base + 3)
    }

    fun rose(r: Int, ox: Double, oy: Double, oz: Double, ax: Double, ay: Double, az: Double, size: Double, open: Double, roseColor: Int, alpha: Float) {
        var e1x = -az
        var e1y = 0.0
        var e1z = ax
        var l1 = sqrt(e1x * e1x + e1y * e1y + e1z * e1z)
        if (l1 < 1.0E-6) {
            e1x = 1.0
            e1y = 0.0
            e1z = 0.0
            l1 = 1.0
        }
        e1x /= l1
        e1y /= l1
        e1z /= l1
        val e2x = ay * e1z - az * e1y
        val e2y = az * e1x - ax * e1z
        val e2z = ax * e1y - ay * e1x
        val solid = roseColor or OPAQUE
        val deep = ColorUtil.lerp(OPAQUE, solid, 0.62f)
        for (layer in 0 until 3) {
            val petalsHere = LAYER_PETALS[layer]
            val curl = when (layer) {
                2 -> 0.35 * open
                1 -> 0.15 * open
                else -> 0.0
            }
            petalShape(LAYER_CLOSED[layer].toDouble() + (LAYER_OPEN[layer] - LAYER_CLOSED[layer]).toDouble() * open, curl)
            val len = size * LAYER_LENGTH[layer].toDouble()
            val inner = ColorUtil.lerp(deep, solid, 0.35f + 0.3f * layer.toFloat())
            val phi = layer.toDouble() * 0.6 + r.toDouble() * 0.9
            val cf = cos(phi)
            val sf = sin(phi)
            val ring = size * LAYER_RING[layer].toDouble()
            val lift = size * LAYER_LIFT[layer].toDouble()
            for (i in 0 until petalsHere) {
                val cp = cf * PETAL_COS[layer][i] - sf * PETAL_SIN[layer][i]
                val sp = sf * PETAL_COS[layer][i] + cf * PETAL_SIN[layer][i]
                val ex = e1x * cp + e2x * sp
                val ey = e1y * cp + e2y * sp
                val ez = e1z * cp + e2z * sp
                petal(ox + ex * ring + ax * lift, oy + ey * ring + ay * lift, oz + ez * ring + az * lift, ax, ay, az, ex, ey, ez, len, LAYER_WIDTH[layer].toDouble(), inner, solid, alpha)
            }
        }
    }

    fun petalShape(beta: Double, curl: Double) {
        for (k in 0 until 3) {
            val b = beta + when (k) {
                2 -> curl
                1 -> curl * 0.3
                else -> 0.0
            }
            rowCos[k] = cos(b)
            rowSin[k] = sin(b)
        }
    }

    fun petal(bx0: Double, by0: Double, bz0: Double, ax: Double, ay: Double, az: Double, ex: Double, ey: Double, ez: Double, len: Double, width: Double, baseColor: Int, tipColor: Int, alpha: Float) {
        val wx = ay * ez - az * ey
        val wy = az * ex - ax * ez
        val wz = ax * ey - ay * ex
        val base = MeshBatch.stage(9)
        var qx = bx0
        var qy = by0
        var qz = bz0
        val a8 = Math.round(255f * Easing.clamp01(alpha)) shl 24
        for (k in 0 until 3) {
            val cb = rowCos[k]
            val sb = rowSin[k]
            val dx = ax * cb + ex * sb
            val dy = ay * cb + ey * sb
            val dz = az * cb + ez * sb
            val inx = ax * sb - ex * cb
            val iny = ay * sb - ey * cb
            val inz = az * sb - ez * cb
            if (k > 0) {
                val step = len * (ROW_AT[k] - ROW_AT[k - 1])
                qx += dx * step
                qy += dy * step
                qz += dz * step
            }
            val hw = len * width * ROW_HALF[k]
            val cup = len * ROW_CUP[k]
            val cc = a8 or (ColorUtil.lerp(baseColor, tipColor, ROW_AT[k].toFloat()) and 0xFFFFFF)
            val o = base + k * 3
            vertexN(o, qx - wx * hw + inx * cup, qy - wy * hw + iny * cup, qz - wz * hw + inz * cup, inx + wx * 0.6, iny + wy * 0.6, inz + wz * 0.6, cc)
            vertexN(o + 1, qx, qy, qz, inx, iny, inz, cc)
            vertexN(o + 2, qx + wx * hw + inx * cup, qy + wy * hw + iny * cup, qz + wz * hw + inz * cup, inx - wx * 0.6, iny - wy * 0.6, inz - wz * 0.6, cc)
        }
        for (k in 0 until 2) {
            val o = base + k * 3
            val o2 = o + 3
            MeshBatch.quad(o, o + 1, o2 + 1, o2)
            MeshBatch.quad(o + 1, o + 2, o2 + 2, o2 + 1)
        }
    }

    fun tumblingPetal(x: Double, y: Double, z: Double, spin: Double, tumble: Double, size: Double, color: Int, alpha: Float) {
        if (alpha <= 0.01f) {
            return
        }
        val ex = cos(spin)
        val ez = sin(spin)
        val deep = ColorUtil.lerp(OPAQUE, color, 0.7f)
        val ct = cos(tumble)
        val st = sin(tumble)
        petalShape(1.2, 0.25)
        petal(x, y, z, -ez * st, ct, ex * st, ex, 0.0, ez, size, 0.9, deep, color, alpha)
    }

    companion object {
        const val SIDES = 8
        const val COARSE_SIDES = 5
        const val WITHERED = 0xFF0E0C0A.toInt()
        private const val OPAQUE = 0xFF000000.toInt()
        private const val TWO_PI = PI * 2
        private const val FAR_SIDE = -0.37
        private const val MID_LENGTH = 1.85
        private val COARSE_MID_LENGTH = 2.0 * cos(TWO_PI / 10.0)
        private val SIDE_COS = DoubleArray(SIDES) { k -> cos(k.toDouble() * TWO_PI / SIDES.toDouble()) }
        private val SIDE_SIN = DoubleArray(SIDES) { k -> sin(k.toDouble() * TWO_PI / SIDES.toDouble()) }
        private val MID_COS = DoubleArray(SIDES) { k -> SIDE_COS[k] + SIDE_COS[(k + 1) % SIDES] }
        private val MID_SIN = DoubleArray(SIDES) { k -> SIDE_SIN[k] + SIDE_SIN[(k + 1) % SIDES] }
        private val COARSE_COS = DoubleArray(COARSE_SIDES) { k -> cos(k.toDouble() * TWO_PI / COARSE_SIDES.toDouble()) }
        private val COARSE_SIN = DoubleArray(COARSE_SIDES) { k -> sin(k.toDouble() * TWO_PI / COARSE_SIDES.toDouble()) }
        private val COARSE_MID_COS = DoubleArray(COARSE_SIDES) { k -> COARSE_COS[k] + COARSE_COS[(k + 1) % COARSE_SIDES] }
        private val COARSE_MID_SIN = DoubleArray(COARSE_SIDES) { k -> COARSE_SIN[k] + COARSE_SIN[(k + 1) % COARSE_SIDES] }
        private val THORN_COS = doubleArrayOf(1.0, -0.5, -0.5)
        private val THORN_SIN = doubleArrayOf(0.0, sqrt(0.75), -sqrt(0.75))
        private val LAYER_PETALS = intArrayOf(3, 5, 5)
        private val LAYER_CLOSED = floatArrayOf(0.1f, 0.25f, 0.42f)
        private val LAYER_OPEN = floatArrayOf(0.5f, 0.98f, 1.38f)
        private val LAYER_LENGTH = floatArrayOf(0.72f, 0.92f, 1.05f)
        private val LAYER_WIDTH = floatArrayOf(0.7f, 0.82f, 0.95f)
        private val LAYER_RING = floatArrayOf(0.06f, 0.2f, 0.34f)
        private val LAYER_LIFT = floatArrayOf(0.26f, 0.13f, 0f)
        private val ROW_AT = doubleArrayOf(0.0, 0.55, 1.0)
        private val ROW_HALF = doubleArrayOf(0.16, 0.5, 0.34)
        private val ROW_CUP = doubleArrayOf(0.0, 0.14, 0.09)
        private val PETAL_COS = Array(3) { layer -> DoubleArray(LAYER_PETALS[layer]) { i -> cos(TWO_PI * i.toDouble() / LAYER_PETALS[layer].toDouble()) } }
        private val PETAL_SIN = Array(3) { layer -> DoubleArray(LAYER_PETALS[layer]) { i -> sin(TWO_PI * i.toDouble() / LAYER_PETALS[layer].toDouble()) } }

        private fun vertexN(i: Int, x: Double, y: Double, z: Double, nx: Double, ny: Double, nz: Double, color: Int) {
            var l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l < 1.0E-9) {
                l = 1.0
            }
            MeshBatch.vertex(i, x, y, z, nx / l, ny / l, nz / l, color, 0f)
        }
    }
}
