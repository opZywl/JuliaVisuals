/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.IChatComponent
import xyz.zywl.visuals.compat.EntityViewRenderEvent
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.KitTextures
import xyz.zywl.visuals.module.ambience.FogCapture
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.weapons.WeaponHooks
import xyz.zywl.visuals.render.post.PostChain

open class EventHandler internal constructor() {
    private val mc = Minecraft.getMinecraft()
    private var lastWorld: WorldClient? = null

    open fun onClientTick() {
        val mod = Core.instance
        try {
            GameClock.tick(mc)
            ClientClock.tick()
            PostChain.tick()
            if (mc.theWorld !== lastWorld) {
                lastWorld = mc.theWorld
                TestDummy.onWorldChange()
                mod!!.hitConfirmer.clear()
                mod.modules.worldChanged()
            }
            Keybinds.handle(mc)
            mod!!.tick()
            Combat.tick(mc)
            mod.modules.clientTick()
            if (mc.theWorld != null && mc.thePlayer != null) {
                TestDummy.tick(mc)
                mod.hitConfirmer.tick(mc)
                mod.modules.tick()
            }
        } finally {
            mod!!.config!!.tick()
        }
    }

    open fun onAttack(entityPlayer: EntityPlayer?, target: Entity?) {
        if (mc.thePlayer != null && entityPlayer === mc.thePlayer) {
            Core.instance!!.onLocalAttack(entityPlayer, target)
        }
    }

    open fun onMouse(button: Int, buttonstate: Boolean, dwheel: Int): Boolean =
        WeaponHooks.wheelMouse(button, buttonstate, dwheel) || TestDummy.onMouse(mc, button, buttonstate)

    open fun onRenderTickStart(renderTickTime: Float) {
        GameClock.frame(mc, renderTickTime)
        ClientClock.frame(mc, renderTickTime)
        MiscHooks.frame(mc, renderTickTime)
        KitTextures.uploadReady()
        WeaponHooks.wheelFrame()
    }

    open fun onKeyInput() {
        WeaponHooks.wheelKeyInput()
    }

    open fun onGuiOpen(gui: GuiScreen?): Boolean = WeaponHooks.wheelScreen(gui)

    open fun onChat(message: IChatComponent?, type: Byte) {
        if (type.toInt() != 2 && message != null && mc.theWorld != null) {
            Core.instance!!.modules.chat(message.formattedText)
        }
    }

    open fun onRenderPlayer(entityPlayer: EntityPlayer?): Boolean =
        entityPlayer != null && Core.instance!!.modules.hidesPlayer(entityPlayer)

    open fun onFogColors(event: EntityViewRenderEvent.FogColors?) {
        if (mc.theWorld != null) {
            Core.instance!!.modules.fogColors(event)
        }
    }

    open fun onFogColorsFinal(event: EntityViewRenderEvent.FogColors?) {
        if (mc.theWorld != null) {
            FogCapture.colors(event)
        }
    }

    open fun onRenderFog(event: EntityViewRenderEvent.RenderFogEvent?) {
        if (mc.theWorld != null) {
            Core.instance!!.modules.renderFog(event)
        }
    }

    open fun onRenderFogFinal(event: EntityViewRenderEvent.RenderFogEvent?) {
        if (mc.theWorld != null) {
            val ambience = Core.instance!!.ambience
            FogCapture.fog(event, if (ambience == null) 1.0f else ambience.fogFactor())
        }
    }

    open fun onRenderWorldLast(partialTicks: Float) {
        if (mc.theWorld == null) return
        FxFrame.nextFrame()
        Core.instance!!.modules.renderWorld(partialTicks, mc.gameSettings.hideGUI)
    }

    open fun onRenderWorldLastFinal() {
        if (mc.theWorld != null) {
            PostChain.beforeHandEvent()
        }
    }

    open fun onRenderHand(partialTicks: Float, renderPass: Int) {
        if (mc.theWorld != null) {
            Core.instance!!.modules.renderHand(partialTicks, renderPass)
        }
    }

    open fun onRenderOverlay(partialTicks: Float) {
        if (mc.theWorld != null) {
            PostChain.beforeHudEvent(partialTicks)
            Core.instance!!.modules.renderOverlay(partialTicks)
        }
    }

    open fun onRenderOverlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean =
        type != RenderGameOverlayEvent.ElementType.ALL && mc.theWorld != null &&
            Core.instance!!.modules.overlayElement(type, partialTicks)

    open fun onChatPosition(posX: Int, posY: Int) {
        UiHooks.chatPosition(posX, posY)
    }

    open fun onRenderOverlayPost(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float) {
        if (mc.theWorld == null) return
        if (type == RenderGameOverlayEvent.ElementType.ALL) {
            Core.instance!!.modules.renderHud(partialTicks)
            PostChain.afterHudEvent()
        } else {
            Core.instance!!.modules.overlayElementPost(type, partialTicks)
        }
    }

    open fun onDrawScreen(gui: GuiScreen?) {
        Core.instance!!.modules.screenDrawn(gui)
    }

    open fun onScreenMouse(gui: GuiScreen?): Boolean = Core.instance!!.modules.screenMouse(gui)

    open fun onScreenKey(gui: GuiScreen?): Boolean = Core.instance!!.modules.screenKey(gui)
}
