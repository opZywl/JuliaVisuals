/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import java.util.Collections

class ItemListSetting(id: String, name: String, description: String) : Setting(id, name, description) {
    private val items = ArrayList<String>()

    fun get(): List<String> = Collections.unmodifiableList(items)

    fun contains(item: String?): Boolean = item != null && items.contains(item)

    fun add(item: String?): Boolean {
        if (item == null || items.contains(item)) {
            return false
        }
        items.add(item)
        fireChanged()
        return true
    }

    fun remove(item: String?) {
        if (item != null && items.remove(item)) {
            fireChanged()
        }
    }

    override fun reset() {
        if (items.isNotEmpty()) {
            items.clear()
            fireChanged()
        }
    }

    override fun toJson(): JsonElement {
        val array = JsonArray()
        for (item in items) {
            array.add(JsonPrimitive(item))
        }
        return array
    }

    override fun fromJson(json: JsonElement?) {
        if (json == null || !json.isJsonArray) {
            return
        }
        items.clear()
        for (element in json.asJsonArray) {
            if (!element.isJsonPrimitive) {
                continue
            }
            val item = element.asString.trim { it <= ' ' }
            if (item.isNotEmpty() && !items.contains(item)) {
                items.add(item)
            }
        }
    }

    companion object {
        @JvmStatic
        fun idOf(stack: ItemStack?): String? {
            val item = stack?.item ?: return null
            val name: ResourceLocation? = Item.itemRegistry.getNameForObject(item)
            return name?.toString()
        }

        @JvmStatic
        fun stackOf(item: String?): ItemStack? {
            val found = if (item == null) null else Item.getByNameOrId(item)
            return if (found == null) null else ItemStack(found)
        }
    }
}
