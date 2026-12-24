/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class FinishWidget(private val setting: FinishSetting) : Widget() {
    private val chips = ChipRow()
    private val labels: Array<String>
    private val dots: IntArray
    private val withDot: BooleanArray
    private val selected: BooleanArray

    init {
        val options = setting.options()
        val count = options.size
        dots = IntArray(count)
        withDot = BooleanArray(count)
        selected = BooleanArray(count)
        labels = Array(count) { i ->
            val finish = options[i]
            dots[i] = if (finish === WeaponOptions.Finish.CUSTOM) 0 else finish.swatch
            withDot[i] = finish !== WeaponOptions.Finish.CUSTOM
            finish.displayName
        }
    }

    override fun height(): Float {
        chips.layout(x, y + 22.0f, w, labels, withDot)
        return 22.0f + chips.height + 6.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        chips.layout(x, y + 22.0f, w, labels, withDot)
        Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
        val options = setting.options()
        for (i in options.indices) selected[i] = options[i] === setting.get()
        chips.draw(labels, selected, null, dots, mx, my, dt, accent)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        val i = chips.at(mx, my)
        if (i >= 0) {
            setting.set(setting.options()[i])
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val i = chips.at(mx, my)
        return if (i >= 0) setting.options()[i].description else setting.description
    }
}
