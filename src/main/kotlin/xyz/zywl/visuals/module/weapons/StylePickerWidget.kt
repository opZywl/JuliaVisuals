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
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class StylePickerWidget(
    private val module: WeaponsModule,
    private val setting: WeaponStyleSetting
) : Widget() {
    private val tiles = arrayOf(WeaponViews.Card(), WeaponViews.Card())
    private val drawn = ArrayList<WeaponViews.Card>(2)
    private val tileHover = FloatArray(2)
    private val uv = FloatArray(4)
    private var angle = 24.0f
    private var ringX = -1.0f

    init {
        tiles[0].style = 0
        tiles[1].style = 1
    }

    private fun tileW(): Float = (w - gap()) / 2.0f

    private fun pictureH(): Float =
        Math.round(tileW() * (if (Density.dense()) 0.4f else if (Density.compact()) 0.46f else 0.5f)).toFloat()

    private fun tileH(): Float = pictureH() + textH()

    override fun height(): Float = tileH() + 5.0f + hintSize() + 4.0f

    override val isVisible: Boolean
        get() = setting.isVisible

    private fun shownDef(): WeaponDef {
        val selected = module.selectedDef()
        if (!selected.isVanilla()) return selected
        for (candidate in module.library.all()) {
            if (candidate.isVanilla() || candidate.isImported()) continue
            return candidate
        }
        return selected
    }

    private fun tileX(i: Int): Float = x + i.toFloat() * (tileW() + gap())

    private fun tileAt(mx: Float, my: Float): Int {
        val tw = tileW()
        val th = tileH()
        for (i in tiles.indices) {
            val tx = tileX(i)
            if (mx >= tx && mx < tx + tw && my >= y && my < y + th) return i
        }
        return -1
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val tw = tileW()
        val th = tileH()
        val ph = pictureH()
        val radius = if (Density.dense()) 5.0f else 7.0f
        val active = if (setting.get() == WeaponOptions.WeaponStyle.PIXELATED) 1 else 0
        ringX = if (ringX < 0.0f) tileX(active) else Easing.approach(ringX, tileX(active), 18.0f, dt)
        val def = shownDef()
        angle = (angle + dt * TURN_SPEED) % 360.0f
        val inset = if (Density.dense()) 3.0f else 4.0f
        val pw = tw - inset * 2.0f
        val pictureH = ph - inset
        drawn.clear()
        for (i in tiles.indices) {
            val card = tiles[i]
            card.def = def
            card.angle = angle
            card.cell = -1
            if (Ui.clippedOut(tileX(i) + inset, y + inset, pw, pictureH)) continue
            drawn.add(card)
        }
        val atlas = if (drawn.isEmpty()) -1 else module.views().drawTiles(drawn, Math.round(pw * Ui.px), Math.round(pictureH * Ui.px))
        for (i in tiles.indices) {
            val tx = tileX(i)
            val over = mx >= tx && mx < tx + tw && my >= y && my < y + th
            tileHover[i] = Easing.approach(tileHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            Ui.surface(tx, y, tw, th, radius, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, tileHover[i]))
        }
        ringFill(ringX, y, tw, th, radius, accent)
        val ts = titleSize()
        val ls = lineSize()
        val textX0 = if (Density.compact()) 7.0f else 9.0f
        for (i in tiles.indices) {
            val tx = tileX(i)
            val px = tx + inset
            val py = y + inset
            if (atlas > 0 && tiles[i].cell >= 0) {
                module.views().tileUv(tiles[i].cell, uv)
                Ui.roundedImage(atlas, px, py, pw, pictureH, radius - 2.0f, uv[0], uv[1], uv[2], uv[3], -1)
            } else {
                Ui.gradientV(px, py, pw, pictureH, radius - 2.0f, -13749699, -15461095)
            }
            val titleY = y + ph + (if (Density.compact()) 4.0f else 6.0f)
            Ui.textBold(TITLES[i], tx + textX0, titleY, ts, if (i == active) Theme.TEXT else Theme.TEXT_DIM)
            Ui.text(Ui.ellipsize(LINES[i], ls, tw - textX0 * 2.0f, false), tx + textX0, titleY + ts + 3.0f, ls, Theme.TEXT_MUTED)
            Ui.registerControl(tx, y, tw, th, TITLES[i])
            if (i != 1 || MenuMemory.seen(SEEN)) continue
            val ns = if (Density.compact()) 5.4f else 6.0f
            val nh = if (Density.compact()) 9.5f else 11.0f
            val nw = Ui.widthBold("NEW", ns) + 8.0f
            val nx = px + pw - nw - 4.0f
            val ny = py + 4.0f
            Ui.roundRect(nx, ny, nw, nh, nh / 2.0f, ColorUtil.withAlpha(accent, 0.92f))
            Ui.textMiddle("NEW", nx + 4.0f, ny + nh / 2.0f, ns, -1, true)
        }
        ringLine(ringX, y, tw, th, radius, accent)
        Ui.text(Ui.ellipsize(HINT, hintSize(), w, false), x, y + th + 5.0f, hintSize(), Theme.TEXT_MUTED)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val i = tileAt(mx, my)
        if (i >= 0) {
            setting.set(if (i == 1) WeaponOptions.WeaponStyle.PIXELATED else WeaponOptions.WeaponStyle.HD)
            MenuMemory.markSeen(SEEN)
            ModSounds.gui(Sfx.SELECT)
        }
        return true
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val i = tileAt(mx, my)
        return if (i >= 0) TIPS[i] else setting.description
    }

    companion object {
        internal const val SEEN = "weapons.stylePicker"
        private val TITLES = arrayOf("HD", "Pixelated")
        private val LINES = arrayOf("Smooth, detailed models", "3D pixel art that fits Minecraft")
        private val TIPS = arrayOf(
            "Every weapon in its smooth, detailed HD model (a weapon's own Style still wins)",
            "Every weapon as 3D pixel art that fits Minecraft (a weapon's own Style still wins)"
        )
        private const val HINT = "Every weapon has both styles. You can also set a style per weapon."
        private const val TURN_SPEED = 26.0f

        private fun gap(): Float = if (Density.dense()) 4.0f else if (Density.compact()) 5.0f else 6.0f

        private fun titleSize(): Float = if (Density.dense()) 8.0f else if (Density.compact()) 8.8f else 9.8f

        private fun lineSize(): Float = if (Density.compact()) 7.0f else 7.6f

        private fun textH(): Float = titleSize() + lineSize() + (if (Density.compact()) 11.0f else 15.0f)

        private fun hintSize(): Float = Density.small()

        private fun ringFill(rx: Float, ry: Float, rw: Float, rh: Float, radius: Float, accent: Int) {
            Ui.glow(rx + rw / 2.0f, ry + rh / 2.0f, rw * 1.15f, ColorUtil.withAlpha(accent, 0.16f))
            Ui.roundRect(rx, ry, rw, rh, radius, Theme.ACCENT_SOFT)
        }

        private fun ringLine(rx: Float, ry: Float, rw: Float, rh: Float, radius: Float, accent: Int) {
            Ui.accentOutline(rx, ry, rw, rh, radius, 1.2f, accent)
        }

        @JvmStatic
        @JvmName("ringForColorCheck")
        internal fun ringForColorCheck(rx: Float, ry: Float, rw: Float, rh: Float, accent: Int): FloatArray {
            val radius = if (Density.dense()) 5.0f else 7.0f
            ringFill(rx, ry, rw, rh, radius, accent)
            Ui.textMiddle(TITLES[1], rx + 7.0f, ry + rh / 2.0f, titleSize(), Theme.TEXT, true)
            ringLine(rx, ry, rw, rh, radius, accent)
            return floatArrayOf(rx + rw / 2.0f - 2.0f, ry - 1.5f, 4.0f, 4.0f)
        }
    }
}
