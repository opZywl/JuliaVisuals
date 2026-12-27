/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.module.watermark.IslandItem
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil

internal class MusicNowWidget(private val wm: WaterMarkModule) : Widget() {
    private val menu = wm.music.menu
    private val d = menu.draw
    private val s = menu.style
    private val strip = MusicStrip(wm.music, menu.view)
    private val card = MusicCard(wm.music, menu.view).also { it.start(!menu.isExample()) }
    private val under = IslandItem.Hit()
    private var unit = 1.0f

    override fun height(): Float = STAGE + NOTE

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        menu.refresh()
        card.buttons(!menu.isExample())
        Ui.gradientV(x, y, w, STAGE, RADIUS, TOP, BOTTOM)
        val size = card.size(s)
        unit = Math.min(1.0f, (w - 24.0f) / size[0])
        val wide = w / unit
        d.place(x, y, unit, unit)
        d.setOuterAlpha(Ui.alpha())
        strip.frame(dt, s, wm.rolling())
        strip.squeeze(d, s, wide - 16.0f - s.pad * 2.0f)
        val stripW = Math.min(wide - 16.0f, strip.measure(d, s) + s.pad * 2.0f)
        val stripX = (wide - stripW) / 2.0f
        s.span(stripX, stripW)
        d.shadow(stripX, PILL_Y + 2.5f, stripW, s.height, s.radius, 9.0f, SHADOW)
        d.roundRectUnclipped(stripX, PILL_Y, stripW, s.height, s.radius, s.bg)
        strip.draw(d, s, stripX + s.pad, PILL_Y + s.height / 2.0f)
        d.outlineUnclipped(stripX, PILL_Y, stripW, s.height, s.radius, 0.6f, s.outline)
        d.flush()
        val cardX = (wide - size[0]) / 2.0f
        val top = PILL_Y + s.height
        val cardY = top + (STAGE / unit - top - size[1]) / 2.0f
        s.span(cardX, size[0])
        under.clear()
        if (contains(mx, my) && my < y + STAGE) card.hit((mx - x) / unit, (my - y) / unit, s, under)
        d.shadow(cardX, cardY + 2.5f, size[0], size[1], s.radius, 10.0f, SHADOW)
        d.roundRectUnclipped(cardX, cardY, size[0], size[1], s.radius, s.bg)
        card.draw(d, s, cardX, cardY, size[0], size[1], 1.0f, 1.0f, 1.0f, under, dt)
        d.outlineUnclipped(cardX, cardY, size[0], size[1], s.radius, 0.6f, s.outline)
        d.flush()
        drawNote()
    }

    private fun drawNote() {
        val song = wm.music.song()
        val color: Int
        val text: String
        when {
            MusicPlayer.state() == MusicPlayer.State.UNAVAILABLE -> {
                color = Theme.TEXT_MUTED
                text = "Example. This needs Windows 10 or 11: the song comes from Windows' own media controls."
            }
            song != null -> {
                color = CONNECTED
                text = "Connected to ${song.player}. No login, and nothing leaves your computer."
            }
            else -> {
                color = WAITING
                text = "Example. Press play in Spotify and it connects by itself, with no login."
            }
        }
        val cy = y + STAGE + NOTE / 2.0f + 2.0f
        Ui.glow(x + 6.0f, cy, 15.0f, ColorUtil.withAlpha(color, (0.42f + 0.16f * Math.sin(ClientClock.seconds() * 3.0)).toFloat()))
        Ui.circle(x + 6.0f, cy, 2.6f, color)
        Ui.textMiddle(Ui.ellipsize(text, 8.0f, w - 18.0f, false), x + 14.0f, cy, 8.0f, Theme.TEXT_DIM, false)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my) || my >= y + STAGE) return false
        val at = IslandItem.Hit()
        if (!menu.isExample() && card.hit((mx - x) / unit, (my - y) / unit, s, at) && at.clickable) {
            card.click(at.action, (mx - x) / unit)
            wm.islandClick()
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? = if (contains(mx, my)) under.tooltip else null

    private companion object {
        const val STAGE = 158.0f
        const val PILL_Y = 11.0f
        const val NOTE = 18.0f
        const val RADIUS = 8.0f
        const val TOP = 0xFF4B3765.toInt()
        const val BOTTOM = 0xFF241C33.toInt()
        const val SHADOW = 0x66000000
        const val CONNECTED = 0xFF3DDC84.toInt()
        const val WAITING = 0xFFFFC46B.toInt()
    }
}
