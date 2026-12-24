/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import xyz.zywl.visuals.core.ConfigManager
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.ambience.AmbienceModule
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.PresetSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingDefaults
import xyz.zywl.visuals.setting.WidgetSetting
import java.util.Collections
import java.util.IdentityHashMap

object WebPresets {
    const val NAME = "\$name"
    private const val CROSSHAIR = "crosshair."

    private fun bindings(): List<Binding> {
        val out = ArrayList<Binding>()
        val core = Core.instance!!
        for (s in core.config!!.presetGeneral()) {
            if (s == null || !s.isSaved || s.isPersonal) {
                continue
            }
            out.add(Plain(null, s))
        }
        for (m in core.modules.modules) {
            val covered: MutableSet<Setting> = Collections.newSetFromMap(IdentityHashMap())
            val picker = when (m) {
                is TrailsModule -> mode(m, "style")
                is AmbienceModule -> mode(m, "editing")
                else -> null
            }
            if (picker != null) {
                val active = Active(m, picker)
                out.add(active)
                covered.addAll(active.switches)
            }
            for (s in m.settings) {
                if (s in covered || !s.isSaved || s.isPersonal) {
                    continue
                }
                out.add(Plain(m, s))
                if (s is PresetSetting) {
                    out.add(PresetList(m, s))
                }
            }
            if (m !is UiModule) {
                continue
            }
            val store = byId(m, "crosshair.defs") ?: continue
            for (s in m.settings) {
                val owner = s.owner
                if (owner !is MiniSection || owner.id != "crosshair" || s.isSaved || s is WidgetSetting || s is KeyBindSetting || !s.id.startsWith(CROSSHAIR)) {
                    continue
                }
                out.add(CrosshairField(m, store, s))
            }
        }
        return out
    }

    @JvmStatic
    fun values(config: JsonObject, name: String?): JsonObject {
        val out = JsonObject()
        if (name != null) {
            out.addProperty(NAME, name)
        }
        for (b in bindings()) {
            val v = try {
                b.read(config)
            } catch (e: RuntimeException) {
                continue
            } ?: continue
            if (v == b.defaults()) {
                continue
            }
            out.add(b.key, v)
        }
        return out
    }

    @JvmStatic
    fun config(values: JsonObject): JsonObject {
        val config = JsonObject()
        config.add("general", JsonObject())
        config.add("modules", JsonObject())
        val byKey = LinkedHashMap<String, JsonElement>()
        for ((key, value) in values.entrySet()) {
            val at = key.indexOf('@')
            byKey[if (at > 0) key.substring(0, at) else key] = value
        }
        for (b in bindings()) {
            var v = byKey[b.key]
            if ((v == null || v.isJsonNull) && b is Plain && b.setting is PresetSetting) {
                v = b.defaults()
            }
            if (v == null || v.isJsonNull) {
                continue
            }
            try {
                b.write(config, v)
            } catch (ignored: RuntimeException) {
            }
        }
        return config
    }

    @JvmStatic
    fun name(values: JsonObject): String? {
        val n = values.get(NAME)
        return if (n != null && n.isJsonPrimitive) n.asString else null
    }

    private fun section(config: JsonObject, m: Module?, create: Boolean): JsonObject? {
        if (m == null) {
            return child(config, "general", create)
        }
        val modules = child(config, "modules", create) ?: return null
        var found = ConfigManager.section(modules, m)
        if (found == null && create) {
            found = JsonObject()
            modules.add(m.id, found)
        }
        return found
    }

    private fun child(o: JsonObject, key: String, create: Boolean): JsonObject? {
        val e = o.get(key)
        if (e != null && e.isJsonObject) {
            return e.asJsonObject
        }
        if (!create) {
            return null
        }
        val c = JsonObject()
        o.add(key, c)
        return c
    }

    private fun mode(m: Module, id: String): ModeSetting<*>? = byId(m, id) as? ModeSetting<*>

    private fun byId(m: Module, id: String): Setting? = m.settings.firstOrNull { it.id == id }

    private abstract class Binding(val key: String) {
        abstract fun read(config: JsonObject): JsonElement?

        abstract fun write(config: JsonObject, web: JsonElement)

        abstract fun defaults(): JsonElement?
    }

    private class Plain(val module: Module?, val setting: Setting) : Binding(WebKeys.key(module, setting)) {
        override fun read(config: JsonObject): JsonElement? {
            val sec = section(config, module, false)
            return if (sec == null || !sec.has(setting.id)) null else WebValues.toWeb(setting, sec.get(setting.id))
        }

