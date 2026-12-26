/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

interface SettingStyle {
    val tab: SettingStyle?
        get() = null

    fun styleName(): String

    fun isShown(): Boolean

    fun isActive(): Boolean

    fun isMultiple(): Boolean

    fun show()

    fun kind(): String = "style"

    fun kinds(): String = "styles"

    fun searchGroup(group: String?): String? = group

    fun foundElsewhereByNameOnly(): Boolean = false

    fun slideOffset(shown: Boolean, appear: Float): Float = 0.0f
}
