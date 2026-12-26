/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.Locale
import net.minecraft.client.Minecraft
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL21
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.popup.Popover
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Segmented
import xyz.zywl.visuals.gui.widget.SliderWidget
import xyz.zywl.visuals.gui.widget.ToggleWidget
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class GuiColors private constructor(viewH: Float) : Popover() {
    private val box = arrayOfNulls<FloatArray>(NAMES.size)
    private val expected = IntArray(NAMES.size)
    private val got = IntArray(NAMES.size)
    private val diff = IntArray(NAMES.size) { -1 }
    private val slider = SliderWidget(SliderSetting("colorcheck.slider", "", "", 0.0, 100.0, 60.0, 1.0))
    private val tabs = Segmented()
    private val again = Pill()
    private var stable = 0
    private var measured = false
    private var gap = 8.0f
    private var head = 38.0f
    private var tileH = 62.0f
    private var islandH = 58.0f
    private var foot = 32.0f

    init {
        if (preferredH() > viewH - 8.0f) {
            gap = 6.0f
            head = 32.0f
            tileH = 48.0f
            islandH = 48.0f
            foot = 28.0f
        }
    }

    override fun preferredW(): Float = W

    override fun preferredH(): Float = head + ROWS * (tileH + gap) + islandH + foot

    override fun renderContent(mx: Float, my: Float, dt: Float, accent: Int) {
        if (appear > 0.99f) appear = 1.0f
        val a = accent or OPAQUE
        Ui.textMiddle("Accent colors", x + PAD, y + head * 0.34f, 10.0f, Theme.TEXT, true)
        val token = if (a == Theme.ACCENT) "" else " (the token is ${hex(Theme.ACCENT)})"
        val sub = "Accent ${hex(a)}$token  ·  each part within ±$TOLERANCE per channel, read where it is solid"
        Ui.textMiddle(Ui.ellipsize(sub, 7.6f, w - PAD * 2.0f, false), x + PAD, y + head * 0.71f, 7.6f, Theme.TEXT_DIM, false)
        val tw = (w - PAD * 2.0f - gap * (COLS - 1)) / COLS
        for (i in 0 until ISLAND) {
            val tx = x + PAD + (i % COLS) * (tw + gap)
            val ty = y + head + (i / COLS) * (tileH + gap)
            tile(i, tx, ty, tw, a, dt)
        }
        islandTile(x + PAD, y + head + ROWS * (tileH + gap), w - PAD * 2.0f)
        if (!measured) {
            stable = if (appear >= 1.0f && Ui.alpha() >= 0.999f) stable + 1 else 0
            if (stable >= 3) measure()
        }
        val fy = y + h - foot + (foot - 20.0f) / 2.0f
        val summary = when {
            lastOff < 0 -> "Measuring…"
            lastOff == 0 -> "All parts show the exact color."
            else -> "$lastOff part${if (lastOff == 1) " is" else "s are"} off: see the red ones."
        }
        val summaryColor = when {
            lastOff == 0 -> Theme.ON
            lastOff > 0 -> Theme.OFF
            else -> Theme.TEXT_DIM
        }
        Ui.textMiddle(summary, x + PAD, fy + 10.0f, 8.4f, summaryColor, true)
        val label = "Again"
        again.layout(x + w - PAD - (Ui.width(label, 8.8f) + 20.0f), fy, label)
        again.draw(label, mx, my, dt, a, false, measured)
    }

    private fun tile(i: Int, tx: Float, ty: Float, tw: Float, a: Int, dt: Float) {
        Ui.roundRect(tx, ty, tw, tileH, 7.0f, Theme.SURFACE)
        Ui.textMiddle(NAMES[i], tx + 7.0f, ty + 9.0f, 7.4f, Theme.TEXT_DIM, false)
        val cx = tx + tw / 2.0f
        val cy = ty + tileH / 2.0f + 1.0f
        expected[i] = a
        box[i] = when (i) {
            0 -> {
                val sx = cx - 14.0f
                val sy = cy - 7.5f
                ToggleWidget.drawSwitch(sx, sy, 28.0f, 15.0f, 1.0f, a)
                floatArrayOf(sx + 3.0f, sy + 5.5f, 4.0f, 4.0f)
            }
            1 -> {
                val px = cx - 14.0f
                ToggleWidget.drawPill(px, cy, 28.0f, 13.0f, 1.0f, a, 0.0f)
                floatArrayOf(px + 2.5f, cy - 1.5f, 3.0f, 3.0f)
            }
            2 -> {
                slider.x = tx + 7.0f
                slider.y = ty + tileH / 2.0f - 21.0f
                slider.w = tw - 14.0f
                slider.render(OFF, OFF, dt, a)
                val m = slider.fillMiddleForCheck()
                floatArrayOf(m[0] - 2.0f, m[1] - 1.0f, 4.0f, 2.0f)
            }
            3 -> {
                val label = "Chip"
                val cw = Ui.widthBold(label, 8.6f) + 20.0f
                val ch = 18.0f
                val chx = cx - cw / 2.0f
                val chy = cy - ch / 2.0f
                Ui.roundRect(chx, chy, cw, ch, ch / 2.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(chx, chy, cw, ch, ch / 2.0f, 1.0f, a)
                Ui.textMiddle(label, chx + 10.0f, cy, 8.6f, Theme.TEXT, true)
                floatArrayOf(cx - 2.0f, chy - 1.5f, 4.0f, 4.0f)
            }
            4 -> {
                val sx = tx + 7.0f
                val sw = tw - 14.0f
                tabs.render(sx, cy - 9.0f, sw, 18.0f, TABS, 0, OFF, OFF, dt, a)
                floatArrayOf(sx + 0.5f, cy - 2.0f, 4.0f, 4.0f)
            }
            5 -> {
                Ui.glow(cx, cy, 14.0f, ColorUtil.withAlpha(a, 0.35f))
                Ui.circle(cx, cy, 2.2f, a)
                floatArrayOf(cx - 1.0f, cy - 1.0f, 2.0f, 2.0f)
            }
            6 -> {
                val fw = Ui.widthHeavy("Julia", 9.6f)
                Ui.textMiddleHeavy("Julia", cx - fw / 2.0f, cy, 9.6f, a)
                floatArrayOf(cx - fw / 2.0f, cy - 4.5f, fw, 9.0f)
            }
            7 -> {
                val label = "Saved"
                val sw = Ui.widthHeavy(label, 8.4f)
                Ui.textMiddleHeavy(label, cx - sw / 2.0f, cy, 8.4f, a)
                floatArrayOf(cx - sw / 2.0f, cy - 4.0f, sw, 8.0f)
            }
            8 -> {
                val label = "Chat"
                val th = 20.0f
                val ic = th * 0.52f
                val tw2 = 9.0f + ic + 5.0f + Ui.widthBold(label, 9.0f) + 9.0f
                val tx2 = cx - tw2 / 2.0f
                val ty2 = cy - th / 2.0f
                Ui.roundRect(tx2, ty2, tw2, th, th / 2.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(tx2, ty2, tw2, th, th / 2.0f, 1.0f, a)
                IslandIcons.draw(IslandIcons.Icon.CHAT, tx2 + 9.0f, ty2 + (th - ic) / 2.0f, ic, a)
                Ui.textMiddle(label, tx2 + 9.0f + ic + 5.0f, cy, 9.0f, Theme.TEXT, true)
                floatArrayOf(tx2 + tw2 / 2.0f - 2.0f, ty2 - 1.5f, 4.0f, 4.0f)
            }
            9 -> {
                TabRow.dot(cx, cy, 2.7f, 1.0f, 0.0f, a, true)
                floatArrayOf(cx - 1.0f, cy - 1.0f, 2.0f, 2.0f)
            }
            ISLAND_SWITCH -> {
                val wm = Core.instance!!.waterMark!!
                val area = wm.drawPanelSwitchForColorCheck(tx, ty + 12.0f, tw, tileH - 24.0f)
                expected[i] = wm.panelSwitchColorForCheck()
                area
            }
            STYLE_RING -> {
                val rw = Math.min(tw - 14.0f, 64.0f)
                val rh = Math.min(22.0f, tileH - 30.0f)
                weapons()?.drawStyleRingForColorCheck(cx - rw / 2.0f, cy - rh / 2.0f, rw, rh, a)
            }
            STYLE_TAG -> weapons()?.drawStyleTagForColorCheck(cx - 8.0f, cy - 5.0f, a)
            COMPARE -> weapons()?.drawCompareHandleForColorCheck(cx, cy, Math.min(26.0f, tileH - 30.0f), a)
            else -> weapons()?.drawNewPillForColorCheck(cx - 10.0f, cy - 5.0f, a)
        }
        result(i, tx, ty + tileH - 9.0f, tw)
    }

    private fun islandTile(tx: Float, ty: Float, tw: Float) {
        Ui.roundRect(tx, ty, tw, islandH, 7.0f, Theme.SURFACE)
        val wm = Core.instance!!.waterMark!!
        box[ISLAND] = wm.drawIslandForColorCheck(tx + 7.0f, ty + 14.0f, tw - 14.0f, islandH - 27.0f)
        val colors = wm.fvColorForCheck()
        expected[ISLAND] = colors[0]
        val caption = if (colors[1] == 1) "the island's accent " else "set to another color "
        Ui.textMiddle("Island icon  ·  $caption${hex(colors[0])}", tx + 7.0f, ty + 9.0f, 7.4f, Theme.TEXT_DIM, false)
        result(ISLAND, tx, ty + islandH - 9.0f, tw)
    }

    private fun result(i: Int, tx: Float, ry: Float, tw: Float) {
        if (diff[i] < 0) {
            Ui.textMiddle("…", tx + 7.0f, ry, 7.2f, Theme.TEXT_MUTED, false)
            return
        }
        val ok = diff[i] <= TOLERANCE
        val prefix = if (ok) "✓ " else "× "
        val suffix = if (diff[i] == 0) "" else "  ${diff[i]} off"
        val text = "$prefix${hex(got[i])}$suffix"
        Ui.textMiddle(Ui.ellipsize(text, 7.2f, tw - 14.0f, true), tx + 7.0f, ry, 7.2f, if (ok) Theme.ON else Theme.OFF, true)
    }

    private fun measure() {
        measured = true
        var off = 0
        val bad = StringBuilder()
        for (i in NAMES.indices) {
            val area = box[i]
            if (area == null) {
                diff[i] = -1
                continue
            }
            read(i, area)
            if (diff[i] > TOLERANCE) {
                off++
                if (bad.isNotEmpty()) bad.append(", ")
                bad.append(NAMES[i]).append(' ').append(hex(got[i])).append(" (").append(diff[i]).append(" off)")
            }
            Core.LOG.info("GUI colors: {} expected {}, read {} ({} off)", NAMES[i], hex(expected[i]), hex(got[i]), diff[i])
        }
        lastOff = off
        val theme = Core.instance!!.theme.get().displayName()
        lastSummary = String.format(
            Locale.ROOT, "%d of %d parts within ±%d of %s (%s, GUI %.2f px/unit)%s",
            NAMES.size - off, NAMES.size, TOLERANCE, hex(expected[0]), theme, Ui.px, if (off == 0) "" else ": off: $bad"
        )
        Core.LOG.info("GUI colors: {}", lastSummary)
        Core.chat("GUI colors: $lastSummary")
    }

    private fun read(i: Int, area: FloatArray) {
        val mc = Minecraft.getMinecraft()
        val x0 = clamp(Math.floor((area[0] * Ui.px).toDouble()).toInt(), 0, mc.displayWidth - 1)
        val x1 = clamp(Math.ceil(((area[0] + area[2]) * Ui.px).toDouble()).toInt(), x0 + 1, mc.displayWidth)
        val y0 = clamp(Math.floor(((area[1] + Ui.offsetY) * Ui.px).toDouble()).toInt(), 0, mc.displayHeight - 1)
        val y1 = clamp(Math.ceil(((area[1] + area[3] + Ui.offsetY) * Ui.px).toDouble()).toInt(), y0 + 1, mc.displayHeight)
        val pw = x1 - x0
        val ph = y1 - y0
        val pixels = BufferUtils.createByteBuffer(pw * ph * 4)
        val packBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING)
        if (packBuffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0)
        try {
            GL11.glReadPixels(x0, mc.displayHeight - y1, pw, ph, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
        } finally {
            if (packBuffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer)
        }
        val e = expected[i]
        val er = (e shr 16) and 0xFF
        val eg = (e shr 8) and 0xFF
        val eb = e and 0xFF
        var best = Int.MAX_VALUE
        var bestColor = 0
        for (p in 0 until pw * ph) {
            val r = pixels.get(p * 4).toInt() and 0xFF
            val g = pixels.get(p * 4 + 1).toInt() and 0xFF
            val bl = pixels.get(p * 4 + 2).toInt() and 0xFF
            val delta = Math.max(Math.abs(r - er), Math.max(Math.abs(g - eg), Math.abs(bl - eb)))
            if (delta >= best) continue
            best = delta
            bestColor = OPAQUE or (r shl 16) or (g shl 8) or bl
        }
        got[i] = bestColor
        diff[i] = best
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && measured && again.contains(mx, my)) {
            resetMeasurement()
            ModSounds.gui(Sfx.CLICK)
        }
        return contains(mx, my)
    }

    override fun tooltip(mx: Float, my: Float): String? =
        if (again.contains(mx, my)) "Reads every part again (after changing the theme or the accent)" else null

    private fun resetMeasurement() {
        measured = false
        stable = 0
        diff.fill(-1)
        lastOff = -1
    }

    companion object {
        const val TOLERANCE = 2
        private const val W = 452.0f
        private const val PAD = 12.0f
        private const val COLS = 5
        private const val OFF = -10000.0f
        private const val OPAQUE = -0x1000000
        private const val ISLAND = 15
        private const val ISLAND_SWITCH = 10
        private const val STYLE_RING = 11
        private const val STYLE_TAG = 12
        private const val COMPARE = 13
        private const val ROWS = 3
        private val NAMES = arrayOf(
            "Switch", "ON pill", "Slider fill", "Selected chip", "Selected tab", "Heading dot", "Bold text", "Accent text", "Section tab",
            "Tab dot", "Island switch", "Weapon Style", "Style tag", "Compare line", "New pill", "Island icon"
        )
        private val TABS = arrayOf("One", "Two")
        private var pending = false

        @JvmField var lastSummary: String? = null
        @JvmField var lastOff = -1

        @JvmStatic
        fun request() {
            pending = true
            lastOff = -1
            lastSummary = null
            Core.instance!!.openMenuNextTick()
        }

        @JvmStatic
        fun attach(viewW: Float, viewH: Float) {
            if (!pending) return
            pending = false
            val board = GuiColors(viewH)
            Popovers.open(board, (viewW - W) / 2.0f, Math.max(0.0f, (viewH - board.preferredH()) / 2.0f - 4.0f), 0.0f, 0.0f)
        }

        @JvmStatic
        fun againForTest() {
            (Popovers.current() as? GuiColors)?.resetMeasurement()
        }

        @JvmStatic
        fun isOpen(): Boolean = Popovers.current() is GuiColors

        private fun clamp(v: Int, lo: Int, hi: Int): Int = when {
            v < lo -> lo
            v > hi -> hi
            else -> v
        }

        private fun hex(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

        private fun weapons(): WeaponsModule? = Core.instance!!.modules.get("weapons") as? WeaponsModule
    }
}
