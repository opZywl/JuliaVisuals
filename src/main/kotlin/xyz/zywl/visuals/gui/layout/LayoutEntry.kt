/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

import xyz.zywl.visuals.setting.Setting

class LayoutEntry internal constructor(
    @JvmField val setting: Setting?,
    @JvmField val link: LayoutPage?,
    @JvmField val depth: Int,
    @JvmField val parent: Setting?
) {
    @JvmField
    internal var group: LayoutGroup? = null

    fun group(): LayoutGroup? = group

    fun page(): LayoutPage? = group!!.page

    override fun toString(): String = setting?.id ?: "> ${link!!.key}"
}
