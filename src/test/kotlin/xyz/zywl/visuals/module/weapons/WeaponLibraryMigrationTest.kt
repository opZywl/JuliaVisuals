/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WeaponLibraryMigrationTest {
    @Rule @JvmField val temp = TemporaryFolder()

    @Test
    fun importsAreSortedAndCannotOverrideVanillaOrBundledEntries() {
        val root = temp.newFolder("imports")
        val fixture = """{"id":"vanilla","name":"Chess piece"}"""
        for (name in listOf("Zulu", "alpha")) {
            assertTrue(File(root, name).mkdir())
            File(File(root, name), "weapon.json").writeText(fixture)
        }

        val library = WeaponLibrary(root)
        val ids = listOf("import:alpha", "import:zulu")
        assertEquals(1, library.version())
        assertEquals(root, library.importFolder())
        assertEquals(ids, library.imported().map { it.id })
        assertEquals(ids, library.all().takeLast(2).map { it.id })
        assertSame(library.vanilla(), library.all().first())
        assertSame(library.vanilla(), library.get("vanilla"))
        assertEquals("Chess piece", library.get(ids.first())?.name)
        assertNull(library.get(null))
        assertNull(library.get("missing"))

        library.replaceImported(library.vanilla())
        assertEquals(ids, library.imported().map { it.id })
        val previouslyListed = library.imported()
        assertTrue(File(File(root, "alpha"), "weapon.json").delete())
        library.reloadImported()
        assertNull(library.get("import:alpha"))
        assertEquals(2, previouslyListed.size)
        assertEquals(2, library.version())
        library.reloadBundled()
        assertEquals(3, library.version())
        assertEquals(1, library.imported().size)
    }

    @Test
    fun fixingAnInvalidManifestClearsItsLiveDiagnosticOnReload() {
        val root = temp.newFolder("imports")
        val dir = File(root, "Figure")
        assertTrue(dir.mkdir())
        val json = File(dir, "weapon.json")
        json.writeText("[]")
        val library = WeaponLibrary(root)
        val problems = library.importProblems()
        assertTrue(problems.containsKey("Figure"))
        assertTrue(library.imported().isEmpty())
        json.writeText("""{"name":"Desk figure"}""")
        library.reloadImported()
        assertFalse(problems.containsKey("Figure"))
        assertEquals("Desk figure", library.get("import:figure")?.name)
    }
}
