package xyz.zywl.visuals.module.glow

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.zywl.visuals.setting.ColorSetting

class HeldGlowVisualsTest {
    @Test
    fun heldItemOscillatorsMatchOriginalJavaFrameByFrame() {
        val motion = HeldGlowMotion()
        val times = floatArrayOf(0f, 0.025f, 0.075f, 0.08f, 0.1f, 0.1f, 4100.125f, 0.045f, 0.044f)
        // Raw Float bits from the pre-migration Java, including zero strength, shimmer pause,
        // skipped updates when disabled, the minimum sweep speed, and clock wrap.
        val expected = arrayOf(
            intArrayOf(1046203869, 1063413698, 1065353216, 0, 1, -1098907648),
            intArrayOf(1065353216, 1065353216, 1063111970, 1025289224, 1, -1113527794),
            intArrayOf(1048973410, 1063651220, 1059723734, 1042066440, 1, 1054807538),
            intArrayOf(1054301954, 1064450501, 1063805026, 1049428282, 0, 1054807538),
            intArrayOf(1065353216, 1065353216, 1065353216, 1054562110, 1, 1066371833),
            intArrayOf(1054912334, 1064542058, 1062501459, 1058330273, 0, 1066371833),
            intArrayOf(1045220556, 1063339950, 1060926904, 1158159454, 0, 1066371833),
            intArrayOf(1065339126, 1066357736, 1059571356, 1158159736, 1, -1101388280),
            intArrayOf(1061042157, 1065713190, 1059657814, 1158160012, 1, 1050263314)
        )
        times.forEachIndexed { i, dt ->
            val depth = if (i == 1 || i == 4) 0f else 0.8f
            motion.updatePulse(dt, depth, 1.8f, i % 2 == 0)
            val flicker = motion.updateFlicker(dt, if (i == 4) 0f else 0.63f, 19f)
            val flow = motion.updateFlow(dt, 1.7f)
            val shimmer = i != 3 && i != 6 && motion.updateShimmer(dt, if (i == 7) 0f else 3.2f, 0.09f)
            assertArrayEquals(
                "frame #" + i,
                expected[i],
                intArrayOf(
                    motion.pulseGain.toBits(), motion.pulseSize.toBits(), flicker.toBits(),
                    flow.toBits(), if (shimmer) 1 else 0, motion.shimmerPosition.toBits()
                )
            )
        }
    }

    @Test
    fun all64ColorSamplesAndMirroringMatchOriginalJava() {
        val sampler = HeldGlowColors()
        val ramp = IntArray(64)
        val static = color(ColorSetting.Mode.STATIC, 0xFF6742CC.toInt())
        val gradient = color(ColorSetting.Mode.GRADIENT, 0xCC6742CC.toInt())
        val chroma = color(ColorSetting.Mode.CHROMA, 0xCC6742CC.toInt())
        val inherit = ColorSetting("inherit", "Inherit", "", 0x50447788).secondary()
        val previousGlobal = ColorSetting.global
        try {
            ColorSetting.global = null
            checkRamp(sampler, ramp, static, false, 480892929, false, 0x7047D798, 0x7047D798)
            checkRamp(sampler, ramp, static, true, 480892929, true, 0x7047D798, 0x7047D798)
            checkRamp(sampler, ramp, gradient, false, -1489225545, false, 0x7047D798, 0xCC6742CC.toInt())
            checkRamp(sampler, ramp, gradient, true, -1489225545, true, 0x7047D798, 0xCC6742CC.toInt())
            checkRamp(sampler, ramp, chroma, false, 468692115, false, 0x7026FFA0, 0x703426FF)
            checkRamp(sampler, ramp, chroma, true, -403725332, false, 0x7026FFA0, 0x7026FFA0)
            checkRamp(sampler, ramp, inherit, false, 614569985, false, 0x50447788, 0x50447788)
            checkRamp(sampler, ramp, inherit, true, 614569985, true, 0x50447788, 0x50447788)

            ColorSetting.global = static
            checkRamp(sampler, ramp, inherit, false, -2021501951, false, 0x70B9EFD7, 0x70B9EFD7)
            checkRamp(sampler, ramp, inherit, true, -2021501951, true, 0x70B9EFD7, 0x70B9EFD7)

            ColorSetting.global = chroma
            checkRamp(sampler, ramp, inherit, false, 468692115, false, 0x7026FFA0, 0x703426FF)
            checkRamp(sampler, ramp, inherit, true, -403725332, false, 0x7026FFA0, 0x7026FFA0)
        } finally {
            ColorSetting.global = previousGlobal
        }
    }

    private fun color(mode: ColorSetting.Mode, end: Int): ColorSetting =
        ColorSetting(mode.name, mode.name, "", mode, 0x7047D798, end, 1.1)

    private fun checkRamp(
        sampler: HeldGlowColors,
        ramp: IntArray,
        color: ColorSetting,
        around: Boolean,
        hash: Int,
        mirrors: Boolean,
        first: Int,
        last: Int
    ) {
        sampler.sample(color, around, ramp)
        assertEquals("ramp of " + color.mode + " around=" + around, hash, ramp.contentHashCode())
        assertEquals(first, ramp.first())
        assertEquals(last, ramp.last())
        assertEquals(mirrors, sampler.mirrors(color, around))
    }
}
