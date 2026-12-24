/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class NametagPreviewWidget(private val element: NametagElement) : RowWidget() {
    private val pills = Array(TESTS.size) { Pill() }
    private val mannequin = NametagMannequin()
    private var testsH = 20.0f

    init {
        element.lastPreview = this
    }

    override fun height(): Float = 126.0f + testsH + 2.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val bx = x
        val by = y
        val bw = w
        val bh = BOX_H
        Ui.gradientV(bx, by, bw, bh, 8.0f, -7490334, -10580922)
        val menuPx = Ui.px
        mannequin.layout(bx, by, bw, bh, menuPx)
        val u = mannequin.labelScale
        val unitPx = mannequin.labelPx
        val behind = mannequin.behind
        val me = NametagElement.myName()
        val names = arrayOf("\u00a7a" + me, "\u00a7c[RED] \u00a7fNetherNova", "\u00a76\u00a7lDAILY REWARDS")
        val who = arrayOf(NametagElement.Who.ME, NametagElement.Who.OTHER, NametagElement.Who.THING)
        Ui.pushScissor(bx, by, bw, bh)
        try {
            val groundY = mannequin.groundY
            if (behind) {
                Ui.roundRect(bx + 10.0f, by + 20.0f, bw - 20.0f, bh - 34.0f, 4.0f, -9539981)
                Ui.rect(bx + 10.0f, by + 20.0f + (bh - 34.0f) / 2.0f, bw - 20.0f, 1.0f, 0x40000000)
            }
            for (i in 0 until 3) {
                val cx = mannequin.center(i)
                val figureH = mannequin.figureHeight
                val figureW = mannequin.figureWidth
                if (!behind) {
                    val body = if (i == 2) 0x55FFFFFF else -869585094
                    Ui.roundRect(cx - figureW / 2.0f, groundY - figureH, figureW, figureH, figureW / 3.0f, body)
                    Ui.roundRect(cx - figureW * 0.45f, groundY - figureH - figureW * 0.85f, figureW * 0.9f, figureW * 0.9f, figureW * 0.2f, body)
                }
                val labelBottom = mannequin.labelBottom(i)
                val sneaking = mannequin.sneaking(i)
                drawLabel(names[i], who[i], cx, labelBottom, u, unitPx, menuPx, sneaking)
                if (mannequin.showsScore(i)) {
                    drawVanillaLabel("12 \u00a7c\u2764", cx, labelBottom + 11.0f * u, u, unitPx, menuPx, behind)
                }
            }
        } finally {
            Ui.popScissor()
        }
        val label = mannequin.distanceLabel()
        if (label != null) {
            val lw = Ui.width(label, 7.6f) + 12.0f
            Ui.roundRect(bx + 5.0f, by + 5.0f, lw, 13.0f, 6.5f, -1946157056)
            Ui.textMiddle(label, bx + 11.0f, by + 11.5f, 7.6f, -251658241, false)
        }
        var tx = x
        val testsStart = y + BOX_H + 6.0f
        var ty = testsStart
        for (i in TESTS.indices) {
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, TESTS[i])
            pills[i].draw(TESTS[i], mx, my, dt, accent, mannequin.active(i), true)
            tx += tw + 5.0f
        }
        testsH = ty - testsStart + 20.0f
    }

    private fun drawLabel(str: String, who: NametagElement.Who, cx: Float, bottom: Float, u: Float, unitPx: Float, menuPx: Float, sneaking: Boolean) {
        val themed = who != NametagElement.Who.THING || element.holograms.get() == ScoreboardElement.Kind.THEMED
        if (!themed) {
            drawVanillaLabel(str, cx, bottom, u, unitPx, menuPx, mannequin.behind)
            return
        }
        val size = element.size.getFloat() / 100.0f
        GlStateManager.pushMatrix()
        GlStateManager.translate(cx, bottom, 0.0f)
        GlStateManager.scale(u * size, u * size, 1.0f)
        GlStateManager.translate(0.0f, -8.0f, 0.0f)
        Ui.px = unitPx * size
        try {
            element.renderer.drawFlat(str, who, sneaking, mannequin.behind)
        } finally {
            Ui.px = menuPx
            GlStateManager.popMatrix()
            restoreMenuState()
        }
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

    fun test(i: Int) = mannequin.toggle(i)

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in TESTS.indices) {
            if (!pills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "The names seen through a wall: the background and a faint name, as vanilla shows them"
                1 -> "The red player sneaks: a faint name at the head, never seen through walls"
                2 -> "Near, middle and far: the text is drawn for its size on the screen"
                else -> "Vanilla's score line under a name (it stays vanilla's)"
            }
        }
        return null
    }

    private companion object {
        const val BOX_H = 120.0f
        val TESTS = arrayOf("Behind Wall", "Sneak", "Distance", "Score")

        fun drawVanillaLabel(str: String, cx: Float, bottom: Float, u: Float, unitPx: Float, menuPx: Float, behind: Boolean) {
            val fr = Minecraft.getMinecraft().fontRendererObj
            GlStateManager.pushMatrix()
            GlStateManager.translate(cx, bottom, 0.0f)
            GlStateManager.scale(u, u, 1.0f)
            GlStateManager.translate(0.0f, -8.0f, 0.0f)
            Ui.px = unitPx
            try {
                val j = fr.getStringWidth(str) / 2
                Ui.rect((-j - 1).toFloat(), -1.0f, (2 * j + 2).toFloat(), 9.0f, 0x40000000)
                fr.drawString(str, -fr.getStringWidth(str) / 2, 0, if (behind) 0x20FFFFFF else -1)
            } finally {
                Ui.px = menuPx
                GlStateManager.popMatrix()
                restoreMenuState()
            }
        }

        fun restoreMenuState() {
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.disableAlpha()
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }
}
