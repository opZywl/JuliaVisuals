/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonNull

abstract class WidgetSetting protected constructor(id: String, name: String, description: String) : Setting(id, name, description), HasWidget {
    override val isSaved: Boolean
        get() = false

    override fun reset() {
    }

    override fun toJson(): JsonElement = JsonNull.INSTANCE

    override fun fromJson(json: JsonElement?) {
    }
}
