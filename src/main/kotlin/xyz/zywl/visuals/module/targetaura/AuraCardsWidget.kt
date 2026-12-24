/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class AuraCardsWidget(private val module: TargetAuraModule) : Widget(), SearchList {
    private val values = EffectType.values()
    private val cardHover = FloatArray(values.size)
    private val cells = IntArray(values.size)
    private val onScreen = ArrayList<EffectType>()
    private val uv = FloatArray(4)
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun columns(): Int {
        if (Density.dense()) {
            return if (w >= 420.0f) 4 else if (w >= 280.0f) 3 else 2
        }
        val min = TILE_W * Density.cardScale()
        val most = if (Density.compact()) 4 else 3
        return Math.max(2, Math.min(most, ((w + GAP) / (min + GAP)).toInt()))
    }

    private fun tileW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1)) / cols
    }

    private fun tileH(): Float =
        if (Density.dense()) Density.textCardH(44.0f)
        else Math.round(tileW() * (if (Density.compact()) 0.68f else 0.74f)).toFloat()

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int = shown?.get(slot) ?: slot

    private fun slotOf(value: Int): Int = shown?.indexOf(value) ?: value

    override fun height(): Float {
        val rows = (count() + columns() - 1) / columns()
        return if (rows == 0) 0.0f else rows * tileH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = module.effect.isVisible

    private fun tileX(slot: Int): Float = x + (slot % columns()) * (tileW() + GAP)

    private fun tileY(slot: Int): Float = y + (slot / columns()) * (tileH() + GAP)

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val dense = Density.dense()
        val tw = tileW()
        val th = tileH()
        val picked = module.effect.get()
        if (picked.isNew()) {
            MenuMemory.markSeen(seenKey(picked))
        }
        val selectedSlot = slotOf(picked.ordinal)
        if (selectedSlot >= 0) {
            val targetX = tileX(selectedSlot)
            val targetY = tileY(selectedSlot) - y
            selX = if (selX < 0.0f) targetX else Easing.approach(selX, targetX, 18.0f, dt)
            selY = if (selY < 0.0f) targetY else Easing.approach(selY, targetY, 18.0f, dt)
        }
        val iw = if (dense) thumbW() else tw
        val ih = if (dense) thumbH() else th
        onScreen.clear()
        for (s in 0 until count()) {
            val ix = if (dense) tileX(s) + 3.0f else tileX(s)
            val iy = if (dense) tileY(s) + 2.0f else tileY(s)
            if (Ui.clippedOut(ix, iy, iw, ih)) continue
            onScreen.add(values[valueAt(s)])
        }
        val atlas = module.previews().drawCards(onScreen, Math.max(16, Math.round(iw * Ui.px)), Math.max(16, Math.round(ih * Ui.px)), cells)
        if (dense) {
            renderList(mx, my, dt, accent, selectedSlot, atlas)
        } else {
            renderTiles(mx, my, dt, accent, selectedSlot, atlas)
        }
    }

    private fun renderTiles(mx: Float, my: Float, dt: Float, accent: Int, selectedSlot: Int, atlas: Int) {
        val compact = Density.compact()
        val tw = tileW()
        val th = tileH()
        if (selectedSlot >= 0) {
            Ui.glow(selX + tw / 2.0f, y + selY + th / 2.0f, tw * 1.35f, ColorUtil.withAlpha(accent, 0.24f))
        }
        val picked = module.effect.index
        for (s in 0 until count()) {
            val i = valueAt(s)
            val type = values[i]
            val tx = tileX(s)
            val ty = tileY(s)
            val over = mx >= tx && mx < tx + tw && my >= ty && my < ty + th
            cardHover[i] = Easing.approach(cardHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (atlas > 0 && cells[i] >= 0) {
                module.previews().cellUv(cells[i], uv)
                Ui.roundedImage(atlas, tx, ty, tw, th, RADIUS, uv[0], uv[1], uv[2], uv[3], -1)
            } else {
                Ui.gradientV(tx, ty, tw, th, RADIUS, -15394262, -14011568)
            }
            if (cardHover[i] > 0.01f) {
                Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.07f * cardHover[i]))
            }
            if (isNew(type)) {
                val ts = if (compact) 5.4f else 6.0f
                val pw = Ui.widthBold("NEW", ts) + 8.0f
                val ph = if (compact) 9.5f else 11.0f
                Ui.roundRect(tx + 6.0f, ty + 6.0f, pw, ph, ph / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle("NEW", tx + 10.0f, ty + 6.0f + ph / 2.0f, ts, -1, true)
            }
            val shadeTop = ty + th * 0.5f
            Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, -805306368)
            val dot = module.getEffect(type).color.displayColor or -0x1000000
            val ns = if (compact) 7.8f else 9.2f
            val ds = 7.0f
            val nameY = if (compact) ty + th - ns - 5.0f else ty + th - ns - ds - 8.0f
            val dx = tx + 9.0f
            val dy = nameY + ns / 2.0f + 0.5f
            Ui.glow(dx, dy, 14.0f, ColorUtil.withAlpha(dot, if (i == picked) 0.6f else 0.35f))
            Ui.circle(dx, dy, if (compact) 2.4f else 2.8f, dot)
            val nameColor = if (i == picked) -1 else ColorUtil.lerp(-1907990, -1, cardHover[i])
            Ui.textBold(Ui.ellipsize(type.displayName(), ns, tw - 24.0f, true), tx + 16.0f, nameY, ns, nameColor)
            if (!compact) {
                Ui.text(Ui.ellipsize(type.description(), ds, tw - 14.0f, false),
                    tx + 7.0f, ty + th - ds - 5.0f, ds, if (i == picked) -419430401 else -1325400065)
            }
            Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (i == picked) 0 else 0x24FFFFFF)
        }
        if (selectedSlot >= 0) {
            Ui.accentOutline(selX - 1.5f, y + selY - 1.5f, tw + 3.0f, th + 3.0f, 8.5f, 1.4f, accent)
        }
    }

    private fun renderList(mx: Float, my: Float, dt: Float, accent: Int, selectedSlot: Int, atlas: Int) {
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = tileX(s)
            val cy = tileY(s)
            val over = mx >= cx && mx < cx + tw && my >= cy && my < cy + th
            cardHover[i] = Easing.approach(cardHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(cx, cy, tw, th, RADIUS, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, cardHover[i]))
        }
        if (selectedSlot >= 0) {
            val hy = y + selY
            Ui.roundRect(selX, hy, tw, th, RADIUS, Theme.ACCENT_SOFT)
            Ui.accentOutline(selX, hy, tw, th, RADIUS, 1.1f, accent)
        }
        val picked = module.effect.index
        val pw = thumbW()
        val ph = thumbH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val type = values[i]
            val cx = tileX(s)
            val cy = tileY(s)
            val px = cx + 3.0f
            val py = cy + 2.0f
            if (atlas > 0 && cells[i] >= 0) {
                module.previews().cellUv(cells[i], uv)
                Ui.roundedImage(atlas, px, py, pw, ph, 3.0f, uv[0], uv[1], uv[2], uv[3], -1)
            } else {
                Ui.roundRect(px, py, pw, ph, 3.0f, -15394262)
            }
            val dot = module.getEffect(type).color.displayColor or -0x1000000
            val dx = px + pw + 6.0f
            val dy = cy + th / 2.0f
            Ui.circle(dx, dy, 2.4f, dot)
            var right = cx + tw - 6.0f
            if (isNew(type)) {
                val ts = 5.4f
                val nw = Ui.widthBold("NEW", ts) + 6.0f
                val nh = 9.0f
                right -= nw
                Ui.roundRect(right, dy - nh / 2.0f, nw, nh, nh / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle("NEW", right + 3.0f, dy, ts, -1, true)
                right -= 4.0f
            }
            val textX = dx + 5.0f
            val ns = 7.8f
            Ui.textBold(Ui.ellipsize(type.displayName(), ns, right - textX, true), textX, dy - ns / 2.0f - 0.5f, ns,
                if (i == picked) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.3f + 0.7f * cardHover[i]))
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = tileX(s)
            val cy = tileY(s)
            if (!(mx >= cx && mx < cx + tw && my >= cy && my < cy + th)) continue
            module.effect.index = i
            ModSounds.gui(Sfx.SELECT)
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val cx = tileX(s)
            val cy = tileY(s)
            if (!(mx >= cx && mx < cx + tw && my >= cy && my < cy + th)) continue
            return values[i].description() + ". Click for its settings."
        }
        return null
    }

    override fun searchItems(out: SearchList.Items) {
    }

    override fun searchFilter(keys: Set<Any>?) {
        if (keys == null) {
            shown = null
            return
        }
        var n = 0
        val idx = IntArray(values.size)
        for (i in values.indices) {
            if (!keys.contains(values[i])) continue
            idx[n++] = i
        }
        shown = idx.copyOf(n)
    }

    override fun reveal(key: Any?): Float {
        if (key is EffectType) {
            val slot = slotOf(key.ordinal)
            return if (slot < 0) -1.0f else (slot / columns()) * (tileH() + GAP)
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = tileH()

    override fun searchVersion(): Int = 0

    companion object {
        private const val GAP = 6.0f
        private const val TILE_W = 118.0f
        private const val RADIUS = 7.0f

        @JvmStatic
        fun seenKey(type: EffectType): String = "card.target_aura." + type.name

        @JvmStatic
        fun isNew(type: EffectType): Boolean = type.isNew() && !MenuMemory.seen(seenKey(type))

        private fun thumbH(): Float = Density.textCardH(44.0f) - 4.0f

        private fun thumbW(): Float = Math.round(thumbH() * 1.4f).toFloat()
    }
}
