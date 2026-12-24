/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.core.Core

/** Reads the catalog shipped inside the mod; user imports are handled separately. */
internal object BundledModelCatalog {
    @JvmStatic
    fun loadInto(destination: MutableMap<String, WeaponDef>) {
        val entries = readJson(WeaponLibrary.ROOT + "index.json")?.get("weapons")
        if (entries == null || !entries.isJsonArray) {
            if (AssetSource.ready()) {
                Core.LOG.warn("The weapon index is missing from the mod's files; only Vanilla is available")
            }
            return
        }

        for (entry in entries.asJsonArray) {
            if (!entry.isJsonPrimitive || !entry.asJsonPrimitive.isString) continue
            val id = entry.asString
            if ('/' in id || !AssetSource.safe(id)) continue
            val folder = WeaponLibrary.ROOT + id + "/"
            val json = readJson(folder + "weapon.json")
            if (json == null) {
                Core.LOG.warn("Weapon {} has no weapon.json in the mod's files", id)
                continue
            }
            try {
                val model = WeaponDef.bundled(json, folder)
                destination[model.id] = model
            } catch (e: RuntimeException) {
                Core.LOG.warn("Weapon $id has an invalid weapon.json", e)
            }
        }
    }

    @JvmStatic
    fun readJson(resource: String?): JsonObject? {
        val text = AssetSource.text(resource) ?: return null
        return try {
            val element = JsonParser().parse(text)
            if (element != null && element.isJsonObject) element.asJsonObject else null
        } catch (e: RuntimeException) {
            Core.LOG.warn("Could not read $resource", e)
            null
        }
    }
}
