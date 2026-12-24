/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.TextSetting

internal class CrosshairProfiles(private val e: CrosshairElement) {
    private val name = TextSetting(
        "crosshair.profileName", "Profile Name", "The name for Save (empty: \"Profile 1\", \"Profile 2\"...).", "", 24
    ).notSaved<TextSetting>().keywords<TextSetting>("profile", "name")
    private val store = Store()
    private val names = ArrayList<String>()
    private val data = ArrayList<JsonObject>()
    private var active = -1
    private val defaults = HashMap<String, JsonElement?>()
    private val defDefaults = HashMap<CrosshairDef.Kind, JsonObject>()
    private var message: String? = null
    private var messageError = false
    private var messageAt = 0L
    private var checkedAt = -1
    private var modified = false

    fun nameSetting(): TextSetting = name

    fun store(): Setting = store

    fun captureDefaults() {
        for (s in e.profileSettings()) {
            defaults[s.id] = s.toJson()
        }
    }

    fun snapshot(): JsonObject {
        val o = JsonObject()
        val set = JsonObject()
        for (s in e.profileSettings()) {
            val v = s.toJson()!!
            if (v != defaults[s.id]) set.add(shortId(s.id), v)
        }
        o.add("s", set)
        val defs = JsonObject()
        for (i in 0 until CrosshairElement.COUNT) {
            if (!e.inUse(i)) continue
            val definition = e.defs[i]
            val all = definition.toJson()
            val def = defaultsOf(definition.kind)
            val diff = JsonObject()
            for ((key, value) in all.entrySet()) {
                if (value != def.get(key)) diff.add(key, value)
            }
            defs.add(CrosshairElement.key(i), diff)
        }
        o.add("d", defs)
        return o
    }

    private fun defaultsOf(kind: CrosshairDef.Kind): JsonObject =
        defDefaults.getOrPut(kind) { CrosshairDef.stored(kind).toJson() }

    fun apply(o: JsonObject): Boolean {
        var image = false
        val set = if (o.has("s") && o.get("s").isJsonObject) o.getAsJsonObject("s") else JsonObject()
        for (s in e.profileSettings()) {
            val v = set.get(shortId(s.id))
            try {
                if (v != null) s.fromJson(v) else s.reset()
            } catch (_: RuntimeException) {
                s.reset()
            }
        }
        val defs = if (o.has("d") && o.get("d").isJsonObject) o.getAsJsonObject("d") else JsonObject()
        for (i in 0 until CrosshairElement.COUNT) {
            val d = defs.get(CrosshairElement.key(i))
            try {
                if (e.defs[i].fromJson(if (d != null && d.isJsonObject) d.asJsonObject else null)) image = true
            } catch (_: RuntimeException) {
                e.defs[i].reset()
            }
        }
        e.defsReplaced()
        if (image) e.imageRemoved()
        return image
    }

    fun names(): List<String> = names

    fun active(): Int = active

    fun modified(): Boolean {
        if (active < 0) return false
        val changes = Core.instance!!.config!!.changeCount()
        if (changes != checkedAt) {
            checkedAt = changes
            modified = snapshot() != data[active]
        }
        return modified
    }

    fun save(wanted: String?): String? {
        var n = wanted?.legacyTrim().orEmpty()
        if (n.isEmpty()) {
            var k = names.size + 1
            while (names.contains("Profile $k")) ++k
            n = "Profile $k"
        }
        val snap = snapshot()
        val at = names.indexOf(n)
        if (at >= 0) {
            data[at] = snap
            active = at
            say("Updated \"$n\"", false)
        } else {
            names.add(n)
            data.add(snap)
            active = names.size - 1
            say("Saved \"$n\"", false)
        }
        checkedAt = -1
        name.set("")
        store.changed()
        return message
    }

    fun load(index: Int) {
        if (index !in names.indices) return
        val image = apply(data[index])
        if (image) data[index] = snapshot()
        active = index
        checkedAt = -1
        say("Loaded \"${names[index]}\"" + if (image) NOW_CLASSIC else "", false)
        store.changed()
    }

    fun delete(index: Int) {
        if (index !in names.indices) return
        val n = names.removeAt(index)
        data.removeAt(index)
        if (active == index) {
            active = -1
        } else if (active > index) {
            --active
        }
        say("Deleted \"$n\"", false)
        store.changed()
    }

    fun next(): String? {
        if (names.isEmpty()) return null
        load((active + 1) % names.size)
        return names[active]
    }

    fun tick() {
        if (message != null && ClientClock.millis() - messageAt > 8000L) message = null
    }

    fun message(): String? = message

    fun messageIsError(): Boolean = messageError

    fun sayCopied(length: Int) {
        say("Code copied ($length characters): paste it anywhere to share", false)
    }

    private fun say(text: String, error: Boolean) {
        message = text
        messageError = error
        messageAt = ClientClock.millis()
    }

