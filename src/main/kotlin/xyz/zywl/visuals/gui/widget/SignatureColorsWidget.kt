/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.function.BooleanSupplier
import kotlin.math.max
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.setting.WidgetSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class SignatureColorsWidget(private val source: Source) : Widget() {
    private val pill = Pill()

    override fun height(): Float = if (Density.compact()) Density.row() + 2.0f else 28.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val signature = source.selectedSignature()
        val inUse = signature.inUse()
        val pillY = y + (height() - Pill.H) / 2.0f
        val pillW = pill.layout(x, pillY, LABEL)
        pill.draw(LABEL, mx, my, dt, accent, false, !inUse)
        var dotX = x + pillW + 12.0f
        val centerY = y + height() / 2.0f
        val colors = signature.colors()
        val room = x + w - DOT_OUTER - dotX
        var step = 11.0f
        if (colors.size > 1 && (colors.size - 1) * step > room) {
            step = max(7.0f, room / (colors.size - 1))
        }
        for (color in colors) {
            Ui.circle(dotX, centerY, DOT_OUTER, Theme.OUTLINE)
            Ui.circle(dotX, centerY, 3.8f, color or OPAQUE)
            dotX += step
        }
        if (inUse && dotX + 2.0f + Ui.width(IN_USE, Density.small()) <= x + w) {
            Ui.textMiddle(IN_USE, dotX + 2.0f, centerY, Density.small(), Theme.TEXT_MUTED, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && pill.contains(mx, my)) {
            val signature = source.selectedSignature()
            if (!signature.inUse()) {
                signature.use()
                ModSounds.gui(Sfx.CLICK)
            }
            return true
        }
        return contains(mx, my)
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!pill.contains(mx, my)) {
            return null
        }
        val styleName = source.selectedStyleName()
        val material = if (source.selectedSignature().hasMaterial()) ", and its material back to the one it is made of" else ""
        return "Sets $styleName's colors back to its own, as Static colors$material (its other settings stay as they are)"
    }

    interface Source {
        fun selectedSignature(): Signature

        fun selectedStyleName(): String
    }

    companion object {
        private const val LABEL = "Use signature colors"
        private const val IN_USE = "In use"
        private const val DOT_OUTER = 4.6f
        private const val OPAQUE = 0xFF000000.toInt()

        @JvmStatic
        fun setting(source: Source): WidgetSetting =
            object : WidgetSetting(
                "signatureColors",
                "Use Signature Colors",
                "Sets the picked style's colors back to its own (as Static colors), and its material back to the one it is made of; its other settings stay as they are.",
            ) {
                override fun createWidget(): Widget = SignatureColorsWidget(source)
            }
                .group<WidgetSetting>("Colors")
                .keywords<WidgetSetting>("signature", "default colors", "reset colors", "original colors")
                .visibleWhen<WidgetSetting>(BooleanSupplier { !source.selectedSignature().isEmpty() })
    }
}
