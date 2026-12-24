/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.WeakHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.settings.KeyBinding
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.gui.Ui

internal class WeaponWheelContent(
    private val module: WeaponsModule,
    private val s: WheelSettings,
) : WheelContent {
    private val previous = WeakHashMap<WeaponRule, WheelSlotsSetting.Slot>()
    private var icons: WheelIcons? = null
    private val requests = Array(ATLAS_CELLS) { WheelIcons.Request() }
    private var requestCount = 0
    private val center = WheelIcons.Request()
    private val uv = FloatArray(4)
    private var litIndex = -1

    private fun icons(): WheelIcons = icons ?: module.wheelIcons().also { icons = it }

    fun slots(): List<WheelSlotsSetting.Slot> = s.slots.get()

    fun targetRule(): WeaponRule? = targetRule(false)

    fun targetRule(bow: Boolean): WeaponRule? {
        val held = held()
        val rule = module.rules.match(held)
        if (bow) {
            if (rule != null && rule.takesBows() && WeaponRule.isBow(held)) return rule
            return module.rules.get().firstOrNull { candidate ->
                candidate.kind == WeaponRule.Kind.GROUP && candidate.group == WeaponRule.Group.BOWS ||
                    candidate.kind == WeaponRule.Kind.ITEM && candidate.item == WeaponRule.BOW_ITEM
            }
        }
        if (rule != null) return rule
        return module.rules.get().firstOrNull { it.kind == WeaponRule.Kind.GROUP && it.group == WeaponRule.Group.SWORDS }
    }

    fun targetLabel(bow: Boolean): String {
        val rule = targetRule(bow)
        val group = if (bow) WeaponRule.Group.BOWS else WeaponRule.Group.SWORDS
        return if (rule == null) group.displayName + " (new rule)" else rule.targetLabel()!!
    }

    private fun isBow(slot: WheelSlotsSetting.Slot?): Boolean = slot != null && module.isBowWeapon(slot.weapon)

    fun remember(rule: WeaponRule?) {
        if (rule != null) {
            previous[rule] = WheelSlotsSetting.Slot(rule.weapon!!, rule.finish, rule.style)
        }
    }

    private fun apply(slot: WheelSlotsSetting.Slot?): Boolean {
        if (slot == null || module.library.get(slot.weapon) == null) return false
        val bow = isBow(slot)
        val rule = targetRule(bow) ?: WeaponRule.group(
            if (bow) WeaponRule.Group.BOWS else WeaponRule.Group.SWORDS, WeaponRule.VANILLA,
        ).also { module.rules.add(it) }
        if (slot.same(rule.weapon, rule.finish, rule.style)) return false
        remember(rule)
        module.rules.setWeapon(rule, slot.weapon)
        module.rules.setFinish(rule, slot.finish)
        module.rules.setStyle(rule, slot.style)
        if (!bow || WeaponRule.isBow(held())) {
            module.playDraw(module.library.get(slot.weapon))
        }
        return true
    }

    fun forgetForTest() {
        previous.clear()
    }

    override fun size(): Int = slots().size

    override fun perPage(): Int = 0

    override fun current(): Int {
        val rule = targetRule()
        val weapon = if (rule == null) WeaponRule.VANILLA else rule.weapon
        val finish = rule?.finish
        val style = rule?.style
        val list = slots()
        for (i in list.indices) {
            if (list[i].same(weapon, finish, style)) return i
        }
        for (i in list.indices) {
            if (list[i].same(weapon, finish)) return i
        }
        for (i in list.indices) {
            if (list[i].weapon == weapon) return i
        }
        return -1
    }

    override fun apply(index: Int): Boolean = index >= 0 && index < slots().size && apply(slots()[index])

    override fun swapBack(): Boolean {
        val rule = targetRule() ?: return false
        val back = previous[rule] ?: return false
        if (module.library.get(back.weapon) == null) return false
        return apply(back)
    }

    private fun def(index: Int): WeaponDef? {
        if (index < 0) {
            val rule = targetRule()
            return module.library.get(if (rule == null) WeaponRule.VANILLA else rule.weapon)
        }
        return if (index < slots().size) module.library.get(slots()[index].weapon) else null
    }

    override fun name(index: Int): String {
        val d = def(index)
        return if (d == null) {
            if (index < 0) "Missing weapon" else "Missing"
        } else {
            d.name
        }
    }

    override fun detail(index: Int): String {
        val def = def(index) ?: return ""
        if (def.isVanilla()) return "Your resource pack's item"
        val finish: WeaponOptions.Finish?
        val style: WeaponOptions.StyleChoice
        if (index < 0) {
            val rule = targetRule()
            finish = if (rule == null) null else WeaponOptions.Finish.of(rule.finish)
            style = WeaponOptions.StyleChoice.of(rule?.style)
        } else {
            finish = slots()[index].finishOrNull()
            style = slots()[index].styleChoice()
        }
        val resolved = finish ?: module.settingsOf(def).finish!!.get()
        return def.categoryName() + " \u00b7 " + resolved.displayName + " \u00b7 " +
            (if (module.pixelOf(def, style)) "Pixelated" else "HD")
    }

    override fun target(): String {
        val list = slots()
        return targetLabel(litIndex >= 0 && litIndex < list.size && isBow(list[litIndex]))
    }

    override fun usable(): Boolean = module.isEnabled

    override fun key(): KeyBinding? = s.key.binding()

    override fun pressed() {
        module.preloadWheel()
    }

    override fun lit(index: Int) {
        litIndex = index
        if (index >= 0 && index < slots().size) {
            val d = module.library.get(slots()[index].weapon)
            if (d != null && !d.isVanilla()) {
                WeaponAssets.of(d, WeaponAssets.Tier.FULL).request(module.textureSize())
            }
        }
    }

    override fun idle() {
        icons?.idle()
    }

    override fun prepare(shown: IntArray, count: Int, lit: Int, middle: Int, slotPx: Int, bigPx: Int, live: Boolean, time: Double) {
        val slots = slots()
        val liveAngle = (time * 24.0 % 360.0).toFloat()
        var n = 0
        var i = 0
        while (i < count && n < requests.size) {
            val index = shown[i++]
            if (index < 0 || index >= slots.size) continue
            val slot = slots[index]
            val request = requests[n++]
            request.def = module.library.get(slot.weapon)
            request.finish = slot.finishOrNull()
            request.pixel = module.pixelOf(request.def, slot.styleChoice())
            request.lit = index == lit
            request.angle = if (request.lit) (time * 90.0 % 360.0).toFloat() else (liveAngle + index.toFloat() * 47.0f) % 360.0f
            request.cell = index % ATLAS_CELLS
        }
        requestCount = n
        val highlighted = if (middle == -2) null else prepareCenter(slots, middle, time)
        icons().prepare(requests, n, highlighted, slotPx, bigPx, live)
    }

    private fun prepareCenter(slots: List<WheelSlotsSetting.Slot>, middle: Int, time: Double): WheelIcons.Request {
        val selected = if (middle >= 0 && middle < slots.size) slots[middle] else null
        if (selected == null) {
            val rule = targetRule()
            center.def = module.library.get(if (rule == null) WeaponRule.VANILLA else rule.weapon)
            center.finish = if (rule == null) null else WeaponOptions.Finish.of(rule.finish)
            center.pixel = module.pixelOf(center.def, WeaponOptions.StyleChoice.of(rule?.style))
        } else {
            center.def = module.library.get(selected.weapon)
            center.finish = selected.finishOrNull()
            center.pixel = module.pixelOf(center.def, selected.styleChoice())
        }
        center.angle = (time * 40.0 % 360.0).toFloat()
        center.lit = true
        return center
    }

    override fun picture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean {
        val ic = icons()
        val tex = ic.atlasTexture()
        val cell = index % ATLAS_CELLS
        var ready = false
        for (i in 0 until requestCount) {
            val r = requests[i]
            if (r.cell != cell || !r.ready || r.def == null) continue
            ready = true
            break
        }
        if (tex <= 0 || !ready) return false
        ic.cellUv(cell, uv)
        image(tex, x - size / 2.0f, y - size / 2.0f, size, size, uv[0], uv[1], uv[2], uv[3], alpha)
        return true
    }

    override fun bigPicture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean {
        val tex = icons().bigTexture()
        if (tex <= 0 || !center.ready || center.def == null) return false
        image(tex, x - size / 2.0f, y - size / 2.0f, size, size, 0.0f, 1.0f, 1.0f, 0.0f, alpha)
        return true
    }

    private companion object {
        const val ATLAS_CELLS = 32

        fun held(): ItemStack? = Minecraft.getMinecraft().thePlayer?.heldItem

        fun image(tex: Int, x: Float, y: Float, w: Float, h: Float, u0: Float, v0: Float, u1: Float, v1: Float, a: Float) {
            val c = Math.round(Math.max(0.0f, Math.min(1.0f, a)) * 255.0f)
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
            Ui.image(tex, x, y, w, h, u0, v0, u1, v1, (c shl 24) or (c shl 16) or (c shl 8) or c)
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        }
    }
}
