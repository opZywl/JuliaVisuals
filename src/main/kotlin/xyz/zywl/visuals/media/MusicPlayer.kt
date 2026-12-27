/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import xyz.zywl.visuals.core.Core

object MusicPlayer {
    enum class State {
        IDLE,
        CONNECTING,
        READY,
        UNAVAILABLE
    }

    private class Order(val command: PlayerCommand, val value: Long)

    private const val KEEP_MS = 3000L
    private const val FRAME_MS = 15L
    private const val AGAIN_MS = 2000L
    private const val DEAF_MS = 3000L
    private const val QUIET_MS = 700L
    private const val UNHEARD_MS = 2500L
    private const val HUSH_MS = 15000L
    private const val TRIES = 4
    private const val NOT_REGISTERED = -2147221164
    private val SUPPORTED = System.getProperty("os.name", "").startsWith("Windows") && "64" in System.getProperty("os.arch", "")

    private val orders = LinkedBlockingQueue<Order>()
    private val shown = SongReader(::paint)
    private var reader: Thread? = null
    private var listener: Thread? = null

    @Volatile private var source = PlayerSource.SPOTIFY_FIRST
    @Volatile private var wantedUntil = 0L
    @Volatile private var soundUntil = 0L
    @Volatile private var state = State.IDLE
    @Volatile private var levels: FloatArray? = null
    @Volatile private var bass = 0.0f
    @Volatile private var deaf = false
    @Volatile private var hasRead = false
    @Volatile private var hasHeard = false
    @Volatile private var sample: Song? = null
    @Volatile private var sampleCover: Cover? = null

    @JvmStatic
    fun isSupported(): Boolean = SUPPORTED

    @JvmStatic
    fun state(): State = state

    @JvmStatic
    fun song(): Song? = sample ?: shown.song

    @JvmStatic
    fun cover(): Cover? = if (sample != null) sampleCover else shown.cover

    @JvmStatic
    fun coverIsNew(): Boolean = shown.settled || sample != null

    @JvmStatic
    fun canHear(): Boolean = !deaf

    @JvmStatic
    fun hears(): Boolean = levels != null && sample == null

    @JvmStatic
    fun levels(out: FloatArray, seconds: Double): Float {
        val heard = if (sample == null) levels else null
        if (heard == null) return Spectrum.imagined(out, seconds)
        System.arraycopy(heard, 0, out, 0, out.size)
        return bass
    }

    @JvmStatic
    @Synchronized
    fun want(from: PlayerSource, sound: Boolean) {
        val now = System.currentTimeMillis()
        source = from
        wantedUntil = now + KEEP_MS
        if (sound) soundUntil = now + KEEP_MS
        if (!SUPPORTED) state = State.UNAVAILABLE
        if (state == State.UNAVAILABLE) return
        if (reader?.isAlive != true) {
            state = State.CONNECTING
            reader = daemon("Julia music", ::read)
        }
        if (sound && !deaf && listener?.isAlive != true) listener = daemon("Julia music bars", ::listen)
    }

    @JvmStatic
    @Synchronized
    fun stop() {
        wantedUntil = 0L
        soundUntil = 0L
        orders.clear()
        reader?.interrupt()
        listener?.interrupt()
    }

    @JvmStatic
    fun toggle() {
        order(PlayerCommand.TOGGLE, 0L)
    }

    @JvmStatic
    fun next() {
        order(PlayerCommand.NEXT, 0L)
    }

    @JvmStatic
    fun previous() {
        order(PlayerCommand.PREVIOUS, 0L)
    }

    @JvmStatic
    fun seek(ms: Long) {
        order(PlayerCommand.SEEK, ms)
    }

    @JvmStatic
    fun sampleForTest(shown: Song?, art: Cover?) {
        sampleCover = art
        sample = shown
    }

    private fun order(command: PlayerCommand, value: Long) {
        if (sample == null && state == State.READY && orders.size < 8) orders.offer(Order(command, value))
    }

    private fun daemon(name: String, task: () -> Unit): Thread = Thread(task, name).apply {
        isDaemon = true
        priority = Thread.NORM_PRIORITY
        start()
    }

