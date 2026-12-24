/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

class BooleanSetting(id: String, name: String, description: String, defaultValue: Boolean) : Setting(id, name, description) {
    val default: Boolean = defaultValue
    private var value = defaultValue

    var isSectionSwitch = false
        private set

    fun get(): Boolean = value

    fun set(value: Boolean) {
        if (this.value != value) {
            this.value = value
            fireChanged()
        }
    }

    fun toggle() {
        set(!value)
    }

    internal fun setQuietly(value: Boolean) {
        this.value = value
    }

    fun sectionSwitch(): BooleanSetting {
        isSectionSwitch = true
        return this
    }

    override fun reset() {
        set(default)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive && json.asJsonPrimitive.isBoolean) {
            set(json.asBoolean)
        }
    }
}
