/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.entity.RenderItem
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.item.ItemStack
import net.minecraft.util.MathHelper
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.module.watermark.Spring
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import java.util.Random

internal class ItemHudRenderer {
    private val base = Spring()
    private val heartsX = Spring()
    private val heartsH = Spring()
    private val armorX = Spring()
    private val armorH = Spring()
    private val foodH = Spring()
    private val airH = Spring()
    private var heartsA = 1.0f
    private var armorA = 1.0f
    private var foodA = 1.0f
    private var airA = 1.0f
    private var xpA = 1.0f
    @JvmField var leftAfterHearts = 0
    @JvmField var leftAfterArmor = 0
    @JvmField var rightAfterFood = 0
    @JvmField var rightAfterAir = 0
    @JvmField var centeredArmor = false
    private val selection = Spring()
    private var lastSelected = -1
    private val pop = FloatArray(9) { 1.0f }
    private val lastCount = IntArray(9)
    private val lastAnim = IntArray(9)
    @JvmField var selectedAt = 0.0f
    private val heartPop = FloatArray(64)
    private val heartGhost = FloatArray(64)
    private val heartFill = IntArray(64)
    private val ghostFill = IntArray(64)
    private val rand = Random()
    private var playerHealth = 0
    private var lastPlayerHealth = 0
    private var lastSystemTime = 0L
    private var healthUpdateCounter = 0L
    private var ghostHealth = -1.0f
    private var ghostHold = 0.0f
    private var xpShown = -1.0f
    private var lastLevel = -1
    private val sparkX = FloatArray(16)
    private val sparkT = FloatArray(16)
    @JvmField var topOfHud = 0.0f
    private val liftOf = FloatArray(9)
    @JvmField var itemTop = 0.0f
    @JvmField var rightEdge = 0.0f

    fun layout(s: ItemHudState, st: Style, w: Float, dt: Float, speed: Float) {
        val instant = speed <= 0.0f
        val omega = 24.0f * Math.max(0.3f, speed)
        val heartsOn = s.survival && !st.hideHearts
        val armorOn = s.survival && !st.hideArmor
        val foodOn = s.survival && (s.mounted || !st.hideFood)
        val airOn = s.survival && s.underwater && !st.hideAir
        val bars = st.icons == 2
        val b = if (st.hideXp && !s.horse) 32.0f else 39.0f
        val hearts = if (!heartsOn) 0.0f else if (bars) 10.0f else heartsHeight(s).toFloat()
        val food = if (!foodOn) 0.0f else if (s.mounted && !bars) mountRows(s) * 10.0f else 10.0f
        val armorRow = if (armorOn) 10.0f else 0.0f
        val mid = (w.toInt() / 2).toFloat()
        val hx: Float
        val ax: Float
        val aH: Float
        val fH: Float
        val rH: Float
        if (!st.centered) {
            hx = mid - 91.0f
            ax = hx
            aH = b + hearts
            fH = b
            rH = b + food
            centeredArmor = false
        } else {
            hx = mid - 40.0f
            val top = b + hearts
            if (!foodOn) {
                ax = hx
                centeredArmor = true
                aH = top
                fH = top + armorRow
                rH = top + armorRow
            } else {
                ax = mid - 91.0f
                centeredArmor = false
                aH = top
                fH = top
                rH = top + food
            }
        }
        step(base, b, omega, dt, instant)
        step(heartsX, hx, omega, dt, instant)
        step(heartsH, hearts, omega, dt, instant)
        step(armorX, ax, omega, dt, instant)
        step(armorH, aH, omega, dt, instant)
        step(foodH, fH, omega, dt, instant)
        step(airH, rH, omega, dt, instant)
        val fade = if (instant) 1000.0f else 12.0f * speed
        heartsA = Easing.approach(heartsA, if (heartsOn) 1.0f else 0.0f, fade, dt)
        armorA = Easing.approach(armorA, if (armorOn) 1.0f else 0.0f, fade, dt)
        foodA = Easing.approach(foodA, if (foodOn) 1.0f else 0.0f, fade, dt)
        airA = Easing.approach(airA, if (airOn) 1.0f else 0.0f, fade, dt)
        xpA = Easing.approach(xpA, if (st.hideXp) 0.0f else 1.0f, fade, dt)
        leftAfterHearts = Math.round(base.value + heartsH.value)
        leftAfterArmor = Math.round(armorH.value) + if (armorOn) 10 else 0
        rightAfterFood = Math.round(foodH.value) + Math.round(food)
        rightAfterAir = Math.round(airH.value) + if (airOn) 10 else 0
        topOfHud = Math.max(leftAfterArmor, rightAfterAir).toFloat()
    }

    fun leftAtHearts(): Int = Math.round(base.value)

    fun baseValue(): Float = base.value

    fun armorTop(): Int = Math.round(armorH.value)

    fun foodTop(): Int = Math.round(foodH.value)

    fun airTop(): Int = Math.round(airH.value)

