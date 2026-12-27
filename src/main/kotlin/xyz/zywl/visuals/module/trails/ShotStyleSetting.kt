/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.gui.widget.StyleCards
import xyz.zywl.visuals.gui.widget.StyleCardsWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class ShotStyleSetting(private val module: TrailsModule) : ModeSetting<ShotStyle>(
    "projectiles.style",
    "Projectile Style",
    "The trail behind what you shoot and throw. A style keeps the settings it has on the main page.",
    ShotStyle::class.java,
    ShotStyle.SAME,
), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = StyleCardsWidget(object : StyleCards {
        private val typeCells = IntArray(TrailStyle.entries.size)
        private val types = ArrayList<TrailStyle>()

        override val values: Array<out Enum<*>> = this@ShotStyleSetting.values

        override val picked: Int
            get() = index

        override val isVisible: Boolean
            get() = this@ShotStyleSetting.isVisible

        override fun draw(shown: List<Int>, w: Int, h: Int, cells: IntArray): Int {
            types.clear()
            for (i in shown) {
                val type = drawnBy(i)
                if (!types.contains(type)) types.add(type)
            }
            val atlas = module.throwPreviews().drawCards(types, w, h, typeCells)
            cells.fill(-1)
            for (i in shown) cells[i] = typeCells[drawnBy(i).ordinal]
            return atlas
        }

        override fun cellUv(cell: Int, out: FloatArray): FloatArray = module.throwPreviews().cellUv(cell, out)

        override fun title(index: Int): String = this@ShotStyleSetting.values[index].displayName()

        override fun about(index: Int): String = this@ShotStyleSetting.values[index].description()

        override fun swatch(index: Int): Int {
            val picked = this@ShotStyleSetting.values[index].trail
            return (if (picked != null) module.getStyle(picked) else module.sameStyle() ?: module.getSelectedStyle()).color.displayColor
        }

        override fun tip(index: Int): String = about(index) + if (index == picked) ". This one is in use." else ". Click to use it."

        override fun pick(index: Int) {
            this@ShotStyleSetting.index = index
        }

        private fun drawnBy(index: Int): TrailStyle =
            this@ShotStyleSetting.values[index].trail ?: module.sameStyle()?.getType() ?: TrailStyle.RIBBON
    })
}
