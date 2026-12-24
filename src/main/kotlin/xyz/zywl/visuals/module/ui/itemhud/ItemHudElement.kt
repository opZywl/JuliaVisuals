/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.compat.GuiIngameForge
import xyz.zywl.visuals.compat.RenderGameOverlayEvent.ElementType
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.hook.HudHooks
import xyz.zywl.visuals.hud.CostMeter
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPosition
import xyz.zywl.visuals.mixin.AccessorGuiIngame
import xyz.zywl.visuals.module.MiniSection
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.module.ui.UiElement
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.module.watermark.Spring
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.EnumChatFormatting

class ItemHudElement(module: UiModule, section: MiniSection) : UiElement(module, section) {
    lateinit var kind: ModeSetting<ScoreboardElement.Kind>
    lateinit var xp: ModeSetting<ScoreboardElement.Kind>
    lateinit var opacity: SliderSetting
    lateinit var look: ModeSetting<HudLook.Mode>
    lateinit var radius: SliderSetting
    lateinit var border: BooleanSetting
    lateinit var glass: ModeSetting<WaterMarkModule.GlassMode>
    lateinit var glint: ModeSetting<HudLook.Glint>
    lateinit var dividers: BooleanSetting
    lateinit var selectionGlow: BooleanSetting
    lateinit var counts: BooleanSetting
    lateinit var durability: BooleanSetting
    lateinit var hideHearts: BooleanSetting
    lateinit var hideFood: BooleanSetting
    lateinit var hideXp: BooleanSetting
    lateinit var hideLevel: BooleanSetting
    lateinit var hideArmor: BooleanSetting
    lateinit var hideAir: BooleanSetting
    lateinit var layout: ModeSetting<Layout>
    lateinit var icons: ModeSetting<Icons>
    lateinit var heartShape: ModeSetting<HeartShape>
    lateinit var foodShape: ModeSetting<FoodShape>
    lateinit var armorShape: ModeSetting<ArmorShape>
    lateinit var heartColor: ModeSetting<IconColor>
    lateinit var foodColor: ModeSetting<IconColor>
    lateinit var armorColor: ModeSetting<IconColor>
    lateinit var airColor: ModeSetting<IconColor>
    lateinit var heartSlot: ColorSetting
    lateinit var foodSlot: ColorSetting
    lateinit var armorSlot: ColorSetting
    lateinit var airSlot: ColorSetting
    lateinit var shake: BooleanSetting
    lateinit var damageTrail: BooleanSetting
    lateinit var animate: BooleanSetting
    lateinit var instant: BooleanSetting
    lateinit var lift: BooleanSetting
    lateinit var itemName: BooleanSetting
    lateinit var iconGlow: BooleanSetting
    lateinit var scale: SliderSetting
    lateinit var barsScale: SliderSetting
    lateinit var position: HudPosition
    lateinit var barsPosition: HudPosition
    private var k = 1.0f
    private var raised = 0.0f
    private var detached = false
    private var kb = 1.0f
    private var barsLeft = 0.0f
    private var barsBottom = 0.0f
    private var barsBaseV = 0.0f
    private var barsBase = 0
    private var rowsTall = 0
    private val barsTall = Spring()
    @JvmField internal val renderer = ItemHudRenderer()
    private val style = ItemHudRenderer.Style()
    @JvmField internal val state = ItemHudState()
    @JvmField val hudLook = HudLook()
    private val cost = CostMeter()
    private var lastFrame = 0L
    private var frameStart = 0L
    private var frameRes: ScaledResolution? = null
    private var dt = 0.0f
    private var ready = false
    private var spent = 0L
    private var nameHookIn: Boolean? = null
    @JvmField internal var lastPreview: ItemHudPreviewWidget? = null

