/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SkinLibraryMigrationTest {
    @Rule @JvmField val tmp = TemporaryFolder()

    @Test
    fun loadsExistingMetadataAndPreservesOrdering() {
        val dir = tmp.newFolder()
        dir.resolve("library.json").writeText(
            """
            {"version":1,"skins":[
              {"file":"Zulu.png","name":"Zulu","model":"slim","added":8,"lastWorn":2,"favorite":true,"hash":"one","size":128},
              {"file":"alpha.PNG","name":"Alpha","model":"classic","added":7,"lastWorn":9,"hash":"two","size":64},
              {"file":"notes.txt","name":"Notes"},
              {"file":"Zulu.png","name":"Duplicate"}],
              "recent":["playerOne","playerTwo","!"]}
            """.trimIndent(),
        )

        val lib = SkinLibrary(dir)
        lib.load()
        assertEquals(listOf("Zulu", "Alpha"), lib.entries().map { it.name })
        assertEquals(listOf("Alpha", "Zulu"), lib.sorted(SkinLibrary.Sort.RECENT, false, null).map { it.name })
        assertEquals(listOf("Zulu", "Alpha"), lib.sorted(SkinLibrary.Sort.RECENT, true, null).map { it.name })
        assertEquals(listOf("Alpha"), lib.sorted(SkinLibrary.Sort.NAME, false, "  ALph ").map { it.name })
        assertEquals(listOf("playerOne", "playerTwo"), lib.recent())
        assertTrue(lib.byHash("one")!!.hd())
        assertTrue(lib.byName("zulu")!!.slim)
        assertNull(lib.byName("Notes"))
    }

    @Test
    fun undoRestoresTheSameEntryWithoutDeletingTheFile() {
        val dir = tmp.newFolder()
        val png = writePng()
        dir.resolve("skin.png").writeBytes(png)
        dir.resolve("library.json").writeText("""{"skins":[{"file":"skin.png","name":"Skin","hash":"sample"}]}""")
        val lib = SkinLibrary(dir)
        lib.load()
        val entry = lib.byHash("sample")!!

        lib.delete(entry, true)
        assertFalse(lib.contains(entry))
        assertNull(lib.byHash("sample"))
        assertSame(entry, lib.undoEntry())
        val wore = BooleanArray(1)
        assertSame(entry, lib.undo(wore))
        assertTrue(wore[0])
        assertTrue(lib.contains(entry))
        assertSame(entry, lib.byHash("sample"))
        assertArrayEquals(png, dir.resolve("skin.png").readBytes())
    }

    @Test
    fun copiesIndependentlyWithoutReplacingCatalogFiles() {
        val dir = tmp.newFolder()
        val lib = SkinLibrary(dir)
        val first = writePng(0xff334455.toInt())
        val second = writePng(0xff556677.toInt())

        val one = lib.copyInto(first, "Preview")
        val two = lib.copyInto(second, "Preview")
        assertEquals("Preview.png", one.name)
        assertEquals("Preview (2).png", two.name)
        assertEquals(dir.canonicalFile, one.parentFile.canonicalFile)
        assertEquals(dir.canonicalFile, two.parentFile.canonicalFile)
        assertArrayEquals(first, one.readBytes())
        assertArrayEquals(second, two.readBytes())
    }

    @Test
    fun importsASelectedPngAndRecognizesTheSamePixels() {
        val dir = tmp.newFolder()
        val source = tmp.newFile("Picked.png")
        source.writeBytes(writePng())
        val lib = SkinLibrary(dir)

        val file = lib.importFile(source)
        assertNotNull(file)
        assertEquals("Picked.png", file)
        assertArrayEquals(source.readBytes(), dir.resolve(file!!).readBytes())
        assertNull(lib.importFile(source))
    }

    private fun writePng(color: Int = 0xff445566.toInt()): ByteArray {
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(8, 8, color)
        return ByteArrayOutputStream().use {
            assertTrue(ImageIO.write(image, "png", it))
            it.toByteArray()
        }
    }
}
