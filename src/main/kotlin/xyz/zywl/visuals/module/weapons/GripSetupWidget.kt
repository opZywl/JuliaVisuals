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
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.SegmentedWidget
import xyz.zywl.visuals.gui.widget.SliderWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class GripSetupWidget(private val module: WeaponsModule) : Widget() {
    private val along = SliderSetting("gripAlong", "Grip Along", "Where the fist holds it: from one end of its longest side (0%) to the other (100%).", 0.0, 100.0, 12.0, 1.0).unit("%")
    private val side = SliderSetting("gripSide", "Grip Side", "Moves the fist across its width.", -100.0, 100.0, 0.0, 1.0).unit("%")
    private val depth = SliderSetting("gripDepth", "Grip Depth", "Moves the fist across its thickness.", -100.0, 100.0, 0.0, 1.0).unit("%")
    private val pitch = SliderSetting("gripPitch", "Pitch", "Tilts it forward or back in the fist (180\u00b0 turns it end for end).", -180.0, 180.0, 0.0, 1.0).unit("\u00b0")
    private val spin = SliderSetting("gripSpin", "Spin", "Turns it about the handle: which side faces forward.", -180.0, 180.0, 0.0, 1.0).unit("\u00b0")
    private val roll = SliderSetting("gripRoll", "Roll", "Leans it sideways in the fist.", -180.0, 180.0, 0.0, 1.0).unit("\u00b0")
    private val size = SliderSetting("gripSize", "Size", "Its size in your hand.", 0.25, 4.0, 1.0, 0.05).unit("x")
    private val hands = ModeSetting("gripHands", "Hands", "One hand, or both.", Hands::class.java, Hands.ONE)
    private val set = ModeSetting(
        "gripSet", "Animations", "How it swings and which inspects it plays.",
        WeaponImport.AnimSet::class.java, WeaponImport.AnimSet.SWORD
    )
    private val rows = arrayOf<Widget>(
        SliderWidget(along), SliderWidget(side), SliderWidget(depth), SliderWidget(pitch), SliderWidget(spin),
        SliderWidget(roll), SliderWidget(size), SegmentedWidget(hands), SegmentedWidget(set)
    )
    private val savePill = Pill()
    private val revertPill = Pill()
    private var active: Widget? = null
    private var loadedId: String? = null
    private var loadedVersion = -1
    private var json: JsonObject? = null
    private var applied: String? = null
    private var dirty = false
    private var status: String? = null
    private var statusError = false

    override val isVisible: Boolean
        get() = module.selectedDef().isImported() && !module.editing()

    override fun height(): Float {
        var h = 18.0f
        for (row in rows) h += row.height()
        return h + 44.0f
    }

    private fun sync() {
        val def = module.selectedDef()
        if (!def.isImported()) {
            loadedId = null
            return
        }
        if (def.id == loadedId && module.library.version() == loadedVersion) return
        loadedId = def.id
        loadedVersion = module.library.version()
        val loaded = read(def.folder)
        json = loaded
        dirty = false
        status = null
        if (loaded == null || !loaded.has("import") || !loaded.get("import").isJsonObject) {
            status = if (loaded == null) "Its weapon.json can't be read." else "Made by hand (no Grip Setup values): edit its weapon.json, then Reload."
            statusError = loaded == null
            json = null
            return
        }
        val grip = loaded.getAsJsonObject("import")
        val off = WeaponImport.floats(grip, "offset", 2)
        val turn = WeaponImport.floats(grip, "turn", 3)
        along.set(grip.get("along").asDouble * 100.0)
        side.set(off[0].toDouble() * 100.0)
        depth.set(off[1].toDouble() * 100.0)
        pitch.set(turn[0].toDouble())
        spin.set(turn[1].toDouble())
        roll.set(turn[2].toDouble())
        size.set(grip.get("size").asDouble)
        hands.set(if (grip.get("hands").asInt >= 2) Hands.TWO else Hands.ONE)
        set.set(WeaponImport.AnimSet.of(grip.get("set").asString))
        applied = values()
    }

    private fun values(): String = String.format(
        Locale.ROOT, "%.3f|%.3f|%.3f|%.1f|%.1f|%.1f|%.3f|%s|%s",
        along.get(), side.get(), depth.get(), pitch.get(), spin.get(), roll.get(), size.get(), hands.get(), set.get()
    )

    private fun store() {
        val model = json!!
        val grip = model.getAsJsonObject("import")
        grip.addProperty("along", along.get() / 100.0)
        grip.add("offset", WeaponImport.array((side.get() / 100.0).toFloat(), (depth.get() / 100.0).toFloat()))
        grip.add("turn", WeaponImport.array(pitch.getFloat(), spin.getFloat(), roll.getFloat()))
        grip.addProperty("size", size.get())
        grip.addProperty("hands", if (hands.get() == Hands.TWO) 2 else 1)
        grip.addProperty("set", set.get().name.lowercase(Locale.ROOT))
        WeaponImport.applyGrip(model)
    }

    private fun preview() {
        val now = values()
        if (now == applied) return
        applied = now
        dirty = true
        status = null
        try {
            store()
            val old = module.library.get(loadedId) ?: return
            val copy = JsonParser().parse(json!!.toString()).asJsonObject
            copy.addProperty("id", loadedId)
            module.library.replaceImported(WeaponDef.imported(copy, old.folder))
        } catch (error: RuntimeException) {
            status = "Can't apply these values (" + error.message + ")."
            statusError = true
        }
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        sync()
        val def = module.selectedDef()
        val folder = def.folder
        val head = def.name + (if (folder != null) "  \u00b7  folder \"" + folder.name + "\"" else "")
        Ui.text(Ui.ellipsize(head, 8.6f, w, false), x, y + 3.0f, 8.6f, Theme.TEXT_DIM)
        var ry = y + 18.0f
        for (row in rows) {
            row.x = x
            row.y = ry
            row.w = w
            if (json != null) row.render(mx, my, dt, accent)
            ry += row.height()
        }
        if (json != null) preview()
        val py = ry + 8.0f
        savePill.layout(x, py, "Save")
        revertPill.layout(savePill.x + savePill.w + 6.0f, py, "Revert")
        savePill.draw("Save", mx, my, dt, accent, true, json != null && dirty)
        revertPill.draw("Revert", mx, my, dt, accent, false, json != null && dirty)
        val message = status ?: when {
            dirty -> "Not saved yet: the preview shows it."
            json != null -> "Saved."
            else -> null
        }
        if (message != null) {
            val sx = revertPill.x + revertPill.w + 10.0f
            Ui.text(Ui.ellipsize(message, 8.2f, x + w - sx, false), sx, py + 6.0f, 8.2f, if (statusError) Theme.DANGER else Theme.TEXT_MUTED)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) return false
        if (json != null) {
            for (row in rows) {
                if (!row.contains(mx, my) || !row.mouseDown(mx, my, button)) continue
                active = row
                return true
            }
        }
        if (button == 0 && json != null && dirty && savePill.contains(mx, my)) {
            save()
            return true
        }
        if (button == 0 && json != null && dirty && revertPill.contains(mx, my)) {
            loadedVersion = -1
            module.library.reloadImported()
            status = "Back to what was saved."
            statusError = false
            return true
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        active?.mouseDrag(mx, my)
    }

    override fun mouseUp(mx: Float, my: Float) {
        val row = active ?: return
        row.mouseUp(mx, my)
        active = null
    }

    override val isDragging: Boolean
        get() = active?.isDragging == true

    override fun tooltip(mx: Float, my: Float): String? {
        if (json == null) return null
        for (row in rows) {
            val tooltip = row.tooltip(mx, my)
            if (tooltip != null) return tooltip
        }
        return null
    }

    private fun save() {
        val def = module.library.get(loadedId) ?: return
        val folder = def.folder ?: return
        try {
            val manifest = json ?: return
            store()
            WeaponImport.write(File(folder, "weapon.json"), manifest)
            dirty = false
            val id = loadedId
            module.library.reloadImported()
            module.select(id)
            status = "Saved."
            statusError = false
            WeaponImport.reload(module, true)
        } catch (error: Exception) {
            if (error !is IOException && error !is RuntimeException) throw error
            Core.LOG.warn("Weapons: could not save {}", *arrayOf(folder, error))
            status = "Could not save its weapon.json (" + error.message + ")."
            statusError = true
        }
    }

    enum class Hands(private val label: String, private val details: String) : Displayable {
        ONE("One Hand", "Held in the right hand (and both hands with Dual Wield)"),
        TWO("Two Hands", "A heavy weapon: the left fist further down the handle");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        fun read(folder: File?): JsonObject? {
            if (folder == null) return null
            try {
                InputStreamReader(Files.newInputStream(File(folder, "weapon.json").toPath()), StandardCharsets.UTF_8).use { reader ->
                    return JsonParser().parse(reader).asJsonObject
                }
            } catch (error: Exception) {
                if (error !is IOException && error !is RuntimeException) throw error
                return null
            }
        }
    }
}
