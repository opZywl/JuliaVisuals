/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.nio.ByteBuffer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.GuiIngame
import net.minecraft.client.gui.GuiNewChat
import net.minecraft.client.gui.GuiPlayerTabOverlay
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.scoreboard.Scoreboard
import net.minecraft.util.IChatComponent
import org.lwjgl.BufferUtils
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.compat.GuiIngameForge
import xyz.zywl.visuals.compat.RenderGameOverlayEvent.ElementType
import xyz.zywl.visuals.core.Command
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.render.post.PostChain

object HudHooks {
    internal val INGAME_HOOKS = arrayOf("itemName", "afterHud")
    internal val SECTION_HOOKS = arrayOf("actionBar", "scoreboard")
    internal val CHAT_HOOKS = arrayOf("chatDraw", "chatHit", "chatScroll", "chatResetScroll", "chatLineStart", "chatLineEnd")
    internal val SCREEN_HOOKS = arrayOf("chatInit", "chatInput", "chatInputBg", "chatTextBefore", "chatTextAfter")
    private const val SIDEBAR_SLOT = 1
    private const val TEAM_SLOT_BASE = 3
    private const val CHAT_LIFT = 48
    private val CHAT: Field? = Hooks.field(GuiIngame::class.java, "persistantChatGUI", "field_73840_e")
    private val TAB: Field? = Hooks.field(GuiIngame::class.java, "overlayPlayerList", "field_175196_v")
    private val SLOTS: Field? = Hooks.field(Scoreboard::class.java, "objectiveDisplaySlots", "field_96541_d")
    private val RENDER_SCOREBOARD: Method? =
        Hooks.method(GuiIngame::class.java, arrayOf("renderScoreboard", "func_180475_a"), ScoreObjective::class.java, ScaledResolution::class.java)
    private val FDP_RENDER_2D: Method? =
        Hooks.method(GuiIngame::class.java, arrayOf("liquidBounce\$injectRender2DEvent"), Float::class.javaPrimitiveType!!)
    private val TYPES = ElementType.values()
    private val CANCELLED = BooleanArray(TYPES.size)
    private val POST_PENDING = BooleanArray(TYPES.size)
    private val MASK: ByteBuffer = BufferUtils.createByteBuffer(16)
    private val SAVED_MASK = BooleanArray(4)
    private var forgeHud = false
    private var objectiveTaken = false
    private var ingameSwapped = false
    private var screenHooks = false
    private var inOverlay = false
    private var sectionOverlay = false
    private var pt = 0.0f
    private var res: ScaledResolution? = null
    private var crossFired = false
    private var xpDone = false
    private var chatStarted = false
    private var actionPushed = false
    private var maskedBy: String? = null
    private var sbSlots: Array<ScoreObjective?>? = null
    private var sbObjective: ScoreObjective? = null
    private var sbSaved1: ScoreObjective? = null
    private var sbSavedTeam: ScoreObjective? = null
    private var sbTeamSlot = -1
    private var failed = false

    internal fun install() {
        val mc = Minecraft.getMinecraft()
        val g = mc.ingameGUI
        if (Host.forge() && ForgeRuntime.isForgeHud(g)) {
            forgeHud = true
            Hooks.on(*INGAME_HOOKS)
        } else {
            val f = Swap.upgrade(g, GuiIngame::class.java, FvGuiIngame::class.java)
            if (f != null) {
                mc.ingameGUI = f
                ingameSwapped = true
                Hooks.on(*INGAME_HOOKS)
            }
        }
        val cur = mc.ingameGUI
        if (CHAT != null && cur != null) {
            val chat = cur.chatGUI
            val fc = Swap.upgrade(chat, GuiNewChat::class.java, FvGuiNewChat::class.java)
            if (fc != null) {
                if (fc !== chat) {
                    Swap.set(CHAT, cur, fc)
                }
                Hooks.on(*CHAT_HOOKS)
            }
        }
        if (TAB != null && cur != null) {
            val tab = cur.tabList
            val ft = Swap.upgrade(tab, GuiPlayerTabOverlay::class.java, FvGuiPlayerTabOverlay::class.java)
            if (ft != null && ft !== tab) {
                Swap.set(TAB, cur, ft)
            }
        }
        screenHooks = true
        Hooks.on(*SCREEN_HOOKS)
        Hooks.on(*SECTION_HOOKS)
        syncScreen()
    }

