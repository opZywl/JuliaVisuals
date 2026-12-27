/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.look.KeepVisible
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.material.MeshBatch

object Liquid {
    const val MESHED_PER_FRAME = 6
    private const val MAX_POINTS = 120000L
    private const val MAX_TRIES = 8
    private const val GROW = 1.4
    private const val BUDGET_NANOS = 12000000L
    private const val EDGE_SLOTS = 16384
    private const val EDGE_HASH = 0x9E3779B1.toInt()
    private const val SEGS = 10
    private const val RINGS = 6
    private const val SPHERE_VERTICES = (RINGS + 1) * (SEGS + 1)
    private const val SPHERE_TRIANGLES = RINGS * SEGS * 2

    private val EDGE_A = IntArray(12)
    private val EDGE_B = IntArray(12)

    init {
        var e = 0
        for (d in 0 until 3) {
            for (c in 0 until 8) {
                if (((c shr d) and 1) != 0) continue
                EDGE_A[e] = c
                EDGE_B[e] = c or (1 shl d)
                e++
            }
        }
    }

    private val CASES: Array<IntArray> = cases()

    private var grid = FloatArray(0)
    private var stamp = IntArray(0)
    private var cellStamp = IntArray(0)
    private var stampNow = 0
    private val CORNER = FloatArray(8)
    private val CORNER_OFFSET = IntArray(8)
    private val GRAD = DoubleArray(3)
    private val EDGE_KEY = IntArray(EDGE_SLOTS)
    private val EDGE_VERTEX = IntArray(EDGE_SLOTS)
    private val EDGE_STAMP = IntArray(EDGE_SLOTS)
    private val KEPT_INDEX = IntArray(MeshBatch.MAX_STAGED)
    private var edgesUsed = 0

    private var budgetFrame = Long.MIN_VALUE
    private var budgetNanos = 0L
    private var grantedNow = 0
    private var grantUpTo = Double.MAX_VALUE
    private val ASKED = DoubleArray(256)
    private var askedCount = 0
    private var meshedNow = 0
    private var reusedNow = 0
    private var spheresNow = 0
    private var meshedLast = 0
    private var reusedLast = 0
    private var spheresLast = 0

    private fun edgeOf(a: Int, b: Int): Int {
        for (e in 0 until 12) {
            if (EDGE_A[e] == a && EDGE_B[e] == b || EDGE_A[e] == b && EDGE_B[e] == a) return e
        }
        error("no edge $a-$b")
    }

    private fun cases(): Array<IntArray> {
        val faceCorners = Array(6) { f ->
            val d = f / 2
            val c0 = (f % 2) shl d
            val u = 1 shl ((d + 1) % 3)
            val v = 1 shl ((d + 2) % 3)
            intArrayOf(c0, c0 or u, c0 or u or v, c0 or v)
        }
        val faceEdges = Array(6) { f ->
            val c = faceCorners[f]
            IntArray(4) { i -> edgeOf(c[i], c[(i + 1) % 4]) }
        }
        return Array(256) { triangulate(it, faceCorners, faceEdges) }
    }

    private fun triangulate(mask: Int, faceCorners: Array<IntArray>, faceEdges: Array<IntArray>): IntArray {
        val link1 = IntArray(12) { -1 }
        val link2 = IntArray(12) { -1 }
        for (f in 0 until 6) {
            val corners = faceCorners[f]
            val edges = faceEdges[f]
            val inside = BooleanArray(4) { ((mask shr corners[it]) and 1) != 0 }
            var crossed = 0
            var first = -1
            var second = -1
            for (i in 0 until 4) {
                if (inside[i] == inside[(i + 1) % 4]) continue
                crossed++
                if (first < 0) first = edges[i] else second = edges[i]
            }
            if (crossed == 2) {
                join(link1, link2, first, second)
            } else if (crossed == 4) {
                if (inside[0]) {
                    join(link1, link2, edges[3], edges[0])
                    join(link1, link2, edges[1], edges[2])
                } else {
                    join(link1, link2, edges[0], edges[1])
                    join(link1, link2, edges[2], edges[3])
                }
            }
        }
        val tris = IntArray(36)
        var count = 0
        val used = BooleanArray(12)
        val loop = IntArray(12)
        for (s in 0 until 12) {
            if (link1[s] < 0 || used[s]) continue
            var len = 0
            var prev = -1
            var cur = s
            do {
                loop[len++] = cur
                used[cur] = true
                val next = if (link1[cur] != prev) link1[cur] else link2[cur]
                prev = cur
                cur = next
            } while (cur != s && cur >= 0 && len < 12)
            for (i in 1 until len - 1) {
                tris[count++] = loop[0]
                tris[count++] = loop[i]
                tris[count++] = loop[i + 1]
            }
        }
        return tris.copyOf(count)
    }

