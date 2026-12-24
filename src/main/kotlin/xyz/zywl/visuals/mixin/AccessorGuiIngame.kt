/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.gui.GuiIngame
import net.minecraft.item.ItemStack

class AccessorGuiIngame private constructor(private val target: GuiIngame?) {
    val fvRemainingHighlightTicks: Int
        get() = REMAINING_HIGHLIGHT_TICKS?.let { Access.getInt(it, target) } ?: 0

    val fvHighlightingItemStack: ItemStack?
        get() = HIGHLIGHTING_ITEM_STACK?.let { Access.get(it, target) as ItemStack? }

    companion object {
        private val REMAINING_HIGHLIGHT_TICKS = Access.field(GuiIngame::class.java, "remainingHighlightTicks", "field_92017_k")
        private val HIGHLIGHTING_ITEM_STACK = Access.field(GuiIngame::class.java, "highlightingItemStack", "field_92016_l")

        @JvmStatic
        fun of(gui: GuiIngame?): AccessorGuiIngame = AccessorGuiIngame(gui)
    }
}