        override fun write(config: JsonObject, web: JsonElement) {
            var mod = WebValues.toMod(setting, web) ?: return
            val def = SettingDefaults.get(setting)
            if (setting is ColorSetting && mod.isJsonObject && def != null && def.isJsonObject) {
                val full = def.asJsonObject
                for ((key, value) in mod.asJsonObject.entrySet()) {
                    full.add(key, value)
                }
                mod = full
            }
            section(config, module, true)!!.add(setting.id, mod)
        }

        override fun defaults(): JsonElement? = WebValues.toWeb(setting, SettingDefaults.get(setting) ?: setting.toJson())
    }

    private class PresetList(val module: Module, val setting: Setting) : Binding(WebKeys.key(module, setting) + ".user") {
        override fun read(config: JsonObject): JsonElement? {
            val v = section(config, module, false)?.get(setting.id)
            return if (v != null && v.isJsonObject && v.asJsonObject.has("user")) v.asJsonObject.get("user") else null
        }

        override fun write(config: JsonObject, web: JsonElement) {
            if (!web.isJsonArray) {
                return
            }
            val sec = section(config, module, true)!!
            val v = sec.get(setting.id)
            val o = if (v != null && v.isJsonObject) v.asJsonObject else JsonObject()
            o.add("user", web)
            sec.add(setting.id, o)
        }

        override fun defaults(): JsonElement = JsonArray()
    }

    private class Active(val module: Module, picker: ModeSetting<*>) : Binding(WebKeys.section(module) + "." + WebKeys.ACTIVE) {
        val styles = ArrayList<Enum<*>>()
        val switches = ArrayList<BooleanSetting>()

        init {
            for (style in picker.values) {
                val sw = WebSchema.styleSwitch(module, style) ?: continue
                styles.add(style)
                switches.add(sw)
            }
        }

        override fun read(config: JsonObject): JsonElement? {
            val sec = section(config, module, false) ?: return null
            val on = JsonArray()
            for (i in styles.indices) {
                val sw = switches[i]
                val v = sec.get(sw.id)
                val enabled = if (v != null && v.isJsonPrimitive) v.asBoolean else sw.default
                if (enabled) {
                    on.add(JsonPrimitive(WebValues.id(styles[i].name)))
                }
            }
            return on
        }

        override fun write(config: JsonObject, web: JsonElement) {
            if (!web.isJsonArray) {
                return
            }
            val on = HashSet<String>()
            for (e in web.asJsonArray) {
                if (e.isJsonPrimitive) {
                    on.add(e.asString)
                }
            }
            val sec = section(config, module, true)!!
            for (i in styles.indices) {
                sec.addProperty(switches[i].id, WebValues.id(styles[i].name) in on)
            }
        }

        override fun defaults(): JsonElement {
            val on = JsonArray()
            for (i in styles.indices) {
                if (switches[i].default) {
                    on.add(JsonPrimitive(WebValues.id(styles[i].name)))
                }
            }
            return on
        }
    }

    private class CrosshairField(val module: Module, val store: Setting, val field: Setting) : Binding(WebKeys.key(module, field)) {
        val name: String = field.id.substring(CROSSHAIR.length)

        override fun read(config: JsonObject): JsonElement? {
            val main = main(section(config, module, false), false)
            return if (main == null || !main.has(name)) null else WebValues.toWeb(field, main.get(name))
        }

        override fun write(config: JsonObject, web: JsonElement) {
            val mod = WebValues.toMod(field, web) ?: return
            main(section(config, module, true), true)!!.add(name, mod)
        }

        override fun defaults(): JsonElement? {
            val d = SettingDefaults.get(store)
            val main = if (d != null && d.isJsonObject && d.asJsonObject.has("main")) d.asJsonObject.getAsJsonObject("main") else null
            return if (main == null || !main.has(name)) null else WebValues.toWeb(field, main.get(name))
        }

        private fun main(sec: JsonObject?, create: Boolean): JsonObject? {
            if (sec == null) {
                return null
            }
            var defs = sec.get(store.id)
            if (defs == null || !defs.isJsonObject) {
                if (!create) {
                    return null
                }
                val d = SettingDefaults.get(store)
                defs = if (d != null && d.isJsonObject) d else JsonObject()
                sec.add(store.id, defs)
            }
            var main = defs.asJsonObject.get("main")
            if (main == null || !main.isJsonObject) {
                if (!create) {
                    return null
                }
                main = JsonObject()
                defs.asJsonObject.add("main", main)
            }
            return main.asJsonObject
        }
    }
}