    private fun join(link1: IntArray, link2: IntArray, a: Int, b: Int) {
        if (link1[a] < 0) link1[a] = b else link2[a] = b
        if (link1[b] < 0) link1[b] = a else link2[b] = a
    }

    private fun frame() {
        val f = FxFrame.currentFrame()
        val now = System.nanoTime()
        if (f == budgetFrame && now - budgetNanos < BUDGET_NANOS) return
        budgetFrame = f
        budgetNanos = now
        grantUpTo = if (askedCount > MESHED_PER_FRAME) {
            ASKED.sort(0, askedCount)
            ASKED[MESHED_PER_FRAME - 1]
        } else {
            Double.MAX_VALUE
        }
        askedCount = 0
        grantedNow = 0
        meshedLast = meshedNow
        reusedLast = reusedNow
        spheresLast = spheresNow
        spheresNow = 0
        reusedNow = 0
        meshedNow = 0
    }

    private fun grant(distSq: Double): Boolean {
        frame()
        if (askedCount < ASKED.size) ASKED[askedCount++] = distSq
        if (grantedNow >= MESHED_PER_FRAME || distSq > grantUpTo) return false
        grantedNow++
        return true
    }

    @JvmStatic
    fun stateForTest(): String {
        var tris = 0
        var most = 0
        for (t in CASES) {
            tris += t.size / 3
            most = max(most, t.size / 3)
        }
        return String.format(
            Locale.ROOT,
            "table %d triangles over 256 cases (at most %d a cell); last frame %d meshed, %d reusing their last mesh, %d as spheres (at most %d meshed)",
            tris, most, meshedLast, reusedLast, spheresLast, MESHED_PER_FRAME
        )
    }

    class Field(maxBalls: Int) {
        private val bx = DoubleArray(maxBalls)
        private val by = DoubleArray(maxBalls)
        private val bz = DoubleArray(maxBalls)
        private val br = DoubleArray(maxBalls)
        private val bw = DoubleArray(maxBalls)
        private val ax = DoubleArray(maxBalls)
        private val ay = DoubleArray(maxBalls)
        private val az = DoubleArray(maxBalls)
        private val sq = DoubleArray(maxBalls)
        private var ballCount = 0
        private var ringX = 0.0
        private var ringY = 0.0
        private var ringZ = 0.0
        private var ringRadius = 0.0
        private var ringReach = 0.0
        private var ringWeight = 0.0
        private var ripple = 0.0
        private var rippleCos = 0.0
        private var rippleSin = 0.0
        private var isoLevel = 0.0
        private var reachRatio = 2.0
        private var minX = Double.NaN
        private var minY = 0.0
        private var minZ = 0.0
        private var maxX = 0.0
        private var maxY = 0.0
        private var maxZ = 0.0
        private var h = 0.0
        private var ox = 0.0
        private var oy = 0.0
        private var oz = 0.0
        private var nx = 0
        private var ny = 0
        private var nz = 0
        private var kx = FloatArray(0)
        private var ky = FloatArray(0)
        private var kz = FloatArray(0)
        private var knx = FloatArray(0)
        private var kny = FloatArray(0)
        private var knz = FloatArray(0)
        private var kept = 0
        private var keptTris = IntArray(0)
        private var keptTriCount = 0
        private var hasKept = false
        private var anchorX = 0.0
        private var anchorY = 0.0
        private var anchorZ = 0.0

        @JvmField
        var lastMode = NOTHING

        @JvmField
        var lastVertices = 0

        @JvmField
        var lastTriangles = 0

        @JvmField
        var lastPoints = 0

        @JvmField
        var lastCell = 0.0

        @JvmField
        var cover = false

        @JvmField
        var plain = false

        fun begin(reachRatio: Double) {
            this.reachRatio = reachRatio
            val k = 1.0 - 1.0 / (reachRatio * reachRatio)
            isoLevel = k * k * k
            ballCount = 0
            ringWeight = 0.0
            minX = Double.NaN
        }