    internal fun uninstall() {
        val mc = Minecraft.getMinecraft()
        reset()
        screenHooks = false
        Hooks.off(*SCREEN_HOOKS)
        Hooks.off(*SECTION_HOOKS)
        Hooks.off(*CHAT_HOOKS)
        Hooks.off(*INGAME_HOOKS)
        if (Swap.ours(mc.currentScreen, FvGuiChat::class.java)) {
            mc.currentScreen = Swap.downgrade(mc.currentScreen, GuiChat::class.java)
        }
        val cur = mc.ingameGUI
        if (cur != null) {
            if (CHAT != null && Swap.ours(cur.chatGUI, FvGuiNewChat::class.java)) {
                Swap.set(CHAT, cur, Swap.downgrade(cur.chatGUI, GuiNewChat::class.java))
            }
            if (TAB != null && Swap.ours(cur.tabList, FvGuiPlayerTabOverlay::class.java)) {
                Swap.set(TAB, cur, Swap.downgrade(cur.tabList, GuiPlayerTabOverlay::class.java))
            }
            if (Swap.ours(cur, FvGuiIngame::class.java)) {
                mc.ingameGUI = Swap.downgrade(cur, GuiIngame::class.java)
            }
        }
        forgeHud = false
        ingameSwapped = false
    }

    internal fun syncScreen() {
        if (!screenHooks) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val s = mc.currentScreen
        if (s == null || s.javaClass != GuiChat::class.java) {
            return
        }
        val f = Swap.upgrade(s, GuiChat::class.java, FvGuiChat::class.java)
        if (f == null) {
            screenHooks = false
            Hooks.off(*SCREEN_HOOKS)
            return
        }
        mc.currentScreen = f
        InputHooks.screenReplaced(s, f)
        f.afterInit()
    }

    internal fun frameEnd() {
        if (inOverlay) {
            reset()
        }
    }

    internal fun guiStart(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        if (forgeHud || ingameSwapped || mc.gameSettings.hideGUI && mc.currentScreen == null || mc.theWorld == null) {
            return
        }
        sectionOverlay = begin(partialTicks)
    }

    internal fun guiEnd(partialTicks: Float) {
        if (sectionOverlay) {
            sectionOverlay = false
            end(partialTicks)
        }
    }

    private fun begin(partialTicks: Float): Boolean {
        if (inOverlay || !Bridge.active()) {
            return false
        }
        reset()
        inOverlay = true
        pt = partialTicks
        res = ScaledResolution(Minecraft.getMinecraft())
        try {
            Bridge.events()?.onRenderOverlay(partialTicks)
        } catch (t: Throwable) {
            fail(t)
        }
        if (forgeHud) {
            takeObjective()
        } else {
            hideScoreboard()
        }
        return true
    }

    private fun end(partialTicks: Float) {
        try {
            if (!forgeHud) {
                flushCrosshair()
                flushXp()
            }
            mask(null)
            popActionBar()
            drawScoreboard(false)
            for (i in TYPES.indices) {
                if (!POST_PENDING[i]) {
                    continue
                }
                POST_PENDING[i] = false
                post(TYPES[i])
            }
            Bridge.events()?.onRenderOverlayPost(ElementType.ALL, partialTicks)
        } catch (t: Throwable) {
            fail(t)
        } finally {
            reset()
        }
    }

    private fun reset() {
        mask(null)
        popActionBar()
        restoreScoreboard()
        if (objectiveTaken) {
            objectiveTaken = false
            GuiIngameForge.renderObjective = true
            if (forgeHud) {
                ForgeRuntime.pushHud()
            }
        }
        sbObjective = null
        inOverlay = false
        crossFired = false
        xpDone = false
        chatStarted = false
        CANCELLED.fill(false)
        POST_PENDING.fill(false)
    }

