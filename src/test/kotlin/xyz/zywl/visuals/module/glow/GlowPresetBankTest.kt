package xyz.zywl.visuals.module.glow

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.module.glow.GlowModule.BuiltIn
import xyz.zywl.visuals.module.glow.GlowModule.Direction
import xyz.zywl.visuals.module.glow.GlowModule.TrailStyle
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class GlowPresetBankTest {
    @Test
    fun keepsCatalogOrderAndCompilesEachVisualSettingWithOriginalRounding() {
        val f = Fixture()
        val suppliedPreset = BuiltIn(
            "heartbeat", "Heartbeat", "existing entry supplied by caller",
            ColorSetting.Mode.STATIC, 0, 0, Direction.EDGE
        )
        val catalog = GlowPresetCatalog.definitions(suppliedPreset)
        f.bank.initialize(catalog)
        assertEquals(
            listOf("emerald_edge", "white_aura", "neon_outline", "soft_bloom", "ghost_echo", "ember", "heartbeat", "inner_light", "electric"),
            catalog.map { it.id }
        )
        assertSame(suppliedPreset, catalog[6])
        assertArrayEquals(intArrayOf(25, 0, 0, 14), catalog[0].steps)
        assertArrayEquals(intArrayOf(30, 0, 0, 32), catalog[1].steps)
        assertArrayEquals(intArrayOf(30, 0, 0, 5), catalog[2].steps)
        assertArrayEquals(intArrayOf(0, 0, 0, 45), catalog[3].steps)
        assertArrayEquals(intArrayOf(20, 1, 0, 12), catalog[4].steps)
        assertArrayEquals(intArrayOf(20, 0, 1, 10), catalog[8].steps)
        val neon = checkNotNull(PresetCodec.decode(f.bank.encodeBuiltIn(catalog[2])))
        assertEquals("Neon Outline", neon.name)
        assertEquals(ColorSetting.Mode.CHROMA, neon.mode)
        assertEquals(Direction.AROUND.ordinal, neon.direction)
        assertArrayEquals(catalog[2].steps, neon.steps)
    }

    @Test
    fun legacyPartialPresetsRetainDefaultsAndPerItemLookupDoesNotMutateSliders() {
        val f = Fixture()
        f.bank.initialize(emptyArray())
        assertEquals(0, f.bank.indexOf(f.width))
        assertEquals(1, f.bank.indexOf(f.trail))
        assertEquals(2, f.bank.indexOf(f.shimmer))
        assertEquals(3, f.bank.indexOf(f.halo))
        val current = f.bank.currentSteps()
        assertArrayEquals(intArrayOf(25, 0, 0, 14), current)
        assertSame(current, f.bank.currentSteps())
        assertArrayEquals(intArrayOf(20, 0, 0, 14), f.bank.completeSteps(intArrayOf(20)))
        assertArrayEquals(intArrayOf(1, 2, 3, 4), f.bank.completeSteps(intArrayOf(1, 2, 3, 4, 5)))

        f.bank.applySteps(intArrayOf(30, 1, 1))
        assertEquals(3.0, f.width.get(), 0.0)
        assertEquals(TrailStyle.ECHO, f.trail.get())
        assertTrue(f.shimmer.get())
        assertEquals(14.0, f.halo.get(), 0.0)
        assertEquals(3.0, f.bank.look(0, null), 0.0)
        assertEquals(1.0, f.bank.look(1, null), 0.0)
        assertEquals(1.0, f.bank.look(2, null), 0.0)
        assertEquals(0.0, f.bank.look(0, intArrayOf(-999, 0, 0, 0)), 0.0)
        assertEquals(6.0, f.bank.look(0, intArrayOf(999, 0, 0, 0)), 0.0)
        assertEquals(0.0, f.bank.look(2, intArrayOf(50, 0, 0, 0)), 0.0)
        assertEquals(3.0, f.width.get(), 0.0)
        assertTrue(f.shimmer.get())
    }

    @Test
    fun preservesColorOnGlobalAndCapturedCodeUsesIndependentSteps() {
        val f = Fixture()
        f.bank.initialize(emptyArray())
        val color = ColorSetting("color", "Color", "", ColorSetting.Mode.STATIC, -1, -1, 1.0)
        val direction = ModeSetting("direction", "Direction", "", Direction::class.java, Direction.EDGE)
        f.bank.applyColor(color, direction, ColorSetting.Mode.GRADIENT, 0x00123456, 0x00442288, Int.MAX_VALUE)
        assertEquals(ColorSetting.Mode.GRADIENT, color.mode)
        assertEquals(0xFF123456.toInt(), color.colorA)
        assertEquals(0xFF442288.toInt(), color.colorB)
        assertEquals(Direction.values().last(), direction.get())
        f.bank.applyColor(color, direction, ColorSetting.Mode.GLOBAL, 0, 0, -40)
        assertEquals(ColorSetting.Mode.GLOBAL, color.mode)
        assertEquals(0xFF123456.toInt(), color.colorA)
        assertEquals(0xFF442288.toInt(), color.colorB)
        assertEquals(Direction.values().first(), direction.get())

        val code = f.bank.capture("Soft mint", color, direction)
        f.bank.applySteps(intArrayOf(40, 1, 1, 22))
        f.bank.currentSteps()
        val captured = checkNotNull(PresetCodec.decode(code))
        assertEquals("Soft mint", captured.name)
        assertTrue(captured.hasColor)
        assertEquals(ColorSetting.Mode.GLOBAL, captured.mode)
        assertEquals(0xFF123456.toInt(), captured.colorA)
        assertEquals(0xFF442288.toInt(), captured.colorB)
        assertEquals(0, captured.direction)
        assertArrayEquals(intArrayOf(25, 0, 0, 14), captured.steps)
        assertFalse(code.isEmpty())
    }

    private class Fixture {
        val width = SliderSetting("rim.width", "Width", "", 0.0, 6.0, 2.5, 0.1)
        val trail = ModeSetting("trail.style", "Trail", "", TrailStyle::class.java, TrailStyle.SMOKE)
        val shimmer = BooleanSetting("shimmer", "Shimmer", "", false)
        val halo = SliderSetting("halo.radius", "Halo", "", 0.0, 64.0, 14.0, 1.0)
        val bank = GlowPresetBank().apply {
            register(width)
            register(trail)
            register(shimmer)
            register(halo)
        }
    }
}
