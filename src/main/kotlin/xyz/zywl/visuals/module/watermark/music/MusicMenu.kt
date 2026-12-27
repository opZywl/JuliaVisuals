/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.setting.ColorSetting

internal class MusicMenu(private val wm: WaterMarkModule, private val o: MusicItem) {
    @JvmField val draw = IslandDraw()
    @JvmField val style = IslandStyle()
    @JvmField val view = MusicView(CoverTexture.MENU)
    private val art = MusicArt(draw, view)
    private var frame = -1L
    private var last = 0L

    fun isExample(): Boolean = o.song() == null

    fun refresh() {
        val now = ClientClock.nanos()
        if (frame == GameClock.frame() && now == last) return
        val dt = if (last == 0L) 0.0f else ((now - last) / 1.0e9f).coerceIn(0.0f, 0.1f)
        frame = GameClock.frame()
        last = now
        wm.ensureTicked()
        if (!wm.isShown(o)) o.tick()
        val real = o.song()
        view.song = real ?: ExampleSong.song(System.currentTimeMillis())
        view.covers.show(if (real == null) ExampleSong.cover() else MusicPlayer.cover())
        style.size(13.0f)
        val clock = ColorSetting.clock()
        style.colors(Core.instance!!.theme.get(), wm.accentNow(clock), 1.0f, dt)
        style.palette(wm.accent, wm.gradientsAcross(), clock)
        view.motion.update(dt, true, real != null && real.playing && o.follow.get(), ClientClock.seconds())
    }

    fun drawLook(look: MusicLook, x: Float, y: Float, w: Float, h: Float) {
        refresh()
        val size = Math.min(h * 0.92f, w / look.wide)
        draw.place(x, y, 1.0f, 1.0f)
        draw.setOuterAlpha(Ui.alpha())
        style.span(0.0f, w)
        val left = Math.min(2.0f, (w - size * look.wide) / 2.0f)
        view.colors.set(o.color.get(), style, left, size * look.wide, ClientClock.seconds())
        art.draw(look, left, h / 2.0f, size)
        draw.flush()
    }
}
