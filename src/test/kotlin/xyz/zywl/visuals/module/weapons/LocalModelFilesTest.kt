/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalModelFilesTest {
    @get:Rule val files = TemporaryFolder()

    @Test
    fun directModelWithNestedTextureKeepsOriginalBytesAndStamp() {
        val catalog = files.newFolder("catalog")
        val model = File(catalog, "Lantern").apply { mkdir() }
        val materials = File(model, "materials").apply { mkdir() }
        val png = File(materials, "purple glass.png")
        val pixels = BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB)
        pixels.setRGB(0, 0, 0x7f982def)
        assertTrue(ImageIO.write(pixels, "png", png))
        val name = "materials/purple glass.png"
        assertTrue(LocalModelFiles.isModelDirectory(catalog, model))
        assertFalse(LocalModelFiles.isModelDirectory(catalog, materials))
        assertTrue(LocalModelFiles.hasFile(model, name))
        assertArrayEquals(png.readBytes(), LocalModelFiles.readTexture(model, name))
        assertEquals("${png.length()} ${png.lastModified()}", LocalModelFiles.stamp(model, name))
        assertNull(LocalModelFiles.readTexture(model, "materials/optional-normal.png"))
        assertEquals("-", LocalModelFiles.stamp(model, "materials/optional-normal.png"))
    }

    @Test
    fun manifestAndObjReadTheirOriginalDataAndRespectStreamContracts() {
        val model = files.newFolder("model")
        val manifest = """{"id":"paper-lantern","name":"Lanterna de papel"}"""
        File(model, "weapon.json").writeText(manifest)
        File(model, "model.obj").writeText("v 0 0 0\n")
        assertEquals(manifest, LocalModelFiles.openManifest(model)?.bufferedReader()?.use { it.readText() })
        checkNotNull(LocalModelFiles.open(model, "model.obj")).use { input ->
            assertEquals('v'.code, input.read())
            assertEquals(1L, input.skip(1))
            assertEquals("0 0 0\n", input.readBytes().toString(Charsets.UTF_8))
            assertEquals(-1, input.read())
            assertEquals(0, input.read(ByteArray(0), 0, 0))
        }
        assertNull(LocalModelFiles.open(model, "model_lod1.obj"))
    }

    @Test
    fun oversizedDescriptionIsNotLoadedAsAnOrdinaryManifest() {
        val model = files.newFolder("model")
        File(model, "weapon.json").bufferedWriter().use {
            it.write("""{"description":"""")
            it.write("a".repeat(1024 * 1024))
            it.write("""" }""")
        }
        try {
            LocalModelFiles.openManifest(model)?.close()
            fail("An oversized manifest should be reported to the catalog")
        } catch (expected: IOException) {
            assertTrue(expected.message.orEmpty().contains("limit"))
        }
    }
}