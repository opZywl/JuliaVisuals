/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.gui.GuiTextField

class AccessorGuiTextField private constructor(private val target: GuiTextField?) {
    var fvCursorCounter: Int
        get() = CURSOR_COUNTER?.let { Access.getInt(it, target) } ?: 0
        set(value) {
            CURSOR_COUNTER?.let { Access.setInt(it, target, value) }
        }

    val fvLineScrollOffset: Int
        get() = LINE_SCROLL_OFFSET?.let { Access.getInt(it, target) } ?: 0

    var fvEnabledColor: Int
        get() = ENABLED_COLOR?.let { Access.getInt(it, target) } ?: 0xE0E0E0
        set(value) {
            ENABLED_COLOR?.let { Access.setInt(it, target, value) }
        }

    companion object {
        private val CURSOR_COUNTER = Access.field(GuiTextField::class.java, "cursorCounter", "field_146214_l")
        private val LINE_SCROLL_OFFSET = Access.field(GuiTextField::class.java, "lineScrollOffset", "field_146225_q")
        private val ENABLED_COLOR = Access.field(GuiTextField::class.java, "enabledColor", "field_146222_t")

        @JvmStatic
        fun of(field: GuiTextField?): AccessorGuiTextField = AccessorGuiTextField(field)
    }
}
