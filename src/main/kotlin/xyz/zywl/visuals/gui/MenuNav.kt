/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.gui.layout.SectionLayouts
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.SettingStyle

object MenuNav {
    @JvmField
    var host: Host? = null

    @JvmStatic
    fun hasPage(module: Module, key: String?): Boolean = SectionLayouts.of(module).page(key) != null

    @JvmStatic
    fun openPage(module: Module?, key: String?): Boolean = host?.openPage(module, key) ?: false

    @JvmStatic
    fun openStylePage(module: Module?, style: SettingStyle?): Boolean = host?.openStylePage(module, style) ?: false

    interface Host {
        fun openPage(module: Module?, key: String?): Boolean

        fun openStylePage(module: Module?, style: SettingStyle?): Boolean
    }
}
