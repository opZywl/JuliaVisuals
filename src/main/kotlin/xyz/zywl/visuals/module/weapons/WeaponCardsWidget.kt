/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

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

internal class WeaponCardsWidget(private val module: WeaponsModule) : Widget(), SearchList {
    private val shown = ArrayList<WeaponDef>()
    private val cards = ArrayList<WeaponViews.Card>()
    private val pool = ArrayList<WeaponViews.Card>()
    private val anim = HashMap<String, FloatArray>()
    private val uv = FloatArray(4)
    private var searchKeys: Set<Any>? = null
    private var selX = -1.0f
    private var selY = -1.0f
    private var lastClickId: String? = null
    private var lastClickAt = 0L

    private fun shown(): List<WeaponDef> {
        shown.clear()
        val keys = searchKeys
        for (d in module.library.all()) {
            if (keys != null) {
                if (keys.contains(d.id)) shown.add(d)
                continue
            }
            if (!d.isVanilla && module.category != null && d.category !== module.category) continue
            shown.add(d)
        }
        return shown
    }

    private fun columns(): Int {
        val min = MIN_CARD_W * Density.cardScale()
        val most = if (Density.dense()) 6 else if (Density.compact()) 5 else 4
        return Math.max(2, Math.min(most, ((w + GAP) / (min + GAP)).toInt()))
    }

    private fun nameSize(): Float = if (Density.dense()) 7.0f else if (Density.compact()) 7.8f else NAME_SIZE

    private fun showsSub(): Boolean = !Density.dense()

