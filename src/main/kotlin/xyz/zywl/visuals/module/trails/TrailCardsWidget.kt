/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class TrailCardsWidget(private val module: TrailsModule) : Widget(), SearchList {
    private val values = TrailStyle.entries
    private val cardHover = FloatArray(values.size)
    private val knob = FloatArray(values.size) { -1.0f }
    private val cells = IntArray(values.size)
    private val onScreen = ArrayList<TrailStyle>()
    private val uv = FloatArray(4)
    private var selX = -1.0f
    private var selY = -1.0f
    private var combineShown = -1.0f
    private var shown: IntArray? = null
    private var refusedAt = 0L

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
        return (w - GAP * (cols - 1)) / cols
    }

    private fun tileH(): Float =
        if (Density.dense()) Density.textCardH(44.0f) else Math.round(tileW() * (if (Density.compact()) 0.6f else 0.66f)).toFloat()

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int = shown?.get(slot) ?: slot

    private fun slotOf(value: Int): Int = shown?.indexOf(value) ?: value

    override fun height(): Float {
        val rows = (count() + columns() - 1) / columns()
        return if (rows == 0) 0.0f else rows * tileH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = module.style.isVisible

    private fun tileX(slot: Int): Float = x + (slot % columns()) * (tileW() + GAP)

    private fun tileY(slot: Int): Float = y + (slot / columns()) * (tileH() + GAP)

    private fun switchX(slot: Int): Float = tileX(slot) + tileW() - (if (Density.dense()) 6.0f else 7.0f) - switchW()

    private fun switchY(slot: Int): Float =
        if (Density.dense()) tileY(slot) + (tileH() - switchH()) / 2.0f else tileY(slot) + 7.0f

    private fun onSwitch(slot: Int, mx: Float, my: Float): Boolean {
        if (!module.combine.get()) return false
        val sx = switchX(slot)
        val sy = switchY(slot)
        return mx >= sx - 4.0f && mx < sx + switchW() + 4.0f && my >= sy - 4.0f && my < sy + switchH() + 4.0f
    }

    private fun runs(type: TrailStyle): Boolean =
        if (module.combine.get()) module.getStyle(type).on.get() else module.style.get() == type

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val dense = Density.dense()
        val tw = tileW()
        val th = tileH()
        val combine = module.combine.get()
        val pickedStyle = module.style.get()
        if (pickedStyle.isNew()) MenuMemory.markSeen("card.trails.${pickedStyle.name}")
        val combineTarget = if (combine) 1.0f else 0.0f
        combineShown = if (combineShown < 0.0f) combineTarget else Easing.approach(combineShown, combineTarget, 14.0f, dt)
        val selectedSlot = slotOf(module.style.index)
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
        val picked = module.style.index
        for (s in 0 until count()) {
            val i = valueAt(s)
            val type = values[i]
            val style = module.getStyle(type)
            val tx = tileX(s)
            val ty = tileY(s)
            val over = mx >= tx && mx < tx + tw && my >= ty && my < ty + th
            cardHover[i] = Easing.approach(cardHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val runs = runs(type)
            updateKnob(i, style.on.get(), dt)
            val tint = if (!module.combine.get() || runs) -1 else DIMMED
            if (atlas > 0 && cells[i] >= 0) {
                module.previews().cellUv(cells[i], uv)
                Ui.roundedImage(atlas, tx, ty, tw, th, RADIUS, uv[0], uv[1], uv[2], uv[3], tint)
            } else {
                Ui.gradientV(tx, ty, tw, th, RADIUS, -15723493, -15065305)
            }
            if (cardHover[i] > 0.01f) {
                Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.07f * cardHover[i]))
            }
            val tag = type.tag()
            val ts = if (compact) 5.4f else 6.0f
            val pw = Ui.widthBold(tag, ts) + 8.0f
            val ph = if (compact) 9.5f else 11.0f
            Ui.roundRect(tx + 6.0f, ty + 6.0f, pw, ph, ph / 2.0f, -1728053248)
            Ui.textMiddle(tag, tx + 10.0f, ty + 6.0f + ph / 2.0f, ts, if (i == picked) -1 else -788529153, true)
            if (isNew(type)) {
                val nw = Ui.widthBold("NEW", ts) + 8.0f
                val nx = tx + 6.0f + pw + 4.0f
                Ui.roundRect(nx, ty + 6.0f, nw, ph, ph / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle("NEW", nx + 4.0f, ty + 6.0f + ph / 2.0f, ts, -1, true)
            }
            val shadeTop = ty + th * 0.48f
            Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, -805306368)
            val dot = style.color.displayColor or OPAQUE
            val ns = if (compact) 7.8f else 9.2f
            val ds = 7.0f
            val nameY = if (compact) ty + th - ns - 5.0f else ty + th - ns - ds - 8.0f
            val dx = tx + 9.0f
            val dy = nameY + ns / 2.0f + 0.5f
            if (runs) Ui.glow(dx, dy, 14.0f, ColorUtil.withAlpha(dot, 0.55f))
            Ui.circle(dx, dy, if (compact) 2.4f else 2.8f, if (runs) dot else ColorUtil.withAlpha(dot, 0.5f))
            val nameColor = when {
                i == picked -> -1
                runs -> ColorUtil.lerp(-1907990, -1, cardHover[i])
                else -> -4934466
            }
            Ui.textBold(Ui.ellipsize(type.displayName(), ns, tw - 24.0f, true), tx + 16.0f, nameY, ns, nameColor)
            if (!compact) {
                Ui.text(
                    Ui.ellipsize(type.description(), ds, tw - 14.0f, false), tx + 7.0f, ty + th - ds - 5.0f, ds,
                    if (i == picked) -419430401 else -1325400065
                )
            }
            if (combineShown > 0.01f) {
                val sw = switchW()
                val sh = switchH()
                val sx = switchX(s)
                val sy = switchY(s)
                Ui.pushAlpha(combineShown)
                Ui.roundRect(sx - 3.0f, sy - 3.0f, sw + 6.0f, sh + 6.0f, (sh + 6.0f) / 2.0f, -1946157056)
                ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[i], dot)
                Ui.popAlpha()
            }
            Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (i == picked) 0 else 0x24FFFFFF)
        }
        if (selectedSlot >= 0) Ui.accentOutline(selX - 1.5f, y + selY - 1.5f, tw + 3.0f, th + 3.0f, 8.5f, 1.4f, accent)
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
        val picked = module.style.index
        val combine = module.combine.get()
        val pw = thumbW()
        val ph = thumbH()
        for (s in 0 until count()) {
            val i = valueAt(s)
            val type = values[i]
            val style = module.getStyle(type)
            val cx = tileX(s)
            val cy = tileY(s)
            val runs = runs(type)
            updateKnob(i, style.on.get(), dt)
            val px = cx + 3.0f
            val py = cy + 2.0f
            if (atlas > 0 && cells[i] >= 0) {
                module.previews().cellUv(cells[i], uv)
                Ui.roundedImage(atlas, px, py, pw, ph, 3.0f, uv[0], uv[1], uv[2], uv[3], if (!combine || runs) -1 else DIMMED)
            } else {
                Ui.roundRect(px, py, pw, ph, 3.0f, -15723493)
            }
            val dot = style.color.displayColor or OPAQUE
            val sw = switchW()
            val sh = switchH()
            val sx = switchX(s)
            val sy = switchY(s)
            val dx = px + pw + 6.0f
            val dy = cy + th / 2.0f
            Ui.circle(dx, dy, 2.4f, if (runs) dot else ColorUtil.withAlpha(dot, 0.45f))
            val right = if (combine) sx - 5.0f else cx + tw - 6.0f
            val ts = 5.6f
            var tagW = Ui.widthBold(type.tag(), ts)
            Ui.textMiddle(type.tag(), right - tagW, dy, ts, Theme.TEXT_MUTED, true)
            if (combine) ToggleWidget.drawSwitch(sx, sy, sw, sh, knob[i], dot)

            val textX = dx + 5.0f
            val ns = 7.8f
            val nts = 5.4f
            val nw = Ui.widthBold("NEW", nts) + 6.0f
            val nh = 9.0f
            if (isNew(type) && right - tagW - nw - 5.0f - 6.0f - textX >= Ui.widthBold("Ww\u2026", ns)) {
                val nx = right - tagW - 5.0f - nw
                Ui.roundRect(nx, dy - nh / 2.0f, nw, nh, nh / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
                Ui.textMiddle("NEW", nx + 3.0f, dy, nts, -1, true)
                tagW += nw + 5.0f
            }
            val room = right - tagW - 6.0f - textX
            if (room >= Ui.widthBold("\u2026", ns)) {
                Ui.textBold(
                    Ui.ellipsize(type.displayName(), ns, room, true), textX, dy - ns / 2.0f - 0.5f, ns,
                    if (i == picked) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.3f + 0.7f * cardHover[i])
                )
            }
        }
    }

    private fun updateKnob(i: Int, on: Boolean, dt: Float) {
        val target = if (on) 1.0f else 0.0f
        knob[i] = if (knob[i] < 0.0f) target else Easing.approach(knob[i], target, 18.0f, dt)
    }

    private fun cardAt(mx: Float, my: Float): Int {
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val cx = tileX(s)
            val cy = tileY(s)
            if (mx >= cx && mx < cx + tw && my >= cy && my < cy + th) return s
        }
        return -1
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val s = cardAt(mx, my)
        if (s < 0) return true
        val i = valueAt(s)
        if (onSwitch(s, mx, my)) {
            val was = module.getStyle(values[i]).on.get()
            if (module.togglePill(values[i])) {
                ModSounds.toggle(!was)
            } else {
                refusedAt = ClientClock.millis()
                ModSounds.gui(Sfx.ERROR)
            }
        } else {
            module.style.index = i
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val s = cardAt(mx, my)
        if (s < 0) return null
        val type = values[valueAt(s)]
        if (onSwitch(s, mx, my)) {
            val on = module.getStyle(type).on.get()
            if (refusedAt != 0L && ClientClock.millis() - refusedAt < 2500L) {
                return if (on) "At least one style runs: switch another one on first" else "Up to 3 styles at once: switch one off first"
            }
            return if (on) "Stop ${type.displayName()} (the others go on)" else "Run ${type.displayName()} with the others (up to 3 at once)"
        }
        val category = if (type.isPath()) "Path: one shape along your path" else "Emitter: drops pieces along the way"
        return "${type.description()}. $category. Click for its settings."
    }

    override fun searchItems(out: SearchList.Items) {}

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
        if (key !is TrailStyle) return -1.0f
        val slot = slotOf(key.ordinal)
        return if (slot < 0) -1.0f else (slot / columns()) * (tileH() + GAP)
    }

    override fun revealHeight(key: Any?): Float = tileH()

    override fun searchVersion(): Int = 0

    private companion object {
        const val GAP = 6.0f
        const val TILE_W = 126.0f
        const val RADIUS = 7.0f
        const val DIMMED = -6645086
        const val OPAQUE = -0x1000000

        fun thumbH(): Float = Density.textCardH(44.0f) - 4.0f

        fun thumbW(): Float = Math.round(thumbH() * 1.8f).toFloat()

        fun switchW(): Float = if (Density.compact()) 20.0f else 24.0f

        fun switchH(): Float = if (Density.compact()) 11.0f else 13.0f

        fun isNew(t: TrailStyle): Boolean = t.isNew() && !MenuMemory.seen("card.trails.${t.name}")
    }
}
