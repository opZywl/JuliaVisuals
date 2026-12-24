package xyz.zywl.visuals.module.weapons

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalWeaponEditorTest {
    @Rule @JvmField val temporary = TemporaryFolder()

    @Test
    fun selectionsImportGroupingAndFallbackKeepTheOriginalMenuBehavior() {
        val root = temporary.newFolder("imports")
        val zulu = model(root, "Zulu")
        val alpha = model(root, "alpha")
        val library = WeaponLibrary(root)
        val editor = LocalWeaponEditor(library)
        val imported = editor.owner("imported", "Imported")
        val vanilla = editor.owner("vanilla", "Vanilla")

        assertEquals("vanilla", editor.selected())
        assertSame(library.vanilla(), editor.selectedDef())
        editor.select(null)
        editor.select("not-a-card")
        assertEquals("vanilla", editor.selected())
        assertTrue(vanilla.isShown())
        assertFalse(imported.isActive())

        imported.show()
        assertEquals("import:alpha", editor.selected())
        assertTrue(imported.isShown())
        assertTrue(imported.isActive())
        assertFalse(imported.isMultiple())
        assertEquals("Imported", imported.styleName())
        assertEquals("weapon", imported.kind())
        assertEquals("weapons", imported.kinds())
        assertEquals("Imported", imported.searchGroup(null))
        assertEquals("Imported \u203a Placement", imported.searchGroup("Placement"))
        assertTrue(imported.foundElsewhereByNameOnly())

        assertTrue(alpha.delete())
        library.reloadImported()
        assertEquals("import:alpha", editor.selected())
        assertSame(library.vanilla(), editor.selectedDef())
        assertFalse(imported.isShown())
        imported.show()
        assertEquals("import:zulu", editor.selected())

        assertTrue(zulu.delete())
        library.reloadImported()
        imported.show()
        assertEquals("import:zulu", editor.selected())
        assertSame(library.vanilla(), editor.selectedDef())
        vanilla.show()
        assertEquals("vanilla", editor.selected())
    }

    @Test
    fun cardOrderAndCategoryCountsRetainTheirDifferentScopes() {
        val root = temporary.newFolder("imports")
        model(root, "Desk")
        val library = WeaponLibrary(root)
        val editor = LocalWeaponEditor(library)
        val bundled = library.bundled()

        assertTrue("embedded model catalog is on the classpath", bundled.isNotEmpty())
        assertEquals(bundled, editor.bundledWeapons())
        assertEquals(listOf(library.vanilla()) + bundled, editor.cardWeapons())
        assertEquals(0, editor.countIn(null))
        for (category in WeaponDef.Category.values()) {
            assertEquals(library.all().count { it.category == category }, editor.countIn(category))
        }
        assertEquals(1, editor.countIn(library.imported().single().category))
    }

    @Test
    fun previewEditorExpiresAtOriginalThresholdAndOnlyExplicitlyReopens() {
        val editor = LocalWeaponEditor(WeaponLibrary(temporary.newFolder("imports")))
        val start = 100L
        assertFalse(editor.editing(start))
        editor.setEditing(true, start)
        assertTrue(editor.editing(start + 499_999_999L))
        assertFalse(editor.editing(start + 500_000_000L))

        // A draw at exactly the boundary refreshes a still-enabled editor.
        editor.editorShown(start + 500_000_000L)
        assertTrue(editor.editing(start + 500_000_001L))
        editor.editorShown(start + 1_000_000_001L)
        assertFalse(editor.editing(start + 1_000_000_002L))
        editor.editorShown(start + 1_000_000_003L)
        assertFalse(editor.editing(start + 1_000_000_004L))

        editor.setEditing(true, start + 1_000_000_005L)
        assertTrue(editor.editing(start + 1_000_000_006L))
        editor.setEditing(false, start + 1_000_000_007L)
        assertFalse(editor.editing(start + 1_000_000_008L))
    }

    private fun model(root: File, name: String): File {
        val folder = File(root, name)
        assertTrue(folder.mkdir())
        return File(folder, "weapon.json").apply { writeText("""{"name":"Desk figure"}""") }
    }
}