    private fun popActionBar() {
        if (actionPushed) {
            actionPushed = false
            GlStateManager.popMatrix()
        }
    }

    private fun pre(type: ElementType): Boolean {
        if (!inOverlay || !Bridge.active()) {
            return false
        }
        return try {
            val handler = Bridge.events() ?: return false
            val c = handler.onRenderOverlayElement(type, pt)
            CANCELLED[type.ordinal] = c
            POST_PENDING[type.ordinal] = !c
            c
        } catch (t: Throwable) {
            fail(t)
            false
        }
    }

    private fun post(type: ElementType) {
        if (!Bridge.active()) {
            return
        }
        try {
            Bridge.events()?.onRenderOverlayPost(type, pt)
        } catch (t: Throwable) {
            fail(t)
        }
    }

    private fun postIfPending(type: ElementType) {
        if (POST_PENDING[type.ordinal]) {
            POST_PENDING[type.ordinal] = false
            post(type)
        }
    }

    internal fun forgePre(type: ElementType, partialTicks: Float, chat: Boolean, chatX: Int, chatY: Int): Boolean {
        if (!forgeHud) {
            return false
        }
        var cancel = false
        try {
            if (type == ElementType.ALL) {
                begin(partialTicks)
                return false
            }
            if (!inOverlay) {
                return false
            }
            if (chat) {
                forgeChat(chatX, chatY)
            } else if (pre(type)) {
                cancel = true
                if (type == ElementType.HOTBAR) {
                    hotbarSkipped(partialTicks)
                }
            }
        } catch (t: Throwable) {
            fail(t)
        }
        return cancel
    }

    private fun hotbarSkipped(partialTicks: Float) {
        FDP_RENDER_2D?.invoke(Minecraft.getMinecraft().ingameGUI, partialTicks)
    }

    private fun takeObjective() {
        if (!Hooks.has("scoreboard") || !GuiIngameForge.renderObjective) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        val board = world.scoreboard
        var objective: ScoreObjective? = null
        val team = board.getPlayersTeam(player.name)
        if (team != null) {
            val color = team.chatFormat.colorIndex
            if (color >= 0) {
                objective = board.getObjectiveInDisplaySlot(TEAM_SLOT_BASE + color)
            }
        }
        if (objective == null) {
            objective = board.getObjectiveInDisplaySlot(SIDEBAR_SLOT)
        }
        if (objective != null) {
            sbObjective = objective
            objectiveTaken = true
            GuiIngameForge.renderObjective = false
        }
    }

    private fun forgeChat(chatX: Int, chatY: Int) {
        drawScoreboard(false)
        if (pre(ElementType.CHAT)) {
            mask("chat")
        } else {
            Bridge.events()?.onChatPosition(chatX, chatY)
        }
    }

