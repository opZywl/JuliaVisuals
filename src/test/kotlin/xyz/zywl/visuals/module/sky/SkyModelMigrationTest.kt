package xyz.zywl.visuals.module.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.zywl.visuals.setting.SettingStyle

class SkyModelMigrationTest {
    @Test
    fun stableStyleIdsStillReferToPackagedShaders() {
        val styles = SkyStyle.entries
        assertEquals(36, styles.size)
        assertEquals(SkyStyle.CIRCUIT_MAZE, styles.first())
        assertEquals(SkyStyle.CUSTOM_IMAGE, styles.last())
        assertEquals(styles.size, styles.map(SkyStyle::shaderName).toSet().size)
        for (style in styles) {
            assertNotNull(style.shaderName(), javaClass.getResource("/assets/julia/shaders/sky/styles/${style.shaderName()}.glsl"))
            assertEquals("sky.${style.shaderName()}", style.seenKey())
        }
    }

    @Test
    fun meteorBuffersReuseStorageAndClearVisibleParticles() {
        val meteors = Meteors()
        val heads = meteors.heads()
        val tails = meteors.tails()
        assertEquals(16, heads.size)
        assertEquals(16, tails.size)
        meteors.update(0.25f, 100f)
        meteors.update(0.125f, 0f)
        assertSame(heads, meteors.heads())
        assertSame(tails, meteors.tails())
        assertTrue(heads[3] > 0f)
        assertTrue(heads.all(Float::isFinite))
        assertTrue(tails.all(Float::isFinite))
        meteors.clear()
        assertTrue(meteors.heads().slice(listOf(3, 7, 11, 15)).all { it == 0f })
    }

    @Test
    fun onlyTheSelectedSkyShowsItsSettings() {
        val owner = SkyOwner()
        val common = SkySettings(SkyStyle.NEBULA, owner, null).common
        assertTrue(common.isNotEmpty())
        for (setting in common) assertSame(setting.id, owner, setting.owner)
        assertTrue(common.none { it.isVisible })
        owner.selected = true
        assertTrue(common.any { it.isVisible })
    }

    private class SkyOwner : SettingStyle {
        var selected = false

        override fun styleName(): String = "Nebula"
        override fun isShown(): Boolean = selected
        override fun isActive(): Boolean = selected
        override fun isMultiple(): Boolean = false
        override fun show() {
            selected = true
        }
    }
}
