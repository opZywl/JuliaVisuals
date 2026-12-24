/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Collections
import java.util.Locale
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

class WheelSlotsSetting internal constructor(private val module: WeaponsModule) : Setting(
    "wheel.slots", "Slots",
    "The weapons on the wheel, each in a finish of its own: drag to reorder; the same weapon may be in it twice."
), HasWidget {
    private val slots = ArrayList<Slot>()
    private var version = 0

    init {
        fillDefaults()
    }

    private fun fillDefaults() {
        slots.clear()
        for (id in DEFAULTS) {
            slots.add(Slot(id, null))
        }
    }

    override fun createWidget(): Widget = WheelSlotsWidget(module, this)

    fun get(): List<Slot> = Collections.unmodifiableList(slots)

    fun size(): Int = slots.size

    fun version(): Int = version

    @JvmName("add")
    internal fun add(slot: Slot) {
        if (slots.size < MAX) {
            slots.add(slot)
            changed()
        }
    }

    @JvmName("set")
    internal fun set(index: Int, slot: Slot) {
        if (index in slots.indices) {
            slots[index] = slot
            changed()
        }
    }

    @JvmName("remove")
    internal fun remove(index: Int) {
        if (index in slots.indices) {
            slots.removeAt(index)
            changed()
        }
    }

    @JvmName("move")
    internal fun move(from: Int, to: Int) {
        if (from !in slots.indices || to !in slots.indices || from == to) return
        slots.add(to, slots.removeAt(from))
        changed()
    }

    @JvmName("setAll")
    internal fun setAll(list: List<Slot>) {
        slots.clear()
        for (slot in list) {
            if (slots.size >= MAX) continue
            slots.add(slot)
        }
        changed()
    }

    private fun changed() {
        ++version
        fireChanged()
    }

    override fun showInMenu(): Boolean = true

    override fun reset() {
        fillDefaults()
        changed()
    }

    override fun toJson(): JsonElement {
        val array = JsonArray()
        for (slot in slots) {
            array.add(slot.toJson())
        }
        return array
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonArray) return
        val read = ArrayList<Slot>()
        for (element in json.asJsonArray) {
            try {
                val slot = Slot.fromJson(element)
                if (slot == null || read.size >= MAX) continue
                read.add(slot)
            } catch (_: RuntimeException) {
            }
        }
        slots.clear()
        slots.addAll(read)
        changed()
    }

    class Slot internal constructor(
        @JvmField val weapon: String,
        @JvmField val finish: String?,
        @JvmField val style: String?
    ) {
        internal constructor(weapon: String, finish: String?) : this(weapon, finish, null)

        @JvmName("same")
        internal fun same(weapon: String?, finish: String?): Boolean =
            this.weapon == weapon && this.finish.equals(finish, ignoreCase = true)

        @JvmName("same")
        internal fun same(weapon: String?, finish: String?, style: String?): Boolean =
            same(weapon, finish) && this.style == style

        @JvmName("finishOrNull")
        internal fun finishOrNull(): WeaponOptions.Finish? = WeaponOptions.Finish.of(finish)

        @JvmName("styleChoice")
        internal fun styleChoice(): WeaponOptions.StyleChoice = WeaponOptions.StyleChoice.of(style)

        @JvmName("toJson")
        internal fun toJson(): JsonObject = JsonObject().apply {
            addProperty("weapon", weapon)
            if (finish != null) addProperty("finish", finish)
            if (style != null) addProperty("style", style)
        }

        companion object {
            @JvmStatic
            @JvmName("fromJson")
            internal fun fromJson(element: JsonElement?): Slot? {
                if (element == null || !element.isJsonObject) return null
                val json = element.asJsonObject
                val weapon = WeaponDef.str(json, "weapon", null)?.trim { it <= ' ' } ?: return null
                if (weapon.isEmpty()) return null
                val finish = WeaponOptions.Finish.of(WeaponDef.str(json, "finish", null))
                val style = WeaponOptions.StyleChoice.of(WeaponDef.str(json, "style", null))
                return Slot(weapon.lowercase(Locale.ROOT), finish?.name?.lowercase(Locale.ROOT), style.json())
            }
        }
    }

    companion object {
        internal const val MAX = 48
        private val DEFAULTS = arrayOf("vanilla", "tactical_bayonet", "dagger", "katana", "scythe", "halberd", "chainsaw", "photon_edge")
    }
}