    internal fun forgePost(type: ElementType, partialTicks: Float) {
        if (!forgeHud || !inOverlay) {
            return
        }
        try {
            if (type == ElementType.ALL) {
                (Minecraft.getMinecraft().mcProfiler as? FvProfiler)?.closeIfOpenOnTop("chat")
                end(partialTicks)
                if (Bridge.active()) {
                    PostChain.afterHudHook()
                }
            } else {
                postIfPending(type)
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    @JvmStatic
    fun elementPost(type: ElementType?, partialTicks: Float) {
        if (Bridge.active()) {
            Bridge.events()?.onRenderOverlayPost(type, partialTicks)
        }
    }

    internal fun sectionStart(name: String?) {
        if (!inOverlay) {
            return
        }
        if (forgeHud) {
            if ("overlayMessage" == name) {
                actionBarStart()
            } else if ("toolHighlight" == name && UiHooks.itemName(res)) {
                mask(name)
            }
            return
        }
        when (name) {
            "bossHealth" -> {
                flushCrosshair()
                mask(if (pre(ElementType.BOSSHEALTH)) name else null)
            }
            "armor" -> {
                flushCrosshair()
                pre(ElementType.HEALTH)
                mask(if (pre(ElementType.ARMOR)) name else null)
            }
            "health" -> mask(if (CANCELLED[ElementType.HEALTH.ordinal]) name else null)
            "food" -> mask(if (pre(ElementType.FOOD)) name else null)
            "mountHealth" -> mask(if (pre(ElementType.HEALTHMOUNT)) name else null)
            "air" -> mask(if (pre(ElementType.AIR)) name else null)
            "selectedItemName", "demo", "titleAndSubtitle" -> flushXp()
            "overlayMessage" -> {
                flushXp()
                actionBarStart()
            }
            "chat" -> {
                flushXp()
                chatStart()
            }
        }
    }

    internal fun sectionEnd(name: String?) {
        if (!inOverlay) {
            return
        }
        if (name == maskedBy) {
            mask(null)
        }
        if (forgeHud) {
            if ("overlayMessage" == name) {
                popActionBar()
            }
            return
        }
        when (name) {
            "bossHealth" -> postIfPending(ElementType.BOSSHEALTH)
            "armor" -> postIfPending(ElementType.ARMOR)
            "health" -> postIfPending(ElementType.HEALTH)
            "food" -> postIfPending(ElementType.FOOD)
            "mountHealth" -> postIfPending(ElementType.HEALTHMOUNT)
            "air" -> {
                postIfPending(ElementType.HEALTH)
                postIfPending(ElementType.AIR)
            }
            "overlayMessage" -> popActionBar()
            "chat" -> if (chatStarted) {
                chatStarted = false
                postIfPending(ElementType.CHAT)
            }
        }
    }

    private fun mask(section: String?) {
        if (section != null && maskedBy == null) {
            MASK.clear()
            GL11.glGetBoolean(GL11.GL_COLOR_WRITEMASK, MASK)
            for (i in SAVED_MASK.indices) {
                SAVED_MASK[i] = MASK.get(i).toInt() != 0
            }
            GlStateManager.colorMask(false, false, false, false)
            maskedBy = section
        } else if (section == null && maskedBy != null) {
            GlStateManager.colorMask(SAVED_MASK[0], SAVED_MASK[1], SAVED_MASK[2], SAVED_MASK[3])
            maskedBy = null
        }
    }

    internal fun crosshair(): Boolean {
        if (!inOverlay || crossFired) {
            return true
        }
        crossFired = true
        return !pre(ElementType.CROSSHAIRS)
    }

    private fun flushCrosshair() {
        crossFired = true
        postIfPending(ElementType.CROSSHAIRS)
    }

    private fun flushXp() {
        if (!inOverlay || xpDone) {
            return
        }
        xpDone = true
        val player = Minecraft.getMinecraft().thePlayer
        val t = if (player != null && player.isRidingHorse) ElementType.JUMPBAR else ElementType.EXPERIENCE
        pre(t)
        postIfPending(t)
    }

    private fun actionBarStart() {
        val r = res
        if (!Hooks.has("actionBar") || actionPushed || r == null) {
            return
        }
        val h = r.scaledHeight
        val dy = UiHooks.actionBarHeight(h) - h
        if (dy != 0) {
            GlStateManager.pushMatrix()
            GlStateManager.translate(0.0f, dy.toFloat(), 0.0f)
            actionPushed = true
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun hideScoreboard() {
        if (!Hooks.has("scoreboard") || SLOTS == null) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        val sb = world.scoreboard
        val slots = Swap.get(SLOTS, sb) as Array<ScoreObjective?>? ?: return
        var teamSlot = -1
        val team = sb.getPlayersTeam(player.name)
        if (team != null) {
            val idx = team.chatFormat.colorIndex
            if (idx >= 0 && TEAM_SLOT_BASE + idx < slots.size) {
                teamSlot = TEAM_SLOT_BASE + idx
            }
        }
        val obj = (if (teamSlot >= 0) slots[teamSlot] else null) ?: slots[SIDEBAR_SLOT] ?: return
        sbSlots = slots
        sbObjective = obj
        sbTeamSlot = teamSlot
        sbSaved1 = slots[SIDEBAR_SLOT]
        sbSavedTeam = if (teamSlot >= 0) slots[teamSlot] else null
        slots[SIDEBAR_SLOT] = null
        if (teamSlot >= 0) {
            slots[teamSlot] = null
        }
    }

    private fun restoreScoreboard() {
        val slots = sbSlots ?: return
        sbSlots = null
        if (slots[SIDEBAR_SLOT] == null) {
            slots[SIDEBAR_SLOT] = sbSaved1
        }
        if (sbTeamSlot >= 0 && slots[sbTeamSlot] == null) {
            slots[sbTeamSlot] = sbSavedTeam
        }
        sbSaved1 = null
        sbSavedTeam = null
        sbTeamSlot = -1
    }

    private fun drawScoreboard(underChatTranslate: Boolean) {
        restoreScoreboard()
        val obj = sbObjective
        sbObjective = null
        if (obj == null) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val lift = if (underChatTranslate) res?.let { -(it.scaledHeight - CHAT_LIFT) } else null
        if (lift != null) {
            GlStateManager.pushMatrix()
            GlStateManager.translate(0.0f, lift.toFloat(), 0.0f)
        }
        try {
            if (!UiHooks.scoreboard(obj, res) && RENDER_SCOREBOARD != null) {
                RENDER_SCOREBOARD.invoke(mc.ingameGUI, obj, res)
            }
        } catch (t: Throwable) {
            fail(t)
        } finally {
            if (lift != null) {
                GlStateManager.popMatrix()
            }
        }
    }

    private fun chatStart() {
        drawScoreboard(true)
        val c = pre(ElementType.CHAT)
        chatStarted = true
        if (c) {
            mask("chat")
            return
        }
        try {
            val r = res
            if (r != null) {
                Bridge.events()?.onChatPosition(0, r.scaledHeight - CHAT_LIFT)
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    internal fun tabPre(): Boolean = !forgeHud && inOverlay && pre(ElementType.PLAYER_LIST)

    internal fun tabPost() {
        if (!forgeHud && inOverlay) {
            postIfPending(ElementType.PLAYER_LIST)
        }
    }

    private fun fail(t: Throwable) {
        GlRecovery.afterFailure()
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a HUD hook threw; it is logged once and the HUD goes on", t)
        }
    }

    private fun xpBar(type: ElementType) {
        if (!inOverlay || xpDone) {
            return
        }
        xpDone = true
        pre(type)
    }

    class FvGuiChat : GuiChat() {
        internal fun afterInit() {
            val moved = UiHooks.chatInit(this, inputField, width, height)
            if (moved != null) {
                inputField = moved
            }
        }

        override fun initGui() {
            super.initGui()
            afterInit()
        }

        override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
            val swapped = UiHooks.chatInput(this, inputField, width, height, buttonList)
            if (swapped != null) {
                inputField = swapped
            }
            val color = UiHooks.chatInputBackground(this, inputField, Int.MIN_VALUE)
            if (color == Int.MIN_VALUE) {
                UiHooks.chatText(this, inputField, true)
                UiHooks.chatText(this, inputField, false)
                super.drawScreen(mouseX, mouseY, partialTicks)
                return
            }
            Gui.drawRect(2, height - 14, width - 2, height - 2, color)
            UiHooks.chatText(this, inputField, true)
            inputField.drawTextBox()
            UiHooks.chatText(this, inputField, false)
            val hover = mc.ingameGUI.chatGUI.getChatComponent(Mouse.getX(), Mouse.getY())
            if (hover != null && hover.chatStyle.chatHoverEvent != null) {
                handleComponentHover(hover, mouseX, mouseY)
            }
            for (i in 0 until buttonList.size) {
                buttonList[i].drawButton(mc, mouseX, mouseY)
            }
            for (j in 0 until labelList.size) {
                labelList[j].drawLabel(mc, mouseX, mouseY)
            }
        }

        override fun handleMouseInput() {
            if (Bridge.active() && Bridge.events()?.onScreenMouse(this) == true) {
                return
            }
            super.handleMouseInput()
        }

        override fun handleKeyboardInput() {
            if (Bridge.active() && Bridge.events()?.onScreenKey(this) == true) {
                return
            }
            super.handleKeyboardInput()
        }

        override fun sendChatMessage(message: String?, addToChat: Boolean) {
            if (!Host.forge() && Command.runTyped(message)) {
                if (addToChat) {
                    mc.ingameGUI.chatGUI.addToSentMessages(message)
                }
                return
            }
            super.sendChatMessage(message, addToChat)
        }
    }

    class FvGuiNewChat(mc: Minecraft?) : GuiNewChat(mc) {
        override fun drawChat(updateCounter: Int) {
            if (UiHooks.chatDraw(this, updateCounter)) {
                return
            }
            super.drawChat(updateCounter)
        }

        override fun getChatComponent(mouseX: Int, mouseY: Int): IChatComponent? =
            if (UiHooks.chatAnswersHits()) UiHooks.chatHit(this, mouseX, mouseY) else super.getChatComponent(mouseX, mouseY)

        override fun scroll(amount: Int) {
            UiHooks.chatScroll(amount)
            super.scroll(amount)
        }

        override fun resetScroll() {
            UiHooks.chatResetScroll()
            super.resetScroll()
        }

        override fun printChatMessageWithOptionalDeletion(component: IChatComponent?, id: Int) {
            val mc = Minecraft.getMinecraft()
            if (!mc.isCallingFromMinecraftThread) {
                mc.addScheduledTask(Runnable { printChatMessageWithOptionalDeletion(component, id) })
                return
            }
            if (id == 0 && !Host.forge()) {
                Install.onChat(component, 0.toByte())
            }
            UiHooks.chatSettingLine(true)
            try {
                super.printChatMessageWithOptionalDeletion(component, id)
            } finally {
                UiHooks.chatSettingLine(false)
            }
        }

        override fun refreshChat() {
            UiHooks.chatSettingLine(true)
            try {
                super.refreshChat()
            } finally {
                UiHooks.chatSettingLine(false)
            }
        }
    }

    class FvGuiPlayerTabOverlay(mc: Minecraft?, gui: GuiIngame?) : GuiPlayerTabOverlay(mc, gui) {
        override fun renderPlayerlist(width: Int, scoreboard: Scoreboard?, objective: ScoreObjective?) {
            if (tabPre()) {
                return
            }
            super.renderPlayerlist(width, scoreboard, objective)
            tabPost()
        }
    }

    class FvGuiIngame(mc: Minecraft?) : GuiIngame(mc) {
        override fun renderGameOverlay(partialTicks: Float) {
            val ours = Minecraft.getMinecraft().theWorld != null && begin(partialTicks)
            try {
                super.renderGameOverlay(partialTicks)
            } finally {
                if (ours) {
                    end(partialTicks)
                    if (Bridge.active()) {
                        PostChain.afterHudHook()
                    }
                }
            }
        }

        override fun renderTooltip(sr: ScaledResolution?, partialTicks: Float) {
            if (pre(ElementType.HOTBAR)) {
                return
            }
            super.renderTooltip(sr, partialTicks)
            postIfPending(ElementType.HOTBAR)
        }

        override fun showCrosshair(): Boolean = crosshair() && super.showCrosshair()

        override fun renderHorseJumpBar(sr: ScaledResolution?, x: Int) {
            xpBar(ElementType.JUMPBAR)
            if (CANCELLED[ElementType.JUMPBAR.ordinal] && inOverlay) {
                return
            }
            super.renderHorseJumpBar(sr, x)
            postIfPending(ElementType.JUMPBAR)
        }

        override fun renderExpBar(sr: ScaledResolution?, x: Int) {
            xpBar(ElementType.EXPERIENCE)
            if (CANCELLED[ElementType.EXPERIENCE.ordinal] && inOverlay) {
                return
            }
            super.renderExpBar(sr, x)
            postIfPending(ElementType.EXPERIENCE)
        }

        override fun renderSelectedItem(sr: ScaledResolution?) {
            flushXp()
            if (inOverlay && UiHooks.itemName(sr)) {
                return
            }
            super.renderSelectedItem(sr)
        }
    }
}