        fun forget() {
            hasKept = false
        }

        fun balls(): Int = ballCount

        fun level(): Double = isoLevel

        fun ball(x: Double, y: Double, z: Double, r: Double, weight: Double, sx: Double, sy: Double, sz: Double, squash: Double) {
            if (ballCount >= bx.size) return
            val b = ballCount++
            bx[b] = x
            by[b] = y
            bz[b] = z
            br[b] = r * reachRatio
            bw[b] = weight
            val l = sqrt(sx * sx + sy * sy + sz * sz)
            if (l < 1.0E-9) {
                ax[b] = 0.0
                ay[b] = 1.0
                az[b] = 0.0
            } else {
                ax[b] = sx / l
                ay[b] = sy / l
                az[b] = sz / l
            }
            sq[b] = squash * squash - 1.0
        }

        fun ring(x: Double, y: Double, z: Double, radius: Double, tube: Double, weight: Double, ripple: Double, rippleCos: Double, rippleSin: Double) {
            ringX = x
            ringY = y
            ringZ = z
            ringRadius = radius
            ringReach = tube * reachRatio
            ringWeight = weight
            this.ripple = ripple
            this.rippleCos = rippleCos
            this.rippleSin = rippleSin
        }

        fun bounds(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) {
            minX = x0
            minY = y0
            minZ = z0
            maxX = x1
            maxY = y1
            maxZ = z1
        }

        fun mesh(cell: Double, anchorX: Double, anchorY: Double, anchorZ: Double, distSq: Double, alpha: Float, tint: Int, keep: KeepVisible?) {
            if (ballCount == 0 && ringWeight <= 0.0) {
                lastMode = NOTHING
                return
            }
            this.anchorX = anchorX
            this.anchorY = anchorY
            this.anchorZ = anchorZ
            when {
                plain -> asSpheres(alpha, tint, keep)
                grant(distSq) -> {
                    march(cell, alpha, tint, keep)
                    meshedNow++
                    lastMode = MESHED
                }
                hasKept -> {
                    replay(alpha, tint, keep)
                    reusedNow++
                    lastMode = REUSED
                }
                else -> asSpheres(alpha, tint, keep)
            }
        }

        private fun asSpheres(alpha: Float, tint: Int, keep: KeepVisible?) {
            spheres(alpha, tint, keep)
            spheresNow++
            lastMode = SPHERES
        }

        private fun layout(cell: Double) {
            h = cell
            var x0 = Double.MAX_VALUE
            var y0 = Double.MAX_VALUE
            var z0 = Double.MAX_VALUE
            var x1 = -Double.MAX_VALUE
            var y1 = -Double.MAX_VALUE
            var z1 = -Double.MAX_VALUE
            for (b in 0 until ballCount) {
                val rx = reachAlong(b, 0)
                val ry = reachAlong(b, 1)
                val rz = reachAlong(b, 2)
                x0 = min(x0, bx[b] - rx)
                y0 = min(y0, by[b] - ry)
                z0 = min(z0, bz[b] - rz)
                x1 = max(x1, bx[b] + rx)
                y1 = max(y1, by[b] + ry)
                z1 = max(z1, bz[b] + rz)
            }
            if (ringWeight > 0.0) {
                val reach = ringReach + ripple
                val outer = ringRadius + reach
                x0 = min(x0, ringX - outer)
                x1 = max(x1, ringX + outer)
                y0 = min(y0, ringY - reach)
                y1 = max(y1, ringY + reach)
                z0 = min(z0, ringZ - outer)
                z1 = max(z1, ringZ + outer)
            }
            var tries = 0
            while (true) {
                var i0 = floor((x0 - anchorX) / h).toInt() - 1
                var i1 = ceil((x1 - anchorX) / h).toInt() + 1
                var j0 = floor((y0 - anchorY) / h).toInt() - 1
                var j1 = ceil((y1 - anchorY) / h).toInt() + 1
                var k0 = floor((z0 - anchorZ) / h).toInt() - 1
                var k1 = ceil((z1 - anchorZ) / h).toInt() + 1
                if (!minX.isNaN()) {
                    i0 = max(i0, Math.round((minX - anchorX) / h).toInt())
                    i1 = min(i1, Math.round((maxX - anchorX) / h).toInt())
                    j0 = max(j0, Math.round((minY - anchorY) / h).toInt())
                    j1 = min(j1, Math.round((maxY - anchorY) / h).toInt())
                    k0 = max(k0, Math.round((minZ - anchorZ) / h).toInt())
                    k1 = min(k1, Math.round((maxZ - anchorZ) / h).toInt())
                }
                nx = max(3, i1 - i0 + 1)
                ny = max(3, j1 - j0 + 1)
                nz = max(3, k1 - k0 + 1)
                ox = anchorX + i0 * h
                oy = anchorY + j0 * h
                oz = anchorZ + k0 * h
                if (nx.toLong() * ny * nz <= MAX_POINTS || tries > MAX_TRIES) break
                h *= GROW
                tries++
            }
            val points = nx * ny * nz
            lastPoints = points
            lastCell = h
            if (grid.size < points) {
                grid = FloatArray(points)
                stamp = IntArray(points)
                cellStamp = IntArray(points)
            }
            stampNow++
            if (stampNow == Int.MAX_VALUE) {
                stamp.fill(0)
                cellStamp.fill(0)
                EDGE_STAMP.fill(0)
                stampNow = 1
            }
            for (q in 0 until 8) {
                CORNER_OFFSET[q] = ((q and 1) * ny + ((q shr 1) and 1)) * nz + ((q shr 2) and 1)
            }
        }

