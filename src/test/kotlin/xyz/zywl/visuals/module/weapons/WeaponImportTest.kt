/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonParser
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WeaponImportTest {
    @get:Rule val temp = TemporaryFolder()
    private val triangle = "v 0 0 0\nv 1 0 0\nv 0 2 0\nf 1 2 3\n"

    @Test fun nestedMaterialWinsAndSameNameFallbackStillWorks() {
        val folder = temp.newFolder("Coleção Local")
        val obj = File(folder, "modelo.obj")
        obj.writeText("mtllib material/body.mtl\n" + triangle)
        val material = File(folder, "material").apply { mkdir() }
        val images = File(material, "cores").apply { mkdir() }
        val first = File(images, "peça.png")
        val sameName = File(folder, "modelo.png")
        for (png in listOf(first, sameName)) {
            ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", png)
        }
        File(material, "body.mtl").writeText("newmtl cores\nmap_Kd cores/peça.png\n")
        assertEquals(first.canonicalFile, WeaponImport.findTexture(obj)?.canonicalFile)
        obj.writeText(triangle)
        assertEquals(sameName.canonicalFile, WeaponImport.findTexture(obj)?.canonicalFile)
        assertTrue(sameName.delete())
        assertNull(WeaponImport.findTexture(obj))
    }

    @Test fun faceBoundsAndBothGripModesSurviveManifestRoundTrip() {
        val folder = temp.newFolder("studio")
        val source = File(folder, "teste_local.OBJ").apply { writeText(triangle) }
        val model = ObjModel.read(WeaponImport.read(source, 1024L).inputStream(), 100)
        assertEquals(1, model.triangles())
        val manifest = WeaponImport.newJson(WeaponImport.displayName(source.name), source.name, model, "albedo.png")
        assertEquals("Teste Local", manifest.get("name").asString)
        assertEquals("albedo.png", manifest.getAsJsonObject("textures").get("albedo").asString)
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 1f, 2f, 0f), WeaponImport.floats(manifest, "bounds", 6), 0f)
        assertTrue(manifest.getAsJsonObject("grips").has("right"))
        assertFalse(manifest.getAsJsonObject("grips").has("left"))
        manifest.getAsJsonObject("import").addProperty("hands", 2)
        WeaponImport.applyGrip(manifest)
        val file = File(folder, "weapon.json")
        WeaponImport.write(file, manifest)
        val parsed = file.reader(Charsets.UTF_8).use { JsonParser().parse(it).asJsonObject }
        assertEquals("two_handed", parsed.get("grip").asString)
        assertTrue(parsed.getAsJsonObject("grips").has("left"))
        assertEquals("saber", parsed.get("animations").asString)
        for (extension in listOf("OBJ", "VOX", "BBMODEL", "JSON")) {
            assertEquals(extension.lowercase(java.util.Locale.ROOT), WeaponImport.kind("name.$extension"))
        }
    }
}
