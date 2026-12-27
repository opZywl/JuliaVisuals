/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import java.awt.Color
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverTest {
    private fun hue(color: Int): Float = Color.RGBtoHSB(color shr 16 and 255, color shr 8 and 255, color and 255, null)[0]

    private fun picture(w: Int, h: Int, paint: (Int, Int) -> Color): BufferedImage {
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) image.setRGB(x, y, paint(x, y).rgb)
        return image
    }

    @Test
    fun aCoverGivesItsTwoStrongestColors() {
        val cover = Cover.of(picture(300, 300) { x, _ -> if (x < 200) Color(230, 60, 90) else Color(50, 90, 220) })
        assertEquals(Cover.SIZE * Cover.SIZE, cover.pixels.size)
        assertEquals(hue(Color(230, 60, 90).rgb), hue(cover.vivid), 0.04f)
        assertEquals(hue(Color(50, 90, 220).rgb), hue(cover.second), 0.04f)
    }

    @Test
    fun aGrayCoverSaysItHasNoColor() {
        val cover = Cover.of(picture(200, 200) { x, y -> Color((x + y) / 2 % 256, (x + y) / 2 % 256, (x + y) / 2 % 256) })
        assertEquals(Cover.PLAIN, cover.vivid)
        assertEquals(Cover.PLAIN, cover.second)
    }

    @Test
    fun aWideThumbnailKeepsItsMiddle() {
        val cover = Cover.of(picture(480, 270) { x, _ -> if (x in 105 until 375) Color(40, 200, 120) else Color.RED })
        for (at in intArrayOf(0, Cover.SIZE - 1, cover.pixels.size / 2, cover.pixels.size - 1)) {
            assertEquals(hue(Color(40, 200, 120).rgb), hue(cover.pixels[at]), 0.05f)
        }
    }

    @Test
    fun aTinyPictureStillFillsTheCover() {
        val cover = Cover.of(picture(16, 16) { _, _ -> Color(240, 150, 40) })
        assertTrue(cover.pixels.all { it ushr 24 == 255 })
    }

    @Test
    fun bytesThatAreNoPictureGiveNoCover() {
        assertNull(Cover.decode(ByteArray(64) { it.toByte() }))
        assertNull(Cover.decode(ByteArray(0)))
    }
}
