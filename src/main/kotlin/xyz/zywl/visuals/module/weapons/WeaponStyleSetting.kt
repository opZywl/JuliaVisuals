/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.ModeSetting

class WeaponStyleSetting internal constructor(
    private val module: WeaponsModule,
    id: String,
    name: String,
    description: String
) : ModeSetting<WeaponOptions.WeaponStyle>(id, name, description, WeaponOptions.WeaponStyle::class.java, WeaponOptions.WeaponStyle.HD), HasWidget {
    override fun createWidget(): Widget = StylePickerWidget(module, this)
}
