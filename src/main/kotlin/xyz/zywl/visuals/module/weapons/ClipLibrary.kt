/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.Arrays
import java.util.Collections
import java.util.Locale
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.core.Core

internal class ClipLibrary(private val overrides: File?) {
    private val clips: MutableMap<String, Clip> = LinkedHashMap()
    private val problems: MutableList<String> = ArrayList()

    init {
        reload()
    }

    fun reload(): Int {
        clips.clear()
        problems.clear()
        val index = WeaponLibrary.readJson("weapons/animations/index.json")
        if (index == null || !index.has("files")) {
            problems.add("animations/index.json is missing")
            if (AssetSource.ready()) {
                Core.LOG.warn("Weapon animations: the index is missing from the mod's files")
            }
            return 0
        }
        for (f in index.getAsJsonArray("files")) {
            val file = f.asString
            read(file, WeaponLibrary.readJson(ROOT + file))
        }
        val own = overrides?.listFiles()
        if (own != null) {
            Arrays.sort(own)
            for (f in own) {
                if (!f.isFile || !f.name.lowercase(Locale.ROOT).endsWith(".json")) continue
                try {
                    InputStreamReader(FileInputStream(f), StandardCharsets.UTF_8).use { reader ->
                        val e = JsonParser().parse(reader)
                        read(f.name, if (e != null && e.isJsonObject) e.asJsonObject else null)
                    }
                } catch (ex: IOException) {
                    problems.add("${f.name} can't be read (${ex.message})")
                } catch (ex: RuntimeException) {
                    problems.add("${f.name} can't be read (${ex.message})")
                }
            }
        }
        return clips.size
    }

    private fun read(file: String, o: JsonObject?) {
        if (o == null || !o.has("clips") || !o.get("clips").isJsonObject) {
            problems.add("$file is missing or not a clip file")
            return
        }
        for ((name, e) in o.getAsJsonObject("clips").entrySet()) {
            try {
                Clip.Ease.takeUnknown()
                clips[name] = Clip(name, e.asJsonObject)
                val eases = Clip.Ease.takeUnknown()
                if (eases.isEmpty()) continue
                problems.add("$file: clip $name names easings that don't exist $eases (inOutSine used)")
            } catch (ex: RuntimeException) {
                problems.add("$file: clip $name (${ex.message})")
                Core.LOG.warn("Weapon animation {} in {} is invalid", *arrayOf<Any>(name, file, ex))
            }
        }
    }

    fun get(name: String?): Clip? = if (name == null) null else clips[name]

    fun has(name: String?): Boolean = name != null && clips.containsKey(name)

    fun names(): List<String> = ArrayList(clips.keys)

    fun problems(): List<String> = Collections.unmodifiableList(problems)

    fun find(suffix: String?, vararg prefixes: String?): Clip? {
        for (p in prefixes) {
            if (p == null) continue
            val c = clips["${p}_$suffix"]
            if (c != null) {
                return c
            }
        }
        return null
    }

    fun swings(prefix: String?): List<Clip> {
        val out = ArrayList<Clip>()
        for ((name, clip) in clips) {
            if (!name.startsWith("${prefix}_swing_")) continue
            out.add(clip)
        }
        return out
    }

    companion object {
        const val ROOT = "weapons/animations/"
    }
}
