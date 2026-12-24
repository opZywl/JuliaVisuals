/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import net.minecraft.block.material.Material
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.SharedMonsterAttributes
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import net.minecraft.potion.Potion

internal class ItemHudState {
    @JvmField val slots = arrayOfNulls<ItemStack>(9)
    @JvmField var selected = 0
    @JvmField var ticks = 0
    @JvmField var partial = 0.0f
    @JvmField var survival = false
    @JvmField var spectator = false
    @JvmField var health = 0.0f
    @JvmField var maxHealth = 0.0f
    @JvmField var absorption = 0.0f
    @JvmField var poison = false
    @JvmField var wither = false
    @JvmField var hardcore = false
    @JvmField var regen = false
    @JvmField var hurtTime = false
    @JvmField var food = 0
    @JvmField var saturation = 0.0f
    @JvmField var hungerEffect = false
    @JvmField var armor = 0
    @JvmField var underwater = false
    @JvmField var air = 0
    @JvmField var level = 0
    @JvmField var xp = 0.0f
    @JvmField var xpShown = false
    @JvmField var mounted = false
    @JvmField var horse = false
    @JvmField var mountHealth = 0.0f
    @JvmField var mountMax = 0.0f
    @JvmField var jump = 0.0f

    fun read(mc: Minecraft, updateCounter: Int, partialTicks: Float) {
        val view = mc.getRenderViewEntity()
        val player = mc.thePlayer
        val p = view as? EntityPlayer ?: player
        val controller = mc.playerController
        ticks = updateCounter
        partial = partialTicks
        survival = controller.shouldDrawHUD() && view is EntityPlayer
        spectator = controller.isSpectator()
        for (i in 0 until 9) slots[i] = player.inventory.mainInventory[i]
        selected = player.inventory.currentItem
        health = p.health
        maxHealth = p.getEntityAttribute(SharedMonsterAttributes.maxHealth).getAttributeValue().toFloat()
        absorption = p.absorptionAmount
        poison = p.isPotionActive(Potion.poison)
        wither = !poison && p.isPotionActive(Potion.wither)
        regen = p.isPotionActive(Potion.regeneration)
        hardcore = mc.theWorld.getWorldInfo().isHardcoreModeEnabled()
        hurtTime = p.hurtResistantTime > 0
        food = player.foodStats.foodLevel
        saturation = p.foodStats.saturationLevel
        hungerEffect = player.isPotionActive(Potion.hunger)
        armor = player.totalArmorValue
        underwater = p.isInsideOfMaterial(Material.water)
        air = p.air
        level = player.experienceLevel
        xp = player.experience
        xpShown = controller.gameIsSurvivalOrAdventure()
        val riding = player.ridingEntity
        mounted = riding is EntityLivingBase
        horse = player.isRidingHorse
        if (riding is EntityLivingBase) {
            mountHealth = riding.health
            mountMax = riding.maxHealth
        }
        jump = if (horse) player.horseJumpPower else 0.0f
    }
}
