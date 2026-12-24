/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.asset

import xyz.zywl.visuals.core.Core
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets

object AssetSource {
    private const val ROOT = "/assets/julia/"
    private const val MAX_BYTES = 0x2000000

    @JvmStatic
    fun open(path: String?): InputStream? = if (safe(path)) ExtensionResources.open(ROOT + path) else null

    @JvmStatic
    fun bytes(path: String?): ByteArray? {
        return try {
            open(path)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16384)
                while (true) {
                    val n = input.read(buffer)
                    if (n == -1) {
                        break
                    }
                    if (out.size() > MAX_BYTES - n) {
                        throw IOException("Resource too large")
                    }
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
        } catch (e: IOException) {
            Core.LOG.warn("Could not read resource {}", path)
            null
        }
    }

    @JvmStatic
    fun text(path: String?): String? = bytes(path)?.let { String(it, StandardCharsets.UTF_8) }

    @JvmStatic
    fun ready(): Boolean = true

    @JvmStatic
    fun generation(): Int = 0

    @JvmStatic
    fun addListener(listener: Runnable?) {
    }

    @JvmStatic
    fun safe(path: String?): Boolean {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.indexOf('\\') >= 0 || path.indexOf(':') >= 0 || path.indexOf('\u0000') >= 0) {
            return false
        }
        for (part in path.split("/")) {
            if (part.isEmpty() || part == "." || part == "..") {
                return false
            }
        }
        return true
    }
}
