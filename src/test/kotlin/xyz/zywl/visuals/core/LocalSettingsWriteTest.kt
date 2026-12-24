/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import xyz.zywl.visuals.setting.TextSetting

class LocalSettingsWriteTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun settingsAndPresetsSaveOverAnOldUnrelatedStagingDirectory() {
        val root = temporary.root.toPath()
        val settings = root.resolve("settings.json")
        val stale = Files.createDirectory(root.resolve("settings.json.tmp"))
        val kept = Files.write(stale.resolve("keep.txt"), "keep".toByteArray())
        val modules = ModuleManager()
        val config = ConfigManager(settings.toFile(), modules)
        val value = TextSetting("fixture", "Fixture", "", "", 32)
        config.addGeneral(value)
        value.set("janela")
        config.save()
        assertEquals("janela", readJson(settings).getAsJsonObject("general").get("fixture").asString)
        value.set("escuro")
        config.save()
        assertEquals("escuro", readJson(settings).getAsJsonObject("general").get("fixture").asString)
        assertEquals("keep", String(Files.readAllBytes(kept), Charsets.UTF_8))

        val presetsDir = Files.createDirectory(root.resolve("presets"))
        val oldPresetTmp = Files.write(presetsDir.resolve("Demo.json.tmp"), "old stage".toByteArray())
        val active = TextSetting("preset", "Preset", "", "", 32)
        val presets = PresetManager(presetsDir.toFile(), config, modules, active)
        assertNull(presets.create("Demo"))
        assertEquals("Demo", active.get())
        val data = readJson(presetsDir.resolve("Demo.json"))
        assertEquals("escuro", data.getAsJsonObject("config").getAsJsonObject("general").get("fixture").asString)
        assertEquals("old stage", String(Files.readAllBytes(oldPresetTmp), Charsets.UTF_8))
        assertNoStages(root)
        assertNoStages(presetsDir)
    }

    @Test fun aFailedReplaceKeepsTheExistingDestinationAndLeavesNoStage() {
        val parent = temporary.newFolder("failed").toPath()
        val occupied = Files.createDirectory(parent.resolve("settings.json"))
        val kept = Files.write(occupied.resolve("original.txt"), byteArrayOf(17, 34, 51))
        try {
            LocalSettingsWrite.replace(occupied, byteArrayOf(0))
            fail("a non-empty directory cannot be replaced with a settings file")
        } catch (_: IOException) {
            assertTrue(Files.isDirectory(occupied))
            assertArrayEquals(byteArrayOf(17, 34, 51), Files.readAllBytes(kept))
            assertNoStages(parent)
        }
    }

    @Test fun nonAtomicFallbackCanCreateButNeverReplacesTheLastGoodFile() {
        val parent = temporary.newFolder("non-atomic").toPath()
        val existing = Files.write(parent.resolve("settings.json"), "last good".toByteArray())
        val notSupported = { from: Path, to: Path ->
            throw AtomicMoveNotSupportedException(from.toString(), to.toString(), "test provider")
        }
        try {
            LocalSettingsWrite.replace(existing, "not published".toByteArray(), notSupported)
            fail("replacement without atomic move could lose the last saved file")
        } catch (_: AtomicMoveNotSupportedException) {
            assertEquals("last good", String(Files.readAllBytes(existing), Charsets.UTF_8))
        }

        val fresh = parent.resolve("new.json")
        LocalSettingsWrite.replace(fresh, "created".toByteArray(), notSupported)
        assertEquals("created", String(Files.readAllBytes(fresh), Charsets.UTF_8))
        assertNoStages(parent)
    }

    @Test fun concurrentWritersOnlyPublishACompleteDocument() {
        val parent = temporary.newFolder("parallel").toPath()
        val destination = parent.resolve("settings.json")
        val start = CountDownLatch(1)
        val first = ("{\"value\":\"" + "A".repeat(16384) + "\"}").toByteArray(Charsets.UTF_8)
        val second = ("{\"value\":\"" + "Z".repeat(16384) + "\"}").toByteArray(Charsets.UTF_8)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val futures = listOf(first, second).map { bytes ->
                pool.submit {
                    assertTrue(start.await(5, TimeUnit.SECONDS))
                    LocalSettingsWrite.replace(destination, bytes)
                }
            }
            start.countDown()
            futures.forEach { it.get(10, TimeUnit.SECONDS) }
            val written = Files.readAllBytes(destination)
            assertTrue(written.contentEquals(first) || written.contentEquals(second))
            assertNoStages(parent)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun readJson(path: Path) =
        JsonParser().parse(String(Files.readAllBytes(path), Charsets.UTF_8)).asJsonObject

    private fun assertNoStages(parent: Path) {
        Files.newDirectoryStream(parent, ".julia-settings-*.tmp").use {
            assertTrue("staged file survived", !it.iterator().hasNext())
        }
    }
}
