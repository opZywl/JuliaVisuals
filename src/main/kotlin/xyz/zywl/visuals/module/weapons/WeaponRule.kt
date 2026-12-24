/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.Locale
import net.minecraft.item.Item
import net.minecraft.item.ItemAxe
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemHoe
import net.minecraft.item.ItemPickaxe
import net.minecraft.item.ItemSpade
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.util.EnumChatFormatting
import net.minecraft.util.ResourceLocation

class WeaponRule internal constructor(@JvmField var kind: Kind) {
    @JvmField var group: Group? = Group.SWORDS
    @JvmField var item: String? = null
    @JvmField var damage = -1
    @JvmField var text: String? = ""
    @JvmField var weapon: String? = VANILLA
    @JvmField var finish: String? = null
    @JvmField var style: String? = null

    fun takesBows(): Boolean =
        (kind == Kind.GROUP && group == Group.BOWS) || (kind == Kind.ITEM && BOW_ITEM == item) || kind == Kind.NAME

    fun kind(): Kind = kind

    fun weapon(): String? = weapon

    fun finish(): String? = finish

    fun style(): String? = style

    fun matches(stack: ItemStack?): Boolean {
        if (stack == null || stack.getItem() == null) {
            return false
        }
        return when (kind) {
            Kind.GROUP -> group!!.contains(stack.getItem())
            Kind.ITEM -> {
                if (item == null || (damage >= 0 && stack.getItemDamage() != damage)) {
                    return false
                }
                val name = Item.itemRegistry.getNameForObject(stack.getItem())
                name != null && name.toString() == item
            }
            Kind.NAME -> {
                val needle = text?.trim { it <= ' ' }?.lowercase(Locale.ROOT).orEmpty()
                if (needle.isEmpty()) {
                    return false
                }
                val name = EnumChatFormatting.getTextWithoutFormattingCodes(stack.getDisplayName())
                name != null && name.lowercase(Locale.ROOT).contains(needle)
            }
        }
    }

    fun targetLabel(): String? = when (kind) {
        Kind.GROUP -> group!!.displayName
        Kind.ITEM -> {
            val stack = stack()
            val name = if (stack != null) stack.getDisplayName() else item
            if (damage >= 0) "$name (damage $damage)" else name
        }
        Kind.NAME -> "Name contains \u201c$text\u201d"
    }

    fun stack(): ItemStack? {
        val id = item
        if (kind != Kind.ITEM || id == null) {
            return null
        }
        val item = Item.itemRegistry.getObject(ResourceLocation(id)) as Item?
        return if (item == null) null else ItemStack(item, 1, Math.max(0, damage))
    }

    fun toJson(): JsonObject {
        val o = JsonObject()
        o.addProperty("target", kind.name.lowercase(Locale.ROOT))
        when (kind) {
            Kind.GROUP -> o.addProperty("group", group!!.name.lowercase(Locale.ROOT))
            Kind.ITEM -> {
                o.addProperty("item", item)
                o.addProperty("damage", damage)
            }
            Kind.NAME -> o.addProperty("text", text)
        }
        o.addProperty("weapon", weapon)
        if (finish != null) {
            o.addProperty("finish", finish)
        }
        if (style != null) {
            o.addProperty("style", style)
        }
        return o
    }

    fun copy(): WeaponRule? = fromJson(toJson())

    enum class Kind {
        GROUP,
        ITEM,
        NAME
    }

    enum class Group(@JvmField val displayName: String) {
        SWORDS("All swords"),
        AXES("All axes"),
        TOOLS("All pickaxes, shovels and hoes"),
        BOWS("All bows");

        fun contains(item: Item?): Boolean = when (this) {
            SWORDS -> item is ItemSword
            AXES -> item is ItemAxe
            BOWS -> item is ItemBow
            TOOLS -> item is ItemPickaxe || item is ItemSpade || item is ItemHoe
        }
    }

    companion object {
        const val BOW_ITEM = "minecraft:bow"
        const val VANILLA = "vanilla"

        @JvmStatic
        fun isBow(stack: ItemStack?): Boolean = stack?.getItem() is ItemBow

        @JvmStatic
        fun group(g: Group?, weapon: String?): WeaponRule = WeaponRule(Kind.GROUP).also {
            it.group = g
            it.weapon = weapon
        }

        @JvmStatic
        fun item(item: String?, damage: Int, weapon: String?): WeaponRule = WeaponRule(Kind.ITEM).also {
            it.item = item
            it.damage = damage
            it.weapon = weapon
        }

        @JvmStatic
        fun name(text: String?, weapon: String?): WeaponRule = WeaponRule(Kind.NAME).also {
            it.text = text
            it.weapon = weapon
        }

        @JvmStatic
        fun fromJson(e: JsonElement?): WeaponRule? {
            if (e == null || !e.isJsonObject) {
                return null
            }
            val o = e.asJsonObject
            val target = WeaponDef.str(o, "target", "group")
            val r = when {
                "item".equals(target, ignoreCase = true) -> {
                    val rule = WeaponRule(Kind.ITEM)
                    rule.item = WeaponDef.str(o, "item", null)
                    rule.damage = WeaponDef.num(o, "damage", -1.0).toInt()
                    if (rule.item == null) {
                        return null
                    }
                    rule
                }
                "name".equals(target, ignoreCase = true) -> {
                    val rule = WeaponRule(Kind.NAME)
                    rule.text = WeaponDef.str(o, "text", "")
                    rule
                }
                else -> {
                    val rule = WeaponRule(Kind.GROUP)
                    val g = WeaponDef.str(o, "group", "swords")
                    for (entry in Group.entries) {
                        if (entry.name.equals(g, ignoreCase = true)) {
                            rule.group = entry
                        }
                    }
                    rule
                }
            }
            r.weapon = WeaponDef.str(o, "weapon", VANILLA).lowercase(Locale.ROOT)
            r.finish = WeaponDef.str(o, "finish", null)
            r.style = WeaponOptions.StyleChoice.of(WeaponDef.str(o, "style", null)).json()
            return r
        }
    }
}
