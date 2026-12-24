/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.physics

import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class BlockCollider(@JvmField var world: World?) {
    private val pos = BlockPos.MutableBlockPos()
    private var floorY = Double.NaN
    private var floorBox: AxisAlignedBB? = null
    private var floorBlocks = false

    fun setFloor(y: Double) {
        floorY = y
        floorBox = if (y.isNaN()) null else AxisAlignedBB(-1.0E7, y - 1000.0, -1.0E7, 1.0E7, y, 1.0E7)
        floorBlocks = false
    }

    fun setBlockFloor(y: Double) {
        setFloor(y)
        floorBlocks = true
    }

    fun collide(b: RigidBox) {
        resolveCorners(b, true)
    }

    fun separate(b: RigidBox) {
        resolveCorners(b, false)
    }

    private fun resolveCorners(b: RigidBox, respond: Boolean) {
        if ((world == null && floorBox == null) || b.invMass == 0.0 || b.sleeping) {
            return
        }
        for (i in 0 until RigidBox.N) {
            if (resolve(b, i, respond)) {
                b.touched = true
            }
        }
    }

    fun solid(x: Double, y: Double, z: Double): Boolean = box(x, y, z) != null

    private fun free(x: Double, y: Double, z: Double): Boolean = box(x, y, z) == null

    private fun box(x: Double, y: Double, z: Double): AxisAlignedBB? {
        val w = world
        if (w == null) {
            val ground = floorBox
            if (ground == null || y >= floorY) {
                return null
            }
            if (floorBlocks) {
                val bx = floor(x)
                val bz = floor(z)
                val by = floor(y)
                return AxisAlignedBB(bx, by, bz, bx + 1.0, min(by + 1.0, floorY), bz + 1.0)
            }
            return ground
        }
        if (y < 0.0 || y >= 256.0) {
            return null
        }
        pos.set(floor(x).toInt(), floor(y).toInt(), floor(z).toInt())
        val state = w.getBlockState(pos)
        val block = state.block
        if (!block.material.blocksMovement()) {
            return null
        }
        val bb = try {
            block.getCollisionBoundingBox(w, pos, state)
        } catch (e: RuntimeException) {
            return null
        }
        if (bb == null || x < bb.minX || x > bb.maxX || y < bb.minY || y > bb.maxY || z < bb.minZ || z > bb.maxZ) {
            return null
        }
        return bb
    }

    private fun resolve(b: RigidBox, i: Int, respond: Boolean): Boolean {
        var x = b.x[i]
        var y = b.y[i]
        var z = b.z[i]
        val bb = box(x, y, z) ?: return false
        val px = b.ox[i]
        val py = b.oy[i]
        val pz = b.oz[i]
        var nx = 0.0
        var ny = 0.0
        var nz = 0.0
        var depth: Double
        if (py >= bb.maxY - EDGE && free(x, bb.maxY + PROBE, z)) {
            ny = 1.0
            depth = bb.maxY - y
        } else if (py <= bb.minY + EDGE && free(x, bb.minY - PROBE, z)) {
            ny = -1.0
            depth = y - bb.minY
        } else if (px <= bb.minX + EDGE && free(bb.minX - PROBE, y, z)) {
            nx = -1.0
            depth = x - bb.minX
        } else if (px >= bb.maxX - EDGE && free(bb.maxX + PROBE, y, z)) {
            nx = 1.0
            depth = bb.maxX - x
        } else if (pz <= bb.minZ + EDGE && free(x, y, bb.minZ - PROBE)) {
            nz = -1.0
            depth = z - bb.minZ
        } else if (pz >= bb.maxZ - EDGE && free(x, y, bb.maxZ + PROBE)) {
            nz = 1.0
            depth = bb.maxZ - z
        } else {
            ny = 1.0
            depth = bb.maxY - y
            var best = Double.MAX_VALUE
            if (bb.maxY - y < best && free(x, bb.maxY + PROBE, z)) {
                best = bb.maxY - y
            }
            if (y - bb.minY < best && free(x, bb.minY - PROBE, z)) {
                best = y - bb.minY
                ny = -1.0
            }
            if (x - bb.minX < best && free(bb.minX - PROBE, y, z)) {
                best = x - bb.minX
                ny = 0.0
                nx = -1.0
            }
            if (bb.maxX - x < best && free(bb.maxX + PROBE, y, z)) {
                best = bb.maxX - x
                ny = 0.0
                nx = 1.0
            }
            if (z - bb.minZ < best && free(x, y, bb.minZ - PROBE)) {
                best = z - bb.minZ
                ny = 0.0
                nx = 0.0
                nz = -1.0
            }
            if (bb.maxZ - z < best && free(x, y, bb.maxZ + PROBE)) {
                best = bb.maxZ - z
                ny = 0.0
                nx = 0.0
                nz = 1.0
            }
            if (best != Double.MAX_VALUE) {
                depth = best
            }
        }
        val push = depth + SKIN
        if (!respond) {
            val sx = nx * push
            val sy = ny * push
            val sz = nz * push
            b.x[i] = x + sx
            b.y[i] = y + sy
            b.z[i] = z + sz
            b.ox[i] = px + sx
            b.oy[i] = py + sy
            b.oz[i] = pz + sz
            return true
        }
        var vx = x - px
        var vy = y - py
        var vz = z - pz
        val vn = vx * nx + vy * ny + vz * nz
        val tx = vx - vn * nx
        val ty = vy - vn * ny
        val tz = vz - vn * nz
        val pressed = if (vn < 0.0) -vn else 0.0
        val bounce = if (vn < 0.0) (if (pressed > RESTING) -vn * b.restitution.toDouble() else 0.0) else vn
        val tl = sqrt(tx * tx + ty * ty + tz * tz)
        val keep = if (tl < 1.0E-12) 0.0 else max(0.0, 1.0 - b.friction.toDouble() * (pressed + bounce) / tl)
        vx = tx * keep + nx * bounce
        vy = ty * keep + ny * bounce
        vz = tz * keep + nz * bounce
        x += nx * push
        y += ny * push
        z += nz * push
        b.x[i] = x
        b.y[i] = y
        b.z[i] = z
        b.ox[i] = x - vx
        b.oy[i] = y - vy
        b.oz[i] = z - vz
        return true
    }

    private companion object {
        private const val RESTING = 0.005
        private const val EDGE = 0.001
        private const val PROBE = 0.01
        private const val SKIN = 1.0E-4
    }
}