    fun hotbar(s: ItemHudState, st: Style, look: HudLook, w: Float, h: Float, dt: Float, speed: Float, accent: Int) {
        val x = (w.toInt() / 2).toFloat() - 91.0f
        val y = h - 22.0f
        itemTop = h - 19.0f
        if (lastSelected < 0 || st.instant || speed <= 0.0f) {
            selection.snap(s.selected.toFloat())
        } else {
            val target = s.selected + 9.0f * Math.round((selection.value - s.selected) / 9.0f)
            selection.update(target, 55.0f * Math.max(0.5f, speed), dt)
            if (selection.isSettled(target)) selection.snap(s.selected.toFloat())
        }
        lastSelected = s.selected
        val sel = (selection.value % 9.0f + 9.0f) % 9.0f
        selectedAt = sel
        val r = Math.min(look.radius, 6.0f)
        if (st.themed) {
            HudPanel.background(x, y, 182.0f, 22.0f, r, look, st.bgOpacity)
            val text = look.colors.text or OPAQUE
            if (st.dividers) dividers(x, y, ColorUtil.mulAlpha(text, 0.1f))
            selectionBox(x, y, sel, accent, st)
            if (sel > 8.0f) selectionBox(x, y, sel - 9.0f, accent, st)
            HudPanel.foreground(x, y, 182.0f, 22.0f, r, look, st.bgOpacity)
        } else {
            Minecraft.getMinecraft().textureManager.bindTexture(WIDGETS)
            guiBlend()
            white()
            texture(x, y, 0, 0, 182, 22, -90.0f)
            if (sel > 8.0f) {
                white(9.0f - sel)
                texture(x - 1.0f + 160.0f, y - 1.0f, 0, 22, 24, 22, -90.0f)
                white(sel - 8.0f)
                texture(x - 1.0f, y - 1.0f, 0, 22, 24, 22, -90.0f)
                white()
            } else {
                texture(x - 1.0f + sel * 20.0f, y - 1.0f, 0, 22, 24, 22, -90.0f)
            }
        }
        items(s, st, x, dt, speed)
    }

    private fun selectionBox(x: Float, y: Float, sel: Float, accent: Int, st: Style) {
        val bx = x + 1.0f + 20.0f * sel
        val by = y + 1.0f
        if (bx < x - 10.0f || bx > x + 182.0f) return
        val vis = Easing.clamp01(1.0f - Math.max(x - bx, bx + 20.0f - (x + 182.0f)) / 20.0f)
        val a = accent or OPAQUE
        if (st.selectionGlow) Ui.glow(bx + 10.0f, by + 10.0f, 30.0f, ColorUtil.mulAlpha(a, 0.35f * vis))
        Ui.roundRect(bx, by, 20.0f, 20.0f, 4.0f, ColorUtil.mulAlpha(a, 0.22f * vis))
        Ui.outline(
            bx, by, 20.0f, 20.0f, 4.0f, Math.max(1.0f, Math.round(Ui.px * 0.5f).toFloat()) / Ui.px,
            ColorUtil.mulAlpha(a, 0.85f * vis)
        )
    }

    private fun items(s: ItemHudState, st: Style, x: Float, dt: Float, speed: Float) {
        val mc = Minecraft.getMinecraft()
        val ri = mc.renderItem
        GlStateManager.enableRescaleNormal()
        guiBlend()
        RenderHelper.enableGUIStandardItemLighting()
        val sel = selectedAt
        for (i in 0 until 9) {
            val stack = s.slots[i]
            val count = stack?.stackSize ?: 0
            val anim = stack?.animationsToGo ?: 0
            if (stack != null && (anim > lastAnim[i] || count > lastCount[i] && lastCount[i] > 0)) pop[i] = 0.0f
            lastCount[i] = count
            lastAnim[i] = anim
            pop[i] = if (speed <= 0.0f) 1.0f else Math.min(1.0f, pop[i] + dt * speed / 0.28f)
            if (stack == null) continue
            val itemX = x + 3.0f + 20.0f * i
            var d = Math.abs(sel - i)
            d = Math.min(d, 9.0f - d)
            val near = if (st.lift) Math.max(0.0f, 1.0f - d) else 0.0f
            val popNow = if (pop[i] >= 1.0f) 0.0f else Math.sin(Math.PI * pop[i]).toFloat() * 0.18f
            val scale = 1.0f + 0.1f * near + popNow
            val lift = near
            val baseY = Math.round(itemTop)
            val moved = scale != 1.0f || lift != 0.0f
            if (moved) {
                GlStateManager.pushMatrix()
                GlStateManager.translate(itemX + 8.0f, baseY + 8.0f - lift, 0.0f)
                GlStateManager.scale(scale, scale, 1.0f)
                GlStateManager.translate(-(itemX + 8.0f), -(baseY + 8.0f), 0.0f)
            }
            ri.renderItemAndEffectIntoGUI(stack, Math.round(itemX), baseY)
            if (moved) GlStateManager.popMatrix()
            liftOf[i] = lift
        }
        RenderHelper.disableStandardItemLighting()
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        GlStateManager.disableRescaleNormal()
        guiBlend()
        val batch = st.modFontCounts
        if (batch) HudFont.beginBatch()
        for (i in 0 until 9) {
            val stack = s.slots[i] ?: continue
            overlay(st, ri, mc.fontRendererObj, stack, Math.round(x + 3.0f + 20.0f * i).toFloat(), Math.round(itemTop) - liftOf[i])
        }
        if (batch) HudFont.endBatch()
        GlStateManager.enableDepth()
        GlStateManager.disableBlend()
    }

