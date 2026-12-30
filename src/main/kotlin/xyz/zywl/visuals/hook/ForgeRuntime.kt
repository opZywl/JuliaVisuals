/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import net.minecraft.client.gui.GuiIngame
import net.minecraftforge.client.ClientCommandHandler
import net.minecraftforge.client.GuiIngameForge
import net.minecraftforge.client.event.ClientChatReceivedEvent
import net.minecraftforge.client.event.MouseEvent
import net.minecraftforge.client.event.RenderGameOverlayEvent
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.entity.player.AttackEntityEvent
import net.minecraftforge.fml.client.FMLClientHandler
import net.minecraftforge.fml.common.eventhandler.EventPriority
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import net.minecraftforge.fml.common.gameevent.InputEvent
import net.minecraftforge.fml.common.gameevent.TickEvent
import xyz.zywl.visuals.core.Command
import xyz.zywl.visuals.compat.GuiIngameForge as CompatHud
import xyz.zywl.visuals.compat.RenderGameOverlayEvent as CompatOverlay

object ForgeRuntime {
    private val EVENTS = Events()

    @JvmStatic
    fun register() {
        ClientCommandHandler.instance.registerCommand(Command())
        MinecraftForge.EVENT_BUS.register(EVENTS)
    }

    internal fun isForgeHud(gui: GuiIngame?): Boolean = gui is GuiIngameForge

    internal fun servesDomain(domain: String?): Boolean = FMLClientHandler.instance().getResourcePackFor(domain) != null

    private fun pullHud() {
        CompatHud.left_height = GuiIngameForge.left_height
        CompatHud.right_height = GuiIngameForge.right_height
        CompatHud.renderObjective = GuiIngameForge.renderObjective
    }

    internal fun pushHud() {
        GuiIngameForge.left_height = CompatHud.left_height
        GuiIngameForge.right_height = CompatHud.right_height
        GuiIngameForge.renderObjective = CompatHud.renderObjective
    }

    private fun element(type: RenderGameOverlayEvent.ElementType): CompatOverlay.ElementType =
        CompatOverlay.ElementType.valueOf(type.name)

    class Events {
        @SubscribeEvent
        fun tick(event: TickEvent.ClientTickEvent) {
            if (event.phase == TickEvent.Phase.END) {
                Install.onTick()
            }
        }

        // OneClient's Pylon has no Mouse.readBuffer, so the hook above stays off there; this takes its place.
        @SubscribeEvent
        fun mouse(event: MouseEvent) {
            if (InputHooks.rawMouseAvailable()) {
                return
            }
            if (Install.onMouse(event.button, event.buttonstate, event.dwheel)) {
                event.isCanceled = true
            }
        }

        @SubscribeEvent
        fun key(event: InputEvent.KeyInputEvent) {
            Install.onKey()
        }

        @SubscribeEvent
        fun attack(event: AttackEntityEvent) {
            Install.onAttack(event.entityPlayer, event.target)
        }

        @SubscribeEvent
        fun chat(event: ClientChatReceivedEvent) {
            Install.onChat(event.message, event.type)
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        fun overlayStart(event: RenderGameOverlayEvent.Pre) {
            pullHud()
            val chat = event as? RenderGameOverlayEvent.Chat
            val cancel = HudHooks.forgePre(element(event.type), event.partialTicks, chat != null, chat?.posX ?: 0, chat?.posY ?: 0)
            pushHud()
            if (cancel) {
                event.isCanceled = true
            }
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        fun overlayEnd(event: RenderGameOverlayEvent.Post) {
            pullHud()
            HudHooks.forgePost(element(event.type), event.partialTicks)
            pushHud()
        }
    }
}
