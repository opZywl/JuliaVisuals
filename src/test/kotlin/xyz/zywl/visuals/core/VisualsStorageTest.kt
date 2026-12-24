/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VisualsStorageTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun aNewInstallImportsTheOldSettingsAndFoldersWithoutChangingThem() {
        val legacy = temporary.newFolder("config")
        val settings = write(legacy, "julia.json", "zywl-settings")
        val image = write(legacy, "julia/particles/spark.png", "image")
        val destination = File(temporary.root, ".zywl/visuals")

        VisualsStorage.prepare(legacy, destination)

        assertEquals("zywl-settings", read(destination, "settings.json"))
        assertEquals("image", read(destination, "particles/spark.png"))
        assertTrue(Files.isRegularFile(settings))
        assertTrue(Files.isRegularFile(image))
    }

    @Test
    fun settingsTheEarlierBuildImportedAreKeptAndRenamed() {
        val legacy = temporary.newFolder("config")
        write(legacy, "julia.json", "source")
        val destination = temporary.newFolder("visuals")
        write(destination, "julia.json", "already-imported-and-changed")
        write(destination, ".legacy-config-imported", "")

        VisualsStorage.prepare(legacy, destination)

        assertEquals("already-imported-and-changed", read(destination, "settings.json"))
        assertFalse(File(destination, "settings.before-import.json").exists())
    }

    @Test
    fun existingFilesAreNeverOverwrittenAndTheImportRunsOnce() {
        val legacy = temporary.newFolder("config")
        val old = write(legacy, "julia.json", "old")
        write(legacy, "julia/presets/mine.json", "old-preset")
        val destination = temporary.newFolder("visuals")
        write(destination, "settings.json", "current")
        write(destination, "presets/mine.json", "current-preset")

        VisualsStorage.prepare(legacy, destination)
        assertEquals("current", read(destination, "settings.json"))
        assertEquals("current-preset", read(destination, "presets/mine.json"))
        Files.delete(File(destination, "settings.json").toPath())
        Files.write(old, "changed".toByteArray(Charsets.UTF_8))
        VisualsStorage.prepare(legacy, destination)
        assertFalse(File(destination, "settings.json").exists())
    }

    @Test
    fun anInstallWithNothingOldStartsEmpty() {
        val legacy = temporary.newFolder("config")
        val destination = File(temporary.root, ".zywl/visuals")

        VisualsStorage.prepare(legacy, destination)

        assertTrue(destination.isDirectory)
        assertFalse(File(destination, "settings.json").exists())
    }

    private fun write(folder: File, relative: String, text: String): Path {
        val target = File(folder, relative).toPath()
        Files.createDirectories(target.parent)
        return Files.write(target, text.toByteArray(Charsets.UTF_8))
    }

    private fun read(folder: File, relative: String): String =
        String(Files.readAllBytes(File(folder, relative).toPath()), Charsets.UTF_8)
}
