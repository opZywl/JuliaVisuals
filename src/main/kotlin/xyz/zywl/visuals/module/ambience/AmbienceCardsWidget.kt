/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuNav
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class AmbienceCardsWidget(private val module: AmbienceModule) : Widget(), SearchList {
    private val values = AmbientStyle.values()
    private val cardHover = FloatArray(values.size)
    private val knob = FloatArray(values.size) { -1.0f }
    private val cells = IntArray(values.size)
    private val onScreen = ArrayList<AmbientStyle>()
    private val uv = FloatArray(4)
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun columns(): Int {
        if (Density.dense()) {
            return when {
                w >= 420.0f -> 4
                w >= 280.0f -> 3
                else -> 2
            }
        }
        val min = TILE_W * Density.cardScale()
        val most = if (Density.compact()) 4 else 3
        return Math.max(2, Math.min(most, ((w + GAP) / (min + GAP)).toInt()))
    }

    private fun tileW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1).toFloat()) / cols.toFloat()
    }

    private fun tileH(): Float =
        if (Density.dense()) Density.textCardH(44.0f)
        else Math.round(tileW() * if (Density.compact()) 0.52f else 0.56f).toFloat()

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int = shown?.get(slot) ?: slot

    private fun slotOf(value: Int): Int = shown?.indexOf(value) ?: value

    override fun height(): Float {
        val rows = (count() + columns() - 1) / columns()
        return if (rows == 0) 0.0f else rows.toFloat() * tileH() + (rows - 1).toFloat() * GAP + 4.0f
    }

    private fun tileX(slot: Int): Float = x + (slot % columns()).toFloat() * (tileW() + GAP)

    private fun tileY(slot: Int): Float = y + (slot / columns()).toFloat() * (tileH() + GAP)

    private fun switchX(slot: Int): Float =
        tileX(slot) + tileW() - (if (Density.dense()) 6.0f else 7.0f) - switchW()

    private fun switchY(slot: Int): Float =
        if (Density.dense()) tileY(slot) + (tileH() - switchH()) / 2.0f else tileY(slot) + 7.0f

    private fun onSwitch(slot: Int, mx: Float, my: Float): Boolean {
        val sx = switchX(slot)
        val sy = switchY(slot)
        return mx >= sx - 4.0f && mx < sx + switchW() + 4.0f && my >= sy - 4.0f && my < sy + switchH() + 4.0f
    }

    private fun live(style: AmbientStyleBase): Boolean = style.isOn() && module.isEnabled

    private fun animateSwitch(i: Int, style: AmbientStyleBase, dt: Float) {
        val target = if (style.isOn()) 1.0f else 0.0f
        knob[i] = if (knob[i] < 0.0f) target else Easing.approach(knob[i], target, 18.0f, dt)
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val dense = Density.dense()
        val tw = tileW()
        val th = tileH()
        val selectedSlot = slotOf(module.editing.get().ordinal)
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
            if (!Ui.clippedOut(ix, iy, iw, ih)) onScreen.add(values[valueAt(s)])
        }
        val atlas = module.previews.drawCards(onScreen, Math.max(16, Math.round(iw * Ui.px)),
            Math.max(16, Math.round(ih * Ui.px)), cells)
        if (dense) renderList(mx, my, dt, accent, selectedSlot, atlas)
        else renderTiles(mx, my, dt, accent, selectedSlot, atlas)
    }

    private fun renderTiles(mx: Float, my: Float, dt: Float, accent: Int, selectedSlot: Int, atlas: Int) {
        val compact = Density.compact()
        val tw = tileW()
        val th = tileH()
        if (selectedSlot >= 0) {
            Ui.glow(selX + tw / 2.0f, y + selY + th / 2.0f, tw * 1.35f, ColorUtil.withAlpha(accent, 0.24f))
        }
        val open = module.editing.get().ordinal
        for (s in 0 until count()) {
            val i = valueAt(s)
            val st = module.style(values[i])
            val tx = tileX(s)
            val ty = tileY(s)
            val over = mx >= tx && mx < tx + tw && my >= ty && my < ty + th
            cardHover[i] = Easing.approach(cardHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val live = live(st)
            animateSwitch(i, st, dt)
            val tint = if (live) -1 else DIMMED
            if (atlas > 0 && cells[i] >= 0) {
                module.previews.cellUv(cells[i], uv)
                Ui.roundedImage(atlas, tx, ty, tw, th, RADIUS, uv[0], uv[1], uv[2], uv[3], tint)
            } else {
                val shade = if (live) 1.0f else 0.45f
                Ui.gradientV(tx, ty, tw, th, RADIUS, ColorUtil.shade(-15723493, shade), ColorUtil.shade(-15065305, shade))
            }
            if (cardHover[i] > 0.01f) {
                Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.07f * cardHover[i]))
            }
            val shadeTop = ty + th * 0.42f
            Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, -805306368)
            val dot = st.color.displayColor or 0xFF000000.toInt()
            val ns = if (compact) 7.8f else 9.2f
            val ds = 7.0f
            val nameY = if (compact) ty + th - ns - 5.0f else ty + th - ns - ds - 8.0f
            val dx = tx + 9.0f
            val dy = nameY + ns / 2.0f + 0.5f
            if (knob[i] > 0.01f) Ui.glow(dx, dy, 14.0f, ColorUtil.withAlpha(dot, 0.55f * knob[i]))
            Ui.circle(dx, dy, if (compact) 2.4f else 2.8f,
                ColorUtil.lerp(ColorUtil.withAlpha(dot, 0.5f), dot, knob[i]))
            val nameColor = when {
                i == open -> -1
                live -> ColorUtil.lerp(-1907990, -1, cardHover[i])
                else -> -4934466
            }
            Ui.textBold(Ui.ellipsize(values[i].displayName(), ns, tw - 24.0f, true), tx + 16.0f, nameY, ns, nameColor)
            if (!compact) {
                Ui.text(Ui.ellipsize(values[i].description(), ds, tw - 14.0f, false),
                    tx + 7.0f, ty + th - ds - 5.0f, ds, if (i == open) -419430401 else -1325400065)
            }
            val sw = switchW()
            val sh = switchH()
            val sx = switchX(s)
            val sy = switchY(s)
            Ui.roundRect(sx - 3.0f, sy - 3.0f, sw + 6.0f, sh + 6.0f, (sh + 6.0f) / 2.0f, -1946157056)
            ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[i], dot)
            Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (i == open) 0 else 0x24FFFFFF)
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
        val open = module.editing.get().ordinal
        val pw = thumbW()
        val ph = thumbH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val st = module.style(values[i])
            val cx = tileX(s)
            val cy = tileY(s)
            val live = live(st)
            animateSwitch(i, st, dt)
            val px = cx + 3.0f
            val py = cy + 2.0f
            if (atlas > 0 && cells[i] >= 0) {
                module.previews.cellUv(cells[i], uv)
                Ui.roundedImage(atlas, px, py, pw, ph, 3.0f, uv[0], uv[1], uv[2], uv[3], if (live) -1 else DIMMED)
            } else {
                Ui.roundRect(px, py, pw, ph, 3.0f, ColorUtil.shade(-15723493, if (live) 1.0f else 0.45f))
            }
            val dot = st.color.displayColor or 0xFF000000.toInt()
            val sw = switchW()
            val sh = switchH()
            val sx = switchX(s)
            val sy = switchY(s)
            val dx = px + pw + 6.0f
            val dy = sy + sh / 2.0f
            Ui.circle(dx, dy, 2.4f, ColorUtil.lerp(ColorUtil.withAlpha(dot, 0.45f), dot, knob[i]))
            ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[i], dot)
            val textX = dx + 5.0f
            val ns = 7.8f
            val nameColor = if (live || i == open) Theme.TEXT
                else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.3f + 0.7f * cardHover[i])
            Ui.textBold(Ui.ellipsize(values[i].displayName(), ns, sx - textX - 5.0f, true),
                textX, dy - ns / 2.0f - 0.5f, ns, nameColor)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val value = values[valueAt(s)]
            val cx = tileX(s)
            val cy = tileY(s)
            if (!(mx >= cx && mx < cx + tw && my >= cy && my < cy + th)) continue
            if (onSwitch(s, mx, my)) {
                module.style(value).on.toggle()
                ModSounds.toggle(module.style(value).on.get())
            } else {
                module.editing.set(value)
                if (!MenuNav.openStylePage(module, module.style(value))) ModSounds.gui(Sfx.SELECT)
            }
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val value = values[valueAt(s)]
            val cx = tileX(s)
            val cy = tileY(s)
            if (!(mx >= cx && mx < cx + tw && my >= cy && my < cy + th)) continue
            val st = module.style(value)
            if (onSwitch(s, mx, my)) {
                val prefix = if (st.isOn()) "Switch " else "Switch on "
                val suffix = if (st.isOn()) " off" else ""
                return "$prefix${value.displayName()}$suffix (several styles can be on at once)"
            }
            return "${value.description()}. Click for its settings."
        }
        return null
    }

    override fun searchItems(out: SearchList.Items) {
        for (value in values) out.item(value, value.displayName(), value.description())
    }

    override fun searchFilter(keys: Set<Any>?) {
        if (keys == null) {
            shown = null
            return
        }
        var n = 0
        val idx = IntArray(values.size)
        for (i in values.indices) {
            if (keys.contains(values[i])) idx[n++] = i
        }
        shown = idx.copyOf(n)
    }

    override fun reveal(key: Any?): Float {
        if (key !is AmbientStyle) return -1.0f
        val slot = slotOf(key.ordinal)
        return if (slot < 0) -1.0f else (slot / columns()).toFloat() * (tileH() + GAP)
    }

    override fun revealHeight(key: Any?): Float = tileH()

    override fun searchVersion(): Int = 0

    private companion object {
        const val GAP = 6.0f
        const val TILE_W = 126.0f
        const val RADIUS = 7.0f
        const val SWITCH_W = 24.0f
        const val SWITCH_H = 13.0f
        const val DIMMED = -6645086

        fun thumbH(): Float = Density.textCardH(44.0f) - 4.0f

        fun thumbW(): Float = Math.round(thumbH() * 2.2f).toFloat()

        fun switchW(): Float = if (Density.compact()) 20.0f else SWITCH_W

        fun switchH(): Float = if (Density.compact()) 11.0f else SWITCH_H
    }
}
