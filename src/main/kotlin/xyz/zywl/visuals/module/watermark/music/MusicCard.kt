/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.media.Song
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.module.watermark.IslandItem
import xyz.zywl.visuals.module.watermark.IslandPanel
import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.module.watermark.ModulesPanel
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class MusicCard(private val o: MusicItem, private val view: MusicView) : IslandPanel {
    private val title = SongLine()
    private val artist = SongLine()
    private val glow = FloatArray(3)
    private var art: MusicArt? = null
    @JvmField var upward = false
    @JvmField var aside = 0.5f
    private var tall = 0.0f
    private var goal = 0.0f
    private var pausing = 1.0f
    private var px = 0.0f
    private var py = 0.0f
    private var pw = 0.0f
    private var ph = 0.0f
    private var barX = 0.0f
    private var barW = 0.0f
    private var barY = 0.0f
    private var keysX = 0.0f
    private var keysY = 0.0f

    fun buttons(on: Boolean) {
        goal = if (on) 1.0f else 0.0f
    }

    fun start(on: Boolean) {
        buttons(on)
        tall = goal
        title.forget()
        artist.forget()
    }

    private fun mix(a: Float, b: Float): Float = a + (b - a) * tall

    fun size(s: IslandStyle): FloatArray {
        val k = s.font / 13.0f
        return floatArrayOf(mix(LOW_W, TALL_W) * k, mix(LOW_H, TALL_H) * k)
    }

    override fun measure(d: IslandDraw, s: IslandStyle, sw: Float, sh: Float, minW: Float, maxH: Float): FloatArray {
        val out = size(s)
        out[0] = Math.min(out[0], Math.max(120.0f, sw - 8.0f))
        return out
    }

    override fun draw(
        d: IslandDraw, s: IslandStyle, x: Float, y: Float, w: Float, h: Float,
        headerA: Float, rowsT: Float, rowsA: Float, hover: IslandItem.Hit, dt: Float
    ) {
        tint(d, s, x, y, w, h, headerA)
        val full = size(s)
        val wide = if (rowsA >= 1.0f && Math.abs(full[0] - w) < 1.5f) w else full[0]
        val high = if (Math.abs(full[1] - h) < 1.5f) h else full[1]
        drawAll(d, s, x + (w - wide) * aside, if (upward) y + h - high else y, wide, high, headerA, hover, dt)
        tall = Easing.approach(tall, goal, 14.0f, dt)
        if (Math.abs(tall - goal) < 0.002f) tall = goal
    }

    private fun drawAll(d: IslandDraw, s: IslandStyle, x: Float, y: Float, w: Float, h: Float, headerA: Float, hover: IslandItem.Hit, dt: Float) {
        px = x
        py = y
        pw = w
        ph = h
        val art = art ?: MusicArt(d, view).also { art = it }
        val song = view.song
        val colors = view.colors
        val k = s.font / 13.0f
        val base = d.getAlpha()
        d.setAlpha(base * headerA)
        val pad = PAD * k
        val side = Math.max(1.0f, h - pad * 2.0f)
        val cx = x + pad + side / 2.0f
        val cy = y + h / 2.0f
        d.glow(cx, cy, side * 1.8f, ColorUtil.withAlpha(colors.at(0.0f), 0.14f + 0.22f * view.motion.bass))
        if (o.look.get() == MusicLook.VINYL) art.vinyl(cx, cy, side / 2.0f) else art.cover(cx, cy, side, side * 0.17f)
        val left = x + pad * 2.2f + side
        val right = x + w - pad * 1.25f
        val bars = BARS * k
        val size = s.font * mix(1.0f, 1.06f)
        val room = Math.max(1.0f, right - left - bars - pad * 0.9f)
        val titleY = y + mix(16.0f, 19.0f) * k
        val artistY = titleY + mix(15.0f, 16.0f) * k
        title.set(song?.title?.ifEmpty { song.artist } ?: "Nothing playing", "")
        artist.set(if (song == null) "Press play in Spotify" else if (song.title.isEmpty()) song.player else song.artist.ifEmpty { song.player }, "")
        title.width(d, true, size, room)
        artist.width(d, false, s.small, room)
        title.update(dt, room, size, true)
        artist.update(dt, room, s.small, true)
        title.draw(d, true, size, left, titleY, room, true, s.text, s.dim)
        artist.draw(d, false, s.small, left, artistY, room, true, s.dim, s.dim)
        art.voice(right - bars, (titleY + artistY) / 2.0f, bars, bars * 0.84f)
        if (song != null) {
            if (tall > 0.02f) drawKeys(d, s, song, (left + right) / 2.0f, y + 57.0f * k, k, base * headerA, hover, dt)
            d.setAlpha(base * headerA)
            drawTime(d, s, song, left, right, y + h - mix(14.0f, 15.0f) * k, k, hover)
        }
        d.setAlpha(base)
    }

    private fun tint(d: IslandDraw, s: IslandStyle, x: Float, y: Float, w: Float, h: Float, headerA: Float) {
        view.colors.set(o.color.get(), s, x, w, ClientClock.seconds())
        val alpha = d.getAlpha() * headerA
        val r = Math.min(h / 2.0f, s.radius)
        Ui.gradientH(
            d.X(x), d.Y(y), d.L(w), d.L(h), d.L(r),
            ColorUtil.withAlpha(view.colors.at(0.0f), (if (s.light) 0.26f else 0.30f) * alpha), ColorUtil.withAlpha(view.colors.at(1.0f), 0.06f * alpha)
        )
    }

    private fun drawTime(d: IslandDraw, s: IslandStyle, song: Song, left: Float, right: Float, cy: Float, k: Float, hover: IslandItem.Hit) {
        val size = s.small * 0.88f
        if (!song.hasTime()) {
            barW = 0.0f
            d.textMiddle(false, size, song.player, left, cy, s.muted)
            return
        }
        val now = System.currentTimeMillis()
        val a = Song.clock(song.positionAt(now))
        val b = Song.clock(song.lengthMs)
        val slot = d.width(false, size, b.map { if (it in '0'..'9') '0' else it }.joinToString("")) + 7.0f * k
        d.textMiddle(false, size, a, left, cy, s.dim)
        d.textMiddle(false, size, b, right - d.width(false, size, b), cy, s.dim)
        barX = left + slot
        barW = Math.max(1.0f, right - left - slot * 2.0f)
        barY = cy
        val over = hover.action == ACT_SEEK
        val h = (if (over) 4.6f else 3.4f) * k
        val at = song.progressAt(now)
        d.roundRect(barX, cy - h / 2.0f, barW, h, h / 2.0f, ColorUtil.withAlpha(s.text, 0.16f))
        d.roundRect(barX, cy - h / 2.0f, Math.max(h, barW * at), h, h / 2.0f, view.colors.at(0.0f))
        if (tall > 0.02f && song.canSeek) {
            d.circle(barX + barW * at, cy, (if (over) 4.4f else 3.3f) * k * tall, if (s.light) view.colors.at(0.0f) else -1)
            ModulesPanel.control(d, barX, cy - 5.0f * k, barW, 10.0f * k, "song place")
        }
    }

    private fun drawKeys(d: IslandDraw, s: IslandStyle, song: Song, cx: Float, cy: Float, k: Float, alpha: Float, hover: IslandItem.Hit, dt: Float) {
        keysX = cx
        keysY = cy
        d.setAlpha(alpha * tall * tall)
        pausing = Easing.approach(pausing, if (song.playing) 1.0f else 0.0f, 18.0f, dt)
        key(d, s, Icon.PREV, cx - STEP * k, cy, k, hover.action == ACT_PREVIOUS, song.canGoBack, 0, dt)
        key(d, s, Icon.NEXT, cx + STEP * k, cy, k, hover.action == ACT_NEXT, song.canSkip, 1, dt)
        glow[2] = Easing.approach(glow[2], if (hover.action == ACT_TOGGLE) 1.0f else 0.0f, 18.0f, dt)
        val r = (12.0f + 0.8f * glow[2]) * k * (0.7f + 0.3f * tall)
        val color = view.colors.at(0.0f)
        d.circle(cx, cy, r, color)
        if (glow[2] > 0.01f) d.circle(cx, cy, r, ColorUtil.withAlpha(-1, 0.18f * glow[2]))
        val ink = if (ColorUtil.luminance(color) > 0.42f) 0xFF17141F.toInt() else -1
        val side = 12.0f * k
        symbol(d, Icon.PAUSE, cx, cy, side * (0.7f + 0.3f * pausing), ColorUtil.withAlpha(ink, pausing))
        symbol(d, Icon.PLAY, cx + 0.6f * k, cy, side * (1.0f - 0.3f * pausing), ColorUtil.withAlpha(ink, 1.0f - pausing))
        ModulesPanel.control(d, cx - 12.0f * k, cy - 12.0f * k, 24.0f * k, 24.0f * k, "song play")
    }

    private fun key(d: IslandDraw, s: IslandStyle, icon: Icon, cx: Float, cy: Float, k: Float, over: Boolean, works: Boolean, i: Int, dt: Float) {
        glow[i] = Easing.approach(glow[i], if (over && works) 1.0f else 0.0f, 18.0f, dt)
        val r = 11.0f * k
        if (glow[i] > 0.01f) d.circle(cx, cy, r, ColorUtil.withAlpha(s.text, 0.13f * glow[i]))
        symbol(d, icon, cx, cy, 13.0f * k, if (works) ColorUtil.lerp(s.dim, s.text, 0.45f + 0.55f * glow[i]) else ColorUtil.mulAlpha(s.muted, 0.55f))
        ModulesPanel.control(d, cx - r, cy - r, r * 2.0f, r * 2.0f, if (i == 0) "song back" else "song next")
    }

    private fun symbol(d: IslandDraw, icon: Icon, cx: Float, cy: Float, size: Float, color: Int) {
        val c = ColorUtil.mulAlpha(color, d.getAlpha())
        if (c ushr 24 > 0) IslandIcons.draw(icon, d.X(cx - size / 2.0f), d.Y(cy - size / 2.0f), d.L(size), c)
    }

    override fun hit(mx: Float, my: Float, s: IslandStyle, hit: IslandItem.Hit): Boolean {
        if (mx < px || mx > px + pw || my < py || my > py + ph) return false
        hit.set(null, px, py, pw, ph, 0, null, false)
        val song = view.song
        if (song == null || tall < 0.5f) return true
        val k = s.font / 13.0f
        val r = 13.0f * k
        val small = 12.0f * k
        val step = STEP * k
        when {
            near(mx, my, keysX, keysY, r) -> hit.set(null, keysX - r, keysY - r, r * 2.0f, r * 2.0f, ACT_TOGGLE, if (song.playing) "Pause" else "Play", true)
            song.canGoBack && near(mx, my, keysX - step, keysY, small) -> hit.set(null, keysX - step - small, keysY - small, small * 2.0f, small * 2.0f, ACT_PREVIOUS, "Previous song", true)
            song.canSkip && near(mx, my, keysX + step, keysY, small) -> hit.set(null, keysX + step - small, keysY - small, small * 2.0f, small * 2.0f, ACT_NEXT, "Next song", true)
            song.canSeek && barW > 1.0f && mx >= barX && mx <= barX + barW && Math.abs(my - barY) <= 6.0f * k ->
                hit.set(null, barX, barY - 5.0f * k, barW, 10.0f * k, ACT_SEEK, "Go to " + Song.clock(placeAt(mx, song)), true)
        }
        return true
    }

    private fun near(mx: Float, my: Float, cx: Float, cy: Float, r: Float): Boolean = (mx - cx) * (mx - cx) + (my - cy) * (my - cy) <= r * r

    private fun placeAt(mx: Float, song: Song): Long = (((mx - barX) / barW).coerceIn(0.0f, 1.0f) * song.lengthMs).toLong()

    fun click(action: Int, mx: Float) {
        when (action) {
            ACT_TOGGLE -> MusicPlayer.toggle()
            ACT_PREVIOUS -> MusicPlayer.previous()
            ACT_NEXT -> MusicPlayer.next()
            ACT_SEEK -> view.song?.let { if (barW > 1.0f) MusicPlayer.seek(placeAt(mx, it)) }
        }
    }

    companion object {
        const val ACT_TOGGLE = 700
        const val ACT_PREVIOUS = 701
        const val ACT_NEXT = 702
        const val ACT_SEEK = 703
        const val ACT_END = 710
        private const val LOW_W = 262.0f
        private const val LOW_H = 64.0f
        private const val TALL_W = 300.0f
        private const val TALL_H = 98.0f
        private const val PAD = 9.0f
        private const val BARS = 24.0f
        private const val STEP = 31.0f
    }
}
