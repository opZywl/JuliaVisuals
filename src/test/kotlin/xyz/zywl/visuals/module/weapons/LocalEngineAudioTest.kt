/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalEngineAudioTest {
    @Test
    fun previewVolumeCombinesTheTwoPercentageSliders() {
        assertEquals(0f, LocalEngineAudio.previewVolume(100f, 0f), 0f)
        assertEquals(0.125f, LocalEngineAudio.previewVolume(25f, 50f), 0f)
        assertEquals(1f, LocalEngineAudio.previewVolume(100f, 100f), 0f)
    }

    @Test
    fun mixesBothLoopsAndUpdatesTheirPitchWithoutAllocatingAnotherMix() {
        val mix = LocalEngineAudio()
        mix.mix(1f, 0.25f, true, 0.5f, false)
        assertEquals(0.3f, mix.idleVolume, 0.000001f)
        assertEquals(0.25f, mix.fullVolume, 0f)
        assertEquals(0.975f, mix.idlePitch, 0.000001f)
        assertEquals(0.90f, mix.fullPitch, 0.000001f)

        mix.mix(0.5f, 1f, false, 1f, false)
        assertEquals(0f, mix.idleVolume, 0f)
        assertEquals(0.5f, mix.fullVolume, 0f)
        assertEquals(1.14f, mix.idlePitch, 0.000001f)
        assertEquals(1.02f, mix.fullPitch, 0.000001f)
    }

    @Test
    fun oneShotKeepsTheLouderLoopAndBreaksTiesInFavorOfIdle() {
        val mix = LocalEngineAudio()
        mix.mix(1f, 0.25f, true, 1f, true)
        assertEquals(0.6f, mix.idleVolume, 0.000001f)
        assertEquals(0f, mix.fullVolume, 0f)
        mix.mix(1f, 0.75f, true, 1f, true)
        assertEquals(0f, mix.idleVolume, 0f)
        assertEquals(0.75f, mix.fullVolume, 0f)

        // 0.8 * (1 - 0.375) * 0.75 = 0.375, exactly.
        mix.mix(1f, 0.375f, true, 0.75f, true)
        assertEquals(0.375f, mix.idleVolume, 0f)
        assertEquals(0f, mix.fullVolume, 0f)
    }

    @Test
    fun previewAdvancesOneFixedStepOnEachOfTheOriginalCues() {
        val actual = Engine().also { it.draw() }
        val expected = Engine().also { it.draw() }
        for (tick in 1..65) {
            when (tick) {
                22, 27, 31 -> expected.rev()
                58 -> expected.stop()
            }
            expected.update(0.05f, false)
            assertEquals("active at tick $tick", tick < 65, LocalEngineAudio.stepPreview(actual, tick))
            assertEquals("running at tick $tick", expected.running, actual.running)
            assertEquals("throttle at tick $tick", expected.throttle, actual.throttle, 0f)
            assertEquals("phase at tick $tick", expected.phase, actual.phase, 0f)
        }
    }
}
