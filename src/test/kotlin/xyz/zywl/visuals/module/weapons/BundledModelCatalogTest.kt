/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledModelCatalogTest {
    @Test
    fun allPackagedDefinitionsLoadInTheDeclaredOrder() {
        val index = checkNotNull(WeaponLibrary.readJson("weapons/index.json"))
        val declared = index.getAsJsonArray("weapons").map { it.asString }
        assertTrue(declared.isNotEmpty())
        val models = LinkedHashMap<String, WeaponDef>()
        BundledModelCatalog.loadInto(models)
        assertEquals(declared, models.keys.toList())
        assertTrue(models.values.all { it.name.isNotBlank() && it.folder == null })
    }

    @Test
    fun animationIndexEntriesRemainReadableThroughTheJavaFacade() {
        val index = checkNotNull(WeaponLibrary.readJson("weapons/animations/index.json"))
        val files = index.getAsJsonArray("files").map { it.asString }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val animation = checkNotNull(WeaponLibrary.readJson("weapons/animations/$file"))
            assertTrue("$file must contain clips", animation.get("clips")?.isJsonObject == true)
        }
    }

    @Test
    fun missingPackagedManifestReturnsNull() {
        assertNull(WeaponLibrary.readJson("weapons/no-such-bundled-model/weapon.json"))
    }
}
