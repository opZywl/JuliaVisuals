/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import kotlin.math.min
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class SegmentedWidget(private val setting: ModeSetting<*>) : Widget() {
    private val labels: Array<String>
    private val control = Segmented()
    private val choice: ChoiceControl
    private val preview = PreviewButton()

    init {
        val values = setting.values
        labels = Array(values.size) { ModeSetting.displayName(values[it]) }
        choice = ChoiceControl(setting, labels)
    }

    private fun fitsInline(): Boolean {
        val labelW = Ui.width(setting.label, LABEL_SIZE) + (if (setting.preview != null) PREVIEW_W else 0.0f)
        return labelW + 14.0f + Segmented.preferredWidth(labels) <= w
    }

    override fun height(): Float {
        if (Density.compact()) {
            return Density.row()
        }
        return if (fitsInline()) 28.0f else 46.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun controlX(): Float = if (fitsInline()) x + w - controlW() else x

    private fun controlY(): Float = if (fitsInline()) y + 4.0f else y + 22.0f

    private fun controlW(): Float = if (fitsInline()) min(w * 0.66f, Segmented.preferredWidth(labels)) else w

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        if (Density.compact()) {
            animateHover(contains(mx, my), dt)
            choice.render(this, setting.label, if (setting.preview != null) preview else null, hover, mx, my, dt, accent)
            return
        }
        val oneLine = fitsInline()
        if (oneLine) {
            Ui.textMiddle(setting.label, x, y + 14.0f, LABEL_SIZE, Theme.TEXT, false)
        } else {
            Ui.text(setting.label, x, y + 4.0f, LABEL_SIZE, Theme.TEXT)
        }
        if (setting.preview != null) {
            preview.render(x + Ui.width(setting.label, LABEL_SIZE) + 13.0f, if (oneLine) y + 14.0f else y + 9.5f, mx, my, dt)
        }
        control.render(controlX(), controlY(), controlW(), CONTROL_H, labels, setting.index, mx, my, dt, accent)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        val playPreview = setting.preview
        if (button == 0 && playPreview != null && preview.contains(mx, my)) {
            playPreview.run()
            return true
        }
        if (Density.compact()) {
            return choice.mouseDown(this, mx, my, button)
        }
        val option = Segmented.hit(controlX(), controlY(), controlW(), CONTROL_H, labels.size, mx, my)
        if (button == 0 && option >= 0) {
            if (option != setting.index) {
                setting.index = option
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (setting.preview != null && preview.contains(mx, my)) {
            return PreviewButton.tooltip()
        }
        if (Density.compact()) {
            return choice.tooltip(this, mx, my)
        }
        return if (contains(mx, my)) setting.description else null
    }

    private companion object {
        private const val PREVIEW_W = 22.0f
        private const val LABEL_SIZE = 10.0f
        private const val CONTROL_H = 20.0f
    }
}