        private fun reachAlong(b: Int, axis: Int): Double {
            val a = when (axis) {
                0 -> ax[b]
                1 -> ay[b]
                else -> az[b]
            }
            val r2 = br[b] * br[b]
            val along2 = r2 / max(0.05, 1.0 + sq[b])
            return sqrt(along2 * a * a + r2 * (1.0 - a * a))
        }

        private fun sampleBall(b: Int) {
            val rx = reachAlong(b, 0)
            val ry = reachAlong(b, 1)
            val rz = reachAlong(b, 2)
            val i0 = clampTo(floorTo((bx[b] - rx - ox) / h), nx)
            val i1 = clampTo(ceilTo((bx[b] + rx - ox) / h), nx)
            val j0 = clampTo(floorTo((by[b] - ry - oy) / h), ny)
            val j1 = clampTo(ceilTo((by[b] + ry - oy) / h), ny)
            val k0 = clampTo(floorTo((bz[b] - rz - oz) / h), nz)
            val k1 = clampTo(ceilTo((bz[b] + rz - oz) / h), nz)
            val r2 = br[b] * br[b]
            val inv = 1.0 / r2
            val w = bw[b]
            val s2 = sq[b]
            val a1 = ax[b]
            val a2 = ay[b]
            val a3 = az[b]
            for (i in i0..i1) {
                val dx = ox + i * h - bx[b]
                for (j in j0..j1) {
                    val dy = oy + j * h - by[b]
                    val row = (i * ny + j) * nz
                    for (k in k0..k1) {
                        val dz = oz + k * h - bz[b]
                        val p = row + k
                        if (stamp[p] != stampNow) {
                            stamp[p] = stampNow
                            grid[p] = 0.0f
                        }
                        val along = dx * a1 + dy * a2 + dz * a3
                        val d2 = dx * dx + dy * dy + dz * dz + s2 * along * along
                        if (d2 < r2) {
                            val f = 1.0 - d2 * inv
                            grid[p] += (w * f * f * f).toFloat()
                        }
                    }
                }
            }
        }

        private fun sampleRing() {
            val reach = ringReach + ripple
            val outer = ringRadius + reach
            val i0 = clampTo(floorTo((ringX - outer - ox) / h), nx)
            val i1 = clampTo(ceilTo((ringX + outer - ox) / h), nx)
            val j0 = clampTo(floorTo((ringY - reach - oy) / h), ny)
            val j1 = clampTo(ceilTo((ringY + reach - oy) / h), ny)
            val k0 = clampTo(floorTo((ringZ - outer - oz) / h), nz)
            val k1 = clampTo(ceilTo((ringZ + outer - oz) / h), nz)
            val r2 = ringReach * ringReach
            val inv = 1.0 / r2
            for (i in i0..i1) {
                val dx = ox + i * h - ringX
                for (k in k0..k1) {
                    val dz = oz + k * h - ringZ
                    val rho = sqrt(dx * dx + dz * dz)
                    val across = rho - ringRadius
                    if (abs(across) >= ringReach || rho < 1.0E-6) continue
                    val lift = ripple * rippleWave(dx / rho, dz / rho, false)
                    for (j in j0..j1) {
                        val p = (i * ny + j) * nz + k
                        if (stamp[p] != stampNow) {
                            stamp[p] = stampNow
                            grid[p] = 0.0f
                        }
                        val dy = oy + j * h - ringY - lift
                        val d2 = across * across + dy * dy
                        if (d2 < r2) {
                            val f = 1.0 - d2 * inv
                            grid[p] += (ringWeight * f * f * f).toFloat()
                        }
                    }
                }
            }
        }