    private fun cardW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1)) / cols
    }

    private fun cardH(): Float = Math.round(cardW() * ASPECT).toFloat()

    private fun cardX(slot: Int): Float = x + (slot % columns()) * (cardW() + GAP)

    private fun cardY(slot: Int): Float = y + (slot / columns()) * (cardH() + GAP)

    private fun slotAt(mx: Float, my: Float): Int {
        val cw = cardW()
        val ch = cardH()
        for (s in shown.indices) {
            if (over(mx, my, cardX(s), cardY(s), cw, ch)) return s
        }
        return -1
    }

    private fun equipButton(cx: Float, cy: Float): FloatArray {
        val bw = Ui.width("Equip", 7.6f) + 16.0f
        return floatArrayOf(cx + cardW() - bw - 6.0f, cy + 6.0f, bw, 15.0f)
    }

    private fun styleTag(cx: Float, cy: Float, tag: String): FloatArray {
        val tw = badgeW(tag)
        val th = 10.0f
        return floatArrayOf(cx + cardW() - tw - 6.0f, cy + cardH() - th - 4.0f, tw, th)
    }

    private fun overTag(d: WeaponDef, cx: Float, cy: Float, mx: Float, my: Float): Boolean {
        if (d.isVanilla || module.importStyles(d) != 0) return false
        if (d.id == WeaponsModule.tagHoverForTest) return true
        return over(mx, my, styleTag(cx, cy, "PX"))
    }

    private fun anim(d: WeaponDef): FloatArray = anim.getOrPut(d.id) { floatArrayOf(24.0f, 0.0f, 0.0f) }

    override fun height(): Float {
        val n = shown().size
        val rows = (n + columns() - 1) / columns()
        return if (rows == 0) 22.0f else rows * cardH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = !module.editing()

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val list = shown()
        if (list.isEmpty()) {
            Ui.text("No weapon matches.", x, y + 4.0f, 8.4f, Theme.TEXT_MUTED)
            return
        }
        val cols = columns()
        val cw = cardW()
        val ch = cardH()
        val selected = module.selected()
        val equipped = module.equippedId()
        val selSlot = list.indexOfLast { it.id == selected }
        if (selSlot >= 0) {
            val tx = x + (selSlot % cols) * (cw + GAP)
            val ty = (selSlot / cols) * (ch + GAP)
            selX = if (selX < 0.0f) tx else Easing.approach(selX, tx, 18.0f, dt)
            selY = if (selY < 0.0f) ty else Easing.approach(selY, ty, 18.0f, dt)
        }
        pool.addAll(cards)
        cards.clear()
        for ((s, d) in list.withIndex()) {
            val cx = cardX(s)
            val cy = cardY(s)
            val over = over(mx, my, cx, cy, cw, ch)
            val a = anim(d)
            a[1] = Easing.approach(a[1], if (over) 1.0f else 0.0f, 10.0f, dt)
            a[0] = (a[0] + dt * (IDLE_SPEED + (HOVER_SPEED - IDLE_SPEED) * a[1])) % 360.0f
            if (Ui.clippedOut(cx, cy, cw, ch)) continue
            val c = if (pool.isEmpty()) WeaponViews.Card() else pool.removeAt(pool.lastIndex)
            c.def = d
            c.angle = a[0]
            c.style = if (overTag(d, cx, cy, mx, my)) {
                if (module.pixelOf(d, WeaponOptions.StyleChoice.SECTION)) 0 else 1
            } else -1
            c.cell = -1
            cards.add(c)
        }
        val atlas = module.views().drawCards(cards, Math.round(cw * Ui.px), Math.round(ch * Ui.px))
        if (selSlot >= 0) {
            Ui.glow(selX + cw / 2.0f, y + selY + ch / 2.0f, cw * 1.35f, ColorUtil.withAlpha(accent, 0.22f))
        }
        for ((s, d) in list.withIndex()) {
            val cx = cardX(s)
            val cy = cardY(s)
            if (Ui.clippedOut(cx, cy, cw, ch)) continue
            drawCard(d, atlas, cx, cy, cw, ch, mx, my, dt, accent, d.id == selected, d.id == equipped)
        }
        if (selSlot >= 0) Ui.accentOutline(selX - 1.5f, y + selY - 1.5f, cw + 3.0f, ch + 3.0f, 8.5f, 1.4f, accent)
    }

    private fun drawCard(
        d: WeaponDef, atlas: Int, cx: Float, cy: Float, cw: Float, ch: Float, mx: Float, my: Float,
        dt: Float, accent: Int, selected: Boolean, equipped: Boolean
    ) {
        val a = anim(d)
        val hovered = over(mx, my, cx, cy, cw, ch)
        var cell = -1
        for (c in cards) if (c.def === d) cell = c.cell
        val ns = nameSize()
        val nameY = if (showsSub()) cy + ch - ns - SUB_SIZE - 11.0f else cy + ch - ns - 5.0f
        if (atlas > 0 && cell >= 0) {
            module.views().cellUv(cell, uv)
            Ui.roundedImage(atlas, cx, cy, cw, ch, RADIUS, uv[0], uv[1], uv[2], uv[3], -1)
        } else {
            Ui.gradientV(cx, cy, cw, ch, RADIUS, -13749699, -15461095)
            val top = cy + 18.0f
            val bottom = if (d.isVanilla) nameY else Math.min(nameY, styleTag(cx, cy, "PX")[1] - 1.0f)
            if (bottom - top >= 9.0f) {
                val loading = Ui.ellipsize("Loading\u2026", 7.4f, cw - 12.0f, false)
                Ui.textMiddle(loading, cx + cw / 2.0f - Ui.width(loading, 7.4f) / 2.0f, top + (bottom - top) / 2.0f, 7.4f, -1711276033, false)
            }
        }
        if (a[1] > 0.01f) Ui.roundRect(cx, cy, cw, ch, RADIUS, ColorUtil.withAlpha(-1, 0.06f * a[1]))
        val blocked = module.bowBlocked(d.id)
        if (blocked) Ui.roundRect(cx, cy, cw, ch, RADIUS, ColorUtil.withAlpha(Theme.PANEL, 0.62f))
        val shadeTop = cy + ch * 0.5f
        Ui.gradientV(cx, shadeTop, cw, cy + ch - shadeTop, RADIUS, 0, -805306368)
        val tag = if (d.isVanilla) null else module.styleTag(d)
        val textW = cw - 12.0f - (if (tag == null) 0.0f else badgeW(tag) + 4.0f)
        val nameColor = if (blocked) -6050627 else if (selected) -1 else ColorUtil.lerp(-1907990, -1, a[1])
        Ui.textBold(Ui.ellipsize(d.name, ns, if (showsSub()) cw - 12.0f else textW, true), cx + 7.0f, nameY, ns, nameColor)
        if (showsSub()) {
            val sub = d.categoryName() + if (d.isVanilla) " \u00b7 your resource pack" else ""
            Ui.text(Ui.ellipsize(sub, SUB_SIZE, textW, false), cx + 7.0f, cy + ch - SUB_SIZE - 6.0f, SUB_SIZE, -1191182337)
        }
        if (tag != null) {
            val t = styleTag(cx, cy, tag)
            badge(tag, t[0], t[1], if (overTag(d, cx, cy, mx, my)) accent or OPAQUE else -1342177280, -1)
            Ui.registerControl(t[0], t[1], t[2], t[3], tag)
        }
        var leftLimit = cx + cw - 6.0f
        if (equipped) {
            val pw = badgeW("EQUIPPED")
            badge("EQUIPPED", cx + cw - pw - 6.0f, cy + 6.0f, accent or OPAQUE, -1)
            leftLimit = cx + cw - pw - 9.0f
        } else if (a[1] > 0.02f && !blocked) {
            val b = equipButton(cx, cy)
            val overButton = over(mx, my, b)
            a[2] = Easing.approach(a[2], if (overButton) 1.0f else 0.0f, 16.0f, dt)
            Ui.pushAlpha(a[1])
            Ui.registerControl(b[0], b[1], b[2], b[3], "Equip")
            Ui.roundRect(b[0], b[1], b[2], b[3], b[3] / 2.0f, if (overButton) Theme.ACCENT_HOVER else Theme.ACCENT)
            Ui.textMiddle("Equip", b[0] + 8.0f, b[1] + b[3] / 2.0f, 7.6f, -1, true)
            Ui.popAlpha()
            leftLimit = b[0] - 3.0f
        }
        var bx = cx + 6.0f
        if (WeaponsModule.showsNew(d) && bx + badgeW("NEW") <= leftLimit) {
            bx = badge("NEW", bx, cy + 6.0f, accent or OPAQUE, -1) + 3.0f
        }
        val hand = if (d.twoHanded) "2H" else "1H"
        if (bx + badgeW(hand) <= leftLimit) {
            bx = badge(hand, bx, cy + 6.0f, -1342177280, -1) + 3.0f
            if (d.dualWield && !d.twoHanded && bx + badgeW("DUAL") <= leftLimit) {
                badge("DUAL", bx, cy + 6.0f, accent or OPAQUE, -1)
            }
        }
        if (module.settingsOf(d).isModified()) {
            val nw = Math.min(cw - 20.0f, Ui.widthBold(d.name, ns))
            Ui.circle(cx + 7.0f + nw + 6.0f, nameY + ns / 2.0f + 0.5f, 2.2f, accent or OPAQUE)
        }
        Ui.outline(cx, cy, cw, ch, RADIUS, 0.8f, if (selected) 0 else 0x24FFFFFF)
        if (hovered && selected) Ui.roundRect(cx, cy, cw, ch, RADIUS, 0x8FFFFFF)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val s = slotAt(mx, my)
        if (s < 0) return true
        val d = shown[s]
        val b = equipButton(cardX(s), cardY(s))
        val onEquip = d.id != module.equippedId() && over(mx, my, b)
        val now = System.currentTimeMillis()
        val doubleClick = d.id == lastClickId && now - lastClickAt < DOUBLE_CLICK_MS
        lastClickId = d.id
        lastClickAt = now
        module.select(d.id)
        if (d.isNew) MenuMemory.markSeen(WeaponsModule.seenKey(d))
        if (onEquip || doubleClick) {
            ModSounds.gui(if (module.equip(d.id)) Sfx.CONFIRM else Sfx.ERROR)
            lastClickId = null
        } else {
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val s = slotAt(mx, my)
        if (s < 0) return null
        val d = shown[s]
        if (overTag(d, cardX(s), cardY(s), mx, my)) {
            return if (module.pixelOf(d, WeaponOptions.StyleChoice.SECTION)) {
                "Pixelated here (its own Style or the section's Weapon Style): the picture shows it HD while you point at this"
            } else {
                "HD here (its own Style or the section's Weapon Style): the picture shows it Pixelated while you point at this"
            }
        }
        if (module.bowBlocked(d.id)) return "Bows only replace bows."
        val t = StringBuilder(if (d.description.isEmpty()) d.name else d.description)
        when {
            d.isBow -> t.append(". A bow: for bow rules (All bows, the bow item, or a name)")
            d.twoHanded -> t.append(". Two-handed")
            !d.dualWield -> t.append(". Can't be dual-wielded")
        }
        if (d.id == module.equippedId()) {
            t.append(". Used by the selected rule (").append(module.selectedRuleLabel(d)).append(")")
        } else {
            t.append(". Double-click or Equip: use it for the selected rule (").append(module.selectedRuleLabel(d)).append(")")
        }
        if (module.settingsOf(d).isModified()) t.append(". Its settings differ from its defaults")
        return t.toString()
    }

    override fun searchItems(out: SearchList.Items) {
        for (d in module.library.all()) {
            val words = ArrayList<String>()
            words.add(d.categoryName())
            words.addAll(d.tags)
            for (f in d.finishes) {
                val finish = WeaponOptions.Finish.of(f) ?: continue
                words.add(finish.displayName)
            }
            words.add(if (d.twoHanded) "two-handed" else "one-handed")
            words.add(if (d.twoHanded) "2h" else "1h")
            if (d.dualWield && !d.twoHanded) words.add("dual wield")
            out.item(d.id, d.name, d.description, *words.toTypedArray())
        }
    }

    override fun searchFilter(keys: Set<Any>?) {
        searchKeys = keys
    }

    override fun reveal(key: Any?): Float {
        val list = shown()
        for ((s, d) in list.withIndex()) {
            if (d.id != key) continue
            module.select(d.id)
            return (s / columns()) * (cardH() + GAP)
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = cardH()

    override fun searchVersion(): Int = module.library.version()

    companion object {
        private const val GAP = 6.0f
        private const val MIN_CARD_W = 126.0f
        private const val ASPECT = 0.66f
        private const val RADIUS = 7.0f
        private const val NAME_SIZE = 8.8f
        private const val SUB_SIZE = 6.6f
        private const val BADGE_SIZE = 5.6f
        private const val DOUBLE_CLICK_MS = 350L
        private const val IDLE_SPEED = 26.0f
        private const val HOVER_SPEED = 190.0f
        private const val OPAQUE = -0x1000000

        private fun over(mx: Float, my: Float, x: Float, y: Float, w: Float, h: Float): Boolean =
            mx >= x && mx < x + w && my >= y && my < y + h

        private fun over(mx: Float, my: Float, rect: FloatArray): Boolean =
            over(mx, my, rect[0], rect[1], rect[2], rect[3])

        private fun badgeW(text: String): Float = Ui.widthBold(text, BADGE_SIZE) + 8.0f

        private fun badge(text: String, bx: Float, by: Float, fill: Int, color: Int): Float {
            val pw = badgeW(text)
            Ui.roundRect(bx, by, pw, 10.0f, 5.0f, fill)
            Ui.textMiddle(text, bx + 4.0f, by + 5.0f, BADGE_SIZE, color, true)
            return bx + pw
        }

        @JvmStatic
        fun tagForColorCheck(bx: Float, by: Float, accent: Int): FloatArray {
            badge("HD", bx, by, accent or OPAQUE, -1)
            return floatArrayOf(bx + 1.5f, by + 3.5f, 2.5f, 3.0f)
        }

        @JvmStatic
        fun newForColorCheck(bx: Float, by: Float, accent: Int): FloatArray {
            badge("NEW", bx, by, accent or OPAQUE, -1)
            return floatArrayOf(bx + 1.5f, by + 3.5f, 2.5f, 3.0f)
        }
    }
}
