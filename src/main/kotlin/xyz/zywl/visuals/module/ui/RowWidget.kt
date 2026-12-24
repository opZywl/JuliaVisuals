/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Setting

abstract class RowWidget : Widget() {
    @JvmField var row: Setting? = null

    override val isVisible: Boolean
        get() = row?.isVisible ?: true
}
