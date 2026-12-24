/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

/** Own local and settings-preview channels. World/player lookup stays outside this class. */
internal class OwnChainsawAudio<V : Any>(private val sink: Sink<V>) {
    enum class Cue { IDLE, FULL, START, PULL, STOP, BITE }

    interface Sink<V : Any> {
        fun keep(previous: V?, cue: Cue, volume: Float, pitch: Float): V?
        fun start(cue: Cue, volume: Float, pitch: Float): V
        fun end(voice: V)
        fun isPlaying(voice: V): Boolean
    }

    private val mix = LocalEngineAudio()
    private var idle: V? = null
    private var full: V? = null
    private var shot: V? = null
    private var shotUntil = 0
    private var wasRunning = false
    private var lastVolume = 0f
    private var demo: Engine? = null
    private var demoTicks = 0
    private var demoVolume = 0f

    fun update(engine: Engine?, volume: Float, idleOn: Boolean, tick: Int) {
        if (engine == null) {
            stopLoops()
            if (wasRunning) oneShot(Cue.STOP, lastVolume * 0.9f, 1f, 6, tick)
            wasRunning = false
            return
        }

        if (engine.cut) {
            engine.cut = false
            stopLoops()
            if (volume > 0f) oneShot(Cue.STOP, volume * 0.9f, 1f, 6, tick)
        }
        if (engine.started) {
            engine.started = false
            if (volume > 0f) oneShot(Cue.START, volume, 1f, 15, tick)
        }
        if (engine.running && volume > 0f) {
            mix.mix(volume, engine.throttle, idleOn, if (idleOn) engine.idleShare() else 0f, tick < shotUntil)
            idle = sink.keep(idle, Cue.IDLE, mix.idleVolume, mix.idlePitch)
            full = sink.keep(full, Cue.FULL, mix.fullVolume, mix.fullPitch)
        } else {
            stopLoops()
        }
        wasRunning = idle != null || full != null
        lastVolume = volume
    }

    fun oneShot(cue: Cue, volume: Float, pitch: Float, length: Int, tick: Int) {
        shot?.let(sink::end)
        shot = sink.start(cue, volume, pitch)
        shotUntil = tick + length
    }

    fun startPreview(itemPercent: Float, masterPercent: Float) {
        stopLoops()
        demo = Engine().also { it.draw() }
        demoTicks = 0
        demoVolume = LocalEngineAudio.previewVolume(itemPercent, masterPercent)
    }

    fun stepPreview(): Engine? {
        val current = demo ?: return null
        if (!LocalEngineAudio.stepPreview(current, ++demoTicks)) demo = null
        return demo
    }

    fun previewVolume(): Float = demoVolume

    fun demoPlaying(): Boolean = demo != null

    fun playingCount(): Int = listOfNotNull(idle, full, shot).count(sink::isPlaying)

    fun stopSounds() {
        stopLoops()
        shot?.let(sink::end)
        shot = null
    }

    fun clearPlaybackState() {
        wasRunning = false
        demo = null
    }

    private fun stopLoops() {
        idle?.let(sink::end)
        idle = null
        full?.let(sink::end)
        full = null
    }
}
