/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.chat

import java.util.Random
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ChatLine
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.event.ClickEvent
import net.minecraft.event.HoverEvent
import net.minecraft.util.ChatComponentText
import net.minecraft.util.ChatStyle
import net.minecraft.util.EnumChatFormatting
import net.minecraft.util.IChatComponent
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ChatPreviewWidget(private val element: ChatElement) : RowWidget() {
    private val renderer = ChatRenderer()
    private val look = HudLook()
    private val pills: Array<Pill>
    private val lines = ArrayList<ChatLine>()
    private val random = Random(5L)
    private val frame = ChatRenderer.Frame()
    private val start = ClientClock.nanos()
    private var open = true
    private var said = 0
    private var loading = 20
    private var testsH = 20.0f
    private var lastFrame = 0L

    init {
        pills = Array(TESTS.size) { Pill() }
        element.lastPreview = this
        add(welcome(), 0)
        add(text("<§aMossyMoth§r> anyone up for a duel?"), 0)
        add(text("§6+25 coins §7(win bonus)"), 0)
        add(text("<§bAuroraSky§r> gg! that was close"), 0)
        add(event(), 0)
        add(text("<§eLanternLynx§r> has anyone found the hidden room behind the waterfall on the jungle map yet? I keep falling into the river"), 0)
        add(text("<§cNetherNova§r> ${myName()} nice shot!"), 0)
    }

    private fun ticks(): Int = ((ClientClock.nanos() - start) / 50000000L).toInt()

    private fun add(component: IChatComponent, id: Int) {
        if (id != 0) {
            for (i in lines.indices) {
                if (lines[i].getChatLineID() != id) continue
                lines.removeAt(i)
                break
            }
        }
        lines.add(0, ChatLine(ticks(), component, id))
        while (lines.size > 100) lines.removeAt(lines.lastIndex)
    }

    override fun height(): Float = BOX_H + 6.0f + testsH + 2.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val bx = x
        val by = y
        val bw = w
        val bh = BOX_H
        Ui.gradientV(bx, by, bw, bh, 8.0f, -8411430, -10843586)
        val menuPx = Ui.px
        val mc = Minecraft.getMinecraft()
        val sf = ScaledResolution(mc).scaleFactor.toFloat()
        val size = element.scale.getFloat()
        val scale = Math.max(0.05f, mc.gameSettings.chatScale) * size
        val res = ScaledResolution(mc)
        val chatW = Math.max(20.0f, Math.min(element.width.getFloat() * size, res.scaledWidth - 4.0f))
        val wantW = chatW + 10.0f
        val wantH = 100.0f * scale + 30.0f
        val fit = Math.min(1.0f, Math.min((bw - 8.0f) * menuPx / (wantW * sf), (bh - 6.0f) * menuPx / (wantH * sf)))
        val unitPx = sf * fit
        val u = unitPx / menuPx
        val inputH = 16.0f
        val now = ClientClock.nanos()
        val realDt = if (lastFrame == 0L) 0.0f else Math.min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        frame.scale = scale
        frame.left = 2.0f
        frame.bottom = 0.0f
        frame.chatWidth = chatW
        frame.heightOpen = Math.min(element.heightOpen.getFloat(), (bh / u - inputH - 14.0f) / scale)
        frame.heightClosed = Math.min(element.heightClosed.getFloat(), frame.heightOpen)
        frame.open = open
        frame.ticks = (ClientClock.nanos() - start).toFloat() / 5.0E7f
        frame.opacity = mc.gameSettings.chatOpacity * 0.9f + 0.1f
        frame.colors = mc.gameSettings.chatColours
        val inBox = element.rowInBox()
        frame.rowFull = if (inBox) 13.0f / scale else 0.0f
        frame.rowIn = if (inBox) renderer.openAmount() else 0.0f
        frame.row = frame.rowFull * Easing.outCubic(frame.rowIn)
        Ui.pushScissor(bx, by, bw, bh)
        val chatBottom = by + bh - inputH * u - 4.0f * u
        GlStateManager.pushMatrix()
        GlStateManager.translate(bx, chatBottom, 0.0f)
        GlStateManager.scale(u * scale, u * scale, 1.0f)
        val savedOffset = Ui.offsetY
        Ui.px = unitPx * scale
        Ui.offsetY = savedOffset * menuPx / Ui.px + chatBottom * menuPx / Ui.px
        try {
            val style = element.style()
            val currentLook = element.updateLook(look, Ui.px, realDt)
            currentLook.glass = false
            renderer.sync(lines, style, ticks(), System.currentTimeMillis(), ClientClock.millis())
            renderer.draw(style, frame, currentLook, realDt, element.speed(), currentLook.colors.accent, false)
        } finally {
            Ui.px = menuPx
            Ui.offsetY = savedOffset
            GlStateManager.popMatrix()
            restoreMenuState()
        }
        val openAmount = renderer.openAmount()
        if (openAmount > 0.01f) {
            val fy: Float
            val fx: Float
            GlStateManager.pushMatrix()
            val e = Easing.outCubic(openAmount)
            if (inBox) {
                GlStateManager.translate(bx, chatBottom, 0.0f)
                fx = frame.left + 4.0f
                fy = ChatRenderer.rowTop() * scale + 3.0f + (1.0f - e) * 5.0f
            } else {
                GlStateManager.translate(bx, by + bh - inputH * u - 1.0f * u, 0.0f)
                fx = 4.0f
                fy = 4.0f + (1.0f - e) * 5.0f
            }
            GlStateManager.scale(u, u, 1.0f)
            Ui.px = unitPx
            try {
                val currentLook = element.updateLook(look, unitPx, 0.0f)
                currentLook.glass = false
                if (!inBox) {
                    Ui.rect(2.0f, fy - 2.0f, bw / u - 4.0f, 12.0f, ColorUtil.mulAlpha(Int.MIN_VALUE, e))
                }
                val typed = "gg everyone"
                val alpha = Math.max(4, Math.round(255.0f * e))
                val typedColor = (alpha shl 24) or 0xE0E0E0
                mc.fontRendererObj.drawStringWithShadow(typed, fx, fy, typedColor)
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                val cx = fx + mc.fontRendererObj.getStringWidth(typed)
                val t = (now - start).toFloat() / 1.0E9f
                val blink = Easing.smoothstep(0.2f, 0.8f, 0.5f + 0.5f * Math.cos(t.toDouble() * Math.PI * 2.0 / 1.06f.toDouble()).toFloat())
                if (inBox) {
                    val cw = Math.max(1.0f, Math.round(unitPx * 0.5f).toFloat()) / unitPx
                    Ui.roundRect(cx, fy - 1.0f, cw, 10.0f, cw / 2.0f, ColorUtil.mulAlpha(currentLook.colors.accent or OPAQUE, blink * e))
                } else if (blink > 0.5f) {
                    mc.fontRendererObj.drawStringWithShadow("_", cx, fy, typedColor)
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                }
            } finally {
                Ui.px = menuPx
                GlStateManager.popMatrix()
                restoreMenuState()
            }
        }
        Ui.popScissor()
        if (fit < 0.99f) {
            val label = "${Math.round(fit * 100.0f)}% of its size"
            val lw = Ui.width(label, 7.6f) + 12.0f
            Ui.roundRect(bx + bw - lw - 5.0f, by + 5.0f, lw, 13.0f, 6.5f, -1946157056)
            Ui.textMiddle(label, bx + bw - lw + 1.0f, by + 11.5f, 7.6f, -251658241, false)
        }
        var tx = x
        var ty = y + BOX_H + 6.0f
        for (i in TESTS.indices) {
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, TESTS[i])
            pills[i].draw(TESTS[i], mx, my, dt, accent, i == 0 && open, true)
            tx += tw + 5.0f
        }
        testsH = ty - (y + BOX_H + 6.0f) + 20.0f
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        for (i in TESTS.indices) {
            if (!pills[i].contains(mx, my)) continue
            test(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return true
    }

    fun test(i: Int) {
        when (i) {
            0 -> {
                open = !open
                if (!open) renderer.scrollToBottom()
            }
            1 -> add(text(CHATTER[said++ % CHATTER.size]), 0)
            2 -> {
                for (k in 0 until 12) {
                    add(text("§7[§bServer§7] §fLoading chunk ${k + 1} of 12…"), 0)
                }
            }
            3 -> {
                loading = Math.min(100, loading + 20 + random.nextInt(10))
                val progress = if (loading >= 100) "§aDone!" else "§e$loading%"
                add(text("§7Loading map… $progress"), 4242)
                if (loading >= 100) loading = 0
            }
            4 -> add(text("§cYou can't place blocks here."), 0)
            5 -> {
                if (!open) open = true
                renderer.scrollBy(3)
            }
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in TESTS.indices) {
            if (pills[i].contains(mx, my)) {
                return when (i) {
                    0 -> "Opens or closes the chat (closed, old messages fade on vanilla's timing)"
                    1 -> "Someone says something: it slides in, the rest moves up"
                    2 -> "Twelve messages at once: shown at once, so nothing lags behind"
                    3 -> "A message updated in place: it crossfades"
                    4 -> "The same message again (stacked as ×2, ×3… with Stack Repeats on)"
                    else -> "Scrolls up three lines (then new messages show the pill, with New Messages Pill on)"
                }
            }
        }
        return null
    }

    private companion object {
        const val BOX_H = 180.0f
        const val OPAQUE = -0x1000000
        val TESTS = arrayOf("Open / Close", "New message", "Burst", "Replace", "Repeat", "Scroll up")
        val CHATTER = arrayOf(
            "<§aMossyMoth§r> anyone up for a duel?",
            "<§bAuroraSky§r> gg! that was close",
            "§6+25 coins §7(win bonus)",
            "<§eLanternLynx§r> has anyone found the hidden room behind the waterfall on the jungle map yet? I keep falling into the river",
            "<§dQuartzQuill§r> brb, getting snacks",
            "§a✔ §7Your party is ready.",
            "<§9TidalTern§r> who placed all these torches",
            "<§cEmberElk§r> the bridge is done ⚔"
        )

        fun myName(): String {
            val mc = Minecraft.getMinecraft()
            return if (mc.thePlayer != null) mc.thePlayer.name else mc.session.username
        }

        fun text(s: String): IChatComponent = ChatComponentText(s)

        fun welcome(): IChatComponent {
            val c = ChatComponentText("§7[§bServer§7] §fWelcome back! Type ")
            val cmd = ChatComponentText("/help")
            cmd.setChatStyle(
                ChatStyle().setColor(EnumChatFormatting.YELLOW)
                    .setChatClickEvent(ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/help"))
                    .setChatHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, ChatComponentText("Click to type /help")))
            )
            c.appendSibling(cmd)
            c.appendSibling(ChatComponentText("§f for commands."))
            return c
        }

        fun event(): IChatComponent {
            val c = ChatComponentText("§d§lEVENT §r§fDouble coins this weekend: ")
            val link = ChatComponentText("details")
            link.setChatStyle(
                ChatStyle().setColor(EnumChatFormatting.AQUA).setUnderlined(true)
                    .setChatClickEvent(ClickEvent(ClickEvent.Action.OPEN_URL, "https://example.com/event"))
                    .setChatHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, ChatComponentText("example.com/event")))
            )
            c.appendSibling(link)
            return c
        }

        fun restoreMenuState() {
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.disableAlpha()
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }
}
