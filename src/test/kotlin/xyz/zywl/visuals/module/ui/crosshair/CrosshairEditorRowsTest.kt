package xyz.zywl.visuals.module.ui.crosshair

import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.setting.BooleanSetting
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class CrosshairEditorRowsTest {
    @Test
    fun previewIsLazyAndLinksEveryWidgetToTheSameRow() {
        var created = 0
        val row = CrosshairEditorRows.preview {
            created++
            object : RowWidget() {
                override fun height(): Float = 1f
                override fun render(mx: Float, my: Float, dt: Float, accent: Int) = Unit
            }
        }
        assertEquals(0, created)
        assertArrayEquals(arrayOf("crosshair", "reticle", "preview", "test", "situation", "editing"), row.keywords)
        val first = row.createWidget() as RowWidget
        val second = row.createWidget() as RowWidget
        assertEquals(2, created)
        assertNotSame(first, second)
        assertSame(row, first.row)
        assertSame(row, second.row)
    }

    @Test
    fun editorRegistrationAppendsSearchWordAndKeepsCallbackIndex() {
        val setting = BooleanSetting("crosshair.sample", "Sample", "Sample option", false)
            .keywords<BooleanSetting>("size", "existing")
        val changes = mutableListOf<Int>()
        CrosshairEditorRows.prepareDefinition(setting, 4) { changes.add(it) }
        assertArrayEquals(arrayOf("size", "existing", "crosshair"), setting.keywords)
        assertFalse(setting.isSaved)
        assertEquals(emptyList<Int>(), changes)
        setting.set(true)
        assertEquals(listOf(4), changes)
    }
}
