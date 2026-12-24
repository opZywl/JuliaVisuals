/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class CrosshairStyleSetting(private val element: CrosshairElement) : ModeSetting<CrosshairStyle>(
    "crosshair.style", "Style", "What the crosshair looks like: click a card.",
    CrosshairStyle::class.java, CrosshairStyle.CLASSIC
), HasWidget {
    init {
        style(Style.CARDS)
    }

    override fun createWidget(): Widget = CrosshairCardsWidget(element, this)
}