    override fun addSettings() {
        val top = section.name
        own(Row("itemhud.preview", "Preview", "The hotbar and its bars as they look in game; the buttons try what happens to them.", Supplier<Widget> { ItemHudPreviewWidget(this) }).keywords<Row>("hotbar", "health", "hearts", "hunger", "food", "xp", "level", "preview"), top)
        val st = "Style"
        kind = own(ModeSetting<ScoreboardElement.Kind>("itemhud.style", "Style", "Vanilla's hotbar, or a themed panel (the island's look).", ScoreboardElement.Kind::class.java, ScoreboardElement.Kind.THEMED).keywords<ModeSetting<ScoreboardElement.Kind>>("hotbar", "themed"), st)
        val themed = BooleanSupplier { kind.get() == ScoreboardElement.Kind.THEMED }
        opacity = own(SliderSetting("itemhud.opacity", "Background Opacity", "How solid the panel is (100%: as the style has it).", 0.1, 1.0, 1.0, 0.05).visibleWhen<SliderSetting>(themed), st)
        look = own(ModeSetting<HudLook.Mode>("itemhud.look", "Look", "The island's own look, or the hotbar's own corner radius, border and glass.", HudLook.Mode::class.java, HudLook.Mode.SAME).visibleWhen<ModeSetting<HudLook.Mode>>(themed), st)
        val custom = BooleanSupplier { themed.getAsBoolean() && look.get() == HudLook.Mode.CUSTOM }
        radius = own(SliderSetting("itemhud.radius", "Corner Radius", "How round its corners are.", 0.0, 8.0, 4.0, 0.5).visibleWhen<SliderSetting>(custom), st)
        border = own(BooleanSetting("itemhud.border", "Border", "A thin outline.", true).visibleWhen<BooleanSetting>(custom), st)
        glass = own(ModeSetting<WaterMarkModule.GlassMode>("itemhud.glass", "Glass", "Frosted glass behind it (from the frame's one shared blur).", WaterMarkModule.GlassMode::class.java, WaterMarkModule.GlassMode.AUTO).visibleWhen<ModeSetting<WaterMarkModule.GlassMode>>(custom), st)
        glint = own(ModeSetting<HudLook.Glint>("itemhud.glint", "Glint", "The island's glint, in sync with it.", HudLook.Glint::class.java, HudLook.Glint.SAME).visibleWhen<ModeSetting<HudLook.Glint>>(themed).keywords<ModeSetting<HudLook.Glint>>("shine"), st)
        dividers = own(BooleanSetting("itemhud.dividers", "Slot Dividers", "Subtle lines between the slots.", true).visibleWhen<BooleanSetting>(themed), st)
        selectionGlow = own(BooleanSetting("itemhud.selectionGlow", "Selection Glow", "A soft glow under the selected slot.", false).visibleWhen<BooleanSetting>(themed), st)
        counts = own(BooleanSetting("itemhud.counts", "Counts in the Mod Font", "Stack counts in the mod's font.", true).keywords<BooleanSetting>("stack", "count"), st)
        durability = own(BooleanSetting("itemhud.durability", "Rounded Durability Bars", "Rounded durability bars, smoothly from green to red.", true).keywords<BooleanSetting>("durability", "damage"), st)
        val hide = "Hide"
        hideHearts = own(BooleanSetting("itemhud.hideHearts", "Hide Hearts", "No hearts (the rest moves down into their place).", false).keywords<BooleanSetting>("health"), hide)
        hideFood = own(BooleanSetting("itemhud.hideHunger", "Hide Hunger", "No hunger.", false).keywords<BooleanSetting>("food"), hide)
        hideXp = own(BooleanSetting("itemhud.hideXp", "Hide XP Bar", "No experience bar (the hearts drop into its place).", false).keywords<BooleanSetting>("experience"), hide)
        hideLevel = own(BooleanSetting("itemhud.hideLevel", "Hide XP Level", "No level number.", false).keywords<BooleanSetting>("experience"), hide)
        hideArmor = own(BooleanSetting("itemhud.hideArmor", "Hide Armor", "No armor row.", false), hide)
        hideAir = own(BooleanSetting("itemhud.hideAir", "Hide Air Bubbles", "No air bubbles under water.", false).keywords<BooleanSetting>("bubbles"), hide)
        layout = own(ModeSetting<Layout>("itemhud.layout", "Layout", "Where the hearts sit.", Layout::class.java, Layout.VANILLA).keywords<ModeSetting<Layout>>("centered hearts"), "Layout")
        scale = own(SliderSetting("itemhud.scale", "Size", "How big the hotbar and its bars are (Move HUD's scroll wheel sets it too).", 0.5, 2.0, 1.0, 0.05).unit("\u00d7").keywords<SliderSetting>("scale", "size", "bigger", "smaller"), "Layout")
        barsScale = own(SliderSetting("itemhud.barsScale", "Hearts & Hunger Size", "How big the hearts, hunger, armor and air are, compared with the hotbar (Move HUD's scroll wheel over them sets it too; drag them there to put them anywhere).", 0.5, 2.0, 1.0, 0.05).unit("\u00d7").keywords<SliderSetting>("hearts", "hunger", "health", "armor", "scale", "size", "move"), "Layout")
        position = own(HudPosition("itemhud.position", "Item HUD Position"), "Layout")
        barsPosition = own(HudPosition("itemhud.barsPosition", "Hearts & Hunger Position"), "Layout")
        val ic = "Icons"
        icons = own(ModeSetting<Icons>("itemhud.icons", "Icon Style", "Hearts, hunger, armor and air.", Icons::class.java, Icons.THEMED).keywords<ModeSetting<Icons>>("hearts", "bars", "icons"), ic)
        val themedIcons = BooleanSupplier { icons.get() == Icons.THEMED }
        heartShape = own(ModeSetting<HeartShape>("itemhud.heartShape", "Heart Shape", "The shape of the hearts.", HeartShape::class.java, HeartShape.HEART).visibleWhen<ModeSetting<HeartShape>>(themedIcons), ic)
        foodShape = own(ModeSetting<FoodShape>("itemhud.foodShape", "Hunger Shape", "The shape of the hunger icons.", FoodShape::class.java, FoodShape.DRUMSTICK).visibleWhen<ModeSetting<FoodShape>>(themedIcons), ic)
        armorShape = own(ModeSetting<ArmorShape>("itemhud.armorShape", "Armor Shape", "The shape of the armor icons.", ArmorShape::class.java, ArmorShape.SHIELD).visibleWhen<ModeSetting<ArmorShape>>(themedIcons), ic)
        iconGlow = own(BooleanSetting("itemhud.iconGlow", "Icon Glow", "A soft glow around the icons, in their own color.", true).visibleWhen<BooleanSetting>(themedIcons).keywords<BooleanSetting>("neon", "glow"), ic)
        val co = "Icon Colors"
        val notVanillaIcons = BooleanSupplier { icons.get() != Icons.VANILLA }
        heartColor = own(colorChoice("itemhud.heartColor", "Hearts", "The hearts' color (poison, wither and absorption keep theirs).", notVanillaIcons), co)
        heartSlot = own(colorSlot("itemhud.heartSlot", "Hearts Color Slot", "Your own color for the hearts.", -50354, -34104, heartColor, notVanillaIcons), co)
        foodColor = own(colorChoice("itemhud.foodColor", "Hunger", "The hunger's color (the hunger effect keeps its green).", notVanillaIcons), co)
        foodSlot = own(colorSlot("itemhud.foodSlot", "Hunger Color Slot", "Your own color for the hunger.", -875952, -11654, foodColor, notVanillaIcons), co)
        armorColor = own(colorChoice("itemhud.armorColor", "Armor", "The armor's color.", notVanillaIcons), co)
        armorSlot = own(colorSlot("itemhud.armorSlot", "Armor Color Slot", "Your own color for the armor.", -2235414, -6310696, armorColor, notVanillaIcons), co)
        airColor = own(colorChoice("itemhud.airColor", "Air", "The air bubbles' color.", notVanillaIcons), co)
        airSlot = own(colorSlot("itemhud.airSlot", "Air Color Slot", "Your own color for the air bubbles.", -6301441, -9790209, airColor, notVanillaIcons), co)
        shake = own(BooleanSetting("itemhud.shake", "Low-Health Shake", "At two hearts or less the hearts shake, like vanilla's.", true), ic)
        damageTrail = own(BooleanSetting("itemhud.damageTrail", "Damage Trail", "Health lost stays a moment as a light trail, then drains away.", true).visibleWhen<BooleanSetting>(BooleanSupplier { icons.get() == Icons.BARS }), ic)
        xp = own(ModeSetting<ScoreboardElement.Kind>("itemhud.xp", "XP Bar", "Vanilla's, or a slim rounded bar in the accent with the level in a small pill.", ScoreboardElement.Kind::class.java, ScoreboardElement.Kind.THEMED).keywords<ModeSetting<ScoreboardElement.Kind>>("experience", "level"), "XP Bar")
        val an = "Animations"
        animate = own(BooleanSetting("itemhud.animate", "Animations", "The selection gliding, pickups popping, hearts animating, rows moving into place.", true).keywords<BooleanSetting>("animation"), an)
        instant = own(BooleanSetting("itemhud.instant", "Instant Selection", "The highlight jumps to the selected slot instead of gliding.", false), an)
        lift = own(BooleanSetting("itemhud.lift", "Selected Item Grows", "The selected item a little bigger, lifted a pixel.", true), an)
        itemName = own(BooleanSetting("itemhud.itemName", "Item Name Pill", "The held item's name in a themed pill when you switch items (fading on vanilla's timing).", true).keywords<BooleanSetting>("tooltip", "item name"), an)
    }

