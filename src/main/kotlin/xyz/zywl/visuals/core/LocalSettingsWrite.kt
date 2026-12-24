/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE

/** Stages complete local settings or preset bytes in the same directory before replacing the old file. */
internal object LocalSettingsWrite {
    @Throws(IOException::class)
    @Synchronized
    fun replace(target: Path, contents: ByteArray) = replace(target, contents) { from, to ->
        Files.move(from, to, REPLACE_EXISTING, ATOMIC_MOVE)
    }

    @Throws(IOException::class)
    internal fun replace(target: Path, contents: ByteArray, atomicMove: (Path, Path) -> Unit) {
        val destination = target.toAbsolutePath()
        val parent = destination.parent ?: throw IOException("No directory for $destination")
        Files.createDirectories(parent)
        val staged = Files.createTempFile(parent, ".julia-settings-", ".tmp")
        try {
            FileChannel.open(staged, WRITE, NOFOLLOW_LINKS).use { channel ->
                val buffer = ByteBuffer.wrap(contents)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            try {
                atomicMove(staged, destination)
            } catch (unsupported: AtomicMoveNotSupportedException) {
                // A provider may leave both paths undefined after a failed non-atomic replacement.
                // Never remove or replace an existing settings file that way.
                if (Files.exists(destination, NOFOLLOW_LINKS)) throw unsupported
                // No REPLACE_EXISTING: another writer may have created it since the check.
                Files.move(staged, destination)
            }
        } catch (failure: Exception) {
            try {
                Files.deleteIfExists(staged)
            } catch (cleanup: Exception) {
                failure.addSuppressed(cleanup)
            }
            throw failure
        }
    }
}
