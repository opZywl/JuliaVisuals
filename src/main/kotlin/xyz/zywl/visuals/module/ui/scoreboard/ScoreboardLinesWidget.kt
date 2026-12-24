/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.scoreboard

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ScoreboardLinesWidget(private val element: ScoreboardElement) : RowWidget() {
    private val texts = ArrayList<String?>()
    private var title: String? = ScoreboardElement.SAMPLE_TITLE
    private var sample = false
    private var hovers = FloatArray(0)

    private fun refresh() {
        texts.clear()
        val objective = ScoreboardElement.currentObjective()
        if (objective != null) {
            sample = false
            title = objective.displayName
            for (line in ScoreboardElement.linesOf(objective)) texts.add(line[0])
        } else {
            sample = true
            title = ScoreboardElement.SAMPLE_TITLE
            for (line in ScoreboardElement.SAMPLE) texts.add(line[0])
        }
        if (hovers.size != texts.size) hovers = FloatArray(texts.size)
    }

    private fun scope(): String =
        if (sample || element.allServers.get()) "*" else ScoreboardRules.scope(title)

    override fun height(): Float {
        refresh()
        return 18.0f + texts.size * ROW + 4.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        refresh()
        val where = when {
            sample -> "No scoreboard here: the sample's lines hide on every server"
            element.allServers.get() -> "Hiding on every server"
            else -> "Hiding on this server, for this scoreboard"
        }
        Ui.text(where, x, y + 2.0f, 8.0f, Theme.TEXT_MUTED)
        val boxY = y + HEAD
        val boxH = texts.size * ROW + 8.0f
        Ui.surface(x, boxY, w, boxH, 7.0f, Theme.SURFACE)
        HudFont.setOnLight(Theme.LIGHT)
        for (i in texts.indices) {
            val t = texts[i]
            val ry = boxY + 4.0f + i * ROW
            val over = mx >= x && mx < x + w && my >= ry && my < ry + ROW
            hovers[i] = Easing.approach(hovers[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (hovers[i] > 0.01f) {
                Ui.roundRect(x + 3.0f, ry, w - 6.0f, ROW, 4.0f, ColorUtil.withAlpha(Theme.TEXT, 0.05f * hovers[i]))
            }
            val quick = element.hiddenByQuickRule(t)
            val hidden = quick || element.rules.hidden(ScoreboardRules.scope(title), ScoreboardRules.normalize(t))
            drawEye(x + 12.0f, ry + 6.5f, !hidden, if (hidden) Theme.TEXT_MUTED else accent)
            val tx = x + 24.0f
            Ui.pushAlpha(if (hidden) 0.4f else 1.0f)
            val shown = if (ScoreboardRules.normalize(t).isEmpty()) "\u00a77\u00a7o(blank line)" else t
            HudFont.draw(shown, tx, ry + 2.0f, Theme.TEXT or -0x1000000, false)
            val tw = HudFont.width(shown)
            if (hidden) {
                Ui.rect(tx, ry + 6.5f - 0.5f, tw, 1.0f, ColorUtil.withAlpha(Theme.TEXT, 0.8f))
            }
            Ui.popAlpha()
            if (quick) Ui.text("quick rule", tx + tw + 6.0f, ry + 3.0f, 7.0f, Theme.TEXT_MUTED)
        }
        HudFont.setOnLight(false)
    }

    private fun rowAt(mx: Float, my: Float): Int {
        val boxY = y + HEAD
        for (i in texts.indices) {
            val ry = boxY + 4.0f + i * ROW
            if (mx >= x && mx < x + w && my >= ry && my < ry + ROW) return i
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val i = rowAt(mx, my)
        if (i >= 0) {
            val t = texts[i]
            if (element.hiddenByQuickRule(t)) {
                ModSounds.gui(Sfx.ERROR)
                return true
            }
            val normalized = ScoreboardRules.normalize(t)
            val currentScope = scope()
            val hidden = element.rules.hidden(ScoreboardRules.scope(title), normalized)
            element.rules.set(currentScope, normalized, !hidden)
            ModSounds.gui(if (hidden) Sfx.TOGGLE_ON else Sfx.TOGGLE_OFF)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = rowAt(mx, my)
        if (i < 0) return null
        val t = texts[i]
        if (element.hiddenByQuickRule(t)) return "Hidden by a quick rule below"
        val normalized = ScoreboardRules.normalize(t)
        val match = if (normalized.isEmpty()) "Blank lines" else "Matches lines like \"${normalized}\""
        return "$match (# is any number)"
    }

    private companion object {
        const val HEAD = 14.0f
        const val ROW = 13.0f

        fun drawEye(cx: Float, cy: Float, open: Boolean, color: Int) {
            val w = 10.0f
            val h = 6.0f
            Ui.outline(cx - w / 2.0f, cy - h / 2.0f, w, h, h / 2.0f, 1.1f, color)
            Ui.circle(cx, cy, 1.6f, color)
            if (!open) Ui.line(cx - 5.5f, cy + 4.0f, cx + 5.5f, cy - 4.0f, 1.2f, true, color)
        }
    }
}
