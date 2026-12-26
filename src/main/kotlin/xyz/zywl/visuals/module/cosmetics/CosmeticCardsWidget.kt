/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class CosmeticCardsWidget<E : Enum<E>>(private val slot: CosmeticSlot<E>) : Widget(), SearchList {
    private val values = slot.picker.values
    private val cardHover = FloatArray(values.size)
    private val cells = IntArray(values.size)
    private val onScreen = ArrayList<Int>()
    private val uv = FloatArray(4)
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun columns(): Int {
        if (Density.dense()) return if (w >= 420.0f) 4 else if (w >= 280.0f) 3 else 2
        val least = TILE_W * Density.cardScale()
        val most = if (Density.compact()) 4 else 3
        return Math.max(2, Math.min(most, ((w + GAP) / (least + GAP)).toInt()))
    }

    private fun tileW(): Float = (w - GAP * (columns() - 1)) / columns()

    private fun tileH(): Float =
        if (Density.dense()) Density.textCardH(44.0f)
        else Math.round(tileW() * (if (Density.compact()) 0.74f else 0.82f)).toFloat()

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(place: Int): Int = shown?.get(place) ?: place

    private fun placeOf(value: Int): Int = shown?.indexOf(value) ?: value

    override fun height(): Float {
        val rows = (count() + columns() - 1) / columns()
        return if (rows == 0) 0.0f else rows * tileH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = slot.picker.isVisible

    private fun tileX(place: Int): Float = x + (place % columns()) * (tileW() + GAP)

    private fun tileY(place: Int): Float = y + (place / columns()) * (tileH() + GAP)

    private fun under(mx: Float, my: Float): Int {
        if (!contains(mx, my)) return -1
        for (place in 0 until count()) {
            val tx = tileX(place)
            val ty = tileY(place)
            if (mx >= tx && mx < tx + tileW() && my >= ty && my < ty + tileH()) return valueAt(place)
        }
        return -1
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val dense = Density.dense()
        val tw = tileW()
        val th = tileH()
        val at = placeOf(slot.picker.index)
        if (at >= 0) {
            val targetX = tileX(at)
            val targetY = tileY(at) - y
            selX = if (selX < 0.0f) targetX else Easing.approach(selX, targetX, 18.0f, dt)
            selY = if (selY < 0.0f) targetY else Easing.approach(selY, targetY, 18.0f, dt)
        }
        val iw = if (dense) thumbW() else tw
        val ih = if (dense) thumbH() else th
        onScreen.clear()
        for (place in 0 until count()) {
            val ix = if (dense) tileX(place) + 3.0f else tileX(place)
            val iy = if (dense) tileY(place) + 2.0f else tileY(place)
            if (!Ui.clippedOut(ix, iy, iw, ih)) onScreen.add(valueAt(place))
        }
        val hovered = under(mx, my)
        for (i in values.indices) cardHover[i] = Easing.approach(cardHover[i], if (i == hovered) 1.0f else 0.0f, 16.0f, dt)
        val atlas = slot.module.previews().drawCards(slot, onScreen, Math.max(16, Math.round(iw * Ui.px)), Math.max(16, Math.round(ih * Ui.px)), cells)
        if (dense) renderList(accent, at, atlas) else renderTiles(accent, at, atlas)
    }

    private fun picture(atlas: Int, i: Int, px: Float, py: Float, pw: Float, ph: Float, radius: Float) {
        if (atlas > 0 && cells[i] >= 0) {
            slot.module.previews().cellUv(cells[i], uv)
            Ui.roundedImage(atlas, px, py, pw, ph, radius, uv[0], uv[1], uv[2], uv[3], -1)
        } else {
            Ui.gradientV(px, py, pw, ph, radius, STAGE_TOP, STAGE_HORIZON)
        }
    }

    private fun renderTiles(accent: Int, at: Int, atlas: Int) {
        val compact = Density.compact()
        val tw = tileW()
        val th = tileH()
        if (at >= 0) Ui.glow(selX + tw / 2.0f, y + selY + th / 2.0f, tw * 1.35f, ColorUtil.withAlpha(accent, 0.24f))
        val picked = slot.picker.index
        for (place in 0 until count()) {
            val i = valueAt(place)
            val tx = tileX(place)
            val ty = tileY(place)
            picture(atlas, i, tx, ty, tw, th, RADIUS)
            if (cardHover[i] > 0.01f) Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.07f * cardHover[i]))
            val shadeTop = ty + th * 0.56f
            Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, SHADE)
            val dot = slot.styleAt(i).swatch()
            val ns = if (compact) 7.8f else 9.2f
            val ds = 7.0f
            val nameY = if (compact) ty + th - ns - 5.0f else ty + th - ns - ds - 8.0f
            val dx = tx + 9.0f
            val dy = nameY + ns / 2.0f + 0.5f
            Ui.glow(dx, dy, 14.0f, ColorUtil.withAlpha(dot, if (i == picked) 0.6f else 0.35f))
            Ui.circle(dx, dy, if (compact) 2.4f else 2.8f, dot)
            Ui.textBold(
                Ui.ellipsize(slot.title(i), ns, tw - 24.0f, true), tx + 16.0f, nameY, ns,
                if (i == picked) -1 else ColorUtil.lerp(NAME, -1, cardHover[i]),
            )
            if (!compact) {
                Ui.text(Ui.ellipsize(slot.about(i), ds, tw - 14.0f, false), tx + 7.0f, ty + th - ds - 5.0f, ds, if (i == picked) ABOUT_PICKED else ABOUT)
            }
            Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (i == picked) 0 else 0x24FFFFFF)
        }
        if (at >= 0) Ui.accentOutline(selX - 1.5f, y + selY - 1.5f, tw + 3.0f, th + 3.0f, 8.5f, 1.4f, accent)
    }

    private fun renderList(accent: Int, at: Int, atlas: Int) {
        val tw = tileW()
        val th = tileH()
        for (place in 0 until count()) {
            val i = valueAt(place)
            Ui.surface(tileX(place), tileY(place), tw, th, RADIUS, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, cardHover[i]))
        }
        if (at >= 0) {
            Ui.roundRect(selX, y + selY, tw, th, RADIUS, Theme.ACCENT_SOFT)
            Ui.accentOutline(selX, y + selY, tw, th, RADIUS, 1.1f, accent)
        }
        val picked = slot.picker.index
        val pw = thumbW()
        for (place in 0 until count()) {
            val i = valueAt(place)
            val cx = tileX(place)
            val cy = tileY(place)
            picture(atlas, i, cx + 3.0f, cy + 2.0f, pw, thumbH(), 3.0f)
            val dx = cx + pw + 9.0f
            val dy = cy + th / 2.0f
            Ui.circle(dx, dy, 2.4f, slot.styleAt(i).swatch())
            val ns = 7.8f
            Ui.textBold(
                Ui.ellipsize(slot.title(i), ns, cx + tw - 6.0f - dx - 5.0f, true), dx + 5.0f, dy - ns / 2.0f - 0.5f, ns,
                if (i == picked) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.3f + 0.7f * cardHover[i]),
            )
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val i = under(mx, my)
        if (i < 0) return true
        slot.wear(i)
        ModSounds.gui(Sfx.SELECT)
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        val i = under(mx, my)
        if (i < 0) return null
        return if (i == slot.picker.index && slot.on) slot.about(i) + ". You are wearing it." else slot.about(i) + ". Click to wear it."
    }

    override fun searchItems(out: SearchList.Items) {
    }

    override fun searchFilter(keys: Set<Any>?) {
        shown = if (keys == null) null else values.indices.filter { keys.contains(values[it]) }.toIntArray()
    }

    override fun reveal(key: Any?): Float {
        val place = placeOf(values.indexOfFirst { it === key }.also { if (it < 0) return -1.0f })
        return if (place < 0) -1.0f else (place / columns()) * (tileH() + GAP)
    }

    override fun revealHeight(key: Any?): Float = tileH()

    override fun searchVersion(): Int = 0

    private companion object {
        const val GAP = 6.0f
        const val TILE_W = 118.0f
        const val RADIUS = 7.0f
        const val STAGE_TOP = -15394262
        const val STAGE_HORIZON = -13221010
        const val SHADE = -805306368
        const val NAME = -1907990
        const val ABOUT = -1325400065
        const val ABOUT_PICKED = -419430401

        fun thumbH(): Float = Density.textCardH(44.0f) - 4.0f

        fun thumbW(): Float = Math.round(thumbH() * 1.4f).toFloat()
    }
}
