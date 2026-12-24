/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.Setting

class ConfigManager(val file: File, private val modules: ModuleManager) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    var isLoading = false
        private set
    private var dirty = false
    private var lastChange = 0L
    private var changeCount = 0
    private var migrateFrom = 0
    private var renamed = false
    private var reshaped = false
    private val general: MutableList<Setting?> = ArrayList()
    private val notInPresets: MutableList<Setting?> = ArrayList()
    private var firstStart: Runnable? = null

    fun addGeneral(setting: Setting?) {
        general.add(setting)
    }

    fun addGeneralNotInPresets(setting: Setting?) {
        general.add(setting)
        notInPresets.add(setting)
    }

    fun onFirstStart(firstStart: Runnable?) {
        this.firstStart = firstStart
    }

    fun presetGeneral(): List<Setting?> = general.filterTo(ArrayList()) { it !in notInPresets }

    fun attachListeners() {
        val listener = Runnable { markDirty() }
        for (m in modules.modules) {
            for (s in m.settings) {
                s.addListener(listener)
            }
        }
        for (s in general) {
            s!!.addListener(listener)
        }
    }

    fun markDirty() {
        ++changeCount
        if (!isLoading) {
            dirty = true
            lastChange = System.currentTimeMillis()
        }
    }

    fun changeCount(): Int = changeCount

    fun tick() {
        if (dirty && System.currentTimeMillis() - lastChange >= SAVE_DELAY_MS) {
            save()
        }
    }

    fun saveIfDirty() {
        if (dirty) {
            save()
        }
    }

    fun load() {
        if (!file.isFile) {
            Core.LOG.info("No config at {}, using defaults", *arrayOf<Any?>(file))
            if (firstStart != null) {
                isLoading = true
                ++reading
                try {
                    firstStart!!.run()
                } finally {
                    isLoading = false
                    --reading
                }
            }
            save()
            return
        }
        isLoading = true
        ++reading
        try {
            InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8).use { reader ->
                val root = JsonParser().parse(reader)
                if (root == null || !root.isJsonObject) {
                    throw IOException("root is not a JSON object")
                }
                val version = if (root.asJsonObject.has("version") && root.asJsonObject["version"].isJsonPrimitive) root.asJsonObject["version"].asInt else 1
                if (version < VERSION) {
                    migrateFrom = version
                }
                val generalJson = if (root.asJsonObject.has("general") && root.asJsonObject["general"].isJsonObject) root.asJsonObject.getAsJsonObject("general") else JsonObject()
                for (s in general) {
                    if (!generalJson.has(s!!.id)) continue
                    try {
                        s.fromJson(generalJson[s.id])
                    } catch (e: RuntimeException) {
                        Core.LOG.warn("Ignoring invalid value for general.{}", *arrayOf<Any?>(s.id))
                    }
                }
                val modulesJson = if (root.asJsonObject.has("modules") && root.asJsonObject["modules"].isJsonObject) root.asJsonObject.getAsJsonObject("modules") else JsonObject()
                for (m in modules.modules) {
                    val moduleJson = section(modulesJson, m) ?: continue
                    if (!modulesJson.has(m.id)) {
                        renamed = true
                        Core.LOG.info("Config: the section saved as '{}' is now '{}' ({})", legacyKey(modulesJson, m), m.id, m.name)
                    }
                    for (s in m.settings) {
                        if (!s.isSaved || !moduleJson.has(s.id)) continue
                        try {
                            s.fromJson(moduleJson[s.id])
                        } catch (e: RuntimeException) {
                            Core.LOG.warn("Ignoring invalid value for {}.{}", m.id, s.id)
                        }
                    }
                    if (!carryOver(m, moduleJson)) continue
                    reshaped = true
                    Core.LOG.info("Config: carried the old settings of {} over to their new places", *arrayOf<Any?>(m.name))
                }
                Core.LOG.info("Loaded config from {}", *arrayOf<Any?>(file))
            }
        } catch (e: Exception) {
            migrateFrom = 0
            val backup = File(file.parentFile, "${file.name}.broken")
            Core.LOG.error("Could not read {}, keeping it as {} and using defaults", file, backup.name, e)
            try {
                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (ignored: IOException) {
            }
            if (firstStart != null) {
                try {
                    firstStart!!.run()
                } catch (failed: RuntimeException) {
                    Core.LOG.error("Could not apply the first-start settings", failed)
                }
            }
        } finally {
            isLoading = false
            --reading
        }
        val wasReshaped = reshaped
        reshaped = false
        if (wasReshaped && migrateFrom == 0 && !renamed) {
            val backup = File(file.parentFile, "${file.name}.before-reshape")
            try {
                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                Core.LOG.warn("Could not keep a copy of the old config as {}", *arrayOf<Any?>(backup.name))
            }
            save()
        }
        val wasRenamed = renamed
        renamed = false
        if (wasRenamed && migrateFrom == 0) {
            val backup = File(file.parentFile, "${file.name}.before-rename")
            try {
                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                Core.LOG.warn("Could not keep a copy of the old config as {}", *arrayOf<Any?>(backup.name))
            }
            save()
        }
        if (migrateFrom > 0) {
            val backup = File(file.parentFile, "${file.name}.v$migrateFrom")
            try {
                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                Core.LOG.warn("Could not keep a copy of the old config as {}", *arrayOf<Any?>(backup.name))
            }
            Core.LOG.info("Migrated config from version {} to {} (old file kept as {})", migrateFrom, VERSION, backup.name)
            migrateFrom = 0
            save()
        }
    }

    private fun build(forPreset: Boolean): JsonObject {
        val root = JsonObject()
        val generalJson = JsonObject()
        for (s in general) {
            if (forPreset && s in notInPresets) continue
            generalJson.add(s!!.id, s.toJson())
        }
        root.add("general", generalJson)
        val modulesJson = JsonObject()
        for (m in modules.modules) {
            val moduleJson = JsonObject()
            for (s in m.settings) {
                if (!s.isSaved) continue
                moduleJson.add(s.id, s.toJson())
            }
            modulesJson.add(m.id, moduleJson)
        }
        root.add("modules", modulesJson)
        return root
    }

    fun snapshot(): JsonObject = build(true)

    fun apply(preset: JsonObject?) {
        ++reading
        try {
            val generalJson = if (preset!!.has("general") && preset["general"].isJsonObject) preset.getAsJsonObject("general") else JsonObject()
            for (s in general) {
                if (s in notInPresets) continue
                applyOne(s!!, generalJson, "general")
            }
            val modulesJson = if (preset.has("modules") && preset["modules"].isJsonObject) preset.getAsJsonObject("modules") else JsonObject()
            for (m in modules.modules) {
                val moduleJson = section(modulesJson, m) ?: JsonObject()
                for (s in m.settings) {
                    if (!s.isSaved) continue
                    applyOne(s, moduleJson, m.id)
                }
                carryOver(m, moduleJson)
            }
        } finally {
            --reading
        }
        markDirty()
    }

    @Synchronized
    fun save() {
        try {
            val root = JsonObject()
            root.addProperty("version", VERSION)
            val body = build(false)
            root.add("general", body["general"])
            root.add("modules", body["modules"])
            LocalSettingsWrite.replace(file.toPath(), gson.toJson(root).toByteArray(StandardCharsets.UTF_8))
            dirty = false
        } catch (e: IOException) {
            dirty = true
            lastChange = System.currentTimeMillis() + 5000L
            Core.LOG.error("Could not save {}; trying again in a few seconds", file, e)
        } catch (e: RuntimeException) {
            dirty = true
            lastChange = System.currentTimeMillis() + 5000L
            Core.LOG.error("Could not save {}; trying again in a few seconds", file, e)
        }
    }

    companion object {
        private const val VERSION = 2
        private const val SAVE_DELAY_MS = 500L
        private var reading = 0

        @JvmStatic
        fun isReadingSettings(): Boolean = reading > 0

        @JvmStatic
        fun version(): Int = VERSION

        @JvmStatic
        fun section(modulesJson: JsonObject, m: Module): JsonObject? {
            if (modulesJson.has(m.id) && modulesJson[m.id].isJsonObject) {
                return modulesJson.getAsJsonObject(m.id)
            }
            return legacyKey(modulesJson, m)?.let { modulesJson.getAsJsonObject(it) }
        }

        private fun carryOver(m: Module, moduleJson: JsonObject): Boolean =
            try {
                m.afterLoad(moduleJson)
            } catch (e: RuntimeException) {
                Core.LOG.warn("Could not carry the old settings of {} over", m.name, e)
                false
            }

        private fun legacyKey(modulesJson: JsonObject, m: Module): String? =
            m.legacyIds.firstOrNull { modulesJson.has(it) && modulesJson[it].isJsonObject }

        private fun applyOne(s: Setting, json: JsonObject, where: String?) {
            if (json.has(s.id)) {
                try {
                    s.fromJson(json[s.id])
                } catch (e: RuntimeException) {
                    Core.LOG.warn("Preset: ignoring invalid value for {}.{}", where, s.id)
                }
            } else if (!s.isPersonal) {
                s.reset()
            }
        }
    }
}
