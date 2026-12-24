/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.PlayerControllerMP
import net.minecraft.client.network.NetHandlerPlayClient
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import xyz.zywl.visuals.core.Core

internal object HostHooks {
    private var controllerFailed = false

    fun sync() {
        val mc = Minecraft.getMinecraft()
        val controller = mc.playerController
        if (controller == null || controllerFailed || Swap.ours(controller, FvPlayerController::class.java)) {
            return
        }
        val actual = controller.javaClass
        val swapped = if (FvPlayerController::class.java.superclass == actual) {
            Swap.upgrade(controller, actual, FvPlayerController::class.java)
        } else {
            null
        }
        if (swapped == null) {
            controllerFailed = true
            Core.LOG.warn("Hooks: the player controller is a {}, so attacks are not seen", actual.name)
            return
        }
        mc.playerController = swapped
    }

    @Suppress("UNCHECKED_CAST")
    fun uninstall() {
        val mc = Minecraft.getMinecraft()
        if (Swap.ours(mc.playerController, FvPlayerController::class.java)) {
            mc.playerController = Swap.downgrade(mc.playerController, FvPlayerController::class.java.superclass as Class<PlayerControllerMP>)
        }
    }

    class FvPlayerController(mc: Minecraft, handler: NetHandlerPlayClient) : PlayerControllerMP(mc, handler) {
        override fun attackEntity(attacker: EntityPlayer?, target: Entity?) {
            Install.onAttack(attacker, target)
            super.attackEntity(attacker, target)
        }
    }
}
