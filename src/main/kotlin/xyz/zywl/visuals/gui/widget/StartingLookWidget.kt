/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.Locale
import java.util.function.Supplier
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class StartingLookWidget @JvmOverloads constructor(
    private val targets: Supplier<List<SliderSetting>>,
    private val custom: Module.StartingLooks? = null,
) : Widget() {
    private val chipHover = FloatArray(NAMES.size)
    private val chipX = FloatArray(NAMES.size)
    private var chipW = 0.0f
    private var chipY = 0.0f
    private var chipH = 0.0f
    private var shownLabel = LABEL

    fun targetsNow(): List<SliderSetting> {
        if (custom == null) {
            return targets.get()
        }
        if (!custom.withPage()) {
            return custom.targets()
        }
        val all = ArrayList<SliderSetting>(targets.get())
        for (slider in custom.targets()) {
            if (slider !in all && slider.isVisible) {
                all.add(slider)
            }
        }
        return all
    }

    private fun valueOf(slider: SliderSetting, look: Int): Double =
        if (custom != null) custom.value(slider, look) else value(slider, look)

    fun apply(look: Int) {
        for (slider in targetsNow()) {
            slider.set(valueOf(slider, look))
        }
    }

    fun current(): Int {
        val sliders = targetsNow()
        if (sliders.isEmpty()) {
            return -1
        }
        for (look in NAMES.indices) {
            val matches = sliders.all { slider ->
                val want = valueOf(slider, look)
                val steps = Math.round((want - slider.min) / slider.step).toDouble()
                val snapped = Math.max(slider.min, Math.min(slider.max, slider.min + steps * slider.step))
                !(Math.abs(slider.get() - snapped) > slider.step * 0.51)
            }
            if (matches) {
                return look
            }
        }
        return -1
    }

    private fun chipsWidth(): Float = widestChip(chipText()) * 3.0f + 8.0f

    private fun wrapped(): Boolean = w > 0.0f && chipsWidth() + 8.0f + MIN_LABEL > w

    override fun height(): Float = if (wrapped()) rowH() + chipHeight() + 4.0f else rowH()

    override val isVisible: Boolean
        get() = targetsNow().isNotEmpty()

    private fun layout() {
        chipH = chipHeight()
        chipY = if (wrapped()) y + rowH() else y + (height() - chipH) / 2.0f
        chipW = widestChip(chipText())
        var right = x + w
        for (i in NAMES.indices.reversed()) {
            chipX[i] = right - chipW
            right = chipX[i] - CHIP_GAP
        }
    }

    private fun chipAt(mx: Float, my: Float): Int {
        if (my < chipY || my >= chipY + chipH) {
            return -1
        }
        for (i in NAMES.indices) {
            if (mx >= chipX[i] && mx < chipX[i] + chipW) {
                return i
            }
        }
        return -1
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        layout()
        val wrap = wrapped()
        val labelY = y + rowH() / 2.0f
        val chipsMidY = chipY + chipH / 2.0f
        val textSize = chipText()
        val labelSize = Density.text()
        val lit = current()
        val room = if (wrap) w else chipX[0] - 8.0f - x
        shownLabel = Ui.ellipsize(LABEL, labelSize, room, false)
        Ui.textMiddle(shownLabel, x, labelY, labelSize, Theme.TEXT, false)
        if (lit < 0 && shownLabel == LABEL) {
            val noteX = x + Ui.width(LABEL, labelSize) + 6.0f
            val own = "· your own"
            if (noteX + Ui.width(own, Density.small()) <= x + room) {
                Ui.textMiddle(own, noteX, labelY, Density.small(), Theme.TEXT_MUTED, false)
            }
        }
        val over = chipAt(mx, my)
        for (i in NAMES.indices) {
            chipHover[i] = Easing.approach(chipHover[i], if (over == i) 1.0f else 0.0f, 16.0f, dt)
            val cx = chipX[i]
            val on = lit == i
            Ui.registerControl(cx, chipY, chipW, chipH, "look " + NAMES[i])
            if (on) {
                Ui.roundRect(cx, chipY, chipW, chipH, chipH / 2.0f, ColorUtil.lerp(Theme.ACCENT_SOFT, Theme.ACCENT_SOFT_HOVER, chipHover[i]))
                Ui.accentOutline(cx, chipY, chipW, chipH, chipH / 2.0f, 1.0f, accent)
            } else {
                Ui.surface(cx, chipY, chipW, chipH, chipH / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
            }
            val name = NAMES[i]
            val nameColor = if (on) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, chipHover[i])
            Ui.textMiddle(name, cx + (chipW - Ui.width(name, textSize)) / 2.0f, chipsMidY, textSize, nameColor, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) {
            return false
        }
        layout()
        val look = chipAt(mx, my)
        if (look < 0) {
            return false
        }
        apply(look)
        ModSounds.gui(Sfx.SELECT)
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        layout()
        val look = chipAt(mx, my)
        if (look >= 0) {
            return if (custom != null) custom.tooltip(look) else TIPS[look]
        }
        if (!contains(mx, my)) {
            return null
        }
        val prefix = if (shownLabel == LABEL) "" else "Starting look: "
        val text = if (custom != null) {
            custom.rowTooltip()
        } else {
            "A starting point for this section's sizes, strengths and motion; colors are never changed"
        }
        return prefix + text
    }

    companion object {
        const val SUBTLE = 0
        const val BALANCED = 1
        const val INTENSE = 2
        private const val LABEL = "Starting look"
        private const val MIN_LABEL = 46.0f
        private const val CHIP_GAP = 4.0f
        private val NAMES = arrayOf("Subtle", "Balanced", "Intense")
        private val TIPS = arrayOf(
            "Smaller, softer, calmer: sizes, strengths and motion a third of the way down (colors stay as they are)",
            "Every size, strength and motion setting at its default (colors stay as they are)",
            "Bigger, stronger, livelier: sizes, strengths and motion a third of the way up (colors stay as they are)",
        )

        @JvmStatic
        fun tip(look: Int): String = TIPS[look]

        @JvmStatic
        fun notAStrength(s: SliderSetting): Boolean {
            if (s.min < 0.0) {
                return true
            }
            when (s.unit.trim { it <= ' ' }.lowercase(Locale.ROOT)) {
                "s", "ms", "sec", "ticks", "°" -> return true
            }
            val text = "${s.id} ${s.label}".lowercase(Locale.ROOT)
            return text.contains("fade") || text.contains("linger") || text.contains("delay") || text.contains("duration") ||
                text.contains("time") || text.contains("direction") || text.contains("angle") || text.contains("offset")
        }

        @JvmStatic
        fun value(s: SliderSetting, look: Int): Double {
            val base = s.default
            return when (look) {
                SUBTLE -> base + (s.min - base) / 3.0
                INTENSE -> base + (s.max - base) / 3.0
                else -> base
            }
        }

        private fun rowH(): Float = if (Density.compact()) Density.row() + 2.0f else 30.0f

        private fun chipHeight(): Float = if (Density.compact()) Density.control() + 1.0f else 20.0f

        private fun chipText(): Float = if (Density.dense()) 7.6f else if (Density.compact()) 8.0f else 9.0f

        private fun widestChip(textSize: Float): Float {
            var widest = 0.0f
            for (name in NAMES) {
                widest = Math.max(widest, Ui.width(name, textSize) + 16.0f)
            }
            return widest
        }
    }
}
