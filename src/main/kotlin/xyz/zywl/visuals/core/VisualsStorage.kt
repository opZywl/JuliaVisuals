/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

object VisualsStorage {
    const val SETTINGS_FILE = "settings.json"
    private const val IMPORTED_MARKER = ".imported"
    private const val EARLIER_MARKER = ".legacy-config-imported"
    private const val EARLIER_SETTINGS = "julia.json"
    private val LEGACY_NAMES = arrayOf("julia")

    @JvmStatic
    fun directory(): File = File(File(System.getProperty("user.home"), ".zywl"), "visuals")

    @JvmStatic
    @Throws(IOException::class)
    fun prepare(legacyConfig: File?): File = prepare(legacyConfig, directory())

    @JvmStatic
    @Throws(IOException::class)
    fun prepare(legacyConfig: File?, destination: File): File {
        val target = destination.toPath()
        Files.createDirectories(target)
        val marker = target.resolve(IMPORTED_MARKER)
        if (!Files.exists(marker)) {
            importSettings(legacyConfig, target)
            for (name in LEGACY_NAMES) {
                copyMissing(File(legacyConfig, name).toPath(), target)
            }
            Files.createFile(marker)
            Files.deleteIfExists(target.resolve(EARLIER_MARKER))
        }
        val earlier = target.resolve(EARLIER_SETTINGS)
        val settings = target.resolve(SETTINGS_FILE)
        if (Files.isRegularFile(earlier) && !Files.exists(settings)) {
            Files.move(earlier, settings)
        }
        return destination
    }

    private fun importSettings(legacyConfig: File?, target: Path) {
        val source = newestSettings(legacyConfig) ?: return
        val settings = target.resolve(SETTINGS_FILE)
        val earlier = target.resolve(EARLIER_SETTINGS)
        if (!Files.exists(settings) && !Files.exists(earlier)) {
            Files.copy(source, settings, StandardCopyOption.COPY_ATTRIBUTES)
        }
    }

    private fun newestSettings(legacyConfig: File?): Path? {
        var newest: Path? = null
        for (name in LEGACY_NAMES) {
            val candidate = File(legacyConfig, "$name.json").toPath()
            if (!Files.isRegularFile(candidate)) {
                continue
            }
            if (newest == null || Files.getLastModifiedTime(candidate) > Files.getLastModifiedTime(newest)) {
                newest = candidate
            }
        }
        return newest
    }

    private fun copyMissing(source: Path, target: Path) {
        if (!Files.isDirectory(source) || source.toAbsolutePath().normalize() == target.toAbsolutePath().normalize()) {
            return
        }
        Files.walkFileTree(source, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(directory: Path, attributes: BasicFileAttributes): FileVisitResult {
                Files.createDirectories(target.resolve(source.relativize(directory).toString()))
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                val output = target.resolve(source.relativize(file).toString())
                if (!Files.exists(output)) {
                    Files.copy(file, output, StandardCopyOption.COPY_ATTRIBUTES)
                }
                return FileVisitResult.CONTINUE
            }
        })
    }
}
