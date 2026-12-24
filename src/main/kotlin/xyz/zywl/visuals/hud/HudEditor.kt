/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen

interface HudEditor {
    fun isDragging(element: Any?): Boolean

    companion object {
        @JvmStatic
        fun isOpen(): Boolean = `is`(Minecraft.getMinecraft().currentScreen)

        @JvmStatic
        fun `is`(screen: GuiScreen?): Boolean = screen is HudEditor

        @JvmStatic
        fun dragging(element: Any?): Boolean {
            val screen = Minecraft.getMinecraft().currentScreen
            return screen is HudEditor && screen.isDragging(element)
        }
    }
}
