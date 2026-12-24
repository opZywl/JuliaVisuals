/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.widget

import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class HeaderWidget(
    title: String,
    private val members: List<Setting>,
    private val key: String?,
    private val collapsible: Boolean,
    private val collapsedByDefault: Boolean,
) : Widget() {
    private val title = title.uppercase(Locale.ROOT)
    private var countInTitle = false
    private var styleInTitle = false
    private var turn = -1.0f

    constructor(title: String, members: List<Setting>) : this(title, members, title, false, false)

    var isCollapsed: Boolean
        get() {
            if (!collapsible) {
                return false
            }
            return MenuMemory.folded(key) ?: collapsedByDefault
        }
        set(collapsed) {
            if (collapsible) {
                MenuMemory.folded(key, collapsed)
            }
        }

    fun countInTitle(): HeaderWidget {
        countInTitle = true
        return this
    }

    fun styleInTitle(): HeaderWidget {
        styleInTitle = true
        return this
    }

    fun titleForTest(): String = title

    private fun suffix(): String {
        if (countInTitle) {
            return " (${count()})"
        }
        if (styleInTitle) {
            for (member in members) {
                val owner = member.owner
                if (owner != null && member.isVisible) {
                    return "  \u00b7  " + owner.styleName().uppercase(Locale.ROOT)
                }
            }
        }
        return ""
    }

    private fun count(): Int = members.count { it.isVisible }

    override fun height(): Float = Density.header()

    override val isVisible: Boolean
        get() = members.any { it.isVisible }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val headerH = height()
        val textY = y + headerH / 2.0f - 2.0f
        val textSize = Density.headerText()
        val folded = isCollapsed
        if (collapsible) {
            animateHover(contains(mx, my), dt)
            val turnTarget = if (folded) 0.0f else 1.0f
            turn = if (turn < 0.0f) turnTarget else Easing.approach(turn, turnTarget, 16.0f, dt)
            if (hover > 0.01f) {
                Ui.roundRect(x - 6.0f, y + 2.0f, w + 12.0f, headerH - 4.0f, 6.0f, ColorUtil.mulAlpha(Theme.SURFACE_HOVER, hover))
            }
            Ui.registerControl(x - 6.0f, y + 2.0f, w + 12.0f, headerH - 4.0f, "group $title")
        }
        val dotScale = textSize / 8.2f
        Ui.glow(x + 3.0f, textY + 0.5f, 14.0f * dotScale, ColorUtil.withAlpha(accent, 0.35f))
        Ui.circle(x + 3.0f, textY + 0.5f, 2.2f * dotScale, accent or OPAQUE)
        val textColor = if (collapsible) ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, hover) else Theme.TEXT_DIM
        Ui.textMiddle(title, x + 11.0f, textY, textSize, textColor, true)
        var titleW = Ui.widthBold(title, textSize)
        val suffix = suffix()
        if (suffix.isNotEmpty()) {
            Ui.textMiddle(suffix, x + 11.0f + titleW, textY, textSize, Theme.TEXT_MUTED, true)
            titleW += Ui.widthBold(suffix, textSize)
        }
        var lineEnd = x + w
        if (collapsible) {
            chevron(x + w - 5.0f, textY + 0.5f, 3.2f, turn, ColorUtil.lerp(Theme.TEXT_MUTED, accent, 0.4f + 0.6f * hover))
            lineEnd -= 16.0f
            if (folded && !countInTitle) {
                val hidden = count().toString() + if (count() == 1) " setting" else " settings"
                val hiddenW = Ui.width(hidden, 7.6f)
                Ui.textMiddle(hidden, lineEnd - hiddenW, textY, 7.6f, Theme.TEXT_MUTED, false)
                lineEnd -= hiddenW + 8.0f
            }
        }
        val lineStart = x + 17.0f + titleW
        Ui.rect(lineStart, textY, max(0.0f, lineEnd - lineStart), 0.6f, Theme.DIVIDER)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (collapsible && button == 0 && contains(mx, my)) {
            isCollapsed = !isCollapsed
            ModSounds.gui(if (isCollapsed) Sfx.CLICK else Sfx.DROPDOWN)
            return true
        }
        return false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!collapsible || !contains(mx, my)) {
            return null
        }
        return if (isCollapsed) "Click to show these settings" else "Click to fold these settings away"
    }

    private companion object {
        private const val OPAQUE = 0xFF000000.toInt()

        private fun chevron(centerX: Float, centerY: Float, size: Float, turn: Float, color: Int) {
            val angle = turn.toDouble() * Math.PI / 2.0
            val dx = cos(angle)
            val dy = sin(angle)
            for (i in 0..6) {
                val k = i / 6.0f
                val offset = (k * size).toDouble() * 1.1 * 0.7071
                val along = size.toDouble() * 0.55 - offset
                for (sign in -1..1 step 2) {
                    val px = (centerX.toDouble() + dx * along - dy * offset * sign).toFloat()
                    val py = (centerY.toDouble() + dy * along + dx * offset * sign).toFloat()
                    Ui.circle(px, py, 0.75f, color)
                }
            }
        }
    }
}
