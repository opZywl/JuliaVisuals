package xyz.zywl.visuals.module.glow

import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.setting.ColorSetting

class PresetCodecTest {
    @Test
    fun readsLegacyColorFixtureAndReencodesTheSameBytes() {
        val p = checkNotNull(PresetCodec.decode(LEGACY_CODE.chunked(5).joinToString(" \n\t")))
        assertEquals("Glow Caf\u00e9", p.name)
        assertArrayEquals(intArrayOf(0, 12, 255, 31), p.steps)
        assertTrue(p.hasColor)
        assertEquals(ColorSetting.Mode.GRADIENT, p.mode)
        assertEquals(0xFF123456.toInt(), p.colorA)
        assertEquals(0xFFA1B2C3.toInt(), p.colorB)
        assertEquals(2, p.direction)
        assertEquals(LEGACY_CODE, PresetCodec.encode(p))
    }

    @Test
    fun preservesLegacyUtf8NameAndCanonicalizesOutOfRangeSteps() {
        val original = PresetCodec.Preset().apply {
            name = "\u2003Soft\u2003"
            steps = intArrayOf(-7, 260, 84)
        }
        val code = PresetCodec.encode(original)
        val decoded = checkNotNull(PresetCodec.decode(code))
        assertEquals(original.name, decoded.name)
        assertArrayEquals(intArrayOf(0, 255, 84), decoded.steps)
        assertFalse(decoded.hasColor)
        assertEquals(code, PresetCodec.encode(decoded))
    }

    @Test
    fun rejectsBrokenChecksumAndUnrelatedText() {
        val body = Base64.getUrlDecoder().decode(LEGACY_CODE.removePrefix(PresetCodec.PREFIX))
        body[body.lastIndex] = (body.last().toInt() xor 1).toByte()
        val corrupted = PresetCodec.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(body)
        assertNull(PresetCodec.decode(corrupted))
        assertNull(PresetCodec.decode("not a glow preset"))
        assertNull(PresetCodec.decode(null))
    }

    private companion object {
        const val LEGACY_CODE = "FVG1-AQQADP8fAQESNFahssMCCkdsb3cgQ2Fmw6kN"
    }
}
