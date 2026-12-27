/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.setting.WidgetSetting

internal class MusicNowSetting(private val wm: WaterMarkModule) : WidgetSetting("music.now", "Now Playing", "The song your player is on, and its buttons.") {
    override fun createWidget(): Widget = MusicNowWidget(wm)
}
