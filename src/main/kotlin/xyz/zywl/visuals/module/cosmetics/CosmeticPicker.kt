/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class CosmeticPicker<E : Enum<E>>(
    private val slot: CosmeticSlot<E>, id: String, name: String, description: String, type: Class<E>, value: E,
) : ModeSetting<E>(id, name, description, type, value), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = CosmeticCardsWidget(slot)
}
