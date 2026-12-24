/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Collections
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

class InspectWeightsSetting internal constructor(
    id: String,
    name: String,
    description: String,
    inspects: List<String>
) : Setting(id, name, description), HasWidget {
    private val inspects = Collections.unmodifiableList(ArrayList(inspects))
    private val weights = LinkedHashMap<String?, Int>()

    @JvmField internal var module: WeaponsModule? = null
    @JvmField internal var def: WeaponDef? = null

    init {
        for (inspect in inspects) weights[inspect] = 1
    }

    fun inspects(): List<String> = inspects

    fun weight(inspect: String?): Int = weights[inspect] ?: 0

    fun setWeight(inspect: String?, weight: Int) {
        val previous = weights[inspect] ?: return
        val next = weight.coerceIn(0, MAX_WEIGHT)
        if (next != previous) {
            weights[inspect] = next
            fireChanged()
        }
    }

    fun enabled(): List<String> {
        val result = ArrayList<String>()
        for (inspect in inspects) {
            if (weight(inspect) > 0) result.add(inspect)
        }
        return result
    }

    override fun showInMenu(): Boolean = true

    override fun createWidget(): Widget = InspectWeightsWidget(module!!, this, def!!)

    override fun reset() {
        var changed = false
        for (inspect in inspects) {
            if (weights.put(inspect, 1) != 1) changed = true
        }
        if (changed) fireChanged()
    }

    override fun toJson(): JsonElement = JsonObject().apply {
        for (inspect in inspects) addProperty(inspect, weight(inspect))
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonObject) return
        var changed = false
        for ((inspect, value) in json.asJsonObject.entrySet()) {
            val previous = weights[inspect] ?: continue
            val next = try {
                value.asInt.coerceIn(0, MAX_WEIGHT)
            } catch (_: RuntimeException) {
                continue
            }
            if (next != previous) {
                weights[inspect] = next
                changed = true
            }
        }
        if (changed) fireChanged()
    }

    companion object {
        const val MAX_WEIGHT = 3
    }
}
