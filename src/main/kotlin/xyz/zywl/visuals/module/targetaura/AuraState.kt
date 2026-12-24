/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import java.util.Random
import net.minecraft.client.entity.EntityOtherPlayerMP
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import net.minecraft.world.World

class AuraState internal constructor(@JvmField val entity: EntityOtherPlayerMP?, @JvmField val startNanos: Long) {
    @JvmField
    val seed: Int

    @JvmField
    val random: Random

    @JvmField
    var emitAccumulator: Float = 0.0f

    internal var aimed = false
    internal var lastAimNanos = startNanos
    internal var released = false
    internal var visible = true
    internal var fade = 0.0f
    internal var alpha = 0.0f
    internal var outroActive = false
    internal var lastX = 0.0
    internal var lastY = 0.0
    internal var lastZ = 0.0
    internal var hasLastPosition = false
    internal var groundTarget = Double.NaN
    internal var groundSmooth = Double.NaN
    internal var lightLevel = Float.NaN
    internal var night = 0.0f
    internal var headTop = Float.NaN
    internal var nameBottom = 0.0f
    internal var nameTop = 0.0f

    init {
        val noise = System.nanoTime()
        seed = (noise xor (noise ushr 32)).toInt() * -1640531535 + (entity?.entityId ?: 0)
        random = Random(seed.toLong())
    }

    fun age(now: Long): Double = (now - startNanos).toDouble() / 1.0E9

    fun isFadingOut(): Boolean = !visible

    internal fun outro(): Float = if (outroActive) 1.0f - fade else 0.0f

    internal fun updateGround(world: World) {
        val e = entity ?: return
        val from = Vec3(e.posX, e.posY + 0.05, e.posZ)
        val to = Vec3(e.posX, e.posY - 4.0, e.posZ)
        val hit = world.rayTraceBlocks(from, to, false, true, false)
        groundTarget = if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && hit.hitVec != null) {
            hit.hitVec.yCoord
        } else {
            e.posY - 4.0
        }
    }
}