    private fun overlay(st: Style, ri: RenderItem, fr: FontRenderer, stack: ItemStack, x: Float, y: Float) {
        if (!st.modFontCounts && !st.roundedDurability) {
            ri.renderItemOverlays(fr, stack, x.toInt(), y.toInt())
            return
        }
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        if (st.roundedDurability && stack.isItemDamaged) {
            val used = stack.itemDamage.toDouble() / stack.maxDamage
            val left = Math.max(0.0, Math.min(1.0, 1.0 - used)).toFloat()
            Ui.roundRect(x + 2.0f, y + 13.0f, 13.0f, 2.0f, 1.0f, -871362544)
            val c = ColorUtil.hsv(left * 0.33f, 0.85f, 1.0f) or OPAQUE
            Ui.roundRect(x + 2.0f, y + 13.0f, Math.max(1.2f, 13.0f * left), 2.0f, 1.0f, c)
        } else if (!st.roundedDurability && stack.isItemDamaged) {
            ri.renderItemOverlayIntoGUI(fr, stack, x.toInt(), y.toInt(), "")
            GlStateManager.disableLighting()
            GlStateManager.disableDepth()
        }
        if (stack.stackSize != 1) {
            val n = if (stack.stackSize < 1) "\u00a7c${stack.stackSize}" else stack.stackSize.toString()
            if (st.modFontCounts) {
                val tw = HudFont.width(n)
                HudFont.draw(n, x + 17.0f - tw, y + 9.0f, -1, true)
            } else {
                fr.drawStringWithShadow(n, x + 19.0f - 2.0f - fr.getStringWidth(n), y + 6.0f + 3.0f, 0xFFFFFF)
                white()
                GlStateManager.enableBlend()
            }
        }
    }

    private fun flash(s: ItemHudState, health: Int): Boolean {
        val highlight = healthUpdateCounter > s.ticks && (healthUpdateCounter - s.ticks) / 3L % 2L == 1L
        val now = ClientClock.millis()
        if (health < playerHealth && s.hurtTime) {
            lastSystemTime = now
            healthUpdateCounter = (s.ticks + 20).toLong()
        } else if (health > playerHealth && s.hurtTime) {
            lastSystemTime = now
            healthUpdateCounter = (s.ticks + 10).toLong()
        }
        if (now - lastSystemTime > 1000L) {
            playerHealth = health
            lastPlayerHealth = health
            lastSystemTime = now
        }
        playerHealth = health
        return highlight
    }

    fun hearts(s: ItemHudState, st: Style, accent: Int, h: Float, dt: Float, speed: Float) {
        if (heartsA <= 0.01f) return
        val health = MathHelper.ceiling_float_int(s.health)
        val highlight = flash(s, health)
        val healthLast = lastPlayerHealth
        val top = h - base.value
        val left = heartsX.value
        val alpha = Easing.outCubic(heartsA)
        if (st.icons == 2) {
            healthBar(s, st, health, left, top, alpha, highlight, dt, speed)
            return
        }
        val max = s.maxHealth
        val absorb = s.absorption
        val slots = MathHelper.ceiling_float_int((max + absorb) / 2.0f)
        val rows = MathHelper.ceiling_float_int((max + absorb) / 2.0f / 10.0f)
        val rowH = Math.max(10 - (rows - 2), 3)
        rand.setSeed(s.ticks * 312871L)
        val regenAt = if (s.regen) s.ticks % 25 + s.partial else -10.0f
        var absorbRemaining = absorb
        val themed = themed(st)
        val status = heartStatus(s)
        val wr = begin(themed)
        for (i in slots - 1 downTo 0) {
            val row = MathHelper.ceiling_float_int((i + 1) / 10.0f) - 1
            val x = left + i % 10 * 8
            var y = top - row * rowH
            if (health <= 4 && st.shake) y += rand.nextInt(2)
            val d = Math.abs(i - regenAt)
            if (d < 1.0f) y -= 2.0f * (1.0f - d)
            val gold = absorbRemaining > 0.0f
            val fill = if (gold) {
                val colorFill = if (absorbRemaining == absorb && absorb % 2.0f == 1.0f) 1 else 2
                absorbRemaining -= 2.0f
                colorFill
            } else fillOf(i * 2 + 1, health)
            stepHeart(i, fill, dt, speed)
            if (wr != null) {
                themedHeart(wr, st, s.hardcore, i, x, y, alpha, highlight, healthLast, fill, gold, status)
            } else {
                vanillaHeart(s, highlight, healthLast, i, fill, gold, x, y, alpha)
            }
        }
        end(themed)
    }

    private fun stepHeart(i: Int, fill: Int, dt: Float, speed: Float) {
        if (i >= heartFill.size) return
        if (fill < heartFill[i] && speed > 0.0f) {
            ghostFill[i] = heartFill[i]
            heartGhost[i] = 0.0f
        } else if (fill > heartFill[i] && speed > 0.0f) {
            heartPop[i] = 0.0f
        }
        heartFill[i] = fill
        heartGhost[i] = Math.min(1.0f, heartGhost[i] + dt * speed / 0.3f)
        heartPop[i] = Math.min(1.0f, heartPop[i] + dt * speed / 0.28f)
    }