    fun describe(): String = names.toString() + if (active >= 0) " active ${names[active]}" else " none active"

    fun loadOldForTest(profileName: String, setup: JsonObject): String {
        val at = names.indexOf(profileName)
        if (at >= 0) {
            names.removeAt(at)
            data.removeAt(at)
        }
        names.add(profileName)
        data.add(setup)
        load(names.size - 1)
        return message + if (modified()) ", counts as changed (FAIL)" else ", not changed since loaded (OK)"
    }

    fun exportCode(): String = encode(snapshot())

    @Suppress("UNUSED_PARAMETER")
    fun importCode(text: String?, unused: Boolean): String? {
        val code = text?.replace(WHITESPACE, "").orEmpty()
        if (!code.regionMatches(0, PREFIX, 0, PREFIX.length, ignoreCase = true)) {
            val error = if (code.isEmpty()) "The clipboard is empty: copy a crosshair code first"
            else "That is not a crosshair code (they start with FVX1:)"
            say(error, true)
            return message
        }
        val o = try {
            val packed = Base64.getUrlDecoder().decode(code.substring(PREFIX.length))
            decode(packed)
        } catch (_: JsonParseException) {
            return brokenCode()
        } catch (_: IllegalArgumentException) {
            return brokenCode()
        } catch (_: IllegalStateException) {
            return brokenCode()
        } catch (_: DataFormatException) {
            return brokenCode()
        }
        val image = apply(o)
        active = -1
        checkedAt = -1
        say("Code loaded" + (if (image) NOW_CLASSIC else "") + ": Save keeps it as a profile", false)
        store.changed()
        return message
    }

    private fun brokenCode(): String? {
        say("That code is broken or cut short (copy all of it)", true)
        return message
    }

    private inner class Store : Setting("crosshair.profiles", "Crosshair Profiles", "Your crosshair profiles.") {
        fun changed() = fireChanged()

        override fun showInMenu(): Boolean = false

        override fun reset() {
            names.clear()
            data.clear()
            active = -1
            fireChanged()
        }

        override fun toJson(): JsonElement {
            val o = JsonObject()
            o.addProperty("active", active)
            val list = JsonArray()
            for (i in names.indices) {
                val p = JsonObject()
                p.addProperty("name", names[i])
                p.add("data", data[i])
                list.add(p)
            }
            o.add("list", list)
            return o
        }

        override fun fromJson(json: JsonElement?) {
            names.clear()
            data.clear()
            active = -1
            if (json == null || !json.isJsonObject) return
            val o = json.asJsonObject
            try {
                if (o.has("list") && o.get("list").isJsonArray) {
                    for (el in o.getAsJsonArray("list")) {
                        if (!el.isJsonObject) continue
                        val entry = el.asJsonObject
                        if (!entry.has("name") || !entry.has("data") || !entry.get("data").isJsonObject) continue
                        val n = entry.get("name").asString.legacyTrim()
                        if (n.isEmpty() || names.contains(n)) continue
                        names.add(n)
                        data.add(entry.getAsJsonObject("data"))
                    }
                }
                val a = if (o.has("active")) o.get("active").asInt else -1
                active = if (a in names.indices) a else -1
            } catch (_: RuntimeException) {
                // Keep profiles already read if a malformed entry interrupts loading.
            }
            checkedAt = -1
        }
    }

    companion object {
        const val PREFIX = "FVX1:"
        private const val MAX_JSON = 262144
        private const val ID_PREFIX = "crosshair."
        private const val NOW_CLASSIC = " (custom image crosshairs were removed: its image is the Classic crosshair now)"
        private val WHITESPACE = Regex("\\s+")

        private fun shortId(id: String): String = if (id.startsWith(ID_PREFIX)) id.substring(ID_PREFIX.length) else id

        private fun String.legacyTrim(): String = trim { it <= ' ' }

        @JvmStatic
        fun encode(setup: JsonObject): String {
            val json = setup.toString().toByteArray(StandardCharsets.UTF_8)
            val d = Deflater(9)
            try {
                d.setInput(json)
                d.finish()
                val out = ByteArrayOutputStream()
                val buf = ByteArray(1024)
                while (!d.finished()) out.write(buf, 0, d.deflate(buf))
                return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
            } finally {
                d.end()
            }
        }

        private fun decode(packed: ByteArray): JsonObject {
            val inf = Inflater()
            val out = ByteArrayOutputStream()
            try {
                inf.setInput(packed)
                val buf = ByteArray(1024)
                while (!inf.finished()) {
                    val n = inf.inflate(buf)
                    if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_JSON) throw DataFormatException("too long")
                }
            } finally {
                inf.end()
            }
            val root = JsonParser().parse(String(out.toByteArray(), StandardCharsets.UTF_8))
            if (!root.isJsonObject || !root.asJsonObject.has("d")) throw DataFormatException("not a crosshair setup")
            return root.asJsonObject
        }
    }
}
