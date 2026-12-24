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
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.Collections
import java.util.Locale
import xyz.zywl.visuals.core.Core

/** Bundled models and local imports in the same order as the picker. */
internal class WeaponLibrary(private val importFolder: File) {
    private val bundled = LinkedHashMap<String, WeaponDef>()
    private val imported = LinkedHashMap<String, WeaponDef>()
    private val vanilla = WeaponDef.vanilla()
    private val importProblems = LinkedHashMap<String, String>()
    private var version = 0

    init {
        loadBundled()
        reloadImported()
    }

    private fun loadBundled() = BundledModelCatalog.loadInto(bundled)

    fun reloadBundled() {
        bundled.clear()
        loadBundled()
        version++
    }

    fun reloadImported() {
        imported.clear()
        importProblems.clear()
        val dirs = if (Files.isDirectory(importFolder.toPath(), NOFOLLOW_LINKS)) importFolder.listFiles() else null
        dirs?.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        for (dir in dirs.orEmpty()) {
            if (!LocalModelFiles.isModelDirectory(importFolder, dir)) continue
            try {
                val input = LocalModelFiles.openManifest(dir) ?: continue
                val json = input.bufferedReader(Charsets.UTF_8).use { JsonParser().parse(it).asJsonObject }
                json.addProperty("id", importId(dir))
                val model = WeaponDef.imported(json, dir)
                imported[model.id] = model
            } catch (e: IOException) {
                reportProblem(dir, e)
            } catch (e: RuntimeException) {
                reportProblem(dir, e)
            }
        }
        WeaponAssets.dropChanged(imported)
        version++
    }

    private fun reportProblem(dir: File, e: Exception) {
        importProblems[dir.name] = "its weapon.json can't be read (${e.message})"
        Core.LOG.warn("Imported weapon ${dir.name} not loaded: $e")
    }

    fun replaceImported(def: WeaponDef) {
        if (imported.containsKey(def.id)) imported[def.id] = def
    }

    fun importFolder(): File = importFolder
    fun importProblems(): Map<String, String> = Collections.unmodifiableMap(importProblems)
    fun version(): Int = version
    fun vanilla(): WeaponDef = vanilla

    fun get(id: String?): WeaponDef? = when (id) {
        null -> null
        "vanilla" -> vanilla
        else -> bundled[id] ?: imported[id]
    }

    fun all(): List<WeaponDef> = ArrayList<WeaponDef>(1 + bundled.size + imported.size).apply {
        add(vanilla)
        addAll(bundled.values)
        addAll(imported.values)
    }

    fun bundled(): List<WeaponDef> = ArrayList(bundled.values)
    fun imported(): List<WeaponDef> = ArrayList(imported.values)

    companion object {
        const val ROOT = "weapons/"
        const val IMPORT_PREFIX = "import:"

        @JvmStatic fun importId(dir: File): String = IMPORT_PREFIX + dir.name.lowercase(Locale.ROOT)
        @JvmStatic fun readJson(resource: String?): JsonObject? = BundledModelCatalog.readJson(resource)
    }
}
