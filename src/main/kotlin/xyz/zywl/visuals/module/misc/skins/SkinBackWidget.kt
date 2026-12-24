/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class SkinBackWidget(private val skins: Skins) : Widget() {
    private val pill = Pill()

    override fun height(): Float = if (Density.compact()) Density.row() + 2.0f else 28.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val py = y + (height() - 20.0f) / 2.0f
        val pw = pill.layout(x, py, LABEL)
        pill.draw(LABEL, mx, my, dt, accent, false, true)
        val note = "Everyone sees your account's skin again; this one stays in the library"
        val nx = x + pw + 10.0f
        if (w - pw - 10.0f > 60.0f) {
            Ui.textMiddle(Ui.ellipsize(note, Density.small(), w - pw - 10.0f, false), nx, y + height() / 2.0f, Density.small(), Theme.TEXT_MUTED, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && pill.contains(mx, my)) {
            skins.wearAccount()
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return contains(mx, my)
    }

    override fun tooltip(mx: Float, my: Float): String? =
        if (pill.contains(mx, my)) "Turns Use a Custom Skin off: your account's skin shows again" else null

    private companion object {
        const val LABEL = "Back to my account skin"
    }
}
