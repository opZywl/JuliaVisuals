/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.gui.widget.StyleCards
import xyz.zywl.visuals.gui.widget.StyleCardsWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class CosmeticPicker<E : Enum<E>>(
    private val slot: CosmeticSlot<E>, id: String, name: String, description: String, type: Class<E>, value: E,
) : ModeSetting<E>(id, name, description, type, value), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = StyleCardsWidget(object : StyleCards {
        override val values: Array<out Enum<*>> = this@CosmeticPicker.values

        override val picked: Int
            get() = index

        override val isVisible: Boolean
            get() = this@CosmeticPicker.isVisible

        override fun draw(shown: List<Int>, w: Int, h: Int, cells: IntArray): Int = slot.module.previews().draw(slot, shown, w, h, cells)

        override fun cellUv(cell: Int, out: FloatArray): FloatArray = slot.module.previews().cellUv(cell, out)

        override fun title(index: Int): String = slot.title(index)

        override fun about(index: Int): String = slot.about(index)

        override fun swatch(index: Int): Int = slot.styleAt(index).swatch()

        override fun tip(index: Int): String = slot.about(index) + if (index == picked && slot.on) ". You are wearing it." else ". Click to wear it."

        override fun pick(index: Int) {
            slot.wear(index)
        }
    })
}
