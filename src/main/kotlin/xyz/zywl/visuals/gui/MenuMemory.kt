/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import xyz.zywl.visuals.setting.StringMapSetting
import java.util.Locale

@JvmSuppressWildcards
object MenuMemory {
    const val SETTINGS = "#settings"
    const val PRESETS = "#presets"
    const val OVERVIEW = "#overview"

    private var store: StringMapSetting? = null
    private val local = HashMap<String, String>()

    @JvmStatic
    fun attach(setting: StringMapSetting?) {
        store = setting
    }

    private fun get(key: String): String? {
        val attached = store
        return if (attached != null) attached.get(key) else local[key]
    }

    private fun put(key: String, value: String) {
        if (value == get(key)) return
        val attached = store
        if (attached != null) attached.put(key, value) else local[key] = value
    }

    @JvmStatic
    fun nextWordmark(count: Int): Int {
        val saved = get("wordmark")
        val next = if (saved == null) 0 else try {
            Math.floorMod(Integer.parseInt(saved) + 1, count)
        } catch (_: NumberFormatException) {
            0
        }
        put("wordmark", next.toString())
        return next
    }

    @JvmStatic
    fun page(): String? = get("page")

    @JvmStatic
    fun page(key: String) {
        put("page", key)
    }

    @JvmStatic
    fun pageForTest(key: String) {
        page(key)
    }

    @JvmStatic
    fun scroll(page: String?): Float {
        val value = get("scroll.$page") ?: return -1.0f
        return try {
            val position = java.lang.Float.parseFloat(value)
            if (position >= 0.0f && !position.isInfinite()) position else -1.0f
        } catch (_: NumberFormatException) {
            -1.0f
        }
    }

    @JvmStatic
    fun scroll(page: String?, units: Float) {
        put("scroll.$page", String.format(Locale.ROOT, "%.1f", maxOf(0.0f, units)))
    }

    @JvmStatic
    fun folded(key: String?): Boolean? = get("fold.$key")?.let { it == "1" }

    @JvmStatic
    fun folded(key: String?, folded: Boolean) {
        put("fold.$key", if (folded) "1" else "0")
    }

    @JvmStatic
    fun subPage(module: String?): String? = get("sub.$module")

    @JvmStatic
    fun subPage(module: String?, page: String) {
        put("sub.$module", page)
    }

    @JvmStatic
    fun pins(module: String?): MutableList<String> {
        val out = ArrayList<String>()
        get("pin.$module")?.split('\n')?.filterTo(out) { it.isNotEmpty() }
        return out
    }

    @JvmStatic
    fun pins(module: String?, ids: List<String?>) {
        val encoded = buildString {
            for (id in ids) {
                if (isNotEmpty()) append('\n')
                append(id)
            }
        }
        put("pin.$module", encoded)
    }

    @JvmStatic
    fun optionsOpen(key: String?): Boolean = get("opt.$key") == "1"

    @JvmStatic
    fun optionsOpen(key: String?, open: Boolean) {
        put("opt.$key", if (open) "1" else "0")
    }

    @JvmStatic
    fun rowOpen(key: String?): Boolean = get("row.$key") == "1"

    @JvmStatic
    fun rowOpen(key: String?, open: Boolean) {
        put("row.$key", if (open) "1" else "0")
    }

    @JvmStatic
    fun opened(module: String?): Boolean = get("opened.$module") != null || get("scroll.$module") != null

    @JvmStatic
    fun markOpened(module: String?) {
        put("opened.$module", "1")
    }

    @JvmStatic
    fun previewDay(module: String?): Boolean = get("backdrop.$module") == "day"

    @JvmStatic
    fun previewDay(module: String?, day: Boolean) {
        put("backdrop.$module", if (day) "day" else "dark")
    }

    @JvmStatic
    fun seen(key: String?): Boolean = get("seen.$key") != null

    @JvmStatic
    fun markSeen(key: String?) {
        put("seen.$key", "1")
    }

    @JvmStatic
    fun forgetSeenForTest(key: String?) {
        val attached = store
        if (attached != null) attached.remove("seen.$key") else local.remove("seen.$key")
    }

    @JvmStatic
    fun hintDue(module: String?): Boolean = get("hint.$module") == null && get("scroll.$module") == null

    @JvmStatic
    fun hintDone(module: String?) {
        put("hint.$module", "1")
    }

    @JvmStatic
    fun guideDone(): Boolean = get("guide") == "1"

    @JvmStatic
    fun guideDone(done: Boolean) {
        put("guide", if (done) "1" else "0")
    }

    @JvmStatic
    fun snapshot(): JsonElement = store?.toJson() ?: JsonObject().apply { local.forEach { (key, value) -> addProperty(key, value) } }

    @JvmStatic
    fun restore(saved: JsonElement?) {
        if (saved == null) return
        val attached = store
        if (attached != null) {
            attached.fromJson(saved)
        } else if (saved.isJsonObject) {
            local.clear()
            for ((key, value) in saved.asJsonObject.entrySet()) local[key] = value.asString
        }
    }

    @JvmStatic
    fun forget() {
        local.clear()
        store?.reset()
    }

    @JvmStatic
    fun describe(): String = store?.toJson()?.toString() ?: local.toString()
}
