/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class SaturationPreviewWidget(private val misc: MiscModule) : Widget() {
    private var split = 0.5f
    private var dragging = false
    private var peeking = false
    private var peekHover = 0.0f
    private var ix = 0.0f
    private var iy = 0.0f
    private var iw = 0.0f
    private var ih = 0.0f
    private var px = 0.0f
    private var py = 0.0f
    private var pw = 0.0f
    private var ph = 0.0f

    private fun imageH(): Float {
        val max = when {
            Density.dense() -> 96.0f
            Density.compact() -> 118.0f
            else -> 148.0f
        }
        return Math.min(max, w * 9.0f / 16.0f)
    }

    override fun height(): Float = imageH() + 8.0f

    private fun aspect(world: Boolean): Float =
        if (world) misc.saturation.beforeWidth().toFloat() / Math.max(1, misc.saturation.beforeHeight()).toFloat()
        else 1.7777778f

    private fun layout(world: Boolean) {
        ih = imageH()
        iw = Math.min(w, ih * aspect(world))
        ix = x + (w - iw) / 2.0f
        iy = y + 4.0f
        val textSize = Density.small()
        ph = if (Density.compact()) 15.0f else 17.0f
        pw = Ui.width(PEEK_LABEL, textSize) + 16.0f
        px = ix + iw - pw - 6.0f
        py = iy + ih - ph - 6.0f
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val world = Minecraft.getMinecraft().theWorld != null
        layout(world)
        misc.saturation.previewShown()
        val before = if (world) misc.saturation.beforeTexture() else SampleImage.texture()
        val bw = if (world) misc.saturation.beforeWidth() else 480
        val bh = if (world) misc.saturation.beforeHeight() else 270
        val radius = Math.min(8.0f, ih * 0.06f)
        if (before <= 0) {
            Ui.roundRect(ix, iy, iw, ih, radius, Theme.PREVIEW_STAGE)
            val text = "Taking a picture of your view…"
            Ui.textMiddle(text, ix + (iw - Ui.width(text, Density.small())) / 2.0f,
                iy + ih / 2.0f, Density.small(), -6050627, false)
            return
        }

        val settings = misc.shownSet()
        val after = misc.saturation.renderAfter(
            before, bw, bh,
            settings[0].getFloat() / 100.0f, settings[1].getFloat() / 100.0f, settings[2].getFloat() / 100.0f
        )
        val v0 = if (world) 1.0f else 0.0f
        val v1 = if (world) 0.0f else 1.0f
        Ui.roundedImage(before, ix, iy, iw, ih, radius, 0.0f, v0, 1.0f, v1, -1)
        val sx = ix + iw * split
        if (after > 0) {
            Ui.pushScissor(sx, iy, ix + iw - sx, ih)
            Ui.roundedImage(after, ix, iy, iw, ih, radius, 0.0f, v0, 1.0f, v1, -1)
            Ui.popScissor()
        }

        Ui.rect(sx - 0.75f, iy, 1.5f, ih, GRAB_COLOR)
        val hr = if (Density.compact()) 6.0f else 7.0f
        Ui.circle(sx, iy + ih / 2.0f, hr + 1.0f, ColorUtil.withAlpha(Theme.PREVIEW_STAGE, 0.6f))
        Ui.circle(sx, iy + ih / 2.0f, hr, if (dragging) accent else GRAB_COLOR)
        Ui.registerControl(sx - hr, iy + ih / 2.0f - hr, hr * 2.0f, hr * 2.0f, "split")
        label("Before", ix + 6.0f, iy + 6.0f)
        label("After", ix + iw - 6.0f - labelW("After"), iy + 6.0f)

        val overPeek = inPeek(mx, my)
        peekHover = Easing.approach(peekHover, if (overPeek || peeking) 1.0f else 0.0f, 16.0f, dt)
        val color = if (peeking) accent else ColorUtil.withAlpha(Theme.PREVIEW_STAGE, 0.75f + 0.2f * peekHover)
        Ui.roundRect(px, py, pw, ph, ph / 2.0f, color)
        Ui.textMiddle(PEEK_LABEL, px + (pw - Ui.width(PEEK_LABEL, Density.small())) / 2.0f,
            py + ph / 2.0f, Density.small(), GRAB_COLOR, false)
        Ui.registerControl(px, py, pw, ph, PEEK_LABEL)
    }

    private fun inPeek(mx: Float, my: Float): Boolean = mx >= px && mx < px + pw && my >= py && my < py + ph

    private fun inImage(mx: Float, my: Float): Boolean = mx >= ix && mx < ix + iw && my >= iy && my < iy + ih

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        layout(Minecraft.getMinecraft().theWorld != null)
        if (inPeek(mx, my)) {
            peeking = true
            ZywlScreen.peek(true)
            return true
        }
        if (inImage(mx, my)) {
            dragging = true
            mouseDrag(mx, my)
            return true
        }
        return false
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (dragging && iw > 0.0f) {
            split = Math.max(0.0f, Math.min(1.0f, (mx - ix) / iw))
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragging = false
        if (peeking) {
            peeking = false
            ZywlScreen.peek(false)
        }
    }

    override val isDragging: Boolean
        get() = dragging || peeking

    override fun tooltip(mx: Float, my: Float): String? {
        if (inPeek(mx, my)) return "Hold to fade the menu out and see the whole screen"
        if (!inImage(mx, my)) return null
        return if (Minecraft.getMinecraft().theWorld != null) {
            "Your view now: as it is on the left of the line, with these values on its right (drag the line)"
        } else {
            "A sample picture (no world is open): as it is on the left of the line, with these values on its right"
        }
    }

    fun splitForTest(to: Float): Float {
        if (to >= 0.0f) split = to
        return split
    }

    private companion object {
        const val PEEK_LABEL = "Hold to peek"
        const val GRAB_COLOR = -920584

        fun labelW(text: String): Float = Ui.width(text, Density.small()) + 12.0f

        fun label(text: String, lx: Float, ly: Float) {
            val h = if (Density.compact()) 14.0f else 16.0f
            Ui.roundRect(lx, ly, labelW(text), h, h / 2.0f, ColorUtil.withAlpha(Theme.PREVIEW_STAGE, 0.7f))
            Ui.textMiddle(text, lx + 6.0f, ly + h / 2.0f, Density.small(), GRAB_COLOR, false)
        }
    }
}
