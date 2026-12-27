/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import net.minecraft.block.Block
import net.minecraft.block.BlockBed
import net.minecraft.block.BlockChest
import net.minecraft.block.BlockDirectional
import net.minecraft.block.BlockDoor
import net.minecraft.block.BlockDoublePlant
import net.minecraft.block.material.Material
import net.minecraft.block.state.IBlockState
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraft.world.World

internal class BlockTarget {
    @JvmField val box = DoubleArray(BoxMotion.SIDES)
    @JvmField val laid = IntArray(OutlineLook.FACES)
    @JvmField val buried = IntArray(OutlineLook.FACES)
    @JvmField var pos: BlockPos = BlockPos.ORIGIN
    private val probe = BlockPos.MutableBlockPos()
    private val at = DoubleArray(3)
    private var surveyed = Long.MIN_VALUE

    var key = 0L
        private set

    fun forget() {
        surveyed = Long.MIN_VALUE
    }

    fun read(world: World, where: BlockPos, join: Boolean): Boolean {
        if (!world.worldBorder.contains(where)) return false
        val state = world.getBlockState(where)
        if (state.block.material === Material.air || !bounds(world, where, state.block, true)) return false
        if (join) partner(world, where, state)?.let { bounds(world, it, state.block, false) }
        key = BlockPos(floor(box[0]).toInt(), floor(box[1]).toInt(), floor(box[2]).toInt()).toLong()
        val tick = world.totalWorldTime
        if (where != pos || tick != surveyed) {
            surveyed = tick
            survey(world)
        }
        pos = where
        return true
    }

    private fun bounds(world: World, where: BlockPos, block: Block, first: Boolean): Boolean {
        val b = try {
            block.setBlockBoundsBasedOnState(world, where)
            block.getSelectedBoundingBox(world, where)
        } catch (e: RuntimeException) {
            null
        } ?: return false
        if (first) {
            box[0] = b.minX
            box[1] = b.minY
            box[2] = b.minZ
            box[3] = b.maxX
            box[4] = b.maxY
            box[5] = b.maxZ
        } else {
            box[0] = min(box[0], b.minX)
            box[1] = min(box[1], b.minY)
            box[2] = min(box[2], b.minZ)
            box[3] = max(box[3], b.maxX)
            box[4] = max(box[4], b.maxY)
            box[5] = max(box[5], b.maxZ)
        }
        return true
    }

    private fun partner(world: World, where: BlockPos, state: IBlockState): BlockPos? {
        val block = state.block
        val other = when (block) {
            is BlockDoor -> if (state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER) where.up() else where.down()
            is BlockDoublePlant -> if (state.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.LOWER) where.up() else where.down()
            is BlockBed -> {
                val facing = state.getValue(BlockDirectional.FACING)
                where.offset(if (state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT) facing else facing.opposite)
            }
            is BlockChest -> EnumFacing.Plane.HORIZONTAL.facings().map { where.offset(it) }.firstOrNull { world.getBlockState(it).block === block }
            else -> null
        } ?: return null
        return if (world.getBlockState(other).block === block) other else null
    }

    private fun survey(world: World) {
        for (face in 0 until OutlineLook.FACES) {
            var over = 0
            var under = 0
            for (patch in 0 until OutlineMesh.PATCHES) {
                val across = patch % 3 - 1
                val up = patch / 3 - 1
                if (across == 0 && up == 0 || !solid(world, face, across, up, BESIDE)) continue
                over = over or (1 shl patch)
                if (solid(world, face, across, up, -BESIDE)) under = under or (1 shl patch)
            }
            laid[face] = over
            buried[face] = under
        }
    }

    private fun solid(world: World, face: Int, across: Int, up: Int, off: Double): Boolean {
        val own = face shr 1
        val out = face and 1 == 1
        at[own] = side(own, if (out) 1 else -1) + if (out) off else -off
        val u = OutlineMesh.acrossAxis(own)
        val v = OutlineMesh.upwardAxis(own)
        at[u] = side(u, across) + across * OUTWARD
        at[v] = side(v, up) + up * OUTWARD
        probe.set(floor(at[2]).toInt(), floor(at[0]).toInt(), floor(at[1]).toInt())
        val block = world.getBlockState(probe).block
        return block.material !== Material.air && block.isFullCube
    }

    private fun side(axis: Int, sign: Int): Double {
        val k = if (axis == 0) 1 else if (axis == 1) 2 else 0
        return if (sign < 0) box[k] else if (sign > 0) box[k + 3] else (box[k] + box[k + 3]) * 0.5
    }

    private companion object {
        const val BESIDE = 0.1
        const val OUTWARD = 0.25
    }
}
