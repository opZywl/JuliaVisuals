/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.fx.style.OwnStyle
import xyz.zywl.visuals.setting.ColorSetting

class CosmeticTypesTest {
    private val families: Map<String, List<CosmeticType>> = linkedMapOf(
        "wings" to WingType.values().toList(),
        "glasses" to GlassesType.values().toList(),
        "halos" to HaloType.values().toList(),
        "capes" to CapeType.values().toList(),
    )

    @Test
    fun theSectionHasTheAdvertisedNumberOfPieces() {
        assertEquals(listOf(31, 15, 14, 13), families.values.map { it.size })
    }

    @Test
    fun everyPieceHasItsOwnKeyAndSettingIds() {
        val keys = HashSet<String>()
        val ids = HashSet<String>()
        for (type in families.values.flatten()) {
            val style = type.create()
            assertTrue("two pieces share the key ${style.key}", keys.add(style.key))
            assertFalse("${style.key} has no color", style.settings.none { it is ColorSetting })
            for (setting in style.settings) {
                assertTrue("two settings share the id ${setting.id}", ids.add(setting.id))
                assertTrue("${setting.id} is not under ${style.key}", setting.id.startsWith(style.key + "."))
                assertTrue("${setting.id} says nothing", setting.description.isNotEmpty())
            }
        }
        assertEquals(73, keys.size)
    }

    @Test
    fun namesAndDescriptionsFitTheirCards() {
        for ((family, types) in families) {
            assertEquals(family, types.size, types.map { it.displayName() }.toSet().size)
            for (type in types) {
                assertTrue(type.displayName(), type.displayName().length in 2..14)
                assertTrue(type.description(), type.description().length in 6..28)
                assertFalse(type.description(), type.description().endsWith("."))
                assertTrue(type.displayName(), type.keywords().orEmpty().isNotEmpty())
            }
        }
    }

    @Test
    fun theMenuNeverTurnsBlackOrWhiteWithTheirColors() {
        for (type in families.values.flatten()) {
            val style = type.create()
            assertTrue("${style.key} accent", OwnStyle.vivid(style.accent()) >= 0.4f)
        }
    }
}
