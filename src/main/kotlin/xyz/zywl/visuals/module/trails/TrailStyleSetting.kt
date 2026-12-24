/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

internal class TrailStyleSetting(private val module: TrailsModule) : ModeSetting<TrailStyle>(
    "style",
    "Style",
    "The look of the trail: click a card for its settings (with Combine Styles, its switch runs it).",
    TrailStyle::class.java,
    TrailStyle.RIBBON
), HasWidget {
    init {
        style(ModeSetting.Style.CARDS)
    }

    override fun createWidget(): Widget = TrailCardsWidget(module)
}