    private fun themedHeart(
        wr: WorldRenderer, st: Style, hardcore: Boolean, i: Int, x: Float, y: Float, alpha: Float,
        highlight: Boolean, healthLast: Int, fill: Int, gold: Boolean, status: Int
    ) {
        val shape = st.heartShape
        val fillColor = if (status != 0) status else st.heartRow[i % 10]
        slot(wr, st, shape, x, y, 9.0f, alpha, highlight)
        if (hardcore) {
            HudIcons.quad(wr, shape, HudIcons.Layer.RIM, x - 0.6f, y - 0.6f, 10.2f, 0.0f, 1.0f, ColorUtil.mulAlpha(-1, alpha * 0.6f))
        }
        if (highlight && i * 2 + 1 <= healthLast && fill < 2) {
            val to = if (i * 2 + 1 < healthLast) 1.0f else 0.5f
            HudIcons.quad(wr, shape, HudIcons.Layer.FILL, x, y, 9.0f, 0.0f, to, ColorUtil.mulAlpha(-1, alpha * 0.75f))
        }
        if (i < heartGhost.size && heartGhost[i] < 1.0f && ghostFill[i] > fill) {
            val g = heartGhost[i]
            val sz = 9.0f * (1.0f - 0.35f * g)
            val to = if (ghostFill[i] == 2) 1.0f else 0.5f
            filled(wr, st, shape, x + (9.0f - sz) / 2.0f, y + (9.0f - sz) / 2.0f, sz, 0.0f, to, fillColor, alpha * (1.0f - g))
        }
        if (fill <= 0) return
        val pp = if (i < heartPop.size && heartPop[i] < 1.0f) 1.0f + 0.35f * (1.0f - Easing.outBack(heartPop[i], 2.0f)) else 1.0f
        val sz = 9.0f * pp
        filled(
            wr, st, shape, x + (9.0f - sz) / 2.0f, y + (9.0f - sz) / 2.0f, sz, 0.0f,
            if (fill == 2) 1.0f else 0.5f, if (gold) ABSORPTION else fillColor, alpha
        )
    }

    private fun vanillaHeart(s: ItemHudState, highlight: Boolean, healthLast: Int, i: Int, fill: Int, gold: Boolean, x: Float, y: Float, alpha: Float) {
        val topV = 9 * if (s.hardcore) 5 else 0
        val margin = 16 + if (s.poison) 36 else if (s.wither) 72 else 0
        white(alpha)
        texture(x, y, if (highlight) 25 else 16, topV, 9, 9, -90.0f)
        if (highlight) {
            if (i * 2 + 1 < healthLast) {
                texture(x, y, margin + 54, topV, 9, 9, -90.0f)
            } else if (i * 2 + 1 == healthLast) {
                texture(x, y, margin + 63, topV, 9, 9, -90.0f)
            }
        }
        when {
            gold -> texture(x, y, if (fill == 1) margin + 153 else margin + 144, topV, 9, 9, -90.0f)
            fill == 2 -> texture(x, y, margin + 36, topV, 9, 9, -90.0f)
            fill == 1 -> texture(x, y, margin + 45, topV, 9, 9, -90.0f)
        }
    }

    private fun healthBar(s: ItemHudState, st: Style, health: Int, left: Float, top: Float, alpha: Float, highlight: Boolean, dt: Float, speed: Float) {
        val cap = Math.max(1.0f, s.maxHealth + s.absorption)
        val w = 81.0f
        val bh = 7.0f
        val y = top + 1.0f
        if (ghostHealth < 0.0f || ghostHealth < s.health) {
            ghostHealth = s.health
            ghostHold = 0.0f
        } else if (ghostHealth > s.health) {
            ghostHold += dt
            if (ghostHold > 0.4f || !st.damageTrail || speed <= 0.0f) {
                ghostHealth = Math.max(s.health, ghostHealth - dt * Math.max(4.0f, (ghostHealth - s.health) * 3.0f) * Math.max(0.5f, speed))
            }
        }
        val status = heartStatus(s)
        Ui.roundRect(left, y, w, bh, bh / 2.0f, ColorUtil.mulAlpha(st.slot, alpha))
        if (st.damageTrail && ghostHealth > s.health) {
            Ui.roundRect(left, y, w * ghostHealth / cap, bh, bh / 2.0f, ColorUtil.mulAlpha(-855638017, alpha * 0.55f))
        }
        val hw = w * Math.max(0.0f, s.health) / cap
        if (hw > 0.5f) {
            val c0 = if (status != 0) status else st.heartRow[0]
            val c1 = if (status != 0) status else st.heartRow[9]
            Ui.gradientH(left, y, hw, bh, bh / 2.0f, ColorUtil.mulAlpha(c0 or OPAQUE, alpha), ColorUtil.mulAlpha(c1 or OPAQUE, alpha))
            Ui.roundRect(left, y, hw, bh / 2.0f, bh / 4.0f, ColorUtil.mulAlpha(-1, alpha * st.gloss * 0.5f))
        }
        if (s.absorption > 0.0f) {
            Ui.roundRect(left + hw, y, w * s.absorption / cap, bh, bh / 2.0f, ColorUtil.mulAlpha(ABSORPTION, alpha))
        }
        if (highlight) Ui.roundRect(left, y, w, bh, bh / 2.0f, ColorUtil.mulAlpha(0x66FFFFFF, alpha))
        if (s.hardcore) Ui.outline(left, y, w, bh, bh / 2.0f, 1.0f / Ui.px, ColorUtil.mulAlpha(-1, alpha * 0.6f))
        val n = "$health / ${Math.round(s.maxHealth)}" +
            if (s.absorption > 0.0f) " \u00a76+${MathHelper.ceiling_float_int(s.absorption)}" else ""
        val rendered = n.replace("\u00a76", "")
        val size = 6.2f
        val tw = Ui.width(rendered, size)
        Ui.text(rendered, left + (w - tw) / 2.0f, y + (bh - Ui.lineHeight(size)) / 2.0f, size, ColorUtil.mulAlpha(-1, alpha))
    }