        private fun rippleWave(ca: Double, sa: Double, cosine: Boolean): Double {
            val c2 = ca * ca - sa * sa
            val s2 = 2.0 * ca * sa
            val c4 = c2 * c2 - s2 * s2
            val s4 = 2.0 * c2 * s2
            val c5 = c4 * ca - s4 * sa
            val s5 = c4 * sa + s4 * ca
            return if (cosine) c5 * rippleCos + s5 * rippleSin else s5 * rippleCos - c5 * rippleSin
        }

        private fun march(cell: Double, alpha: Float, tint: Int, keep: KeepVisible?) {
            layout(cell)
            for (b in 0 until ballCount) sampleBall(b)
            if (ringWeight > 0.0) sampleRing()
            edgesUsed = 0
            kept = 0
            keptTriCount = 0
            for (b in 0 until ballCount) {
                val rx = reachAlong(b, 0)
                val ry = reachAlong(b, 1)
                val rz = reachAlong(b, 2)
                cells(
                    floorTo((bx[b] - rx - ox) / h), ceilTo((bx[b] + rx - ox) / h),
                    floorTo((by[b] - ry - oy) / h), ceilTo((by[b] + ry - oy) / h),
                    floorTo((bz[b] - rz - oz) / h), ceilTo((bz[b] + rz - oz) / h),
                    alpha, tint, keep
                )
            }
            if (ringWeight > 0.0) {
                val reach = ringReach + ripple
                val outer = ringRadius + reach
                cells(
                    floorTo((ringX - outer - ox) / h), ceilTo((ringX + outer - ox) / h),
                    floorTo((ringY - reach - oy) / h), ceilTo((ringY + reach - oy) / h),
                    floorTo((ringZ - outer - oz) / h), ceilTo((ringZ + outer - oz) / h),
                    alpha, tint, keep
                )
            }
            hasKept = keptTriCount > 0
            lastVertices = kept
            lastTriangles = keptTriCount / 3
        }

        private fun cells(i0: Int, i1: Int, j0: Int, j1: Int, k0: Int, k1: Int, alpha: Float, tint: Int, keep: KeepVisible?) {
            val lv = isoLevel.toFloat()
            for (i in max(0, i0 - 1)..min(nx - 2, i1)) {
                for (j in max(0, j0 - 1)..min(ny - 2, j1)) {
                    val row = (i * ny + j) * nz
                    for (k in max(0, k0 - 1)..min(nz - 2, k1)) {
                        val c = row + k
                        if (cellStamp[c] == stampNow) continue
                        cellStamp[c] = stampNow
                        var mask = 0
                        for (q in 0 until 8) {
                            val p = c + CORNER_OFFSET[q]
                            val v = if (stamp[p] == stampNow) grid[p] else 0.0f
                            CORNER[q] = v
                            if (v > lv) mask = mask or (1 shl q)
                        }
                        if (mask == 0 || mask == 255) continue
                        val tris = CASES[mask]
                        for (q in 0 until tris.size step 3) {
                            val va = vertexOn(c, i, j, k, tris[q], lv, alpha, tint, keep)
                            val vb = vertexOn(c, i, j, k, tris[q + 1], lv, alpha, tint, keep)
                            val vc = vertexOn(c, i, j, k, tris[q + 2], lv, alpha, tint, keep)
                            if (va < 0 || vb < 0 || vc < 0) continue
                            MeshBatch.tri(va, vb, vc)
                            keepTri(lastKept(va), lastKept(vb), lastKept(vc))
                        }
                    }
                }
            }
        }

        private fun lastKept(v: Int): Int = if (v < 0) -1 else KEPT_INDEX[v]

        private fun keepTri(a: Int, b: Int, c: Int) {
            if (a < 0 || b < 0 || c < 0) return
            if (keptTriCount + 3 > keptTris.size) keptTris = keptTris.copyOf(max(256, keptTris.size * 2))
            keptTris[keptTriCount++] = a
            keptTris[keptTriCount++] = b
            keptTris[keptTriCount++] = c
        }

