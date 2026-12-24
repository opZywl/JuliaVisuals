/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.init.Blocks
import net.minecraft.init.Items
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ItemHudPreviewWidget(private val element: ItemHudElement) : RowWidget() {
    private val renderer = ItemHudRenderer()
    private val state = ItemHudState()
    private val look = HudLook()
    private val pills = Array(TESTS.size) { Pill() }
    private val start = ClientClock.nanos()
    private var lastFrame = 0L
    private var hurtUntil = 0L
    private var airTick = 0
    private var testsH = 20.0f

    init {
        element.lastPreview = this
        val items = arrayOf(
            ItemStack(Items.diamond_sword),
            ItemStack(Items.bow),
            ItemStack(Items.iron_pickaxe),
            ItemStack(Blocks.planks, 48),
            ItemStack(Items.golden_apple, 3),
            ItemStack(Items.ender_pearl, 16),
            ItemStack(Items.cooked_beef, 12),
            null,
            ItemStack(Items.water_bucket),
        )
        items[2]!!.itemDamage = 180
        System.arraycopy(items, 0, state.slots, 0, 9)
        state.survival = true
        state.health = 15.0f
        state.maxHealth = 20.0f
        state.food = 14
        state.saturation = 3.0f
        state.armor = 12
        state.air = 300
        state.level = 23
        state.xp = 0.55f
        state.xpShown = true
        state.mountMax = 22.0f
        state.mountHealth = 15.0f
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
        val sf = ScaledResolution(mc).scaleFactor.toFloat() * element.scale.getFloat()
        val fit = Math.min(1.0f, Math.min((bw - 10.0f) * menuPx / (200.0f * sf), (bh - 8.0f) * menuPx / (80.0f * sf)))
        val unitPx = sf * fit
        val u = unitPx / menuPx
        val now = ClientClock.nanos()
        val realDt = if (lastFrame == 0L) 0.0f else Math.min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        state.ticks = ((now - start) / 50_000_000L).toInt()
        state.partial = ((now - start) % 50_000_000L).toFloat() / 5.0E7f
        state.hurtTime = now < hurtUntil
        val screenW = bw / u
        val screenH = (bh - 4.0f) / u
        Ui.pushScissor(bx, by, bw, bh)
        GlStateManager.pushMatrix()
        GlStateManager.translate(bx, by + 2.0f, 0.0f)
        GlStateManager.scale(u, u, 1.0f)
        val savedOffset = Ui.offsetY
        Ui.px = unitPx
        Ui.offsetY = savedOffset * menuPx / unitPx + (by + 2.0f) * menuPx / unitPx
        try {
            val l = element.updateLook(look, unitPx, realDt)
            l.glass = false
            val st = element.style(l)
            val speed = element.speed()
            renderer.rightEdge = screenW.toInt() / 2 + 91.0f
            renderer.layout(state, st, screenW, realDt, speed)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            renderer.hotbar(state, st, l, screenW, screenH, realDt, speed, l.colors.accent)
            renderer.hearts(state, st, l.colors.accent, screenH, realDt, speed)
            renderer.armor(state, st, screenH, 1.0f)
            if (state.mounted) renderer.mount(state, st, screenH, 1.0f)
            else renderer.food(state, st, screenH, 1.0f)
            renderer.air(state, st, screenH, 1.0f)
            renderer.xp(state, st, l, l.colors.accent, screenW, screenH, realDt, speed)
        } finally {
            Ui.px = menuPx
            Ui.offsetY = savedOffset
            GlStateManager.popMatrix()
            Ui.popScissor()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.disableAlpha()
            GlStateManager.enableTexture2D()
            GlStateManager.disableLighting()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
        if (fit < 0.99f) {
            val label = Math.round(fit * 100.0f).toString() + "% of its size"
            val lw = Ui.width(label, 7.6f) + 12.0f
            Ui.roundRect(bx + 5.0f, by + 5.0f, lw, 13.0f, 6.5f, -1946157056)
            Ui.textMiddle(label, bx + 11.0f, by + 11.5f, 7.6f, -251658241, false)
        }
        drawTests(mx, my, dt, accent)
        val steps = Math.max(0, Math.min(300, state.ticks - airTick))
        airTick = state.ticks
        state.air = if (state.underwater) Math.max(0, state.air - 3 * steps) else Math.min(300, state.air + 12 * steps)
    }

    private fun drawTests(mx: Float, my: Float, dt: Float, accent: Int) {
        var tx = x
        var ty = y + BOX_H + 6.0f
        for (i in TESTS.indices) {
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, TESTS[i])
            val on = when (i) {
                3 -> state.poison || state.wither
                4 -> state.regen
                8 -> state.underwater
                9 -> state.mounted
                else -> false
            }
            pills[i].draw(TESTS[i], mx, my, dt, accent, on, true)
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
        val now = ClientClock.nanos()
        when (i) {
            0 -> {
                state.health = Math.max(1.0f, state.health - 5.0f)
                hurtUntil = now + 500_000_000L
            }
            1 -> {
                state.health = Math.min(state.maxHealth, state.health + 4.0f)
                hurtUntil = now + 500_000_000L
            }
            2 -> state.absorption = if (state.absorption > 0.0f) 0.0f else 4.0f
            3 -> {
                if (!state.poison && !state.wither) state.poison = true
                else if (state.poison) {
                    state.poison = false
                    state.wither = true
                } else state.wither = false
            }
            4 -> state.regen = !state.regen
            5 -> {
                val planks = state.slots[3] ?: return
                planks.stackSize = Math.min(64, planks.stackSize + 8)
                planks.animationsToGo = 5
            }
            6 -> state.selected = (state.selected + 1) % 9
            7 -> {
                ++state.level
                state.xp = 0.1f
            }
            8 -> state.underwater = !state.underwater
            9 -> state.mounted = !state.mounted
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in TESTS.indices) {
            if (pills[i].contains(mx, my)) return TEST_TOOLTIPS[i]
        }
        return null
    }

    companion object {
        private const val BOX_H = 120.0f
        private val TESTS = arrayOf("Damage", "Heal", "Absorption", "Poison", "Regen", "Pickup", "Switch", "Level Up", "Under Water", "Ride")
        private val TEST_TOOLTIPS = arrayOf(
            "Takes two and a half hearts: lost hearts shrink away, the bar leaves a trail",
            "Heals two hearts: they pop in",
            "Two gold absorption hearts (on and off)",
            "Poison, then wither, then neither",
            "Regeneration: the wave along the hearts",
            "Picks up eight planks: their slot pops",
            "The next slot: the highlight glides (from the last slot round to the first)",
            "One level more: the bar fills and sparkles",
            "Under water: air bubbles above the hunger",
            "Riding: the mount's hearts take the hunger's place",
        )
    }
}