    fun armor(s: ItemHudState, st: Style, h: Float, alpha0: Float) {
        if (armorA <= 0.01f || s.armor <= 0) return
        val alpha = Easing.outCubic(armorA) * alpha0
        val left = armorX.value
        val top = h - armorH.value
        if (st.icons == 2) {
            thinBar(st, left, top + 3.0f, s.armor / 20.0f, st.armorRow[0], alpha)
            return
        }
        val themed = themed(st)
        val wr = begin(themed)
        for (i in 1 until 20 step 2) {
            val x = left + (i - 1) / 2 * 8
            val fill = fillOf(i, s.armor)
            if (wr != null) {
                slot(wr, st, st.armorShape, x, top, 9.0f, alpha, false)
                if (fill > 0) filled(wr, st, st.armorShape, x, top, 9.0f, 0.0f, if (fill == 2) 1.0f else 0.5f, st.armorRow[(i - 1) / 2], alpha)
            } else {
                white(alpha)
                texture(x, top, if (fill == 2) 34 else if (fill == 1) 25 else 16, 9, 9, 9, -90.0f)
            }
        }
        end(themed)
    }

    fun food(s: ItemHudState, st: Style, h: Float, alpha0: Float) {
        if (foodA <= 0.01f) return
        val alpha = Easing.outCubic(foodA) * alpha0
        val top = h - foodH.value
        val r = rightEdge
        if (st.icons == 2) {
            val w = 81.0f
            Ui.roundRect(r - w, top + 2.0f, w, 5.0f, 2.5f, ColorUtil.mulAlpha(st.slot, alpha))
            val fw = w * Math.max(0, s.food) / 20.0f
            if (fw > 0.5f) {
                val c0 = if (s.hungerEffect) HUNGER_EFFECT else st.foodRow[9]
                val c1 = if (s.hungerEffect) HUNGER_EFFECT else st.foodRow[0]
                Ui.gradientH(r - fw, top + 2.0f, fw, 5.0f, 2.5f, ColorUtil.mulAlpha(c0 or OPAQUE, alpha), ColorUtil.mulAlpha(c1 or OPAQUE, alpha))
            }
            return
        }
        val themed = themed(st)
        rand.setSeed(s.ticks * 312871L + 7L)
        val wr = begin(themed)
        for (i in 0 until 10) {
            val idx = i * 2 + 1
            val x = r - i * 8 - 9.0f
            var y = top
            if (s.saturation <= 0.0f && s.ticks % (s.food * 3 + 1) == 0) y = top + (rand.nextInt(3) - 1)
            val fill = fillOf(idx, s.food)
            if (wr != null) {
                slot(wr, st, st.foodShape, x, y, 9.0f, alpha, false)
                if (fill > 0) {
                    val c = if (s.hungerEffect) HUNGER_EFFECT else st.foodRow[i]
                    filled(wr, st, st.foodShape, x, y, 9.0f, if (fill == 2) 0.0f else 0.5f, 1.0f, c, alpha)
                }
            } else {
                val icon = 16 + if (s.hungerEffect) 36 else 0
                val bg = if (s.hungerEffect) 13 else 0
                white(alpha)
                texture(x, y, 16 + bg * 9, 27, 9, 9, -90.0f)
                if (fill == 2) texture(x, y, icon + 36, 27, 9, 9, -90.0f)
                else if (fill == 1) texture(x, y, icon + 45, 27, 9, 9, -90.0f)
            }
        }
        end(themed)
    }

    fun mount(s: ItemHudState, st: Style, h: Float, alpha0: Float) {
        val alpha = Easing.outCubic(foodA) * alpha0
        val top = h - foodH.value
        val r = rightEdge
        if (st.icons == 2) {
            val w = 81.0f
            val frac = if (s.mountMax <= 0.0f) 0.0f else Math.max(0.0f, s.mountHealth) / s.mountMax
            Ui.roundRect(r - w, top + 1.0f, w, 7.0f, 3.5f, ColorUtil.mulAlpha(st.slot, alpha))
            if (frac > 0.0f) Ui.roundRect(r - w * frac, top + 1.0f, w * frac, 7.0f, 3.5f, ColorUtil.mulAlpha(MOUNT, alpha))
            return
        }
        val health = Math.ceil(s.mountHealth.toDouble()).toInt()
        var hearts = Math.min(30, (s.mountMax + 0.5f).toInt() / 2)
        val themed = themed(st)
        val wr = begin(themed)
        var y = top
        var heart = 0
        while (hearts > 0) {
            val rowCount = Math.min(hearts, 10)
            hearts -= rowCount
            for (i in 0 until rowCount) {
                val x = r - i * 8 - 9.0f
                val idx = i * 2 + 1 + heart
                val fill = fillOf(idx, health)
                if (wr != null) {
                    slot(wr, st, st.heartShape, x, y, 9.0f, alpha, false)
                    if (fill > 0) filled(wr, st, st.heartShape, x, y, 9.0f, 0.0f, if (fill == 2) 1.0f else 0.5f, MOUNT, alpha)
                } else {
                    white(alpha)
                    texture(x, y, 52, 9, 9, 9, -90.0f)
                    if (fill == 2) texture(x, y, 88, 9, 9, 9, -90.0f)
                    else if (fill == 1) texture(x, y, 97, 9, 9, 9, -90.0f)
                }
            }
            y -= 10.0f
            heart += 20
        }
        end(themed)
    }

