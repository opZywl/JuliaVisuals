/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.physics

import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.PlayerModel
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class Ragdoll {
    @JvmField
    val parts = Array(PARTS) { RigidBox() }

    @JvmField
    var gravity = 26f

    @JvmField
    var damping = 0.0035f

    @JvmField
    var stiffness = 0.15f

    @JvmField
    val attached = BooleanArray(JOINTS) { true }

    private val wChild = Array(JOINTS) { DoubleArray(RigidBox.N) }
    private val wParent = Array(JOINTS) { DoubleArray(RigidBox.N) }
    private val wFar = Array(JOINTS) { DoubleArray(RigidBox.N) }
    private val restDir = Array(JOINTS) { DoubleArray(3) }
    private val boneLen = DoubleArray(JOINTS)
    private val cosLimit = DoubleArray(JOINTS)
    private val pa = DoubleArray(3)
    private val pb = DoubleArray(3)
    private val pf = DoubleArray(3)
    private val turned = DoubleArray(3)
    private val anchor = DoubleArray(PARTS * 9)
    private val ic = DoubleArray(3)
    private var still = 0
    private var groupAsleep = false
    private var steps = 0

    fun build(proxy: Array<BodyProxy.Part>, slim: Boolean) {
        groupAsleep = false
        still = 0
        steps = 0
        for (i in 0 until PARTS) {
            val b = PlayerModel.base(i, slim)
            val p = proxy[i]
            val s = PX * p.scale.toDouble()
            val box = parts[i]
            box.place(p.x, p.y, p.z, p.r, b.w.toDouble() / 2.0 * s, b.h.toDouble() / 2.0 * s, b.d.toDouble() / 2.0 * s)
            box.invMass = when (i) {
                1 -> 0.45
                0 -> 0.9
                else -> 0.8
            }
        }
        val body = parts[1]
        for (j in 0 until JOINTS) {
            attached[j] = true
            val c = CHILD[j]
            val child = parts[c]
            val b = PlayerModel.base(c, slim)
            val s = PX * proxy[c].scale.toDouble()
            val pxl = (-b.cx()).toDouble() * s
            val pyl = (-b.cy()).toDouble() * s
            val pzl = (-b.cz()).toDouble() * s
            val fyl = (if (c == 0) b.y else b.y + b.h).toDouble() * s - b.cy().toDouble() * s
            child.weights(pxl, pyl, pzl, wChild[j])
            child.weights(0.0, fyl, 0.0, wFar[j])
            val wx = child.cx + child.rot[0] * pxl + child.rot[1] * pyl + child.rot[2] * pzl
            val wy = child.cy + child.rot[3] * pxl + child.rot[4] * pyl + child.rot[5] * pzl
            val wz = child.cz + child.rot[6] * pxl + child.rot[7] * pyl + child.rot[8] * pzl
            val dx = wx - body.cx
            val dy = wy - body.cy
            val dz = wz - body.cz
            val lx = body.rot[0] * dx + body.rot[3] * dy + body.rot[6] * dz
            val ly = body.rot[1] * dx + body.rot[4] * dy + body.rot[7] * dz
            val lz = body.rot[2] * dx + body.rot[5] * dy + body.rot[8] * dz
            body.weights(lx, ly, lz, wParent[j])
            val bx = 0.0 - pxl
            val by = fyl - pyl
            val bz = 0.0 - pzl
            val ex = child.rot[0] * bx + child.rot[1] * by + child.rot[2] * bz
            val ey = child.rot[3] * bx + child.rot[4] * by + child.rot[5] * bz
            val ez = child.rot[6] * bx + child.rot[7] * by + child.rot[8] * bz
            val len = sqrt(ex * ex + ey * ey + ez * ez)
            boneLen[j] = len
            restDir[j][0] = (body.rot[0] * ex + body.rot[3] * ey + body.rot[6] * ez) / len
            restDir[j][1] = (body.rot[1] * ex + body.rot[4] * ey + body.rot[7] * ez) / len
            restDir[j][2] = (body.rot[2] * ex + body.rot[5] * ey + body.rot[8] * ez) / len
            cosLimit[j] = cos(Math.toRadians(LIMIT[j]))
        }
    }

    fun detach(part: Int) {
        for (j in 0 until JOINTS) {
            if (CHILD[j] == part) {
                attached[j] = false
            }
        }
        parts[part].sleeping = false
    }

    fun isAttached(part: Int): Boolean {
        for (j in 0 until JOINTS) {
            if (CHILD[j] == part) {
                return attached[j]
            }
        }
        return true
    }

    fun fling(ix: Double, iy: Double, iz: Double, vx: Double, vy: Double, vz: Double, dx: Double, dy: Double, dz: Double, strength: Double, spin: Double) {
        var ax = dz
        var az = -dx
        var al = sqrt(ax * ax + az * az)
        if (al < 1.0E-6) {
            ax = 1.0
            az = 0.0
            al = 1.0
        }
        ax /= al
        az /= al
        var mx = 0.0
        var my = 0.0
        var mz = 0.0
        var mass = 0.0
        for (i in parts.indices) {
            if (!inGroup(i)) {
                continue
            }
            val b = parts[i]
            val m = if (b.invMass > 0.0) 1.0 / b.invMass else 0.0
            mx += b.cx * m
            my += b.cy * m
            mz += b.cz * m
            mass += m
        }
        if (mass > 0.0) {
            mx /= mass
            my /= mass
            mz /= mass
        }
        val wx = ax * spin
        val wz = az * spin
        for (i in parts.indices) {
            if (!inGroup(i)) {
                continue
            }
            val b = parts[i]
            val ex = b.cx - ix
            val ey = b.cy - iy
            val ez = b.cz - iz
            val d = sqrt(ex * ex + ey * ey + ez * ez)
            val k = strength * (0.55 + 0.45 / (1.0 + d * 2.2))
            val rx = b.cx - mx
            val ry = b.cy - my
            val rz = b.cz - mz
            val tx = -wz * ry
            val ty = wz * rx - wx * rz
            val tz = wx * ry
            b.setVelocity(vx + dx * k + tx, vy + dy * k + strength * 0.22 + ty, vz + dz * k + tz, wx, 0.0, wz, PhysicsClock.STEP)
        }
    }

    fun step(world: BlockCollider) {
        val body = parts[1]
        for (i in parts.indices) {
            if (groupAsleep && inGroup(i)) {
                continue
            }
            val b = parts[i]
            b.integrate(PhysicsClock.STEP, gravity.toDouble(), damping.toDouble())
            world.collide(b)
        }
        if (!groupAsleep) {
            repeat(JOINT_PASSES) {
                for (j in 0 until JOINTS) {
                    if (attached[j]) {
                        joint(j, body, parts[CHILD[j]])
                    }
                }
                for (i in parts.indices) {
                    if (inGroup(i)) {
                        parts[i].matchShape()
                        world.separate(parts[i])
                    }
                }
            }
        }
        for (i in parts.indices) {
            if (groupAsleep && inGroup(i)) {
                continue
            }
            val b = parts[i]
            b.matchShape()
            world.separate(b)
            b.matchShape()
            if (inGroup(i)) {
                continue
            }
            b.settle()
            b.updateSleep()
        }
        if (!groupAsleep) {
            sleepGroup()
        }
    }

    private fun inGroup(part: Int): Boolean = part == 1 || isAttached(part)

    private fun sleepGroup() {
        steps++
        var drift = 0.0
        for (i in parts.indices) {
            if (!inGroup(i)) {
                continue
            }
            parts[i].settle()
            if (steps >= TORSO_ONLY_AFTER && i != 1) {
                continue
            }
            drift = max(drift, drift(i))
        }
        if (drift < DRIFT && still > 0) {
            if (++still > STILL_STEPS) {
                groupAsleep = true
                for (i in parts.indices) {
                    if (inGroup(i)) {
                        parts[i].sleep()
                    }
                }
            }
            return
        }
        still = 1
        for (i in parts.indices) {
            mark(i)
        }
    }

    private fun mark(i: Int) {
        val b = parts[i]
        val s = max(b.hx, max(b.hy, b.hz))
        val o = i * 9
        anchor[o] = b.cx
        anchor[o + 1] = b.cy
        anchor[o + 2] = b.cz
        anchor[o + 3] = b.cx + b.rot[0] * s
        anchor[o + 4] = b.cy + b.rot[3] * s
        anchor[o + 5] = b.cz + b.rot[6] * s
        anchor[o + 6] = b.cx + b.rot[1] * s
        anchor[o + 7] = b.cy + b.rot[4] * s
        anchor[o + 8] = b.cz + b.rot[7] * s
    }

    private fun drift(i: Int): Double {
        val b = parts[i]
        val s = max(b.hx, max(b.hy, b.hz))
        val o = i * 9
        var d = dist(b.cx, b.cy, b.cz, anchor[o], anchor[o + 1], anchor[o + 2])
        d = max(d, dist(b.cx + b.rot[0] * s, b.cy + b.rot[3] * s, b.cz + b.rot[6] * s, anchor[o + 3], anchor[o + 4], anchor[o + 5]))
        return max(d, dist(b.cx + b.rot[1] * s, b.cy + b.rot[4] * s, b.cz + b.rot[7] * s, anchor[o + 6], anchor[o + 7], anchor[o + 8]))
    }

    private fun joint(j: Int, body: RigidBox, child: RigidBox) {
        if (body.sleeping && child.sleeping) {
            return
        }
        child.point(wChild[j], pa)
        body.point(wParent[j], pb)
        val dx = pb[0] - pa[0]
        val dy = pb[1] - pa[1]
        val dz = pb[2] - pa[2]
        val mc = child.invMass
        val mp = body.invMass
        val sum = mc + mp
        if (sum > 0.0) {
            child.movePoint(wChild[j], dx, dy, dz, mc / sum)
            body.movePoint(wParent[j], -dx, -dy, -dz, mp / sum)
        }
        child.point(wChild[j], pa)
        child.point(wFar[j], pf)
        var bx = pf[0] - pa[0]
        var by = pf[1] - pa[1]
        var bz = pf[2] - pa[2]
        val bl = sqrt(bx * bx + by * by + bz * bz)
        if (bl < 1.0E-9) {
            return
        }
        val r = restDir[j]
        val rx = body.rot[0] * r[0] + body.rot[1] * r[1] + body.rot[2] * r[2]
        val ry = body.rot[3] * r[0] + body.rot[4] * r[1] + body.rot[5] * r[2]
        val rz = body.rot[6] * r[0] + body.rot[7] * r[1] + body.rot[8] * r[2]
        bx /= bl
        by /= bl
        bz /= bl
        val cos = bx * rx + by * ry + bz * rz
        var tx = bx
        var ty = by
        var tz = bz
        var move = false
        if (cos < cosLimit[j]) {
            slerpDirection(rx, ry, rz, bx, by, bz, acos(cosLimit[j]), turned)
            tx = turned[0]
            ty = turned[1]
            tz = turned[2]
            move = true
        }
        val k = if (child.touched) 0.0 else (stiffness * stiffness).toDouble() * 0.06
        if (k > 1.0E-4) {
            tx += (rx - tx) * k
            ty += (ry - ty) * k
            tz += (rz - tz) * k
            move = true
        }
        if (move) {
            val tl = sqrt(tx * tx + ty * ty + tz * tz)
            if (tl > 1.0E-9) {
                val fx = pa[0] + tx / tl * boneLen[j]
                val fy = pa[1] + ty / tl * boneLen[j]
                val fz = pa[2] + tz / tl * boneLen[j]
                child.movePoint(wFar[j], fx - pf[0], fy - pf[1], fz - pf[2], 0.6)
            }
        }
    }

    fun asleep(): Boolean {
        for (i in parts.indices) {
            val resting = if (inGroup(i)) groupAsleep else parts[i].sleeping
            if (!resting) {
                return false
            }
        }
        return true
    }

    fun hold() {
        groupAsleep = true
        for (i in parts.indices) {
            if (inGroup(i)) {
                parts[i].sleep()
            }
        }
    }

    fun isHeld(): Boolean = groupAsleep

    fun wake() {
        groupAsleep = false
        still = 0
        steps = 0
        for (b in parts) {
            b.sleeping = false
        }
    }

    fun apply(proxy: Array<BodyProxy.Part>, alpha: Double) {
        for (i in parts.indices) {
            parts[i].interpolate(alpha, ic, proxy[i].r)
            proxy[i].x = ic[0]
            proxy[i].y = ic[1]
            proxy[i].z = ic[2]
        }
    }

    private companion object {
        private const val PARTS = 6
        private const val JOINTS = 5
        private const val JOINT_PASSES = 4
        private const val PX = 0.05859375
        private const val STILL_STEPS = 36
        private const val DRIFT = 0.02
        private const val TORSO_ONLY_AFTER = 120
        private val CHILD = intArrayOf(0, 2, 3, 4, 5)
        private val LIMIT = doubleArrayOf(50.0, 150.0, 150.0, 95.0, 95.0)

        private fun dist(ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double): Double {
            val dx = ax - bx
            val dy = ay - by
            val dz = az - bz
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        private fun slerpDirection(ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, angle: Double, out: DoubleArray) {
            val d = ax * bx + ay * by + az * bz
            var px = bx - ax * d
            var py = by - ay * d
            var pz = bz - az * d
            var pl = sqrt(px * px + py * py + pz * pz)
            if (pl < 1.0E-9) {
                px = -ay
                py = ax
                pz = 0.0
                pl = sqrt(px * px + py * py)
                if (pl < 1.0E-9) {
                    px = 0.0
                    py = -az
                    pz = ay
                    pl = sqrt(py * py + pz * pz)
                }
            }
            val c = cos(angle)
            val s = sin(angle)
            out[0] = ax * c + px / pl * s
            out[1] = ay * c + py / pl * s
            out[2] = az * c + pz / pl * s
        }
    }
}
