/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.media.MusicPlayer
import xyz.zywl.visuals.media.Spectrum
import xyz.zywl.visuals.render.Easing

internal class MusicMotion {
    private val heard = FloatArray(Spectrum.BANDS)
    private val levels = FloatArray(Spectrum.BANDS)
    private val peaks = FloatArray(LAMPS)

    var bass = 0.0f
        private set
    var playing = 0.0f
        private set
    var spin = 0.0f
        private set
    var time = 0.0
        private set

    fun update(dt: Float, plays: Boolean, follow: Boolean, clock: Double) {
        playing = Easing.approach(playing, if (plays) 1.0f else 0.0f, 5.0f, dt)
        if (playing < 0.002f && !plays) playing = 0.0f
        val beat = if (playing <= 0.0f) 0.0f else if (follow) MusicPlayer.levels(heard, clock) else Spectrum.imagined(heard, clock)
        for (b in levels.indices) {
            val goal = heard[b] * playing
            levels[b] = Easing.approach(levels[b], goal, if (goal > levels[b]) 42.0f else 10.0f, dt)
        }
        val thump = beat * playing
        bass = Easing.approach(bass, thump, if (thump > bass) 46.0f else 8.0f, dt)
        for (i in peaks.indices) peaks[i] = Math.max(bar(i, LAMPS), peaks[i] - dt * 0.55f)
        spin = (spin + dt * 200.0f * playing) % 360.0f
        time += dt * (0.12 + 0.88 * playing)
    }

    fun bar(index: Int, count: Int): Float = Spectrum.bar(levels, index, count)

    fun peak(index: Int): Float = peaks[index]

    companion object {
        const val LAMPS = 5
    }
}
