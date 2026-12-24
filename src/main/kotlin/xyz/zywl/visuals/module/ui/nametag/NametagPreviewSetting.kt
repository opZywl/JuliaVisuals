/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.WidgetSetting

internal class NametagPreviewSetting(private val element: NametagElement) : WidgetSetting(
    "nametag.preview",
    "Preview",
    "Names as they look in game; the buttons try sneaking, a wall and distance.",
) {
    override fun createWidget(): Widget = NametagPreviewWidget(element).also { it.row = this }
}