    override fun applyTheme() {
        kind.set(ScoreboardElement.Kind.THEMED)
        icons.set(Icons.THEMED)
        xp.set(ScoreboardElement.Kind.THEMED)
    }

    @JvmName("style")
    internal fun style(l: HudLook): ItemHudRenderer.Style {
        val s = style
        s.themed = kind.get() == ScoreboardElement.Kind.THEMED
        s.dividers = dividers.get()
        s.selectionGlow = selectionGlow.get()
        s.modFontCounts = counts.get()
        s.roundedDurability = durability.get()
        s.hideHearts = hideHearts.get()
        s.hideFood = hideFood.get()
        s.hideXp = hideXp.get()
        s.hideLevel = hideLevel.get()
        s.hideArmor = hideArmor.get()
        s.hideAir = hideAir.get()
        s.centered = layout.get() == Layout.CENTERED
        s.icons = icons.get().ordinal
        s.heartShape = heartShape.get().icon
        s.foodShape = foodShape.get().icon
        s.armorShape = armorShape.get().icon
        val accent = l.colors.accent or OPAQUE
        val glass = l.colors.glass
        val light = l.colors.light
        fillRow(s.heartRow, heartColor.get(), heartSlot, -50354, accent)
        fillRow(s.foodRow, foodColor.get(), foodSlot, -875952, accent)
        fillRow(s.armorRow, armorColor.get(), armorSlot, if (light) -7363649 else -2235414, accent)
        fillRow(s.airRow, airColor.get(), airSlot, -6301441, accent)
        s.heartColor = s.heartRow[0]
        val glow: Float
        if (glass) {
            s.slot = ColorUtil.withAlpha(l.colors.glassTint, Math.max(0.34f, (l.colors.glassTint ushr 24).toFloat() / 255.0f * 0.9f))
            s.slotRim = ColorUtil.withAlpha(l.colors.glassRim, 0.6f)
            s.gloss = 0.6f
            s.lighten = 0.3f
            glow = 0.4f
        } else {
            s.slot = ColorUtil.withAlpha(l.colors.bg, if (light) 0.72f else 0.62f)
            s.slotRim = if (light) 0x33000000 else ColorUtil.withAlpha(ColorUtil.lerp(l.colors.outline or OPAQUE, -1, 0.5f), 0.22f)
            s.gloss = if (light) 0.5f else 0.45f
            s.lighten = if (light) 0.25f else 0.28f
            glow = if (light) 0.22f else 0.42f
        }
        s.glow = if (iconGlow.get()) glow else 0.0f
        s.glassEdge = glass
        s.shake = shake.get()
        s.xpThemed = xp.get() == ScoreboardElement.Kind.THEMED
        s.animate = animate.get()
        s.instant = instant.get()
        s.lift = lift.get()
        s.damageTrail = damageTrail.get()
        s.bgOpacity = opacity.getFloat()
        return s
    }

