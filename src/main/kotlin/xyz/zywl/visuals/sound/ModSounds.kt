/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.sound

import net.minecraft.client.Minecraft
import net.minecraft.client.audio.SoundCategory
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Core
import java.util.ArrayDeque
import java.util.Collections
import java.util.Locale
import java.util.Random

object ModSounds {
    private const val SAME_SOUND_GAP_MS = 40L
    private const val SLIDER_TICK_GAP_MS = 50L
    private const val MAX_PLAYING = 4
    private const val MAX_VARIANTS = 12
    private var settings: SoundSettings? = null
    private val lastPlayed = LongArray(Sfx.values().size)
    private val playing = ArrayDeque<ModSound>()
    private val RANDOM = Random()
    private val lastVariant = HashMap<String, Int>()
    private var recorded: MutableList<String>? = null
    private var themeOverride: SoundTheme? = null
    private var requests = 0
    private var eventKey = 0

    @Volatile
    private var demo = 0

    @JvmStatic
    fun init(s: SoundSettings?) {
        settings = s
    }

    @JvmStatic
    fun settings(): SoundSettings? = settings

    @JvmStatic
    fun gui(sfx: Sfx) {
        gui(sfx, 1.0f)
    }

    @JvmStatic
    fun gui(sfx: Sfx, pitch: Float) {
        gui(sfx, null, pitch)
    }

    private fun gui(sfx: Sfx, file: String?, pitch: Float) {
        ++requests
        val s = settings
        if (s == null || !s.gui.get()) {
            return
        }
        play(sfx, file, pitch, s.guiVolume.getFloat() / 100.0f, false, false)
    }

    @JvmStatic
    fun requestCount(): Int = requests

    @JvmStatic
    fun toggle(on: Boolean) {
        gui(if (on) Sfx.TOGGLE_ON else Sfx.TOGGLE_OFF)
    }

    @JvmStatic
    fun sliderTick(fraction: Double) {
        ++requests
        val s = settings
        if (s != null && s.sliderTicks.get()) {
            gui(Sfx.SLIDER_TICK, 0.8f + 0.5f * Math.max(0.0, Math.min(1.0, fraction)).toFloat())
        }
    }

    @JvmStatic
    fun hover() {
        val s = settings
        if (s != null && s.hover.get()) {
            gui(Sfx.HOVER)
        }
    }

    @JvmStatic
    fun keyEvent(keyCode: Int) {
        eventKey = keyCode
    }

    @JvmStatic
    fun key() {
        val s = settings
        if (s != null && s.typing.get()) {
            gui(Sfx.KEY, specialKey(eventKey), 1.0f)
        }
    }

    @JvmStatic
    fun keyUp(keyCode: Int) {
        val s = settings
        if (s != null && s.typing.get()) {
            gui(Sfx.KEY_UP, null, 1.0f)
        }
    }

    private fun specialKey(keyCode: Int): String? {
        return when (keyCode) {
            57 -> "key_space"
            28, 156 -> "key_enter"
            14 -> "key_backspace"
            else -> null
        }
    }

    @JvmStatic
    fun noResults() {
        val s = settings
        if (s != null && s.noResults.get()) {
            gui(Sfx.EMPTY)
        }
    }

    @JvmStatic
    fun island(sfx: Sfx, pitch: Float, channelVolume: Float) {
        ++requests
        play(sfx, null, pitch, channelVolume, true, false)
    }

    @JvmStatic
    fun preview(sfx: Sfx, channelVolume: Float) {
        preview(sfx, 1.0f, channelVolume)
    }

    @JvmStatic
    fun preview(sfx: Sfx, pitch: Float, channelVolume: Float) {
        ++requests
        play(sfx, null, pitch, channelVolume, true, true)
    }

    @JvmStatic
    fun previewTheme() {
        ++requests
        val s = settings ?: return
        val theme = theme()
        if (exists(theme, "key_1")) {
            typingDemo(s)
        } else {
            play(Sfx.SUCCESS, null, 1.0f, s.guiVolume.getFloat() / 100.0f, true, true)
        }
    }

    private fun typingDemo(s: SoundSettings) {
        val id = ++demo
        val volume = s.guiVolume.getFloat() / 100.0f
        val events = ArrayList<LongArray>()
        val text = "hello world\n"
        val r = Random()
        var t = 0L
        for (i in text.indices) {
            val c = text[i]
            val code = if (c == ' ') 57 else if (c == '\n') 28 else 30
            t += if (i == 0) 0L else (if (c == ' ' || c == '\n') 170L else 95L) + r.nextInt(60).toLong()
            events.add(longArrayOf(t, code.toLong(), 1L))
            events.add(longArrayOf(t + 60L + r.nextInt(30).toLong(), code.toLong(), 0L))
        }
        events.sortBy { it[0] }
        val thread = Thread(Runnable {
            val start = System.currentTimeMillis()
            for (e in events) {
                val wait = start + e[0] - System.currentTimeMillis()
                if (wait > 0L) {
                    try {
                        Thread.sleep(wait)
                    } catch (ex: InterruptedException) {
                        return@Runnable
                    }
                }
                if (demo != id) {
                    return@Runnable
                }
                if (e[2] == 1L) {
                    play(Sfx.KEY, specialKey(e[1].toInt()), 1.0f, volume, true, true)
                    continue
                }
                play(Sfx.KEY_UP, null, 1.0f, volume, true, true)
            }
        }, "Julia typing demo")
        thread.isDaemon = true
        thread.start()
    }