        private fun vertexOn(c: Int, i: Int, j: Int, k: Int, e: Int, lv: Float, alpha: Float, tint: Int, keep: KeepVisible?): Int {
            val a = EDGE_A[e]
            val axis = (EDGE_B[e] xor a).countTrailingZeroBits()
            val key = (c + CORNER_OFFSET[a]) * 3 + axis
            var slot = (key * EDGE_HASH) ushr 18
            while (EDGE_STAMP[slot] == stampNow) {
                if (EDGE_KEY[slot] == key) return EDGE_VERTEX[slot]
                slot = (slot + 1) and (EDGE_SLOTS - 1)
            }
            if (edgesUsed >= EDGE_SLOTS / 2 || MeshBatch.room() < 1) return -1
            val v = MeshBatch.stage(1)
            EDGE_STAMP[slot] = stampNow
            EDGE_KEY[slot] = key
            EDGE_VERTEX[slot] = v
            edgesUsed++
            surfaceVertex(v, i, j, k, e, lv, alpha, tint, keep)
            return v
        }

        private fun surfaceVertex(v: Int, i: Int, j: Int, k: Int, e: Int, lv: Float, alpha: Float, tint: Int, keep: KeepVisible?) {
            val a = EDGE_A[e]
            val b = EDGE_B[e]
            val va = CORNER[a]
            val vb = CORNER[b]
            val t = if (abs(vb - va) < 1.0E-9f) 0.5 else ((lv - va) / (vb - va)).toDouble()
            val xa = ox + (i + (a and 1)) * h
            val ya = oy + (j + ((a shr 1) and 1)) * h
            val za = oz + (k + ((a shr 2) and 1)) * h
            val xb = ox + (i + (b and 1)) * h
            val yb = oy + (j + ((b shr 1) and 1)) * h
            val zb = oz + (k + ((b shr 2) and 1)) * h
            val x = xa + (xb - xa) * t
            val y = ya + (yb - ya) * t
            val z = za + (zb - za) * t
            gradient(x, y, z)
            var nxv = -GRAD[0]
            var nyv = -GRAD[1]
            var nzv = -GRAD[2]
            var l = sqrt(nxv * nxv + nyv * nyv + nzv * nzv)
            if (l < 1.0E-12) {
                nxv = 0.0
                nyv = 1.0
                nzv = 0.0
                l = 1.0
            }
            nxv /= l
            nyv /= l
            nzv /= l
            MeshBatch.vertex(v, x, y, z, nxv, nyv, nzv, color(x, y, z, alpha, tint, keep), 0.0f)
            if (kept == kx.size) {
                val n = max(256, kept * 2)
                kx = kx.copyOf(n)
                ky = ky.copyOf(n)
                kz = kz.copyOf(n)
                knx = knx.copyOf(n)
                kny = kny.copyOf(n)
                knz = knz.copyOf(n)
            }
            kx[kept] = (x - anchorX).toFloat()
            ky[kept] = (y - anchorY).toFloat()
            kz[kept] = (z - anchorZ).toFloat()
            knx[kept] = nxv.toFloat()
            kny[kept] = nyv.toFloat()
            knz[kept] = nzv.toFloat()
            KEPT_INDEX[v] = kept++
        }

        private fun color(x: Double, y: Double, z: Double, alpha: Float, tint: Int, keep: KeepVisible?): Int {
            val k = if (keep == null) alpha else alpha * (if (cover) keep.cover(x, y, z) else keep.solid(x, y, z))
            return (Math.round(255.0f * Easing.clamp01(k)) shl 24) or (tint and 0xFFFFFF)
        }

