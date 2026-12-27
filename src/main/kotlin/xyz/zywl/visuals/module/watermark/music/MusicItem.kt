/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.media.PlayerSource
import xyz.zywl.visuals.media.Song
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.module.watermark.IslandItem
import xyz.zywl.visuals.module.watermark.IslandStyle
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

internal class MusicItem(wm: WaterMarkModule) : IslandItem(
    wm, "music", "Music", "The song Spotify (or another player) is playing, with bars that follow its sound.", Icon.NOTE
) {
    @JvmField val now: Setting = option(MusicNowSetting(wm))
    @JvmField val look: ModeSetting<MusicLook> = option(
        ModeSetting("music.look", "Look", "What moves before the title.", MusicLook::class.java, MusicLook.BARS)
            .style(ModeSetting.Style.CARDS)
            .keywords<ModeSetting<MusicLook>>("spotify", "song", "equalizer", "visualizer", "vinyl", "cover", "bars")
    )
    @JvmField val color: ModeSetting<MusicColor> = option(
        ModeSetting("music.color", "Color", "Where its colors come from.", MusicColor::class.java, MusicColor.COVER)
    )
    @JvmField val text: ModeSetting<MusicText> = option(
        ModeSetting("music.text", "Text", "What is written next to it.", MusicText::class.java, MusicText.TITLE)
    )
    @JvmField val room: SliderSetting = option(
        SliderSetting("music.room", "Text Width", "The most space the text takes (at 1080p; grows with the font size).", 50.0, 320.0, 130.0, 5.0).unit(" px")
            .visibleWhen(BooleanSupplier { text.get() != MusicText.NOTHING })
    )
    @JvmField val scroll: BooleanSetting = option(
        BooleanSetting("music.scroll", "Scroll Long Titles", "A title that does not fit slides by; off: it ends in \u2026", true)
            .visibleWhen(BooleanSupplier { text.get() != MusicText.NOTHING })
    )
    @JvmField val tail: BooleanSetting = option(
        BooleanSetting("music.tail", "Bars After the Title", "Small bars at the end, for the looks without bars of their own.", true)
            .visibleWhen(BooleanSupplier { !look.get().hasBars() })
    )
    @JvmField val time: ModeSetting<MusicTime> = option(
        ModeSetting("music.time", "Time", "How far the song is.", MusicTime::class.java, MusicTime.OFF)
    )
    @JvmField val progress: ModeSetting<MusicProgress> = option(
        ModeSetting("music.progress", "Progress", "Shows how far the song is without numbers.", MusicProgress::class.java, MusicProgress.OFF)
    )
    @JvmField val news: ModeSetting<MusicNews> = option(
        ModeSetting("music.news", "New Song", "What the island does when the song changes.", MusicNews::class.java, MusicNews.CARD)
    )
    @JvmField val newsTime: SliderSetting = option(
        SliderSetting("music.newsTime", "Card Time", "How long the card stays open.", 2.0, 10.0, 4.0, 0.5).unit(" s")
            .visibleWhen(BooleanSupplier { news.get() == MusicNews.CARD })
    )
    @JvmField val source: ModeSetting<PlayerSource> = option(
        ModeSetting("music.source", "Player", "Whose song it shows.", PlayerSource::class.java, PlayerSource.SPOTIFY_FIRST)
            .keywords<ModeSetting<PlayerSource>>("spotify", "youtube", "browser", "app")
    )
    @JvmField val paused: ModeSetting<MusicPaused> = option(
        ModeSetting("music.paused", "When Paused", "What happens when you pause the song.", MusicPaused::class.java, MusicPaused.SOON)
    )
    @JvmField val follow: BooleanSetting = option(
        BooleanSetting(
            "music.follow", "Follow the Sound",
            "The bars move with the player's own sound, never the game's. It is only measured while it plays: nothing is recorded, saved or sent. Off: they dance by themselves.", true
        ).unavailableWhen(Supplier<String> { wm.musicUnavailableReason() })
    )

    @JvmField val view = MusicView(CoverTexture.ISLAND)
    private val strip = MusicStrip(this, view)
    @JvmField val menu = MusicMenu(wm, this)
    private var ready = false
    private var pausedAt = 0L
    private var freshAt = 0L
    private var cardUntil = 0L

    override fun available(): Boolean {
        val s = view.song ?: return false
        if (s.playing) return true
        return when (paused.get()) {
            MusicPaused.KEEP -> true
            MusicPaused.HIDE -> false
            MusicPaused.SOON -> System.currentTimeMillis() - pausedAt < SOON_MS
        }
    }

    override fun panelValue(): String = view.song?.let(::label) ?: if (MusicPlayer.state() == MusicPlayer.State.UNAVAILABLE) "Not on this system" else "Nothing playing"

    override fun panelDescription(): String = "The song playing"

    fun song(): Song? = view.song

    override fun tick() {
        MusicPlayer.want(source.get(), follow.get())
        val before = view.song
        val s = MusicPlayer.song()
        val nowMs = System.currentTimeMillis()
        if (s != null && s.playing) pausedAt = 0L else if (pausedAt == 0L) pausedAt = nowMs
        if (s == null) freshAt = 0L
        else if (!s.sameTrack(before)) {
            if (ready && s.playing) freshAt = nowMs
            if (before != null) resetHeld()
            if (ready && before != null && before.app != s.app && news.get() != MusicNews.CARD && heard()) wm.playerChanged(s.player)
        }
        view.song = s
        view.covers.show(if (s == null) null else MusicPlayer.cover())
        ready = MusicPlayer.state() == MusicPlayer.State.READY
        if (freshAt != 0L && s != null && (MusicPlayer.coverIsNew() || nowMs - freshAt > COVER_WAIT_MS)) {
            freshAt = 0L
            if (s.playing && heard()) announce(s)
        }
    }

    private fun heard(): Boolean = wm.isEnabled && wm.isShown(this)

    private fun announce(s: Song) {
        when (news.get()) {
            MusicNews.CARD -> {
                cardUntil = ClientClock.millis() + Math.round(newsTime.get() * 1000.0)
                wm.songCard()
            }
            MusicNews.MESSAGE -> wm.songMessage(label(s))
            MusicNews.OFF -> Unit
        }
    }

    fun wantsCard(nowMs: Long): Boolean = nowMs < cardUntil && view.song != null

    fun holdCard(nowMs: Long) {
        if (nowMs < cardUntil) cardUntil = Math.max(cardUntil, nowMs + HOLD_MS)
    }

    fun closeCard() {
        cardUntil = 0L
    }

    fun forget() {
        view.song = null
        ready = false
        freshAt = 0L
        cardUntil = 0L
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        move(dt)
        strip.frame(dt, s, wm.rolling())
    }

    fun move(dt: Float) {
        view.motion.update(dt, view.song?.playing == true, follow.get(), ClientClock.seconds())
    }

    override fun measure(d: IslandDraw, s: IslandStyle): Float = strip.measure(d, s)

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        strip.draw(d, s, x, cy)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        val playing = view.song ?: return false
        hit.set(this, x - s.pad, cy - s.height / 2.0f, full, s.height, 1, short(label(playing)) + "  (click for the player)", true)
        return true
    }

    override fun click(hit: Hit, mx: Float, my: Float) {
        wm.openPlayer(true)
    }

    companion object {
        private const val SOON_MS = 10_000L
        private const val COVER_WAIT_MS = 900L
        private const val HOLD_MS = 900L
        private const val LONGEST = 70

        private fun short(text: String): String = if (text.length <= LONGEST) text else text.substring(0, LONGEST).trimEnd() + "\u2026"

        fun label(s: Song): String = when {
            s.title.isEmpty() -> s.artist.ifEmpty { s.player }
            s.artist.isEmpty() -> s.title
            else -> s.title + "  \u00b7  " + s.artist
        }
    }
}
