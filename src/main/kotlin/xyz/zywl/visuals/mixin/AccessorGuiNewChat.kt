/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.gui.ChatLine
import net.minecraft.client.gui.GuiNewChat
import java.util.Collections

class AccessorGuiNewChat private constructor(private val target: GuiNewChat?) {
    val fvChatLines: List<ChatLine>
        get() {
            @Suppress("UNCHECKED_CAST")
            val lines = CHAT_LINES?.let { Access.get(it, target) } as List<ChatLine>?
            return lines ?: Collections.emptyList()
        }

    companion object {
        private val CHAT_LINES = Access.field(GuiNewChat::class.java, "chatLines", "field_146252_h")

        @JvmStatic
        fun of(chat: GuiNewChat?): AccessorGuiNewChat = AccessorGuiNewChat(chat)
    }
}
