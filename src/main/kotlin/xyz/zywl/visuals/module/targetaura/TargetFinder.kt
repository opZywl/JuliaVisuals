/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityOtherPlayerMP
import net.minecraft.entity.Entity
import xyz.zywl.visuals.core.PlayerFilter

internal class TargetFinder {
    fun find(mc: Minecraft, range: Double, tolerance: Double, ignoreTeammates: Boolean, ignoreNpcs: Boolean): EntityOtherPlayerMP? {
        val world = mc.theWorld
        val viewer: Entity? = mc.renderViewEntity ?: mc.thePlayer
        if (world == null || viewer == null || mc.thePlayer == null) {
            return null
        }
        val eye = viewer.getPositionEyes(1.0f)
        val look = viewer.getLook(1.0f)
        val end = eye.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range)
        val block = world.rayTraceBlocks(eye, end, false, true, false)
        var best: EntityOtherPlayerMP? = null
        var bestDistance = if (block != null && block.hitVec != null) min(range, eye.distanceTo(block.hitVec)) else range
        val reach = range + REACH_MARGIN
        val players = world.playerEntities
        for (i in players.indices) {
            val p = players[i]
            if (p !is EntityOtherPlayerMP || p === viewer || !isValidTarget(mc, p, ignoreTeammates, ignoreNpcs)) {
                continue
            }
            if (p.getDistanceSq(eye.xCoord, eye.yCoord, eye.zCoord) > reach * reach) {
                continue
            }
            val box = p.entityBoundingBox.expand(tolerance, tolerance, tolerance)
            if (box.isVecInside(eye)) {
                return p
            }
            val hit = box.calculateIntercept(eye, end)
            if (hit == null || hit.hitVec == null) {
                continue
            }
            val distance = eye.distanceTo(hit.hitVec)
            if (distance <= bestDistance) {
                best = p
                bestDistance = distance
            }
        }
        return best
    }

    private companion object {
        private const val REACH_MARGIN = 4.0

        fun isValidTarget(mc: Minecraft, p: EntityOtherPlayerMP, ignoreTeammates: Boolean, ignoreNpcs: Boolean): Boolean {
            if (p.isDead || p.health <= 0.0f || p.isInvisible || p.isSpectator) {
                return false
            }
            if (ignoreNpcs && PlayerFilter.isNpc(p)) {
                return false
            }
            return !ignoreTeammates || !PlayerFilter.isTeammate(mc, p)
        }
    }
}
