/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.image.ImageLoader
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.channels.Channels
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.READ
import java.nio.file.attribute.BasicFileAttributes

/** All imported-model reads are relative to one selected, ordinary model directory. */
internal object LocalModelFiles {
    private const val MANIFEST_LIMIT = 1024L * 1024
    private const val JSON_LIMIT = 16L * 1024 * 1024
    private const val MODEL_LIMIT = 64L * 1024 * 1024

    @JvmStatic
    fun isModelDirectory(catalog: File, candidate: File): Boolean = inspect {
        val root = realDirectory(catalog) ?: return@inspect false
        val dir = candidate.toPath().toAbsolutePath().normalize()
        if (dir.parent != catalog.toPath().toAbsolutePath().normalize()) return@inspect false
        val child = root.resolve(dir.fileName)
        Files.isDirectory(child, NOFOLLOW_LINKS) && child.toRealPath() == child
    } ?: false

    @JvmStatic
    fun hasFile(folder: File, name: String?): Boolean = member(folder, name) != null

    @JvmStatic
    fun stamp(folder: File, name: String?): String {
        val path = member(folder, name) ?: return "-"
        return inspect {
            val a = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (a.isRegularFile) "${a.size()} ${a.lastModifiedTime().toMillis()}" else "-"
        } ?: "-"
    }

    @JvmStatic
    @Throws(IOException::class)
    fun openManifest(folder: File): InputStream? = openMember(folder, "weapon.json", MANIFEST_LIMIT)

    @JvmStatic
    @Throws(IOException::class)
    fun readTexture(folder: File, name: String?): ByteArray? =
        openMember(folder, name, ImageLoader.MAX_BYTES)?.use { it.readBytes() }

    @JvmStatic
    @Throws(IOException::class)
    fun open(folder: File, name: String?): InputStream? {
        val limit = when {
            name.equals("weapon.json", ignoreCase = true) -> MANIFEST_LIMIT
            name?.endsWith(".json", ignoreCase = true) == true -> JSON_LIMIT
            else -> MODEL_LIMIT
        }
        return openMember(folder, name, limit)
    }

    internal fun checkedModelDirectory(folder: File): Path? = inspect { realDirectory(folder) }

    private fun realDirectory(folder: File): Path? {
        val path = folder.toPath().toAbsolutePath().normalize()
        val parent = path.parent ?: return null
        // The library and the model directory themselves may not redirect to another tree.
        val base = parent.parent?.toRealPath()?.resolve(parent.fileName) ?: parent
        if (!Files.isDirectory(base, NOFOLLOW_LINKS) || base.toRealPath() != base) return null
        val dir = base.resolve(path.fileName)
        return dir.takeIf { Files.isDirectory(it, NOFOLLOW_LINKS) && it.toRealPath() == it }
    }

    private fun member(folder: File, name: String?): Path? = inspect {
        val relative = name?.replace('\\', '/') ?: return@inspect null
        if (!AssetSource.safe(relative)) return@inspect null
        var path = realDirectory(folder) ?: return@inspect null
        val parts = relative.split('/')
        for ((index, part) in parts.withIndex()) {
            path = path.resolve(part)
            val a = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
            if (if (index == parts.lastIndex) !a.isRegularFile else !a.isDirectory) return@inspect null
            if (path.toRealPath() != path) return@inspect null
        }
        path
    }

    private inline fun <T> inspect(block: () -> T): T? = try {
        block()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: InvalidPathException) {
        null
    }

    private fun openMember(folder: File, name: String?, limit: Long): InputStream? {
        val path = member(folder, name) ?: return null
        val channel = Files.newByteChannel(path, READ, NOFOLLOW_LINKS)
        try {
            val size = channel.size()
            if (size > limit) throw IOException("Model asset exceeds the " + limit / 1024 + " KiB limit")
            if (member(folder, name) != path) throw IOException("Model asset changed while opening")
            // Bound the actual reads as well as the size check; do not buffer a full OBJ in memory.
            return SnapshotInput(Channels.newInputStream(channel), size)
        } catch (failure: Throwable) {
            channel.close()
            throw failure
        }
    }

    private class SnapshotInput(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
        override fun read(): Int {
            if (remaining == 0L) return -1
            return super.read().also { if (it >= 0) remaining-- }
        }

        override fun read(bytes: ByteArray, off: Int, len: Int): Int {
            if (off < 0 || len < 0 || off > bytes.size - len) throw IndexOutOfBoundsException()
            if (len == 0) return 0
            if (remaining == 0L) return -1
            val size = minOf(remaining, len.toLong()).toInt()
            return super.read(bytes, off, size).also { if (it > 0) remaining -= it.toLong() }
        }

        override fun skip(n: Long): Long =
            if (n <= 0L) 0L else super.skip(minOf(n, remaining)).also { remaining -= it }

        override fun available(): Int = minOf(remaining, super.available().toLong()).toInt()
    }
}