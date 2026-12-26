/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JuliaIconArtTest {
    private fun at(sheet: IntArray, px: Int, index: Int, x: Int, y: Int): Int {
        val n = JuliaIconArt.cell(px)
        return sheet[(index / JuliaIconArt.COLUMNS * n + y) * n * JuliaIconArt.COLUMNS + index % JuliaIconArt.COLUMNS * n + x]
    }

    @Test
    fun everyFrameIsARoundedTileWithAnEmptyMargin() {
        for (px in intArrayOf(8, 15, 26, 48)) {
            val sheet = JuliaIconArt.paint(px)
            val n = JuliaIconArt.cell(px)
            for (frame in 0..JuliaIconArt.TILE) {
                for (i in 0 until n) {
                    assertEquals(0, at(sheet, px, frame, i, 0) ushr 24)
                    assertEquals(0, at(sheet, px, frame, 0, i) ushr 24)
                    assertEquals(0, at(sheet, px, frame, n - 1, i) ushr 24)
                }
                assertTrue(at(sheet, px, frame, JuliaIconArt.EDGE, JuliaIconArt.EDGE) ushr 24 < 128)
                assertEquals(255, at(sheet, px, frame, n / 2, n / 2) ushr 24)
            }
        }
    }

    @Test
    fun theLetterIsReadableAtEverySize() {
        for (px in 8..64 step 4) {
            val sheet = JuliaIconArt.paint(px)
            val n = JuliaIconArt.cell(px)
            var ink = 0L
            for (y in 0 until n) for (x in 0 until n) ink += (at(sheet, px, JuliaIconArt.PLAIN, x, y) ushr 24).toLong()
            val share = ink / 255.0 / (n * n)
            assertTrue("$px px: $share", share in 0.12..0.34)
        }
    }

    @Test
    fun theSilkMovesAndTheLoopHasNoJump() {
        val px = 24
        val sheet = JuliaIconArt.paint(px)
        val n = JuliaIconArt.cell(px)
        fun step(a: Int, b: Int): Double {
            var sum = 0L
            for (y in 0 until n) for (x in 0 until n) sum += abs((at(sheet, px, a, x, y) shr 8 and 255) - (at(sheet, px, b, x, y) shr 8 and 255))
            return sum.toDouble() / (n * n)
        }
        val steps = (0 until JuliaIconArt.FRAMES).map { step(it, (it + 1) % JuliaIconArt.FRAMES) }
        assertNotEquals(0.0, steps.minOrNull()!!, 0.05)
        assertTrue(steps.last() < steps.dropLast(1).maxOrNull()!! * 1.5)
    }

    @Test
    fun theTintedFramesAreGray() {
        val px = 20
        val sheet = JuliaIconArt.paint(px)
        for (frame in JuliaIconArt.FRAMES until JuliaIconArt.FRAMES * 2) {
            val c = at(sheet, px, frame, 20, 20)
            assertEquals(c and 255, c shr 8 and 255)
            assertEquals(c and 255, c shr 16 and 255)
        }
    }
}