    private fun read() {
        try {
            val com = Com()
            com.check("RoInitialize", com.run(Com.COMBASE, "RoInitialize", 1))
            try {
                connect(com)
            } finally {
                com.run(Com.COMBASE, "RoUninitialize")
            }
            state = State.IDLE
        } catch (e: InterruptedException) {
            state = State.IDLE
        } catch (t: Throwable) {
            state = State.UNAVAILABLE
            Core.LOG.info("The music module cannot read this system's player: {}", t.toString())
        } finally {
            shown.forget()
            orders.clear()
        }
    }

    private fun connect(com: Com) {
        var failed = 0
        while (wanted()) {
            try {
                MediaSessions(com).use {
                    hasRead = true
                    follow(it)
                }
            } catch (e: ComFailure) {
                if (e.code == NOT_REGISTERED || !hasRead && ++failed >= TRIES) throw e
                state = State.CONNECTING
                shown.forget()
                orders.clear()
                Thread.sleep(AGAIN_MS)
            }
        }
    }

    private fun follow(sessions: Sessions) {
        while (wanted()) {
            val wait = shown.poll(sessions, source, System.currentTimeMillis())
            state = State.READY
            val order = orders.poll(wait, TimeUnit.MILLISECONDS) ?: continue
            obey(sessions, order)
            Thread.sleep(60L)
        }
    }

    private fun wanted(): Boolean = System.currentTimeMillis() < wantedUntil

    private fun paint(bytes: ByteArray): Cover? = try {
        Cover.decode(bytes)
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    private fun obey(sessions: Sessions, order: Order) {
        try {
            sessions.send(order.command, order.value)
        } catch (e: ComFailure) {
            Core.LOG.info("The player did not take the command: {}", e.message)
        }
    }

    private fun listen() {
        try {
            val com = Com()
            com.check("RoInitialize", com.run(Com.COMBASE, "RoInitialize", 1))
            try {
                var failed = 0
                while (hearing()) {
                    val playing = shown.song?.takeIf { it.playing }
                    val process = if (playing == null) 0 else processOf(com, playing.app)
                    if (playing == null || process <= 0) {
                        levels = null
                        Thread.sleep(500L)
                        continue
                    }
                    try {
                        PlayerAudio(com, process).use {
                            hasHeard = true
                            hear(it, playing.app)
                        }
                    } catch (e: ComFailure) {
                        if (!hasHeard && ++failed >= TRIES) throw e
                        levels = null
                        bass = 0.0f
                        Thread.sleep(DEAF_MS)
                    }
                    levels = null
                }
            } finally {
                com.run(Com.COMBASE, "RoUninitialize")
            }
        } catch (e: InterruptedException) {
            levels = null
        } catch (t: Throwable) {
            deaf = true
            Core.LOG.info("The music bars cannot follow the sound on this system: {}", t.toString())
        } finally {
            levels = null
            bass = 0.0f
        }
    }

    private fun processOf(com: Com, app: String): Int = try {
        PlayerAudio.processOf(com, app)
    } catch (e: ComFailure) {
        0
    }

    private fun hearing(): Boolean = System.currentTimeMillis() < Math.min(soundUntil, wantedUntil)

    private fun hear(audio: PlayerAudio, app: String) {
        val spectrum = Spectrum(PlayerAudio.RATE)
        var last = System.nanoTime()
        var heardAt = System.currentTimeMillis()
        var heard = false
        while (hearing()) {
            Thread.sleep(FRAME_MS)
            val got = audio.read(spectrum)
            val now = System.nanoTime()
            val out = FloatArray(Spectrum.BANDS)
            if (got > 0) spectrum.analyse((now - last) / 1.0e9f, out)
            last = now
            val clock = System.currentTimeMillis()
            if (got > 0 && !spectrum.isSilent()) {
                heard = true
                heardAt = clock
                levels = out
                bass = spectrum.bass
            } else if (got > 0 && heard) {
                levels = out
                bass = 0.0f
            } else if (clock - heardAt > QUIET_MS) {
                levels = null
                bass = 0.0f
            }
            val current = shown.song
            if (current == null || current.app != app || clock - heardAt > (if (heard) HUSH_MS else UNHEARD_MS)) return
        }
    }
}