    fun air(s: ItemHudState, st: Style, h: Float, alpha0: Float) {
        if (airA <= 0.01f || !s.underwater) return
        val alpha = Easing.outCubic(airA) * alpha0
        val top = h - airH.value
        val r = rightEdge
        if (st.icons == 2) {
            thinBar(st, r - 81.0f, top + 3.0f, Math.max(0, s.air) / 300.0f, st.airRow[0], alpha)
            return
        }
        val full = MathHelper.ceiling_double_int((s.air - 2) * 10.0 / 300.0)
        val partial = MathHelper.ceiling_double_int(s.air * 10.0 / 300.0) - full
        val themed = themed(st)
        val wr = begin(themed)
        for (i in 0 until full + partial) {
            val x = r - i * 8 - 9.0f
            if (wr != null) {
                val icon = if (i < full) HudIcons.Icon.BUBBLE else HudIcons.Icon.BUBBLE_POP
                filled(wr, st, icon, x, top, 9.0f, 0.0f, 1.0f, st.airRow[Math.min(9, i)], alpha)
            } else {
                white(alpha)
                texture(x, top, if (i < full) 16 else 25, 18, 9, 9, -90.0f)
            }
        }
        end(themed)
    }

    fun xp(s: ItemHudState, st: Style, look: HudLook, accent: Int, w: Float, h: Float, dt: Float, speed: Float) {
        if (!s.xpShown && !s.horse) return
        val left = (w.toInt() / 2).toFloat() - 91.0f
        val top = h - 29.0f
        val alpha = if (s.horse) 1.0f else Easing.outCubic(xpA)
        if (s.horse) {
            jumpBar(s, st, left, top)
            return
        }
        val target = s.level + s.xp
        if (xpShown < 0.0f || speed <= 0.0f || Math.abs(target - xpShown) > 3.0f) {
            xpShown = target
        } else {
            xpShown = Easing.approach(xpShown, target, 9.0f * speed, dt)
            if (Math.abs(xpShown - target) < 5.0E-4f) xpShown = target
        }
        if (lastLevel >= 0 && s.level > lastLevel && speed > 0.0f) {
            for (i in sparkX.indices) {
                sparkX[i] = Math.random().toFloat()
                sparkT[i] = -Math.random().toFloat() * 0.15f
            }
        }
        lastLevel = s.level
        var frac = xpShown - Math.floor(xpShown.toDouble()).toFloat()
        if (target - xpShown < 1.0E-4f && s.xp >= 0.9999f) frac = 1.0f
        if (alpha > 0.01f) {
            if (st.xpThemed) {
                val y = top + 1.0f
                Ui.roundRect(left, y, 182.0f, 3.0f, 1.5f, ColorUtil.mulAlpha(-1728053248, alpha))
                val fw = 182.0f * frac
                if (fw > 0.5f) {
                    val a = accent or OPAQUE
                    Ui.gradientH(left, y, fw, 3.0f, 1.5f, ColorUtil.mulAlpha(a, alpha), ColorUtil.mulAlpha(ColorUtil.lerp(a, -1, 0.4f), alpha))
                }
                for (i in sparkX.indices) {
                    if (!(sparkT[i] < 0.6f)) continue
                    sparkT[i] += dt * speed
                    val t = Math.max(0.0f, sparkT[i]) / 0.6f
                    if (!(sparkT[i] > 0.0f)) continue
                    Ui.glow(left + 182.0f * sparkX[i], y + 1.5f - 7.0f * t, 6.0f * (1.0f - t), ColorUtil.mulAlpha(-1, (1.0f - t) * alpha))
                }
            } else {
                Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
                white(alpha)
                texture(left, top, 0, 64, 182, 5, -90.0f)
                val filled = (frac * 183.0f).toInt()
                if (filled > 0) texture(left, top, 0, 69, filled, 5, -90.0f)
                white()
            }
        }
        if (!st.hideLevel && s.level > 0) level(s, st, look, w, h, left, top)
    }

    private fun jumpBar(s: ItemHudState, st: Style, left: Float, top: Float) {
        if (st.xpThemed) {
            val y = top + 1.0f
            Ui.roundRect(left, y, 182.0f, 3.0f, 1.5f, -1728053248)
            val fw = 182.0f * Easing.clamp01(s.jump)
            if (fw > 0.5f) Ui.gradientH(left, y, fw, 3.0f, 1.5f, ABSORPTION, -30147)
        } else {
            white()
            texture(left, top, 0, 84, 182, 5, -90.0f)
            val filled = (s.jump * 183.0f).toInt()
            if (filled > 0) texture(left, top, 0, 89, filled, 5, -90.0f)
        }
    }

