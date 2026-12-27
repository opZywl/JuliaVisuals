/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectrumTest {
    private fun heard(loud: Double, vararg tones: Double): FloatArray {
        val spectrum = Spectrum(RATE)
        val out = FloatArray(Spectrum.BANDS)
        var frame = 0
        repeat(120) {
            val block = ShortArray(STEP * 2)
            for (i in 0 until STEP) {
                val v = (tones.sumOf { hz -> sin(2.0 * PI * hz * frame / RATE) } / tones.size * loud * 32000.0).toInt().toShort()
                block[i * 2] = v
                block[i * 2 + 1] = v
                frame++
            }
            spectrum.add(block, block.size)
            spectrum.analyse(STEP / RATE.toFloat(), out)
        }
        assertFalse(spectrum.isSilent())
        return out
    }

    @Test
    fun silenceHasNoBars() {
        val spectrum = Spectrum(RATE)
        val out = FloatArray(Spectrum.BANDS) { 1.0f }
        spectrum.silence(4096)
        spectrum.analyse(0.016f, out)
        assertTrue(spectrum.isSilent())
        assertEquals(0.0f, out.maxOrNull()!!, 0.0f)
        assertEquals(0.0f, spectrum.bass, 0.0f)
    }

    @Test
    fun lowSoundsLiftTheFirstBarsAndHighSoundsTheLast() {
        val low = heard(0.6, 70.0)
        val high = heard(0.6, 7000.0)
        assertTrue(Spectrum.bar(low, 0, 5) > 0.5f)
        assertTrue(Spectrum.bar(low, 4, 5) < 0.1f)
        assertTrue(Spectrum.bar(high, 4, 5) > 0.5f)
        assertTrue(Spectrum.bar(high, 0, 5) < 0.1f)
    }

    @Test
    fun aQuietPlayerMovesTheBarsAsMuchAsALoudOne() {
        val loud = heard(0.8, 90.0, 900.0, 5000.0)
        val quiet = heard(0.08, 90.0, 900.0, 5000.0)
        for (b in loud.indices) assertEquals("band $b", loud[b], quiet[b], 0.12f)
    }

    @Test
    fun everyBandBelongsToABar() {
        val flat = FloatArray(Spectrum.BANDS) { 0.4f }
        for (count in 1..Spectrum.BANDS) for (i in 0 until count) assertEquals(0.4f, Spectrum.bar(flat, i, count), 0.0001f)
    }

    @Test
    fun theMadeUpDanceStaysInRangeAndMoves() {
        val before = FloatArray(Spectrum.BANDS)
        val now = FloatArray(Spectrum.BANDS)
        var moved = 0.0f
        for (step in 0 until 600) {
            val kick = Spectrum.imagined(now, step / 60.0)
            assertTrue(kick in 0.0f..1.0f)
            for (b in now.indices) {
                assertTrue(now[b] in 0.0f..1.0f)
                moved += abs(now[b] - before[b])
            }
            System.arraycopy(now, 0, before, 0, now.size)
        }
        assertTrue(moved / 600.0f / Spectrum.BANDS > 0.01f)
    }

    private companion object {
        const val RATE = 44100
        const val STEP = 735
    }
}
