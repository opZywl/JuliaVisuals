/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import net.minecraft.entity.Entity
import net.minecraft.entity.item.EntityEnderPearl
import net.minecraft.entity.item.EntityExpBottle
import net.minecraft.entity.projectile.EntityArrow
import net.minecraft.entity.projectile.EntityEgg
import net.minecraft.entity.projectile.EntityFishHook
import net.minecraft.entity.projectile.EntityLargeFireball
import net.minecraft.entity.projectile.EntityPotion
import net.minecraft.entity.projectile.EntitySnowball
import net.minecraft.init.Items
import net.minecraft.item.ItemPotion
import net.minecraft.item.ItemStack
import xyz.zywl.visuals.setting.Displayable

enum class ShotKind(
    private val title: String,
    private val about: String,
    @JvmField val picture: String,
    @JvmField val color: Int,
    @JvmField val behind: Double,
) : Displayable {
    ARROW("Arrows", "Arrows from your bow", "arrow", 0xFFFFD9A0.toInt(), 0.55),
    PEARL("Ender Pearls", "The ender pearls you throw", "ender_pearl", 0xFF39DDBE.toInt(), 0.08),
    SNOWBALL("Snowballs", "The snowballs you throw", "snowball", 0xFFE4F4FF.toInt(), 0.08),
    EGG("Eggs", "The eggs you throw", "egg", 0xFFFFE3AE.toInt(), 0.08),
    POTION("Splash Potions", "The splash potions you throw", "potion_bottle_splash", 0xFFF27BC4.toInt(), 0.08),
    BOTTLE("XP Bottles", "The bottles o' enchanting you throw", "experience_bottle", 0xFFBDF750.toInt(), 0.08),
    FIREBALL("Fireballs", "The fireballs you throw", "fireball", 0xFFFF8B3D.toInt(), 0.45),
    HOOK("Fishing Hook", "The hook, while it flies out", "fishing_rod_cast", 0xFF9BCBFF.toInt(), 0.05);

    override fun displayName(): String = title

    override fun description(): String = about

    fun colorOf(e: Entity): Int =
        if (e is EntityPotion) OPAQUE or Items.potionitem.getColorFromDamage(e.potionDamage) else color

    companion object {
        private const val OPAQUE = 0xFF000000.toInt()

        fun of(e: Entity): ShotKind? = when (e) {
            is EntityArrow -> ARROW
            is EntityEnderPearl -> PEARL
            is EntitySnowball -> SNOWBALL
            is EntityEgg -> EGG
            is EntityPotion -> POTION
            is EntityExpBottle -> BOTTLE
            is EntityLargeFireball -> FIREBALL
            is EntityFishHook -> HOOK
            else -> null
        }

        fun thrownFrom(stack: ItemStack?): ShotKind? {
            val item = stack?.item ?: return null
            return when {
                item === Items.ender_pearl -> PEARL
                item === Items.snowball -> SNOWBALL
                item === Items.egg -> EGG
                item === Items.potionitem -> if (ItemPotion.isSplash(stack.metadata)) POTION else null
                item === Items.experience_bottle -> BOTTLE
                item === Items.fire_charge -> FIREBALL
                else -> null
            }
        }
    }
}
