/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Segmented
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ModeSetting

internal class AssignmentWidget(
    private val module: ParticlesModule,
    private val setting: ImageAssignmentSetting,
    private val kind: Int
) : Widget() {
    private val labels = ImageAssignmentSetting.Mode.entries.map { ModeSetting.displayName(it) }.toTypedArray()
    private val control = Segmented()
    private val itemX = FloatArray(MAX)
    private val itemY = FloatArray(MAX)
    private val itemW = FloatArray(MAX)
    private val itemName = arrayOfNulls<String>(MAX)
    private val itemMissing = BooleanArray(MAX)
    private var items = 0
    private var gridH = 0.0f

    override fun height(): Float {
        var h = 46.0f
        if (setting.getMode() !== ImageAssignmentSetting.Mode.VANILLA) h += gridH + 8.0f
        return h
    }

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
        control.render(x, y + 20.0f, w, 20.0f, labels, setting.getMode().ordinal, mx, my, dt, accent)
        if (setting.getMode() === ImageAssignmentSetting.Mode.VANILLA) return
        layout()
        val entries = module.library.entries()
        if (items == 0) {
            Ui.text(if (entries.isEmpty()) "Import an image above first." else "No usable images yet.", x, y + 50.0f, 8.4f, Theme.TEXT_MUTED)
            return
        }
        for (i in 0 until items) {
            val name = itemName[i]
            val used = setting.uses(name)
            val ix = itemX[i]
            val iy = itemY[i]
            val over = inItem(i, mx, my)
            if (itemMissing[i]) {
                Ui.roundRect(ix, iy, itemW[i], THUMB, 7.0f, ColorUtil.withAlpha(Theme.DANGER, if (over) 0.3f else 0.18f))
                Ui.outline(ix, iy, itemW[i], THUMB, 7.0f, 0.9f, ColorUtil.withAlpha(Theme.DANGER, 0.8f))
                Ui.textMiddle(Ui.ellipsize("missing: $name", 8.0f, itemW[i] - 12.0f, false), ix + 6.0f, iy + 15.0f, 8.0f, Theme.TEXT, false)
                continue
            }
            val entry = module.library.find(name)
            Ui.checker(ix, iy, THUMB, THUMB, 6.0f, 3.5f)
            if (entry != null && entry.state === ImageLibrary.State.READY) {
                Ui.image(entry.texture, ix, iy, THUMB, THUMB, 0.0f, 0.0f, 1.0f, 1.0f, -1)
            }
            if (used) {
                Ui.glow(ix + 15.0f, iy + 15.0f, 51.0f, ColorUtil.withAlpha(accent, 0.25f))
                Ui.accentOutline(ix - 1.0f, iy - 1.0f, 32.0f, 32.0f, 7.0f, 1.4f, accent)
                continue
            }
            Ui.outline(ix, iy, THUMB, THUMB, 6.0f, 0.8f, ColorUtil.mulAlpha(Theme.OUTLINE_HOVER, if (over) 1.0f else 0.5f))
        }
    }

    private fun layout() {
        items = 0
        var cx = x
        var cy = y + 48.0f
        for (entry in module.library.entries()) {
            if (entry.state === ImageLibrary.State.ERROR || items >= MAX) continue
            cx = place(entry.name, false, THUMB, cx, cy)
            cy = itemY[items - 1]
        }
        for (name in setting.active()) {
            val entry = module.library.find(name)
            if (entry != null && entry.state !== ImageLibrary.State.ERROR || items >= MAX || !module.library.hasScanned()) continue
            cx = place(name, true, Math.min(w, 22.0f + Ui.width("missing: $name", 8.0f)), cx, cy)
            cy = itemY[items - 1]
        }
        gridH = if (items == 0) 16.0f else itemY[items - 1] + THUMB - (y + 48.0f)
    }

    private fun place(name: String?, missing: Boolean, width: Float, cx: Float, cy: Float): Float {
        var ix = cx
        var iy = cy
        if (ix > x && ix + width > x + w) {
            ix = x
            iy += THUMB + GAP
        }
        itemX[items] = ix
        itemY[items] = iy
        itemW[items] = width
        itemName[items] = name
        itemMissing[items] = missing
        ++items
        return ix + width + GAP
    }

    private fun inItem(i: Int, mx: Float, my: Float): Boolean =
        mx >= itemX[i] && mx < itemX[i] + itemW[i] && my >= itemY[i] && my < itemY[i] + THUMB

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        val m = Segmented.hit(x, y + 20.0f, w, 20.0f, labels.size, mx, my)
        if (m >= 0) {
            setting.setMode(ImageAssignmentSetting.Mode.entries[m])
            return true
        }
        if (setting.getMode() === ImageAssignmentSetting.Mode.VANILLA) return true
        for (i in 0 until items) {
            if (!inItem(i, mx, my)) continue
            if (itemMissing[i]) setting.remove(itemName[i]) else setting.click(itemName[i])
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val m = Segmented.hit(x, y + 20.0f, w, 20.0f, labels.size, mx, my)
        if (m >= 0) return ImageAssignmentSetting.Mode.entries[m].description()
        for (i in 0 until items) {
            if (!inItem(i, mx, my)) continue
            val name = itemName[i]
            if (itemMissing[i]) return "$name is not in the particles folder any more (click to drop it)"
            val entry = module.library.find(name)
            val what = if (setting.getMode() === ImageAssignmentSetting.Mode.RANDOM) {
                if (setting.uses(name)) "click to take it out of the set" else "click to add it to the set"
            } else "click to use it"
            return name.toString() + (if (entry != null && entry.state === ImageLibrary.State.READY) "  ·  " + entry.sizes() else "") + "  ·  " + what
        }
        return setting.description
    }

    private companion object {
        const val THUMB = 30.0f
        const val GAP = 6.0f
        const val MAX = 128
    }
}