    @JvmStatic
    fun previewGui(sfx: Sfx) {
        val s = settings
        if (s != null) {
            preview(sfx, s.guiVolume.getFloat() / 100.0f)
        }
    }

    private fun theme(): SoundTheme = themeOverride ?: settings!!.theme.get()

    private fun exists(theme: SoundTheme, file: String): Boolean {
        return try {
            val handler = Minecraft.getMinecraft().soundHandler
            handler != null && handler.getSound(ResourceLocation("julia", theme.dir() + "." + file)) != null
        } catch (e: RuntimeException) {
            false
        }
    }

    private fun fileFor(theme: SoundTheme, sfx: Sfx, special: String?): String? {
        val base = if (special != null && exists(theme, special)) special else sfx.file()
        var count = 0
        while (count < MAX_VARIANTS && exists(theme, base + "_" + (count + 1))) {
            count++
        }
        if (count > 0) {
            val key = theme.dir() + "." + base
            val pick = synchronized(lastVariant) {
                val last = lastVariant[key]
                var chosen = 1 + RANDOM.nextInt(count)
                if (count > 1 && last != null && chosen == last) {
                    chosen = chosen % count + 1
                }
                lastVariant[key] = chosen
                chosen
            }
            return base + "_" + pick
        }
        return if (sfx.isOptional() && !exists(theme, base)) null else base
    }

    private fun play(sfx: Sfx, special: String?, pitch: Float, channelVolume: Float, priority: Boolean, preview: Boolean) {
        val s = settings
        if (s == null || s.mute.get()) {
            return
        }
        val volume = Math.min(1.0f, channelVolume * s.volume.getFloat() / 100.0f)
        if (volume <= 0.001f) {
            return
        }
        val now = System.currentTimeMillis()
        val gap = if (sfx == Sfx.SLIDER_TICK) SLIDER_TICK_GAP_MS else SAME_SOUND_GAP_MS
        if (!preview && now - lastPlayed[sfx.ordinal] < gap) {
            return
        }
        val theme = theme()
        val file = fileFor(theme, sfx, special) ?: return
        lastPlayed[sfx.ordinal] = now
        val p = Math.max(0.5f, Math.min(2.0f, pitch * (0.97f + RANDOM.nextFloat() * 0.06f)))
        val location = ResourceLocation("julia", theme.dir() + "." + file)
        val mc = Minecraft.getMinecraft()
        val record = recorded
        if (record != null) {
            val master = mc.gameSettings.getSoundLevel(SoundCategory.MASTER)
            record.add(String.format(Locale.ROOT, "%s.%s x%.2f vol %.2f", theme.dir(), file, p, volume * master))
        }
        val typing = sfx == Sfx.KEY || sfx == Sfx.KEY_UP
        val menu = !priority || preview
        if (mc.isCallingFromMinecraftThread) {
            start(mc, location, volume, p, priority, typing, menu)
        } else {
            mc.addScheduledTask(Runnable { start(mc, location, volume, p, priority, typing, menu) })
        }
    }

    private fun start(mc: Minecraft, location: ResourceLocation, volume: Float, pitch: Float, priority: Boolean, typing: Boolean, menu: Boolean) {
        val handler = mc.soundHandler ?: return
        val iterator = playing.iterator()
        while (iterator.hasNext()) {
            if (!handler.isSoundPlaying(iterator.next())) {
                iterator.remove()
            }
        }
        if (playing.size >= MAX_PLAYING) {
            val victim = when {
                priority -> playing.peekFirst()
                typing -> playing.firstOrNull { it.menu }
                else -> null
            } ?: return
            playing.remove(victim)
            handler.stopSound(victim)
        }
        val sound = ModSound(location, volume, pitch, menu)
        try {
            handler.playSound(sound)
            playing.addLast(sound)
        } catch (e: RuntimeException) {
            Core.LOG.debug("Could not play {}", location, e)
        }
    }

    @JvmStatic
    fun recordForTest(on: Boolean) {
        recorded = if (on) Collections.synchronizedList(ArrayList<String>()) else null
    }

    @JvmStatic
    fun noteForTest(name: String?, pitch: Float, volume: Float) {
        val r = recorded ?: return
        val master = Minecraft.getMinecraft().gameSettings.getSoundLevel(SoundCategory.MASTER)
        val players = Minecraft.getMinecraft().gameSettings.getSoundLevel(SoundCategory.PLAYERS)
        r.add(String.format(Locale.ROOT, "%s x%.2f vol %.2f", name, pitch, volume * master * players))
    }

    @JvmStatic
    fun playedForTest(): List<String> {
        val r = recorded ?: return ArrayList()
        synchronized(r) {
            val out = ArrayList(r)
            r.clear()
            return out
        }
    }

    @JvmStatic
    fun playedCountForTest(): Int = recorded?.size ?: 0

    @JvmStatic
    fun resetSpamGuardForTest() {
        lastPlayed.fill(0L)
    }

    @JvmStatic
    fun themeForTest(theme: SoundTheme?) {
        themeOverride = theme
    }
}
