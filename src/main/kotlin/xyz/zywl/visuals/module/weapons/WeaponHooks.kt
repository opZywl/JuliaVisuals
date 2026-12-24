/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.renderer.ItemRenderer
import net.minecraft.client.renderer.entity.RenderItem
import net.minecraft.client.renderer.entity.layers.LayerHeldItem
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.hook.Hooks
import xyz.zywl.visuals.module.ui.UiHooks

/** Adapts renderer and cosmetic-wheel callbacks, with a vanilla fallback for incompatible hooks. */
class WeaponHooks private constructor() {
    companion object {
        const val FIRST_PERSON = "firstPerson"
        const val FIRST_PERSON_END = "firstPersonEnd"
        private var module: WeaponsModule? = null
        private var broken = false
        private var brokenReason: String? = null
        private var hooksIn: Boolean? = null
        private var worldEntity: Entity? = null
        private var worldPartialTicks = 0f
        private var wheelBroken = false
        private var installed: Set<String>? = null
        private var pluginLoaded = false
        private var looked = false

        private fun module(): WeaponsModule? {
            if (module == null) {
                module = Core.instance!!.modules.get("weapons") as? WeaponsModule
            }
            return module
        }

        private fun activeModule(): WeaponsModule? {
            val m = module()
            return if (m != null && m.isEnabled && !broken && hooksIn()) m else null
        }

        @JvmStatic
        fun hooksIn(): Boolean = hooksIn ?: missingHooks().isEmpty().also { hooksIn = it }

        private fun requiredHooks(): Array<String> =
            arrayOf(FIRST_PERSON, FIRST_PERSON_END, "armPose", "heldItem", "heldItemEnd", "icon")

        @JvmStatic
        fun missingHooks(): List<String> = requiredHooks().filterNot { installed(it) }

        @JvmStatic
        fun broken(): Boolean = broken

        @JvmStatic
        fun brokenReason(): String? = brokenReason

        private fun fail(where: String, e: Throwable) {
            if (!broken) {
                broken = true
                brokenReason = "Weapons stopped after an error ($e) and items are drawn as vanilla until you restart."
                Core.LOG.error("Weapons: {} failed; the section is off for this session", where, e)
            }
        }

        private inline fun <T> render(where: String, fallback: T, draw: () -> T): T = try {
            draw()
        } catch (e: LinkageError) {
            fail(where, e)
            fallback
        } catch (e: RuntimeException) {
            fail(where, e)
            fallback
        }

        @JvmStatic
        fun firstPerson(itemToRender: ItemStack?, partialTicks: Float): Boolean {
            val m = activeModule() ?: return false
            return render("the first-person view model", false) { m.firstPerson(itemToRender, partialTicks) }
        }

        @JvmStatic
        fun firstPersonEnd(partialTicks: Float) {
            val m = module ?: return
            if (broken) return
            render("the first-person view model", Unit) { m.firstPersonEnd(partialTicks) }
        }

        @JvmStatic
        fun maskPass(on: Boolean) {
            WeaponsModule.maskPass = on
        }

        @JvmStatic
        fun icon(stack: ItemStack?, x: Int, y: Int, zLevel: Float): Boolean {
            if (stack == null) return false
            val m = activeModule() ?: return false
            return render("the weapon icons", false) { m.icon(stack, x, y, zLevel) }
        }

        @JvmStatic
        fun armPose(model: ModelPlayer?, entity: Entity?, limbSwing: Float, limbSwingAmount: Float, ageInTicks: Float) {
            if (entity is AbstractClientPlayer) {
                ThirdPerson.resetShoulders(model!!, entity.skinType == "slim")
            }
            val m = activeModule() ?: return
            render("the third-person pose", Unit) { m.thirdPerson().pose(model!!, entity, limbSwing, limbSwingAmount, ageInTicks) }
        }

        @JvmStatic
        fun worldItemEntity(entity: Entity?, partialTicks: Float) {
            worldEntity = entity
            worldPartialTicks = partialTicks
        }

        @JvmStatic
        fun worldItem(stack: ItemStack?, frame: Boolean): Boolean {
            if (stack == null) return false
            val entity = worldEntity ?: return false
            val m = activeModule() ?: return false
            return render("dropped items and item frames", false) {
                m.thirdPerson().drawWorldItem(entity, stack, frame, worldPartialTicks)
            }
        }

        @JvmStatic
        fun armorPose(model: ModelBiped?, entity: Entity?) {
            if (entity !is EntityPlayer) return
            val m = activeModule() ?: return
            render("the third-person pose", Unit) { m.thirdPerson().copyPose(model!!, entity) }
        }

        @JvmStatic
        fun heldItem(model: ModelBase?, entity: EntityLivingBase?, partialTicks: Float): Boolean {
            val m = activeModule() ?: return false
            if (model !is ModelBiped) return false
            return render("the third-person weapon", false) { m.thirdPerson().drawHeld(model, entity, partialTicks) }
        }

        @JvmStatic
        fun heldItemEnd(model: ModelBase?, entity: EntityLivingBase?) {
            val m = activeModule() ?: return
            if (model !is ModelBiped) return
            render("the third-person left hand", Unit) { m.thirdPerson().drawVanillaCopy(model, entity) }
        }

        private fun wheelFail(where: String, e: Throwable) {
            if (!wheelBroken) {
                wheelBroken = true
                Core.LOG.error("Weapons: the wheels failed ({}) and are off for this session", where, e)
            }
            try {
                for (wheel in WeaponWheel.ALL) wheel.cancel(false)
            } catch (_: RuntimeException) {
                // The wheel is already disabled for the session.
            }
        }

        private inline fun <T> wheel(where: String, fallback: T, frame: () -> T): T = try {
            frame()
        } catch (e: LinkageError) {
            wheelFail(where, e)
            fallback
        } catch (e: RuntimeException) {
            wheelFail(where, e)
            fallback
        }

        @JvmStatic
        fun wheelFrame() {
            module()
            if (wheelBroken) return
            wheel("its frame", Unit) {
                for (w in WeaponWheel.ALL) {
                    w.frame()
                    if (w.showing()) w.renderer.prepare()
                }
            }
        }

        @JvmStatic
        fun turn(entity: Any?, yaw: Float, pitch: Float): Boolean {
            if (wheelBroken || entity !== Minecraft.getMinecraft().thePlayer) return false
            return wheel("the mouse", false) { WeaponWheel.ALL.any { it.turn(yaw, pitch) } }
        }

        @JvmStatic
        fun wheelMouse(button: Int, down: Boolean, wheelTurn: Int): Boolean {
            if (wheelBroken) return false
            return wheel("the mouse", false) { WeaponWheel.ALL.any { it.mouse(button, down, wheelTurn) } }
        }

        @JvmStatic
        fun wheelKeyInput() {
            if (wheelBroken) return
            wheel("the keys", Unit) {
                for (w in WeaponWheel.ALL) w.keyInput()
            }
        }

        @JvmStatic
        fun wheelScreen(screen: GuiScreen?): Boolean {
            if (wheelBroken) return false
            return wheel("a screen opening", false) {
                var keep = false
                for (w in WeaponWheel.ALL) keep = keep or w.screenOpening(screen)
                keep
            }
        }

        @JvmStatic
        fun turnHooked(): Boolean = UiHooks.installed("turn", Entity::class.java)

        @JvmStatic
        fun hookCheckForTest(): String {
            installed(FIRST_PERSON)
            val reported = if (pluginLoaded) installed else null
            return buildString {
                append(if (reported != null) "plugin reported" else "PLUGIN DID NOT REPORT")
                for (h in requiredHooks()) {
                    val plugin = when {
                        reported == null -> "?"
                        h in reported -> "+"
                        else -> "-"
                    }
                    append("; ").append(h).append(" plugin").append(plugin)
                        .append(" class").append(if (merged(h)) "+" else "-")
                }
            }
        }

        @JvmStatic
        fun installed(hook: String?): Boolean {
            if (!looked) {
                looked = true
                pluginLoaded = true
                installed = Hooks.INSTALLED
                if (!pluginLoaded) {
                    Core.LOG.info("Weapons: the mixin plugin did not report; the hooks are looked up in their classes instead")
                }
            }
            val reported = if (pluginLoaded) installed else null
            if (reported != null) return hook in reported
            return merged(hook)
        }

        private fun merged(hook: String?): Boolean {
            val target = when (hook) {
                FIRST_PERSON, FIRST_PERSON_END -> ItemRenderer::class.java
                "armPose" -> ModelPlayer::class.java
                "heldItem", "heldItemEnd" -> LayerHeldItem::class.java
                "icon" -> RenderItem::class.java
                else -> return false
            }
            try {
                for (m in target.declaredMethods) {
                    val name = m.name
                    val at = name.indexOf("fv\$" + hook)
                    val end = at + 3 + hook.length
                    if (at >= 0 && (name.length == end || name[end] == '$')) return true
                }
            } catch (e: Throwable) {
                Core.LOG.warn("Weapons: could not look for the {} hook in {}", hook, target.name, e)
            }
            return false
        }
    }
}
