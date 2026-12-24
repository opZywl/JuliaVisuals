/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.GuiNewChat
import net.minecraft.client.gui.GuiTextField
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RendererLivingEntity
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.util.IChatComponent
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.hook.Hooks

/** Java-facing entry points for local HUD, chat and vanilla-label presentation. */
class UiHooks private constructor() {
    companion object {
        private var installed: Set<String>? = null
        private var pluginLoaded = false
        private var looked = false

        private fun ui(): UiModule? = Core.instance?.ui

        @JvmStatic
        fun scoreboard(objective: ScoreObjective?, resolution: ScaledResolution?): Boolean =
            ui()?.scoreboardHook(objective, resolution) ?: false

        @JvmStatic
        fun itemName(res: ScaledResolution?): Boolean = ui()?.itemNameHook(res) ?: false

        @JvmStatic
        fun actionBarHeight(height: Int): Int = height - Math.round(itemHudLift())

        @JvmStatic
        fun itemHudLift(): Float = ui()?.itemHudLift() ?: 0f

        @JvmStatic
        fun nametag(
            render: Render<*>?, entity: Entity?, str: String?, x: Double, y: Double, z: Double, maxDistance: Int
        ): Boolean = ui()?.nametagHook(render, entity, str, x, y, z, maxDistance) ?: false

        @JvmStatic
        fun nametagSneaking(
            render: RendererLivingEntity<*>?, entity: EntityLivingBase?, x: Double, y: Double, z: Double
        ): Boolean = ui()?.nametagSneakingHook(render, entity, x, y, z) ?: false

        @JvmStatic
        fun nametagOwn(entity: EntityLivingBase?): Boolean? = ui()?.nametagOwnHook(entity)

        @JvmStatic
        fun chatDraw(chat: GuiNewChat?, updateCounter: Int): Boolean = ui()?.chatDrawHook(chat, updateCounter) ?: false

        @JvmStatic
        fun chatAnswersHits(): Boolean = ui()?.chatAnswersHits() ?: false

        @JvmStatic
        fun chatHit(chat: GuiNewChat?, mouseX: Int, mouseY: Int): IChatComponent? = ui()?.chatHitHook(chat, mouseX, mouseY)

        @JvmStatic
        fun chatScroll(amount: Int) {
            ui()?.chatScrollHook(amount, false)
        }

        @JvmStatic
        fun chatResetScroll() {
            ui()?.chatScrollHook(0, true)
        }

        @JvmStatic
        fun chatSettingLine(inside: Boolean) {
            ui()?.let { it.chat().settingChatLine(inside) }
        }

        @JvmStatic
        fun chatInit(screen: GuiChat?, field: GuiTextField?, width: Int, height: Int): GuiTextField? =
            ui()?.chatInitHook(screen, field, width, height)

        @JvmStatic
        fun chatInput(
            screen: GuiChat?, field: GuiTextField?, width: Int, height: Int, buttons: List<GuiButton>?
        ): GuiTextField? = ui()?.chatInputHook(screen, field, width, height, buttons)

        @JvmStatic
        fun chatInputBackground(screen: GuiChat?, field: GuiTextField?, color: Int): Int =
            ui()?.chatInputBackgroundHook(screen, field, color) ?: color

        @JvmStatic
        fun chatText(screen: GuiChat?, field: GuiTextField?, before: Boolean) {
            ui()?.chatTextHook(screen, field, before)
        }

        @JvmStatic
        fun chatPosition(x: Int, y: Int) {
            ui()?.let { it.chat().eventPosition(x, y) }
        }

        @JvmStatic
        fun chatInputClearance(): Float = ui()?.let { it.chat().inputClearance() } ?: 17f

        @JvmStatic
        fun chatTypingRow(): FloatArray? {
            val u = ui() ?: return null
            return if (u.chatMovable()) u.chat().typingRow() else null
        }

        @JvmStatic
        fun installed(hook: String?, target: Class<*>?): Boolean {
            if (!looked) {
                looked = true
                pluginLoaded = true
                installed = Hooks.INSTALLED
            }
            if (pluginLoaded) {
                installed?.let { return hook in it }
            }
            try {
                for (method in target!!.declaredMethods) {
                    val name = method.name
                    val at = name.indexOf("fv\$$hook")
                    val end = at + 3 + hook!!.length
                    if (at >= 0 && (name.length == end || name[end] == '$')) return true
                }
            } catch (error: Throwable) {
                Core.LOG.warn("UI: could not look for the {} hook in {}", hook, target!!.name, error)
            }
            return false
        }
    }
}