    fun updateLook(l: HudLook, px: Float, dt: Float): HudLook {
        val wm = Core.instance!!.waterMark!!
        l.update(look.get(), true, wm.lookOpacity(), radius.getFloat(), border.get(), glass.get(), glint.get(), px, dt)
        l.background = true
        return l
    }

    fun speed(): Float = if (animate.get()) module.speed() else 0.0f

    override fun wantsGlass(): Boolean = kind.get() == ScoreboardElement.Kind.THEMED && hudLook.glass

    override fun onRenderOverlay(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val t0 = System.nanoTime()
        val now = ClientClock.nanos()
        dt = if (lastFrame == 0L) 0.0f else Math.min(0.1f, (now - lastFrame).toFloat() / 1.0E9f)
        lastFrame = now
        ready = false
        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) return
        frameStart = t0
        spent = 0L
        val res = ScaledResolution(mc)
        frameRes = res
        state.read(mc, mc.ingameGUI.getUpdateCounter(), partialTicks)
        val w = res.getScaledWidth().toFloat()
        val h = res.getScaledHeight().toFloat()
        val sf = res.getScaleFactor().toFloat()
        k = Math.max(0.25f, Math.min(scale.getFloat(), (w - 8.0f) / 182.0f))
        val uw = w / k
        val l = updateLook(hudLook, sf * k, dt)
        val st = style(l)
        renderer.rightEdge = (uw.toInt() / 2).toFloat() + 91.0f
        val speed = speed()
        renderer.layout(state, st, uw, dt, speed)
        val barsMoved = barsPosition.moved()
        kb = Math.max(0.25f, Math.min(k * barsScale.getFloat(), (w - 8.0f) / 182.0f))
        detached = barsMoved || kb != k
        barsBase = renderer.leftAtHearts()
        barsBaseV = renderer.baseValue()
        rowsTall = Math.max(0, Math.round(renderer.topOfHud) - barsBase - 1)
        if (speed <= 0.0f || !barsTall.isStarted()) {
            barsTall.snap(rowsTall.toFloat())
        } else {
            barsTall.update(rowsTall.toFloat(), 24.0f * Math.max(0.3f, speed), dt)
        }
        val tall = Math.max(0.0f, barsTall.value) * kb
        raised = 0.0f
        if (position.moved()) {
            val hotbar = 22.0f * k
            raised = Math.max(0.0f, h - (position.y(h, hotbar) + hotbar))
            val above = if (barsMoved) Math.max(22.0f, barsBaseV - 10.0f) * k else (barsBaseV - 9.0f) * k + tall
            raised = Math.min(raised, Math.max(0.0f, h - above))
            raised = Math.round(raised * sf).toFloat() / sf
        }
        if (barsMoved) {
            barsLeft = barsPosition.x(w, 182.0f * kb)
            barsBottom = barsPosition.y(h, tall) + tall
        } else {
            barsLeft = (uw.toInt() / 2).toFloat() * k - 91.0f * kb
            barsBottom = h - raised - (barsBaseV - 9.0f) * k
        }
        barsLeft = Math.round(barsLeft * sf).toFloat() / sf
        barsBottom = Math.round(barsBottom * sf).toFloat() / sf
        ready = true
        spent += System.nanoTime() - t0
    }

    private fun placed(): Boolean = k != 1.0f || raised != 0.0f

    private fun height(units: Int): Int = if (placed()) Math.round(units.toFloat() * k + raised) else units

    private fun rowHeight(units: Int): Int {
        if (!detached) return height(units)
        if (barsPosition.moved()) return height(barsBase)
        return Math.round(frameRes!!.getScaledHeight().toFloat() - barsBottom + (units.toFloat() - barsBaseV + 9.0f) * kb)
    }

    fun extraHeight(): Float {
        if (!ready || (!placed() && !detached)) return 0.0f
        val top = if (detached) rowHeight(Math.round(renderer.topOfHud)).toFloat() else renderer.topOfHud * k + raised
        return Math.max(0.0f, top - renderer.topOfHud)
    }

    override fun onOverlayElement(type: ElementType, partialTicks: Float): Boolean {
        if (!ready) return false
        when (type) {
            ElementType.HOTBAR, ElementType.HEALTH, ElementType.ARMOR, ElementType.FOOD,
            ElementType.HEALTHMOUNT, ElementType.AIR, ElementType.EXPERIENCE, ElementType.JUMPBAR -> Unit
            else -> return false
        }
        if (type == ElementType.HOTBAR && state.spectator) return false
        val t0 = System.nanoTime()
        val res = frameRes!!
        val placed = placed()
        val own = detached && (
            type == ElementType.HEALTH || type == ElementType.ARMOR || type == ElementType.FOOD ||
                type == ElementType.HEALTHMOUNT || type == ElementType.AIR
            )
        val w = res.getScaledWidth().toFloat() / k
        val h = (res.getScaledHeight().toFloat() - raised) / k
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        val pushed = own || placed
        if (own) {
            GlStateManager.pushMatrix()
            GlStateManager.translate(barsLeft - (renderer.rightEdge - 182.0f) * kb, barsBottom - (h - barsBaseV + 9.0f) * kb, 0.0f)
            GlStateManager.scale(kb, kb, 1.0f)
        } else if (placed) {
            GlStateManager.pushMatrix()
            GlStateManager.scale(k, k, 1.0f)
        }
        Ui.px = res.getScaleFactor().toFloat() * (if (own) kb else k)
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        var drawn = true
        try {
            val st = style
            val accent = hudLook.colors.accent
            val speed = speed()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.disableAlpha()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            when (type) {
                ElementType.HOTBAR -> {
                    renderer.hotbar(state, st, hudLook, w, h, dt, speed, accent)
                    if (placed || detached) {
                        val baseHeight = height(barsBase)
                        GuiIngameForge.right_height = baseHeight
                        GuiIngameForge.left_height = baseHeight
                    }
                }
                ElementType.HEALTH -> {
                    renderer.hearts(state, st, accent, h, dt, speed)
                    drawn = !st.hideHearts
                    GuiIngameForge.left_height = rowHeight(renderer.leftAfterHearts)
                    if (st.centered) GuiIngameForge.right_height = rowHeight(renderer.leftAfterHearts)
                }
                ElementType.ARMOR -> {
                    renderer.armor(state, st, h, 1.0f)
                    drawn = !st.hideArmor
                    GuiIngameForge.left_height = rowHeight(renderer.leftAfterArmor)
                    if (renderer.centeredArmor) GuiIngameForge.right_height = rowHeight(renderer.leftAfterArmor)
                }
                ElementType.FOOD -> {
                    renderer.food(state, st, h, 1.0f)
                    drawn = !st.hideFood
                    GuiIngameForge.right_height = rowHeight(renderer.rightAfterFood)
                }
                ElementType.HEALTHMOUNT -> {
                    renderer.mount(state, st, h, 1.0f)
                    GuiIngameForge.right_height = rowHeight(renderer.rightAfterFood)
                }
                ElementType.AIR -> {
                    renderer.air(state, st, h, 1.0f)
                    drawn = !st.hideAir
                    GuiIngameForge.right_height = rowHeight(renderer.rightAfterAir)
                }
                else -> {
                    renderer.xp(state, st, hudLook, accent, w, h, dt, speed)
                    drawn = !st.hideXp || !st.hideLevel || state.horse
                }
            }
        } finally {
            Ui.endFrame()
            if (pushed) GlStateManager.popMatrix()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.enableTexture2D()
            GlStateManager.enableAlpha()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            if (type == ElementType.EXPERIENCE || type == ElementType.JUMPBAR) {
                GlStateManager.enableBlend()
            } else {
                GlStateManager.disableBlend()
            }
            spent += System.nanoTime() - t0
        }
        if (drawn) HudHooks.elementPost(type, partialTicks)
        return true
    }

    override fun onRenderHud(partialTicks: Float) {
        if (spent > 0L) {
            cost.add(spent)
            spent = 0L
        }
    }

    private fun nameHookIn(): Boolean {
        val known = nameHookIn
        if (known != null) return known
        val installed = UiHooks.installed("itemName", GuiIngameForge::class.java)
        nameHookIn = installed
        return installed
    }

    fun itemName(res: ScaledResolution): Boolean {
        val mc = Minecraft.getMinecraft()
        if (!nameHookIn() || mc.playerController.isSpectator() || !mc.gameSettings.heldItemTooltips) return false
        if (!itemName.get()) return extraHeight() > 0.0f && vanillaName(mc, res)
        val acc = AccessorGuiIngame.of(mc.ingameGUI)
        val ticks = acc.fvRemainingHighlightTicks
        val stack = acc.fvHighlightingItemStack
        if (ticks <= 0 || stack == null) return true
        var name = stack.getDisplayName()
        if (stack.hasDisplayName()) name = EnumChatFormatting.ITALIC.toString() + name
        val alpha = Math.min(1.0f, Math.max(0.0f, (ticks.toFloat() - state.partial) * 256.0f / 10.0f / 255.0f))
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        Ui.px = res.getScaleFactor().toFloat()
        Ui.offsetY = 0.0f
        Ui.beginFrameQuick(HudGl.program())
        try {
            val top = Math.max(GuiIngameForge.left_height, GuiIngameForge.right_height)
            val floor = (if (mc.playerController.shouldDrawHUD()) 39.0f else 25.0f) * k + raised
            val bottom = res.getScaledHeight().toFloat() - Math.max(top.toFloat(), floor) - 2.0f
            ItemHudRenderer.itemName(name, hudLook, res.getScaledWidth().toFloat(), bottom, alpha)
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
        return true
    }

    private fun vanillaName(mc: Minecraft, res: ScaledResolution): Boolean {
        val acc = AccessorGuiIngame.of(mc.ingameGUI)
        val ticks = acc.fvRemainingHighlightTicks
        val stack = acc.fvHighlightingItemStack
        if (ticks <= 0 || stack == null) return true
        var name = stack.getDisplayName()
        if (stack.hasDisplayName()) name = EnumChatFormatting.ITALIC.toString() + name
        val opacity = Math.min(255, (ticks.toFloat() * 256.0f / 10.0f).toInt())
        if (opacity <= 0) return true
        var y = res.getScaledHeight() - 59 - Math.round(extraHeight())
        if (!mc.playerController.shouldDrawHUD()) y += 14
        GlStateManager.pushMatrix()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        val font = mc.fontRendererObj
        font.drawStringWithShadow(name, ((res.getScaledWidth() - font.getStringWidth(name)) / 2).toFloat(), y.toFloat(), 0xFFFFFF or (opacity shl 24))
        GlStateManager.disableBlend()
        GlStateManager.popMatrix()
        return true
    }

    fun boundsGui(): FloatArray? {
        val res = frameRes
        if (!ready || res == null || state.spectator) return null
        val w = res.getScaledWidth().toFloat()
        val h = res.getScaledHeight().toFloat()
        val x = (((w / k).toInt() / 2).toFloat() - 91.0f) * k
        val tall = Math.max(22.0f, barsBaseV - 10.0f) * k
        return floatArrayOf(x, h - raised - tall, 182.0f * k, tall)
    }

    fun placeGui(top: Float, tall: Float, sw: Float, sh: Float) {
        val hotbar = 22.0f * k
        position.place((sw - 182.0f * k) / 2.0f, top + tall - hotbar, 182.0f * k, hotbar, sw, sh)
    }

    fun scaleSetting(): SliderSetting = scale
    fun positionSetting(): HudPosition = position

    fun resetPlace() {
        position.reset()
        scale.reset()
    }

    fun barsBoundsGui(): FloatArray? {
        if (!ready || frameRes == null || barsMissing() != null || barsTall.value < 1.0f) return null
        val tall = barsTall.value * kb
        return floatArrayOf(barsLeft, barsBottom - tall, 182.0f * kb, tall)
    }

    fun barsMissing(): String? {
        if (state.spectator) return "vanilla while spectating"
        if (!state.survival) return "shown in Survival"
        return if (rowsTall <= 0) "all hidden" else null
    }

    fun placeBarsGui(x: Float, y: Float, w: Float, h: Float, sw: Float, sh: Float) {
        barsPosition.place(x, y, w, h, sw, sh)
    }

    fun barsOnHotbar(): Boolean = !barsPosition.moved()
    fun barsScaleSetting(): SliderSetting = barsScale
    fun barsPositionSetting(): HudPosition = barsPosition

    fun resetBarsPlace() {
        barsPosition.reset()
        barsScale.reset()
    }

    override fun onWorldChange() {
        renderer.reset()
    }

    fun previewTestForTest(button: Int) {
        lastPreview?.test(button)
    }

    fun stateForTest(): String {
        val s = "item name hook " + (if (nameHookIn()) "in" else "MISSING") +
            ", left_height after hearts " + renderer.leftAfterHearts + ", after armor " + renderer.leftAfterArmor +
            ", right_height after food " + renderer.rightAfterFood + ", after air " + renderer.rightAfterAir +
            ", hearts & hunger " + (if (barsPosition.moved()) "moved" else "on the hotbar") +
            (if (detached) String.format(
                Locale.ROOT, " (own: x %.1f, bottom %.1f, size %.2f, Forge's row heights %d / %d)",
                barsLeft, barsBottom, kb, rowHeight(renderer.leftAfterHearts), rowHeight(renderer.rightAfterFood),
            ) else "") + ", selection at " + String.format("%.2f", renderer.selectedAt) + ", cost " + cost.describe()
        cost.reset()
        return s
    }

    enum class Layout(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Hearts on the left, hunger on the right"),
        CENTERED("Centered Hearts", "The hearts in the middle; armor and hunger a row above, left and right");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class Icons(private val label: String, private val details: String) : Displayable {
        VANILLA("Vanilla", "Your resource pack's icons"),
        THEMED("Themed Icons", "Crisp vector icons, drawn at your screen's pixels"),
        BARS("Bars", "Health as a rounded bar with its number, hunger as a bar, armor and air as thin bars");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class HeartShape(private val label: String, private val details: String, @JvmField internal val icon: HudIcons.Icon) : Displayable {
        HEART("Heart", "A heart", HudIcons.Icon.HEART),
        SQUARE("Rounded Square", "A rounded square", HudIcons.Icon.HEART_SQUARE),
        HEXAGON("Hexagon", "A hexagon", HudIcons.Icon.HEART_HEX),
        CIRCLE("Circle", "A circle", HudIcons.Icon.HEART_CIRCLE);

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class FoodShape(private val label: String, private val details: String, @JvmField internal val icon: HudIcons.Icon) : Displayable {
        DRUMSTICK("Drumstick", "A drumstick", HudIcons.Icon.FOOD_DRUMSTICK),
        BOLT("Energy Bolt", "A lightning bolt", HudIcons.Icon.FOOD_BOLT),
        CIRCLE("Circle", "A circle", HudIcons.Icon.FOOD_CIRCLE);

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class ArmorShape(private val label: String, private val details: String, @JvmField internal val icon: HudIcons.Icon) : Displayable {
        SHIELD("Shield", "A shield", HudIcons.Icon.ARMOR_SHIELD),
        CHESTPLATE("Chestplate", "A chestplate", HudIcons.Icon.ARMOR_CHEST);

        override fun displayName(): String = label
        override fun description(): String = details
    }

    enum class IconColor(private val label: String, private val details: String) : Displayable {
        CLASSIC("Classic", "The usual color: red hearts, golden hunger, silver armor, blue air"),
        ACCENT("Accent", "The theme's accent color (the island's)"),
        SLOT("Color Slot", "A color of your own; a gradient runs along the row");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    internal class Row(id: String, name: String, description: String, private val widget: Supplier<Widget>) : WidgetSetting(id, name, description) {
        override fun createWidget(): Widget {
            val w = widget.get()
            if (w is RowWidget) w.row = this
            return w
        }
    }

    companion object {
        private const val OPAQUE = -16777216

        @JvmStatic
        fun forgeHeightsForTest(): String = GuiIngameForge.left_height.toString() + " / " + GuiIngameForge.right_height

        private fun colorChoice(id: String, name: String, description: String, visible: BooleanSupplier): ModeSetting<IconColor> =
            ModeSetting(id, name, description, IconColor::class.java, IconColor.CLASSIC)
                .visibleWhen<ModeSetting<IconColor>>(visible)
                .keywords<ModeSetting<IconColor>>("color", "colour")

        private fun colorSlot(id: String, name: String, description: String, a: Int, b: Int, choice: ModeSetting<IconColor>, visible: BooleanSupplier): ColorSetting =
            ColorSetting(id, name, description, ColorSetting.Mode.STATIC, a, b, 1.0)
                .skipSetAll()
                .visibleWhen<ColorSetting>(BooleanSupplier { visible.getAsBoolean() && choice.get() == IconColor.SLOT })

        private fun fillRow(row: IntArray, choice: IconColor, slot: ColorSetting, classic: Int, accent: Int) {
            for (i in row.indices) {
                row[i] = when (choice) {
                    IconColor.ACCENT -> accent
                    IconColor.SLOT -> slot.getColor(i.toFloat() / (row.size - 1).toFloat()) or OPAQUE
                    IconColor.CLASSIC -> classic
                }
            }
        }
    }
}
