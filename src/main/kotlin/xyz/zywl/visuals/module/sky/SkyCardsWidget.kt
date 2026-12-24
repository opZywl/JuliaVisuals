/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.sky

import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class SkyCardsWidget(
    private val module: SkyModule,
    private val setting: SkyStyleSetting
) : Widget(), SearchList {
    private val values = SkyStyle.values()
    private val tileHover = FloatArray(values.size)
    private var selX = -1.0f
    private var selY = -1.0f
    private var shown: IntArray? = null

    private fun columns(): Int {
        val minimum = MIN_TILE_W * Density.cardScale()
        val maximum = when {
            Density.dense() -> 6
            Density.compact() -> 5
            else -> 4
        }
        return ((w + GAP) / (minimum + GAP)).toInt().coerceIn(2, maximum)
    }

    private fun showsDescription(): Boolean = !Density.dense()

    private fun nameSize(): Float = when {
        Density.dense() -> 6.8f
        Density.compact() -> 7.6f
        else -> NAME_SIZE
    }

    private fun tileW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1)) / cols
    }

    private fun tileH(): Float = Math.round(tileW() * ASPECT).toFloat()

    private fun count(): Int = shown?.size ?: values.size

    private fun valueAt(slot: Int): Int = shown?.get(slot) ?: slot

    private fun slotOf(value: Int): Int = shown?.indexOf(value) ?: value

    private fun tileX(slot: Int): Float = x + (slot % columns()) * (tileW() + GAP)

    private fun tileY(slot: Int): Float = y + (slot / columns()) * (tileH() + GAP)

    private fun slotAt(mx: Float, my: Float): Int {
        val tw = tileW()
        val th = tileH()
        for (slot in 0 until count()) {
            val tx = tileX(slot)
            val ty = tileY(slot)
            if (mx >= tx && mx < tx + tw && my >= ty && my < ty + th) return slot
        }
        return -1
    }

    override fun height(): Float {
        val cols = columns()
        val rows = (count() + cols - 1) / cols
        return if (rows == 0) 0.0f else rows * tileH() + (rows - 1) * GAP + 4.0f
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val cols = columns()
        val tw = tileW()
        val th = tileH()
        val selectedSlot = slotOf(setting.index)
        if (selectedSlot >= 0) {
            val targetX = x + (selectedSlot % cols) * (tw + GAP)
            val targetY = (selectedSlot / cols) * (th + GAP)
            selX = if (selX < 0.0f) targetX else Easing.approach(selX, targetX, 18.0f, dt)
            selY = if (selY < 0.0f) targetY else Easing.approach(selY, targetY, 18.0f, dt)
        }
        val atlas = module.drawCardViews(Math.max(8, Math.round(tw * Ui.px)), Math.max(8, Math.round(th * Ui.px)))
        if (selectedSlot >= 0) {
            Ui.glow(selX + tw / 2.0f, y + selY + th / 2.0f, tw * 1.35f, ColorUtil.withAlpha(accent, 0.24f))
        }

        var hovered: SkyStyle? = null
        val selected = setting.index
        for (slot in 0 until count()) {
            val i = valueAt(slot)
            val sky = values[i]
            val tx = tileX(slot)
            val ty = tileY(slot)
            val over = mx >= tx && mx < tx + tw && my >= ty && my < ty + th
            val usable = module.isUsable(sky)
            if (over && usable) hovered = sky
            tileHover[i] = Easing.approach(tileHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            val isSelected = i == selected
            Ui.pushAlpha(if (usable) 1.0f else 0.4f)
            if (atlas > 0) {
                val uv = module.cardViewUv(sky)
                Ui.roundedImage(atlas, tx, ty, tw, th, RADIUS, uv[0], uv[1], uv[2], uv[3], -1)
            } else {
                Ui.gradientH(tx, ty, tw, th, RADIUS, ColorUtil.shade(sky.colorA, 0.35f), ColorUtil.shade(sky.colorB, 0.35f))
            }
            if (tileHover[i] > 0.01f) {
                Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.07f * tileHover[i]))
            }
            val shadeTop = ty + th * 0.28f
            Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, -671088640)
            val nameColor = if (isSelected) -1 else ColorUtil.lerp(-1907990, -1, tileHover[i])
            val ns = nameSize()
            if (showsDescription()) {
                Ui.textBold(Ui.ellipsize(sky.displayName(), ns, tw - 12.0f, true),
                    tx + 6.0f, ty + th - ns - DESC_SIZE - 8.0f, ns, nameColor)
                Ui.text(Ui.ellipsize(sky.description(), DESC_SIZE, tw - 12.0f, false),
                    tx + 6.0f, ty + th - DESC_SIZE - 5.0f, DESC_SIZE, if (isSelected) -419430401 else -1191182337)
            } else {
                Ui.textBold(Ui.ellipsize(sky.displayName(), ns, tw - 8.0f, true), tx + 4.0f, ty + th - ns - 4.0f, ns, nameColor)
            }
            val tag = sky.tag()
            if (tag != null) {
                val pw = Ui.widthBold(tag, 5.6f) + 7.0f
                val px = tx + tw - pw - 4.0f
                Ui.roundRect(px, ty + 4.0f, pw, 9.5f, 4.75f, if (isSelected) accent or OPAQUE else -1342177280)
                Ui.textMiddle(tag, px + 3.5f, ty + 8.75f, 5.6f, -1, true)
            }
            if (module.isModified(sky)) {
                Ui.circle(tx + 8.5f, ty + 8.5f, 3.6f, -1342177280)
                Ui.circle(tx + 8.5f, ty + 8.5f, 2.4f, ColorUtil.lerp(accent, -1, 0.15f) or OPAQUE)
            }
            Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (isSelected) 0 else 0x24FFFFFF)
            Ui.popAlpha()
        }
        module.onOptionHover(setting, hovered)
        if (selectedSlot >= 0) {
            Ui.accentOutline(selX - 1.5f, y + selY - 1.5f, tw + 3.0f, th + 3.0f, 8.5f, 1.4f, accent)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val slot = slotAt(mx, my)
        if (slot >= 0) {
            val i = valueAt(slot)
            if (module.isUsable(values[i])) {
                setting.index = i
                ModSounds.gui(Sfx.SELECT)
            } else {
                ModSounds.gui(Sfx.ERROR)
            }
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val slot = slotAt(mx, my)
        if (slot < 0) return null
        val sky = values[valueAt(slot)]
        val why = module.unusableReason(sky)
        if (why != null) return "${sky.displayName()}: $why"
        val full = if (!showsDescription() || Ui.width(sky.description(), DESC_SIZE) > tileW() - 12.0f) sky.description() else null
        val changed = if (module.isModified(sky)) "Its settings differ from its defaults" else null
        if (sky.isDynamic()) {
            val intro = if (sky.tag() != null) "New: its" else "Its"
            return (full?.let { "$it. " } ?: "") + "$intro own options show under the skies once it is picked" +
                (changed?.let { ". $it" } ?: "")
        }
        return if (full != null && changed != null) "$full. $changed" else full ?: changed
    }

    // This setting already supplies its index entries; the grid only filters and reveals them.
    override fun searchItems(out: SearchList.Items) {}

    override fun searchFilter(keys: Set<Any>?) {
        if (keys == null) {
            shown = null
            return
        }
        val indices = IntArray(values.size)
        var count = 0
        for (i in values.indices) {
            if (keys.contains(values[i])) indices[count++] = i
        }
        shown = indices.copyOf(count)
    }

    override fun reveal(key: Any?): Float {
        for (i in values.indices) {
            if (values[i] !== key) continue
            val slot = slotOf(i)
            return if (slot < 0) -1.0f else (slot / columns()) * (tileH() + GAP)
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = tileH()

    override fun searchVersion(): Int = 0

    private companion object {
        const val GAP = 6.0f
        const val MIN_TILE_W = 120.0f
        const val ASPECT = 0.42f
        const val RADIUS = 7.0f
        const val NAME_SIZE = 8.6f
        const val DESC_SIZE = 6.6f
        const val OPAQUE = -16777216
    }
}
