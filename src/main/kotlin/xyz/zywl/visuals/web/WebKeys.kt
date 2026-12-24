/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.Setting

object WebKeys {
    const val GENERAL = "settings."
    const val ACTIVE = "active"

    @JvmStatic
    fun section(m: Module): String = WebValues.id(m.id)

    @JvmStatic
    fun key(m: Module?, s: Setting): String = (if (m == null) GENERAL else section(m) + ".") + s.id
}
