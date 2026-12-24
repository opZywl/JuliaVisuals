/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.util.IdentityHashMap

object SettingDefaults {
    private val DEFAULTS: MutableMap<Setting, JsonElement> = IdentityHashMap()

    @JvmStatic
    fun capture(settings: Iterable<Setting>) {
        for (setting in settings) {
            try {
                val json = setting.toJson() ?: continue
                DEFAULTS[setting] = json
            } catch (ignored: RuntimeException) {
            }
        }
    }

    @JvmStatic
    fun known(setting: Setting): Boolean = DEFAULTS.containsKey(setting)

    @JvmStatic
    fun get(setting: Setting): JsonElement? {
        val captured = DEFAULTS[setting] ?: return null
        return JsonParser().parse(captured.toString())
    }

    @JvmStatic
    fun isDefault(setting: Setting): Boolean {
        val captured = DEFAULTS[setting] ?: return true
        return try {
            captured == setting.toJson()
        } catch (e: RuntimeException) {
            true
        }
    }
}