    private fun level(s: ItemHudState, st: Style, look: HudLook, w: Float, h: Float, left: Float, top: Float) {
        val text = s.level.toString()
        val y = h - 35.0f + if (st.hideXp) 5.0f else 0.0f
        if (st.xpThemed) {
            val size = 7.2f
            val tw = Ui.width(text, size)
            val pw = tw + 8.0f
            val ph = 9.0f
            var px = (w - pw) / 2.0f
            var py = y - 0.5f
            if (st.centered && !st.hideXp) {
                px = left - pw - 3.0f
                py = top + 2.5f - ph / 2.0f
            }
            Ui.roundRect(px, py, pw, ph, ph / 2.0f, look.bg(0.9f))
            Ui.text(text, px + 4.0f, py + (ph - Ui.lineHeight(size)) / 2.0f, size, -8323296)
        } else {
            val fr = Minecraft.getMinecraft().fontRendererObj
            val x = ((w - fr.getStringWidth(text)) / 2.0f).toInt()
            val iy = y.toInt()
            fr.drawString(text, x + 1, iy, 0)
            fr.drawString(text, x - 1, iy, 0)
            fr.drawString(text, x, iy + 1, 0)
            fr.drawString(text, x, iy - 1, 0)
            fr.drawString(text, x, iy, 8453920)
            white()
        }
    }

    fun reset() {
        xpShown = -1.0f
        lastLevel = -1
        ghostHealth = -1.0f
        lastSelected = -1
        heartFill.fill(0)
    }

    class Style {
        @JvmField var themed = true
        @JvmField var dividers = true
        @JvmField var selectionGlow = false
        @JvmField var modFontCounts = true
        @JvmField var roundedDurability = true
        @JvmField var hideHearts = false
        @JvmField var hideFood = false
        @JvmField var hideXp = false
        @JvmField var hideLevel = false
        @JvmField var hideArmor = false
        @JvmField var hideAir = false
        @JvmField var centered = false
        @JvmField var icons = 1
        @JvmField var heartShape = HudIcons.Icon.HEART
        @JvmField var foodShape = HudIcons.Icon.FOOD_DRUMSTICK
        @JvmField var armorShape = HudIcons.Icon.ARMOR_SHIELD
        @JvmField var heartColor = HEART_RED
        @JvmField val heartRow = IntArray(10) { HEART_RED }
        @JvmField val foodRow = IntArray(10) { FOOD_ORANGE }
        @JvmField val armorRow = IntArray(10) { ARMOR_SILVER }
        @JvmField val airRow = IntArray(10) { AIR_BLUE }
        @JvmField var slot = -1726736352
        @JvmField var slotRim = 0x2EFFFFFF
        @JvmField var gloss = 0.45f
        @JvmField var lighten = 0.28f
        @JvmField var glow = 0.42f
        @JvmField var glassEdge = false
        @JvmField var shake = true
        @JvmField var xpThemed = true
        @JvmField var animate = true
        @JvmField var instant = false
        @JvmField var lift = true
        @JvmField var damageTrail = true
        @JvmField var bgOpacity = 1.0f
    }

