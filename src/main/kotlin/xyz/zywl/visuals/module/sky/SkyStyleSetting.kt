/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

class SkyStyleSetting(private val module: SkyModule) : ModeSetting<SkyStyle>(
    "style",
    "Sky",
    "The sky you see: click a card (it crossfades in).",
    SkyStyle::class.java,
    SkyStyle.MOLTEN_MARBLE
), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = SkyCardsWidget(module, this)
}
