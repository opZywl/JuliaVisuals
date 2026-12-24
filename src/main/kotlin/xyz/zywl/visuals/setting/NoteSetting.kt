/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import xyz.zywl.visuals.gui.widget.NoteWidget
import xyz.zywl.visuals.gui.widget.Widget

class NoteSetting(id: String, text: String) : WidgetSetting(id, "", text) {
    override fun createWidget(): Widget = NoteWidget(this)
}
