/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module

import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SettingStyle

class MiniSection internal constructor(
    private val owner: MiniSections,
    val id: String,
    val name: String,
    val icon: IslandIcons.Icon,
    private val dividerBefore: Boolean,
) : SettingStyle {
    var switch: BooleanSetting? = null
        set(value) {
            field = value?.sectionSwitch()
        }

    fun dividerBefore(): Boolean = dividerBefore

    fun module(): Module = owner.module

    fun on(): Boolean = owner.module.isEnabled && isActive()

    override fun styleName(): String = name

    override fun isShown(): Boolean = owner.current() === this

    override fun isActive(): Boolean = switch?.get() ?: true

    override fun isMultiple(): Boolean = true

    override fun show() {
        owner.select(this)
    }

    override fun kind(): String = "mini section"

    override fun kinds(): String = "mini sections"

    override fun toString(): String = id
}
