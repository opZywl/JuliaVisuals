/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnChainsawAudioTest {
    private class Voice(val cue: OwnChainsawAudio.Cue)
    private class Sink : OwnChainsawAudio.Sink<Voice> {
        val events = mutableListOf<String>()
        val playing = mutableSetOf<Voice>()

        override fun keep(previous: Voice?, cue: OwnChainsawAudio.Cue, volume: Float, pitch: Float): Voice? {
            if (volume <= 0.002f) {
                previous?.let(::end)
                return null
            }
            return previous ?: start(cue, volume, pitch)
        }

        override fun start(cue: OwnChainsawAudio.Cue, volume: Float, pitch: Float): Voice {
            events.add("start:$cue")
            return Voice(cue).also(playing::add)
        }

        override fun end(voice: Voice) {
            events.add("end:${voice.cue}")
            playing.remove(voice)
        }

        override fun isPlaying(voice: Voice): Boolean = voice in playing
    }

    @Test
    fun releasingOwnItemEndsBothLoopsAndPlaysTheStopCueOnlyOnce() {
        val sink = Sink()
        val audio = OwnChainsawAudio(sink)
        val engine = Engine().apply { throttle = 0.5f }
        audio.update(engine, 1f, true, 1)
        assertEquals(2, audio.playingCount())
        audio.update(null, 0f, false, 2)
        audio.update(null, 0f, false, 3)
        assertEquals(listOf("start:IDLE", "start:FULL", "end:IDLE", "end:FULL", "start:STOP"), sink.events)
        assertEquals(1, audio.playingCount())
    }

    @Test
    fun previewKeepsTheOriginalBoundaryAndLocalClearStopsItsChannels() {
        val sink = Sink()
        val audio = OwnChainsawAudio(sink)
        assertFalse(audio.demoPlaying())
        audio.startPreview(33.5f, 40f)
        assertTrue(audio.demoPlaying())
        assertEquals(LocalEngineAudio.previewVolume(33.5f, 40f), audio.previewVolume(), 0f)
        for (tick in 1..64) audio.update(audio.stepPreview().also { assertNotNull(it) }, audio.previewVolume(), true, tick)
        assertNull(audio.stepPreview())
        assertFalse(audio.demoPlaying())
        audio.startPreview(100f, 100f)
        audio.update(audio.stepPreview(), audio.previewVolume(), true, 66)
        audio.stopSounds()
        audio.clearPlaybackState()
        assertEquals(0, audio.playingCount())
        assertFalse(audio.demoPlaying())
        val previousEvents = sink.events.toList()
        audio.update(null, 0f, false, 67)
        assertEquals(previousEvents, sink.events)
    }

    @Test
    fun consumedFlagsDoNotPlayWhenMuted() {
        val sink = Sink()
        val audio = OwnChainsawAudio(sink)
        val engine = Engine().apply { started = true; cut = true }
        audio.update(engine, 0f, true, 1)
        assertFalse(engine.started)
        assertFalse(engine.cut)
        assertTrue(sink.events.isEmpty())
    }
}
