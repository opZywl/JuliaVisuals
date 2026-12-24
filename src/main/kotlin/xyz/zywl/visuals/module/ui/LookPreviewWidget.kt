/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.module.watermark.WaterMarkModule

internal class LookPreviewWidget(private val module: UiModule?) : Widget() {
    private val board = HudLook()
    private val chat = HudLook()
    private val pill = HudLook()

    override fun height(): Float = 104.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val top = y + 4.0f
        val h = height() - 8.0f
        Ui.gradientV(x, top, w, h, 8.0f, -8804632, -10580930)
        updateLook(board, dt)
        updateLook(chat, dt)
        updateLook(pill, dt)
        pill.glass = false
        chat.glass = false
        board.glass = false

        val alpha = Ui.alpha()
        HudFont.setOnLight(board.colors.light)
        var bw = 0.0f
        for (line in BOARD) bw = Math.max(bw, HudFont.width(line))
        val bh = BOARD.size * 10.0f + 8.0f
        bw += 12.0f
        val bx = x + w - bw - 10.0f
        val by = top + (h - bh) / 2.0f
        HudPanel.background(bx, by, bw, bh, board.radius, board, alpha)
        for ((i, line) in BOARD.withIndex()) {
            val ty = by + 4.0f + i * 10.0f
            if (i == 0) {
                HudFont.drawCentered(line, bx + bw / 2.0f, ty, board.colors.text or OPAQUE, false)
            } else {
                HudFont.draw(line, bx + 6.0f, ty, board.colors.text or OPAQUE, false)
            }
        }
        HudPanel.foreground(bx, by, bw, bh, board.radius, board, alpha)

        val cw = HudFont.width(CHAT) + 12.0f
        val ch = 13.0f
        val cx = x + 10.0f
        val cy = top + h - ch - 10.0f
        HudPanel.background(cx, cy, cw, ch, chat.radius, chat, alpha)
        HudFont.draw(CHAT, cx + 6.0f, cy + 2.5f, chat.colors.text or OPAQUE, !chat.colors.light)
        HudPanel.foreground(cx, cy, cw, ch, chat.radius, chat, alpha)

        val pw = HudFont.width(PILL) + 16.0f
        val ph = 15.0f
        val pxl = x + 10.0f
        val pyl = top + 10.0f
        HudPanel.background(pxl, pyl, pw, ph, ph / 2.0f, pill, alpha)
        HudFont.draw(PILL, pxl + 8.0f, pyl + 3.5f, pill.colors.text or OPAQUE, false)
        HudPanel.foreground(pxl, pyl, pw, ph, ph / 2.0f, pill, alpha)
        HudFont.setOnLight(false)
        Ui.textMiddle("The island's look, glint and the mod font", x + 10.0f, top + h / 2.0f, 8.0f, -6050627, false)
    }

    private companion object {
        const val OPAQUE = -0x1000000
        val BOARD = arrayOf(
            "\u00a7e\u00a7lZYWL \u00a7r\u00a77\u00a7o(sample)",
            "\u00a7fKills: \u00a7a12",
            "\u00a7fMap: \u00a7bGlacier",
            "\u00a7c\u2764 \u00a7f20  \u00a76\u272b \u00a77Rank  \u00a7d\u2694",
            "\u00a7nunderline\u00a7r \u00a7mstrike\u00a7r \u00a7kobfus\u00a7r"
        )
        const val CHAT = "\u00a77<\u00a7bSteve\u00a77> \u00a7fhello \u00a7e\u00a7lworld\u00a7r \u00a7a\u00a7o:)"
        const val PILL = "\u00a7d\u00a7lFV \u00a78\u00b7 \u00a7fThemed"

        fun updateLook(look: HudLook, dt: Float) {
            look.update(
                HudLook.Mode.SAME, true, 0.85f, 4.0f, true, WaterMarkModule.GlassMode.OFF,
                HudLook.Glint.SAME, Ui.px, dt
            )
        }
    }
}
