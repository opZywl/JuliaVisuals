/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.fx.style.OwnStyle
import xyz.zywl.visuals.setting.ColorSetting

class OutlineTypesTest {
    private val folder = File("src/main/resources/assets/julia/shaders/outline")

    @Test
    fun thereAreTwentyFourStyles() {
        assertEquals(24, OutlineType.values().size)
    }

    @Test
    fun everyStyleHasItsOwnKeySettingsAndShader() {
        val keys = HashSet<String>()
        val ids = HashSet<String>()
        for (type in OutlineType.values()) {
            val style = type.create()
            assertTrue("two styles share the key ${style.key}", keys.add(style.key))
            assertTrue("${style.key} has no shader", File(folder, "styles/${style.key}.glsl").isFile)
            assertFalse("${style.key} has no color", style.settings.none { it is ColorSetting })
            for (setting in style.settings) {
                assertTrue("two settings share the id ${setting.id}", ids.add(setting.id))
                assertTrue("${setting.id} is not under ${style.key}", setting.id.startsWith(style.key + "."))
                assertTrue("${setting.id} says nothing", setting.description.isNotEmpty())
            }
        }
        assertEquals(keys, File(folder, "styles").listFiles().orEmpty().map { it.nameWithoutExtension }.toSet())
    }

    @Test
    fun namesAndDescriptionsFitTheirCards() {
        assertEquals(24, OutlineType.values().map { it.displayName() }.toSet().size)
        for (type in OutlineType.values()) {
            assertTrue(type.displayName(), type.displayName().length in 2..14)
            assertTrue(type.description(), type.description().length in 6..28)
            assertFalse(type.description(), type.description().endsWith("."))
            assertTrue(type.displayName(), type.keywords().isNotEmpty())
        }
    }

    @Test
    fun theMenuNeverTurnsBlackOrWhiteWithTheirColors() {
        for (type in OutlineType.values()) assertTrue(type.displayName(), OwnStyle.vivid(type.create().accent()) >= 0.4f)
    }

    @Test
    fun theirLightAlwaysFitsInsideTheDrawnArea() {
        for (type in OutlineType.values()) {
            val style = type.create()
            for (setting in style.settings) if (setting is xyz.zywl.visuals.setting.SliderSetting) setting.set(setting.max)
            val look = OutlineLook()
            style.apply(look)
            assertTrue(style.key, look.extent >= look.reach)
            assertTrue(style.key, look.extent >= look.line * 2.0f)
            assertTrue("${style.key} reaches ${look.extent} blocks", look.extent < 1.6f)
        }
    }

    @Test
    fun theLightOfABreakingBlockIsNeverCutOff() {
        val tail = File(folder, "tail.glsl").readText()
        val (least, grows) = Regex("halo\\(edge, ([0-9.]+) \\+ ([0-9.]+) \\* uState\\.y\\)").find(tail)!!.destructured
        val burst = Regex("uState\\.w \\* \\(halo\\(edge, ([0-9.]+)\\)").find(tail)!!.groupValues[1].toFloat()
        for (type in OutlineType.values()) {
            val style = type.create()
            for (broken in floatArrayOf(0.2f, 0.6f, 1.0f)) {
                val look = OutlineLook()
                look.breaking = Breaking.HEAT
                look.broken = broken
                style.apply(look)
                assertTrue("${style.key} at $broken", look.extent >= least.toFloat() + grows.toFloat() * broken - 1.0E-5f)
            }
            val look = OutlineLook()
            look.burst = 0.5f
            style.apply(look)
            assertTrue(style.key, look.extent >= burst)
        }
    }

    @Test
    fun smallBlocksGetLessLight() {
        val whole = OutlineLook()
        val torch = OutlineLook()
        torch.place(0.0, 0.0, 0.0, 0.2, 0.6, 0.2)
        assertEquals(1.0f, whole.slimness(), 1.0E-6f)
        assertTrue(torch.slimness() in 0.5f..0.7f)
    }

    @Test
    fun onlyTheFacesTurnedToTheEyeCount() {
        val look = OutlineLook()
        look.place(2.0, 0.0, 2.0, 3.0, 1.0, 3.0)
        look.seenFrom(0.0, 1.6, 0.0)
        assertEquals(listOf(OutlineLook.UP, OutlineLook.NORTH, OutlineLook.WEST), (0 until OutlineLook.FACES).filter { look.faces(it) })
        look.seenFrom(2.5, 0.5, 2.5)
        assertEquals(emptyList<Int>(), (0 until OutlineLook.FACES).filter { look.faces(it) })
    }
}
