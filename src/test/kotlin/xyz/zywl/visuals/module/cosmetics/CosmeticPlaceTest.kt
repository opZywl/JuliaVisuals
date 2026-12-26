/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SettingStyle

class CosmeticPlaceTest {
    private class Place(private val name: String, override val tab: SettingStyle? = null) : SettingStyle {
        override fun styleName(): String = name

        override fun isShown(): Boolean = true

        override fun isActive(): Boolean = true

        override fun isMultiple(): Boolean = false

        override fun show() {
        }
    }

    @Test
    fun aStylesOptionLivesInTheTabTheStyleSitsIn() {
        val wings = Place("Wings")
        val capes = Place("Capes")
        val angel = Place("Angel", wings)
        val loose = BooleanSetting("a", "A", "a", true)
        val ofTab = BooleanSetting("b", "B", "b", true).ownedBy<BooleanSetting>(wings)
        val ofStyle = BooleanSetting("c", "C", "c", true).ownedBy<BooleanSetting>(angel)
        assertTrue(ofTab.livesIn(wings))
        assertTrue(ofStyle.livesIn(wings))
        assertTrue(ofStyle.livesIn(angel))
        assertFalse(ofStyle.livesIn(capes))
        assertFalse(ofTab.livesIn(angel))
        assertTrue(loose.livesIn(null))
        assertFalse(ofTab.livesIn(null))
        assertFalse(loose.livesIn(wings))
    }

    @Test
    fun thePreviewCameraSwaysAroundItsAngle() {
        val stage = PreviewStage(172.0f, 28.0f, 8.0f, 9.7f, 1.2f)
        var low = Float.MAX_VALUE
        var high = -Float.MAX_VALUE
        for (i in 0..3000) {
            val yaw = stage.yawAt(i * 0.02)
            low = minOf(low, yaw)
            high = maxOf(high, yaw)
        }
        assertTrue(low >= 144.0f && low < 145.0f)
        assertTrue(high <= 200.0f && high > 199.0f)
    }
}
