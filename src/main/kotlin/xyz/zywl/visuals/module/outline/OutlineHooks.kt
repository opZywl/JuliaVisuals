/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import net.minecraft.client.Minecraft
import net.minecraft.util.MovingObjectPosition
import xyz.zywl.visuals.hook.Bridge

internal object OutlineHooks {
    private var module: BlockOutlineModule? = null
    private var real: MovingObjectPosition? = null
    private var decoy: MovingObjectPosition? = null
    private var seen: MovingObjectPosition? = null

    @JvmField
    var broken = false

    fun attach(module: BlockOutlineModule) {
        this.module = module
    }

    fun start() {
        end()
        val mc = Minecraft.getMinecraft()
        val hit = mc.objectMouseOver ?: return
        if (broken || module?.isEnabled != true || !Bridge.active() || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return
        seen = hit
        real = hit
        decoy = MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, hit.hitVec, hit.sideHit, hit.blockPos)
        mc.objectMouseOver = decoy
    }

    fun end() {
        val hit = real ?: return
        val mc = Minecraft.getMinecraft()
        if (mc.objectMouseOver === decoy) mc.objectMouseOver = hit
        real = null
        decoy = null
    }

    fun take(): MovingObjectPosition? {
        val hit = seen
        seen = null
        return hit
    }
}