    companion object {
        @JvmField val WIDGETS = ResourceLocation("textures/gui/widgets.png")
        const val HEART_RED = -50354
        const val FOOD_ORANGE = -875952
        const val ARMOR_SILVER = -2235414
        const val ARMOR_STEEL = -7363649
        const val AIR_BLUE = -6301441
        const val BONE_TOP = -265242
        const val BONE = -1517116
        const val POISON = -8535477
        const val WITHER = -11908526
        const val ABSORPTION = -10934
        const val HUNGER_EFFECT = -7617718
        const val MOUNT = -30116
        private const val OPAQUE = -0x1000000

        @JvmStatic
        fun heartsHeight(s: ItemHudState): Int {
            val rows = MathHelper.ceiling_float_int((s.maxHealth + s.absorption) / 2.0f / 10.0f)
            val rowH = Math.max(10 - (rows - 2), 3)
            val h = rows * rowH
            return if (rowH != 10) h + 10 - rowH else h
        }

        private fun mountRows(s: ItemHudState): Int {
            val hearts = Math.min(30, (s.mountMax + 0.5f).toInt() / 2)
            return Math.max(1, (hearts + 9) / 10)
        }

        private fun step(sp: Spring, target: Float, omega: Float, dt: Float, instant: Boolean) {
            if (instant || !sp.isStarted()) sp.snap(target) else sp.update(target, omega, dt)
        }

        private fun fillOf(index: Int, amount: Int): Int = if (index < amount) 2 else if (index == amount) 1 else 0

        private fun heartStatus(s: ItemHudState): Int = if (s.poison) POISON else if (s.wither) WITHER else 0

        private fun themed(st: Style): Boolean = st.icons == 1 && HudIcons.ready(Math.round(9.0f * Ui.px))

        private fun guiBlend() {
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        }

        private fun white(alpha: Float = 1.0f) = GlStateManager.color(1.0f, 1.0f, 1.0f, alpha)

        private fun dividers(x: Float, y: Float, c: Int) {
            val lineW = 1.0f / Ui.px
            GlStateManager.disableTexture2D()
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val a = c ushr 24
            for (i in 1 until 9) {
                val lx = Math.round((x + 1.0f + 20.0f * i) * Ui.px) / Ui.px - lineW / 2.0f
                wr.pos(lx.toDouble(), (y + 17.0f).toDouble(), 0.0).color(r, g, b, a).endVertex()
                wr.pos((lx + lineW).toDouble(), (y + 17.0f).toDouble(), 0.0).color(r, g, b, a).endVertex()
                wr.pos((lx + lineW).toDouble(), (y + 5.0f).toDouble(), 0.0).color(r, g, b, a).endVertex()
                wr.pos(lx.toDouble(), (y + 5.0f).toDouble(), 0.0).color(r, g, b, a).endVertex()
            }
            tess.draw()
            GlStateManager.enableTexture2D()
        }

        private fun slot(wr: WorldRenderer, st: Style, icon: HudIcons.Icon, x: Float, y: Float, size: Float, alpha: Float, flash: Boolean) {
            HudIcons.quad(wr, icon, HudIcons.Layer.FILL, x, y, size, 0.0f, 1.0f, ColorUtil.mulAlpha(if (flash) -637534209 else st.slot, alpha))
            HudIcons.quad(wr, icon, HudIcons.Layer.RIM, x, y, size, 0.0f, 1.0f, ColorUtil.mulAlpha(if (flash) -1 else st.slotRim, alpha))
        }

        @JvmStatic
        fun filled(
            wr: WorldRenderer, st: Style, icon: HudIcons.Icon, x: Float, y: Float, size: Float,
            from: Float, to: Float, color: Int, alpha: Float
        ) {
            val c = color or OPAQUE
            if (st.glow > 0.0f) {
                HudIcons.quad(wr, icon, HudIcons.Layer.GLOW, x, y, size, from, to, ColorUtil.mulAlpha(c, alpha * st.glow))
            }
            val top = ColorUtil.lerp(c, -1, st.lighten)
            HudIcons.quad(
                wr, icon, HudIcons.Layer.FILL, x, y, size, from, to, ColorUtil.mulAlpha(top, alpha), ColorUtil.mulAlpha(shade(c, 0.8f), alpha)
            )
            if (HudIcons.hasDetail(icon)) {
                val bone = icon == HudIcons.Icon.FOOD_DRUMSTICK
                val dt = if (bone) BONE_TOP else ColorUtil.withAlpha(shade(c, 0.7f), 0.8f)
                val db = if (bone) BONE else ColorUtil.withAlpha(shade(c, 0.62f), 0.8f)
                HudIcons.quad(wr, icon, HudIcons.Layer.DETAIL, x, y, size, from, to, ColorUtil.mulAlpha(dt, alpha), ColorUtil.mulAlpha(db, alpha))
            }
            if (st.gloss > 0.0f) {
                HudIcons.quad(wr, icon, HudIcons.Layer.GLOSS, x, y, size, from, to, ColorUtil.mulAlpha(-1, alpha * st.gloss))
            }
            val rim = if (st.glassEdge) -1275068417 else ColorUtil.withAlpha(ColorUtil.lerp(c, -1, 0.65f), 0.75f)
            HudIcons.quad(wr, icon, HudIcons.Layer.RIM, x, y, size, from, to, ColorUtil.mulAlpha(rim, alpha))
        }

        private fun shade(c: Int, k: Float): Int {
            val r = Math.round(((c shr 16) and 0xFF) * k)
            val g = Math.round(((c shr 8) and 0xFF) * k)
            val b = Math.round((c and 0xFF) * k)
            return (c and OPAQUE) or (r shl 16) or (g shl 8) or b
        }

        private fun thinBar(st: Style, x: Float, y: Float, frac: Float, color: Int, alpha: Float) {
            val w = 81.0f
            Ui.roundRect(x, y, w, 3.0f, 1.5f, ColorUtil.mulAlpha(st.slot, alpha))
            val fw = w * Easing.clamp01(frac)
            if (fw > 0.5f) Ui.roundRect(x, y, fw, 3.0f, 1.5f, ColorUtil.mulAlpha(color or OPAQUE, alpha))
        }

        @JvmStatic
        fun itemName(name: String?, look: HudLook, w: Float, bottom: Float, alpha: Float) {
            if (alpha <= 0.02f) return
            val tw = HudFont.width(name)
            val pw = tw + 12.0f
            val ph = 12.0f
            val x = (w - pw) / 2.0f
            val y = bottom - ph
            HudPanel.background(x, y, pw, ph, ph / 2.0f, look, alpha)
            HudFont.setOnLight(look.colors.light)
            HudFont.draw(name, x + 6.0f, y + 2.0f, ColorUtil.mulAlpha(look.colors.text or OPAQUE, alpha), false)
            HudFont.setOnLight(false)
            HudPanel.foreground(x, y, pw, ph, ph / 2.0f, look, alpha)
        }

        private fun begin(themed: Boolean): WorldRenderer? {
            guiBlend()
            if (!themed) {
                Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
                return null
            }
            GlStateManager.enableTexture2D()
            GlStateManager.bindTexture(HudIcons.texture())
            val wr = Tessellator.getInstance().worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR)
            return wr
        }

        private fun end(themed: Boolean) {
            if (themed) Tessellator.getInstance().draw()
            white()
            Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
        }

        @JvmStatic
        fun texture(x: Float, y: Float, u: Int, v: Int, w: Int, h: Int, z: Float) {
            val f = 0.00390625f
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
            wr.pos(x.toDouble(), (y + h).toDouble(), z.toDouble()).tex((u * f).toDouble(), ((v + h) * f).toDouble()).endVertex()
            wr.pos((x + w).toDouble(), (y + h).toDouble(), z.toDouble()).tex(((u + w) * f).toDouble(), ((v + h) * f).toDouble()).endVertex()
            wr.pos((x + w).toDouble(), y.toDouble(), z.toDouble()).tex(((u + w) * f).toDouble(), (v * f).toDouble()).endVertex()
            wr.pos(x.toDouble(), y.toDouble(), z.toDouble()).tex((u * f).toDouble(), (v * f).toDouble()).endVertex()
            tess.draw()
        }
    }
}