        private fun gradient(x: Double, y: Double, z: Double) {
            var gx = 0.0
            var gy = 0.0
            var gz = 0.0
            for (b in 0 until ballCount) {
                val dx = x - bx[b]
                val dy = y - by[b]
                val dz = z - bz[b]
                val along = dx * ax[b] + dy * ay[b] + dz * az[b]
                val d2 = dx * dx + dy * dy + dz * dz + sq[b] * along * along
                val r2 = br[b] * br[b]
                if (d2 >= r2) continue
                val f = 1.0 - d2 / r2
                val k = -3.0 * bw[b] * f * f / r2 * 2.0
                val extra = sq[b] * along
                gx += k * (dx + extra * ax[b])
                gy += k * (dy + extra * ay[b])
                gz += k * (dz + extra * az[b])
            }
            if (ringWeight > 0.0) {
                val dx = x - ringX
                val dz = z - ringZ
                val rho = sqrt(dx * dx + dz * dz)
                if (rho > 1.0E-6) {
                    val across = rho - ringRadius
                    val ca = dx / rho
                    val sa = dz / rho
                    val dy = y - ringY - ripple * rippleWave(ca, sa, false)
                    val d2 = across * across + dy * dy
                    val r2 = ringReach * ringReach
                    if (d2 < r2) {
                        val f = 1.0 - d2 / r2
                        val k = -3.0 * ringWeight * f * f / r2 * 2.0
                        val slope = 5.0 * ripple * rippleWave(ca, sa, true) / rho
                        gx += k * (across * ca + dy * slope * sa)
                        gy += k * dy
                        gz += k * (across * sa - dy * slope * ca)
                    }
                }
            }
            GRAD[0] = gx
            GRAD[1] = gy
            GRAD[2] = gz
        }

        private fun replay(alpha: Float, tint: Int, keep: KeepVisible?) {
            if (kept > MeshBatch.MAX_STAGED) {
                spheres(alpha, tint, keep)
                return
            }
            val base = MeshBatch.stage(kept)
            for (v in 0 until kept) {
                val x = anchorX + kx[v]
                val y = anchorY + ky[v]
                val z = anchorZ + kz[v]
                MeshBatch.vertex(base + v, x, y, z, knx[v].toDouble(), kny[v].toDouble(), knz[v].toDouble(), color(x, y, z, alpha, tint, keep), 0.0f)
            }
            for (t in 0 until keptTriCount step 3) {
                MeshBatch.tri(base + keptTris[t], base + keptTris[t + 1], base + keptTris[t + 2])
            }
            lastVertices = kept
            lastTriangles = keptTriCount / 3
        }

        private fun spheres(alpha: Float, tint: Int, keep: KeepVisible?) {
            var verts = 0
            var tris = 0
            for (b in 0 until ballCount) {
                if (bw[b] <= isoLevel) continue
                val r = br[b] * sqrt(1.0 - cbrt(isoLevel / bw[b]))
                val longer = 1.0 / sqrt(max(0.05, 1.0 + sq[b]))
                val base = MeshBatch.stage(SPHERE_VERTICES)
                for (p in 0..RINGS) {
                    val phi = PI * p / RINGS
                    val sp = sin(phi)
                    val cp = cos(phi)
                    for (s in 0..SEGS) {
                        val th = PI * 2 * s / SEGS
                        val nxv = sp * cos(th)
                        val nzv = sp * sin(th)
                        val on = nxv * ax[b] + cp * ay[b] + nzv * az[b]
                        val far = on * (longer - 1.0)
                        val lean = on * (1.0 / longer - 1.0)
                        val x = bx[b] + (nxv + ax[b] * far) * r
                        val y = by[b] + (cp + ay[b] * far) * r
                        val z = bz[b] + (nzv + az[b] * far) * r
                        val ux = nxv + ax[b] * lean
                        val uy = cp + ay[b] * lean
                        val uz = nzv + az[b] * lean
                        val l = sqrt(ux * ux + uy * uy + uz * uz)
                        MeshBatch.vertex(base + p * (SEGS + 1) + s, x, y, z, ux / l, uy / l, uz / l, color(x, y, z, alpha, tint, keep), 0.0f)
                    }
                }
                for (p in 0 until RINGS) {
                    for (s in 0 until SEGS) {
                        val a = base + p * (SEGS + 1) + s
                        val c = a + SEGS + 1
                        MeshBatch.quad(a, a + 1, c + 1, c)
                    }
                }
                verts += SPHERE_VERTICES
                tris += SPHERE_TRIANGLES
            }
            lastVertices = verts
            lastTriangles = tris
        }

        private fun floorTo(v: Double): Int = floor(v).toInt()

        private fun ceilTo(v: Double): Int = ceil(v).toInt()

        private fun clampTo(v: Int, n: Int): Int = if (v < 1) 1 else if (v > n - 2) n - 2 else v

        companion object {
            const val MESHED = 0
            const val REUSED = 1
            const val SPHERES = 2
            const val NOTHING = -1
        }
    }
}
