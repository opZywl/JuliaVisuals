/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil

internal class LibraryImageWidget(private val setting: LibraryImageSetting) : Widget() {
    private val itemX = FloatArray(MAX)
    private val itemY = FloatArray(MAX)
    private val itemName = arrayOfNulls<String>(MAX)
    private var items = 0
    private var gridH = 16.0f

    override fun height(): Float = 24.0f + gridH + 8.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        Ui.text(setting.name, x, y + 4.0f, 10.0f, Theme.TEXT)
        val p = LibraryImageSetting.particles() ?: return
        p.ensureLibrary()
        val names = p.imageNames()
        items = 0
        var cx = x
        var cy = y + 22.0f
        for (name in names) {
            if (items >= MAX) break
            if (cx > x && cx + THUMB > x + w) {
                cx = x
                cy += THUMB + GAP
            }
            itemX[items] = cx
            itemY[items] = cy
            itemName[items] = name
            ++items
            cx += THUMB + GAP
        }
        gridH = if (items == 0) 16.0f else itemY[items - 1] + THUMB - (y + 22.0f)
        if (items == 0) {
            Ui.text("No images yet: add some in Particles > Custom Images.", x, y + 24.0f, 8.4f, Theme.TEXT_MUTED)
            return
        }
        for (i in 0 until items) {
            val ix = itemX[i]
            val iy = itemY[i]
            val over = inItem(i, mx, my)
            val used = itemName[i]!!.equals(setting.get())
            Ui.checker(ix, iy, THUMB, THUMB, 6.0f, 3.5f)
            val tex = p.imageTexture(itemName[i])
            if (tex > 0) Ui.image(tex, ix, iy, THUMB, THUMB, 0.0f, 0.0f, 1.0f, 1.0f, -1)
            if (used) {
                Ui.glow(ix + 15.0f, iy + 15.0f, 51.0f, ColorUtil.withAlpha(accent, 0.25f))
                Ui.accentOutline(ix - 1.0f, iy - 1.0f, 32.0f, 32.0f, 7.0f, 1.4f, accent)
                continue
            }
            Ui.outline(ix, iy, THUMB, THUMB, 6.0f, 0.8f, ColorUtil.mulAlpha(Theme.OUTLINE_HOVER, if (over) 1.0f else 0.5f))
        }
    }

    private fun inItem(i: Int, mx: Float, my: Float): Boolean =
        mx >= itemX[i] && mx < itemX[i] + THUMB && my >= itemY[i] && my < itemY[i] + THUMB

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my) || button != 0) return false
        for (i in 0 until items) {
            if (!inItem(i, mx, my)) continue
            val name = itemName[i]!!
            setting.set(if (name == setting.get()) "" else name)
            return true
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        for (i in 0 until items) {
            if (!inItem(i, mx, my)) continue
            val name = itemName[i]!!
            return name + (if (name == setting.get()) "  ·  click to stop using it" else "  ·  click to use it")
        }
        return setting.description
    }

    private companion object {
        const val THUMB = 30.0f
        const val GAP = 6.0f
        const val MAX = 128
    }
}
