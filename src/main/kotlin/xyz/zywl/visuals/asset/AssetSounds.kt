/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.asset

import net.minecraft.client.Minecraft
import net.minecraft.client.audio.ISoundEventAccessor
import net.minecraft.client.audio.SoundCategory
import net.minecraft.client.audio.SoundEventAccessorComposite
import net.minecraft.client.audio.SoundManager
import net.minecraft.client.audio.SoundPoolEntry
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.mixin.AccessorSoundHandler
import java.io.FileNotFoundException
import java.io.InputStream
import java.lang.reflect.Method
import java.net.MalformedURLException
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.nio.charset.StandardCharsets

object AssetSounds {
    private const val DIR = "sounds/weapons/"
    private val NAMES = arrayOf("chainsaw_idle", "chainsaw_full", "chainsaw_start", "chainsaw_pull", "chainsaw_stop", "chainsaw_bite", "chainsaw_others")
    private var warned = false

    @JvmStatic
    fun event(name: String?): ResourceLocation = ResourceLocation("julia", "weapons.$name")

    @JvmStatic
    @Throws(MalformedURLException::class)
    fun url(location: ResourceLocation?): URL? {
        if (location == null || "julia" != location.resourceDomain) {
            return null
        }
        val path = location.resourcePath
        if (!path.startsWith(DIR) || !AssetSource.safe(path)) {
            return null
        }
        return URL(null, "julia-asset:$path", object : URLStreamHandler() {
            override fun openConnection(u: URL): URLConnection {
                return object : URLConnection(u) {
                    override fun connect() {
                    }

                    override fun getInputStream(): InputStream = AssetSource.open(path) ?: throw FileNotFoundException(path)
                }
            }
        })
    }

    @JvmStatic
    fun ensure(): Boolean {
        if (!AssetSource.ready()) {
            return false
        }
        return try {
            val handler = Minecraft.getMinecraft().soundHandler ?: return false
            if (handler.getSound(event(NAMES[0])) != null) {
                return true
            }
            val registry = AccessorSoundHandler.getFvSoundRegistry(handler) ?: throw IllegalStateException("The game's sound registry is out of reach")
            for (n in NAMES) {
                val composite = SoundEventAccessorComposite(event(n), 1.0, 1.0, SoundCategory.PLAYERS)
                composite.addSoundToEventPool(Entry(SoundPoolEntry(ResourceLocation("julia", "$DIR$n.ogg"), 1.0, 1.0, false)))
                registry.registerSound(composite)
            }
            true
        } catch (e: LinkageError) {
            silent(e)
        } catch (e: RuntimeException) {
            silent(e)
        }
    }

    private fun silent(failure: Throwable): Boolean {
        if (!warned) {
            warned = true
            Core.LOG.warn("The weapons' sounds could not be added to the game's sounds; they stay silent", failure)
        }
        return false
    }

    @JvmStatic
    fun checkForTest(): String {
        val sb = StringBuilder("events added " + ensure())
        try {
            var method: Method? = null
            for (name in arrayOf("getURLForSoundResource", "func_148612_a")) {
                try {
                    method = SoundManager::class.java.getDeclaredMethod(name, ResourceLocation::class.java)
                    break
                } catch (ignored: NoSuchMethodException) {
                }
            }
            if (method == null) {
                return sb.append("; SoundManager.getURLForSoundResource not found").toString()
            }
            method.isAccessible = true
            val handler = Minecraft.getMinecraft().soundHandler
            for (n in NAMES) {
                val url = method.invoke(null, ResourceLocation("julia", "$DIR$n.ogg")) as URL
                val head = ByteArray(4)
                var total = 0L
                url.openStream().use { input ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) {
                            break
                        }
                        if (total < 4L) {
                            System.arraycopy(buf, 0, head, total.toInt(), Math.min(4L - total, r.toLong()).toInt())
                        }
                        total += r.toLong()
                    }
                }
                sb.append("; ").append(n).append(": event ").append(if (handler.getSound(event(n)) != null) "yes" else "NO").append(", ").append(url.protocol).append(", ").append(total).append(" bytes").append(if (String(head, StandardCharsets.ISO_8859_1) == "OggS") " (Ogg)" else " (NOT Ogg)")
            }
        } catch (e: Exception) {
            sb.append("; failed: ").append(e)
        }
        return sb.toString()
    }

    private class Entry(private val entry: SoundPoolEntry) : ISoundEventAccessor<SoundPoolEntry> {
        override fun getWeight(): Int = 1

        override fun cloneEntry(): SoundPoolEntry = SoundPoolEntry(entry)
    }
}
