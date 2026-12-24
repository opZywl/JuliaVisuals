/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx

import net.minecraft.entity.Entity
import net.minecraft.world.World

class Anchor private constructor(
    private var entity: Entity?,
    private val follow: Boolean,
    private var feetX: Double,
    private var feetY: Double,
    private var feetZ: Double,
    @JvmField val offX: Double,
    @JvmField val offY: Double,
    @JvmField val offZ: Double,
) {
    private var prevX = 0.0
    private var prevY = 0.0
    private var prevZ = 0.0
    private var first = true

    @JvmField
    var x = feetX + offX

    @JvmField
    var y = feetY + offY

    @JvmField
    var z = feetZ + offZ

    @JvmField
    var dx = 0.0

    @JvmField
    var dy = 0.0

    @JvmField
    var dz = 0.0

    @JvmField
    var frame = -1L

    fun update(partialTicks: Float, world: World?) {
        val e = entity
        if (e != null) {
            val gone = e.isDead || world == null || e.worldObj !== world || world.getEntityByID(e.entityId) !== e
            if (gone) {
                entity = null
            } else if (follow) {
                val pt = partialTicks.toDouble()
                feetX = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt
                feetY = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt
                feetZ = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt
            }
        }
        x = feetX + offX
        y = feetY + offY
        z = feetZ + offZ
        if (first) {
            prevX = x
            prevY = y
            prevZ = z
            first = false
        }
        dx = x - prevX
        dy = y - prevY
        dz = z - prevZ
        prevX = x
        prevY = y
        prevZ = z
        frame = FxFrame.currentFrame()
    }

    fun entity(): Entity? = entity

    fun feetX(): Double = feetX

    fun feetY(): Double = feetY

    fun feetZ(): Double = feetZ

    companion object {
        @JvmStatic
        fun world(x: Double, y: Double, z: Double): Anchor = Anchor(null, false, x, y, z, 0.0, 0.0, 0.0)

        @JvmStatic
        fun fixed(feetX: Double, feetY: Double, feetZ: Double, offX: Double, offY: Double, offZ: Double): Anchor =
            Anchor(null, false, feetX, feetY, feetZ, offX, offY, offZ)

        @JvmStatic
        fun entity(e: Entity, offX: Double, offY: Double, offZ: Double, follow: Boolean, partialTicks: Float): Anchor {
            val pt = partialTicks.toDouble()
            return Anchor(
                e,
                follow,
                e.lastTickPosX + (e.posX - e.lastTickPosX) * pt,
                e.lastTickPosY + (e.posY - e.lastTickPosY) * pt,
                e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt,
                offX,
                offY,
                offZ,
            )
        }
    }
}
