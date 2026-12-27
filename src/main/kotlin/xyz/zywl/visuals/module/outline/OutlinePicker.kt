/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import xyz.zywl.visuals.gui.widget.StyleCards
import xyz.zywl.visuals.gui.widget.StyleCardsWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class OutlinePicker(private val module: BlockOutlineModule) :
    ModeSetting<OutlineType>("style", "Style", "The look of the outline.", OutlineType::class.java, OutlineType.NEON), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = StyleCardsWidget(object : StyleCards {
        override val values: Array<out Enum<*>> = this@OutlinePicker.values

        override val picked: Int
            get() = index

        override val isVisible: Boolean
            get() = this@OutlinePicker.isVisible

        override fun draw(shown: List<Int>, w: Int, h: Int, cells: IntArray): Int = module.previews().draw(shown, w, h, cells)

        override fun cellUv(cell: Int, out: FloatArray): FloatArray = module.previews().cellUv(cell, out)

        override fun title(index: Int): String = this@OutlinePicker.values[index].displayName()

        override fun about(index: Int): String = this@OutlinePicker.values[index].description()

        override fun swatch(index: Int): Int = module.styleOf(this@OutlinePicker.values[index]).swatch()

        override fun tip(index: Int): String = about(index) + if (index == picked) ". This one is in use." else ". Click to use it."

        override fun pick(index: Int) {
            this@OutlinePicker.index = index
        }
    })
}
