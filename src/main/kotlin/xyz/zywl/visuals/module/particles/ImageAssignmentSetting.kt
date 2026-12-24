/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.util.Collections
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

internal class ImageAssignmentSetting(
    private val module: ParticlesModule,
    private val kind: Int,
    id: String,
    name: String,
    description: String
) : Setting(id, name, description), HasWidget {
    private var currentMode = Mode.VANILLA
    private var singleImage: String? = null
    private val selectedImages = ArrayList<String?>()
    private var revision = 0

    override fun createWidget(): Widget = AssignmentWidget(module, this, kind)

    fun getMode(): Mode = currentMode

    fun setMode(mode: Mode?) {
        if (mode != null && mode !== currentMode) {
            currentMode = mode
            changed()
        }
    }

    fun getSingle(): String? = singleImage

    fun getSet(): List<String?> = Collections.unmodifiableList(selectedImages)

    fun active(): List<String?> = when (currentMode) {
        Mode.IMAGE -> singleImage?.let { Collections.singletonList(it) } ?: Collections.emptyList()
        Mode.RANDOM -> getSet()
        Mode.VANILLA -> Collections.emptyList()
    }

    fun activeCount(): Int = when (currentMode) {
        Mode.IMAGE -> if (singleImage == null) 0 else 1
        Mode.RANDOM -> selectedImages.size
        Mode.VANILLA -> 0
    }

    fun uses(name: String?): Boolean = active().contains(name)

    fun click(name: String?) {
        if (currentMode === Mode.IMAGE) {
            if (!name!!.equals(singleImage)) {
                singleImage = name
                changed()
            }
        } else if (currentMode === Mode.RANDOM) {
            if (!selectedImages.remove(name)) selectedImages.add(name)
            changed()
        }
    }

    fun rename(from: String?, to: String?) {
        var updated = false
        if (from!!.equals(singleImage)) {
            singleImage = to
            updated = true
        }
        for (i in selectedImages.indices) {
            if (!selectedImages[i]!!.equals(from)) continue
            selectedImages[i] = to
            updated = true
        }
        if (updated) changed()
    }

    fun remove(name: String?) {
        var updated = selectedImages.remove(name)
        if (name!!.equals(singleImage)) {
            singleImage = null
            updated = true
        }
        if (updated) changed()
    }

    fun version(): Int = revision

    private fun changed() {
        ++revision
        fireChanged()
    }

    override fun reset() {
        currentMode = Mode.VANILLA
        singleImage = null
        selectedImages.clear()
        changed()
    }

    override fun toJson(): JsonElement {
        val result = JsonObject()
        result.addProperty("mode", currentMode.name)
        val chosen = singleImage
        if (chosen != null) result.addProperty("image", chosen)
        val list = JsonArray()
        for (s in selectedImages) list.add(JsonPrimitive(s))
        result.add("set", list)
        return result
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonObject) return
        val obj = json.asJsonObject
        try {
            if (obj.has("mode")) {
                for (mode in Mode.entries) {
                    if (mode.name.equals(obj.get("mode").asString, ignoreCase = true)) currentMode = mode
                }
            }
            singleImage = if (obj.has("image") && obj.get("image").isJsonPrimitive) obj.get("image").asString else null
            selectedImages.clear()
            if (obj.has("set") && obj.get("set").isJsonArray) {
                for (entry in obj.getAsJsonArray("set")) {
                    if (!entry.isJsonPrimitive || selectedImages.contains(entry.asString)) continue
                    selectedImages.add(entry.asString)
                }
            }
            changed()
        } catch (_: RuntimeException) {
            // Keep the same lenient configuration loading as the Java implementation.
        }
    }

    enum class Mode(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla sprite", "The particle's own sprite"),
        IMAGE("One image", "Every particle uses the chosen image"),
        RANDOM("Random from set", "Each particle picks one of the chosen images when it spawns");

        override fun displayName(): String = label
        override fun description(): String = details
    }
}
