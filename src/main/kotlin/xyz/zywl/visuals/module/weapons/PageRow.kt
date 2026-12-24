/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.function.Supplier
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.WidgetSetting

internal class PageRow(
    id: String,
    name: String,
    description: String,
    private val widget: Supplier<Widget>
) : WidgetSetting(id, name, description) {
    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = widget.get()
}
