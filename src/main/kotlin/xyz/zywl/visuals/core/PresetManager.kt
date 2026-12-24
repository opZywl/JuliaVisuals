/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.web.WebCodes
import xyz.zywl.visuals.web.WebPresets
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.Collections
import java.util.Locale
import java.util.zip.DataFormatException
import java.util.zip.Inflater

class PresetManager internal constructor(
    val dir: File,
    private val config: ConfigManager,
    private val modules: ModuleManager,
    private val activeName: TextSetting
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val presets = ArrayList<Preset>()
    private var scanned = false
    private var listener: Listener? = null
    var isApplying = false
        private set
    private var modifiedAt = -1
    private val unmodified = ArrayList<Preset>()

    val active: Preset?
        get() = if (activeName.get().isEmpty()) null else find(activeName.get())

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun list(): List<Preset> {
        if (!scanned) refresh()
        return Collections.unmodifiableList(presets)
    }

    fun refresh() {
        scanned = true
        presets.clear()
        modifiedAt = -1
        val files = dir.listFiles() ?: return
        for (f in files) {
            if (!f.isFile || !f.name.lowercase(Locale.ROOT).endsWith(".json")) continue
            presets.add(read(f))
        }
        Collections.sort(presets, Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) })
    }

    private fun read(f: File): Preset {
        val fileName = f.name.substring(0, f.name.length - 5)
        try {
            val root = JsonParser().parse(String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8))
            if (!(root != null && root.isJsonObject && root.asJsonObject.has("config") && root.asJsonObject.get("config").isJsonObject)) {
                return Preset(fileName, f, f.lastModified(), null, "Not a Julia preset")
            }
            val o = root.asJsonObject
            val format = if (o.has("format") && o.get("format").isJsonPrimitive) o.get("format").asInt else FORMAT
            if (format > FORMAT) {
                return Preset(fileName, f, f.lastModified(), null, "Made by a newer version of the mod")
            }
            val saved = if (o.has("saved") && o.get("saved").isJsonPrimitive) o.get("saved").asLong else f.lastModified()
            return Preset(fileName, f, saved, migrate(o), null)
        } catch (e: Exception) {
            return Preset(fileName, f, f.lastModified(), null, "Damaged file")
        }
    }

    private fun migrate(file: JsonObject): JsonObject? = file.getAsJsonObject("config")

    fun find(name: String?): Preset? = list().firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun isModified(p: Preset?): Boolean {
        if (p == null || p.isBroken) return false
        if (modifiedAt != config.changeCount()) {
            modifiedAt = config.changeCount()
            unmodified.clear()
            val now = config.snapshot()
            for (each in presets) {
                val cfg = each.config ?: continue
                if (matches(cfg, now)) unmodified.add(each)
            }
        }
        return p !in unmodified
    }

    private fun matches(preset: JsonObject, now: JsonObject?): Boolean =
        sectionMatches(preset, now, "general") && modulesMatch(preset, now)

    private fun modulesMatch(preset: JsonObject, now: JsonObject?): Boolean {
        if (!preset.has("modules") || !preset.get("modules").isJsonObject) return true
        for (e in preset.getAsJsonObject("modules").entrySet()) {
            val m = modules.get(e.key)
            if (m == null || !e.value.isJsonObject) continue
            val mine = now!!.getAsJsonObject("modules").getAsJsonObject(e.key) ?: continue
            for (s in e.value.asJsonObject.entrySet()) {
                val setting = settingOf(m, s.key)
                if (setting != null && !setting.isPersonal && s.value != mine.get(s.key)) return false
            }
        }
        return true
    }

    private fun sectionMatches(preset: JsonObject, now: JsonObject?, key: String): Boolean {
        if (!preset.has(key) || !preset.get(key).isJsonObject) return true
        val mine = now!!.getAsJsonObject(key)
        for (e in preset.getAsJsonObject(key).entrySet()) {
            if (mine.has(e.key) && e.value != mine.get(e.key)) return false
        }
        return true
    }

    private fun settingOf(m: Module, id: String?): Setting? = m.settings.firstOrNull { it.id == id }

    fun checkName(name: String?, except: Preset?): String? {
        val n = if (name == null) "" else name.trim { it <= ' ' }
        if (n.isEmpty()) return "Give the preset a name."
        if (n.length > MAX_NAME) return "Names can be at most 32 characters."
        if (n.any { it < ' ' || it in "\\/:*?\"<>|" }) return "Names cannot contain \\ / : * ? \" < > |"
        if (n.endsWith(".")) return "Names cannot end with a dot."
        val lower = n.lowercase(Locale.ROOT)
        val dot = lower.indexOf('.')
        val base = if (dot >= 0) lower.substring(0, dot) else lower
        if (base in RESERVED) return "\"$n\" cannot be used as a file name."
        val same = find(n)
        if (same != null && same !== except) return "A preset called \"${same.name}\" already exists."
        return null
    }

    fun create(name: String?): String? {
        val problem = checkName(name, null)
        if (problem != null) return problem
        val n = name!!.trim { it <= ' ' }
        val error = write(n, config.snapshot(), System.currentTimeMillis())
        if (error != null) return error
        activeName.set(n)
        refresh()
        return null
    }

    fun update(p: Preset): String? {
        val error = write(p.name, config.snapshot(), System.currentTimeMillis())
        if (error != null) return error
        activeName.set(p.name)
        refresh()
        return null
    }

    fun rename(p: Preset?, newName: String?): String? {
        val problem = checkName(newName, p)
        if (problem != null) return problem
        val n = newName!!.trim { it <= ' ' }
        if (n == p!!.name) return null
        if (p.isBroken) return "This file cannot be read, so it cannot be renamed here."
        if (p.name.equals(n, ignoreCase = true)) {
            val aside = File(dir, "${p.name}.json.rename")
            try {
                Files.move(p.file.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                return "Could not rename ${p.file.name}."
            }
            val error = write(n, p.config, p.saved)
            if (error != null) {
                aside.renameTo(p.file)
                return error
            }
            if (!aside.delete()) Core.LOG.warn("Could not remove {}", *arrayOf<Any?>(aside))
        } else {
            val error = write(n, p.config, p.saved)
            if (error != null) return error
            if (!p.file.delete()) Core.LOG.warn("Could not remove {} after renaming it", *arrayOf<Any?>(p.file))
        }
        if (activeName.get().equals(p.name, ignoreCase = true)) activeName.set(n)
        refresh()
        return null
    }

    fun duplicate(p: Preset): String? {
        if (p.isBroken) return "This file cannot be read."
        val n = freeName(p.name)
        val error = write(n, p.config, System.currentTimeMillis())
        refresh()
        return error
    }

    fun delete(p: Preset): String? {
        if (p.file.exists() && !p.file.delete()) return "Could not delete ${p.file.name} (is it open somewhere?)"
        if (activeName.get().equals(p.name, ignoreCase = true)) activeName.set("")
        refresh()
        return null
    }

    fun load(p: Preset): String? {
        val cfg = p.config ?: return p.error
        isApplying = true
        try {
            config.apply(cfg)
        } finally {
            isApplying = false
        }
        Core.instance!!.renameOldWatermarkText()
        activeName.set(p.name)
        var warning: StringBuilder? = null
        for (m in modules.modules) {
            val text = m.loadWarning ?: continue
            warning = if (warning == null) StringBuilder(text) else warning.append(' ').append(text)
        }
        val w = warning?.toString()
        listener?.presetLoaded(p.name, w)
        return w
    }

    fun exportCode(p: Preset): String? {
        val cfg = p.config ?: return null
        return WebCodes.encode(WebPresets.values(withoutPersonal(cfg), p.name))
    }

    fun importCode(code: String?): String {
        if (WebCodes.isCode(code)) {
            val values = WebCodes.decode(code) ?: return "!That code is damaged."
            return addImported(WebPresets.name(values) ?: "Imported", WebPresets.config(values))
        }
        if (code == null || !code.trim { it <= ' ' }.startsWith(CODE_PREFIX)) {
            return "!The clipboard does not hold a preset code (they start with FVP2-)."
        }
        val body = try {
            val packed = Base64.getUrlDecoder().decode(code.trim { it <= ' ' }.substring(CODE_PREFIX.length))
            val inflater = Inflater()
            inflater.setInput(packed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
                if (out.size() > 0x400000) break
            }
            inflater.end()
            val parsed = JsonParser().parse(String(out.toByteArray(), StandardCharsets.UTF_8)).asJsonObject
            if (!parsed.has("config") || !parsed.get("config").isJsonObject) return "!That code is damaged."
            parsed
        } catch (e: JsonParseException) {
            return "!That code is damaged."
        } catch (e: IllegalArgumentException) {
            return "!That code is damaged."
        } catch (e: IllegalStateException) {
            return "!That code is damaged."
        } catch (e: DataFormatException) {
            return "!That code is damaged."
        }
        val wanted = if (body.has("name") && body.get("name").isJsonPrimitive) body.get("name").asString else "Imported"
        return addImported(wanted, body.getAsJsonObject("config"))
    }

    private fun addImported(name: String?, cfg: JsonObject?): String {
        val cleaned = TextSetting.clean(name, MAX_NAME).trim { it <= ' ' }
        val wanted = if (checkName(cleaned, null) != null && find(cleaned) == null) "Imported" else cleaned
        val n = freeName(wanted)
        val error = write(n, withoutPersonal(cfg!!), System.currentTimeMillis())
        refresh()
        return if (error != null) "!$error" else n
    }

    private fun freeName(name: String): String {
        if (find(name) == null && checkName(name, null) == null) return name
        for (i in 2 until 1000) {
            val suffix = " ($i)"
            val base = if (name.length + suffix.length > MAX_NAME) name.substring(0, MAX_NAME - suffix.length).trim { it <= ' ' } else name
            val n = base + suffix
            if (find(n) == null && checkName(n, null) == null) return n
        }
        return "$name ${System.currentTimeMillis()}"
    }

    private fun withoutPersonal(cfg: JsonObject): JsonObject {
        val copy = JsonParser().parse(cfg.toString()).asJsonObject
        if (copy.has("modules") && copy.get("modules").isJsonObject) {
            for (e in copy.getAsJsonObject("modules").entrySet()) {
                val m = modules.get(e.key)
                if (m == null || !e.value.isJsonObject) continue
                for (s in m.settings) {
                    if (s.isPersonal) e.value.asJsonObject.remove(s.id)
                }
            }
        }
        return copy
    }

    private fun fileFor(name: String) = File(dir, "$name.json")

    private fun write(name: String, cfg: JsonObject?, saved: Long): String? {
        val root = JsonObject()
        root.addProperty("format", FORMAT)
        root.addProperty("name", name)
        root.addProperty("saved", saved)
        root.addProperty("configVersion", ConfigManager.version())
        root.add("config", cfg)
        try {
            LocalSettingsWrite.replace(fileFor(name).toPath(), gson.toJson(root).toByteArray(StandardCharsets.UTF_8))
            return null
        } catch (e: IOException) {
            Core.LOG.error("Could not save preset {}", name, e)
            return "Could not save the preset file."
        }
    }

    companion object {
        const val FORMAT = 1
        const val MAX_NAME = 32
        const val CODE_PREFIX = "FVP1-"
        private val RESERVED = arrayOf(
            "con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9"
        )
    }

    interface Listener {
        fun presetLoaded(name: String, warning: String?)
    }

    class Preset internal constructor(
        @JvmField val name: String,
        @JvmField val file: File,
        @JvmField val saved: Long,
        internal val config: JsonObject?,
        @JvmField val error: String?
    ) {
        val isBroken: Boolean
            get() = config == null

        fun settings(): JsonObject? = if (config == null) null else JsonParser().parse(config.toString()).asJsonObject
    }
}
