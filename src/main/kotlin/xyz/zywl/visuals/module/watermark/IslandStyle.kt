/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ColorSetting

class IslandStyle {
    @JvmField internal var font = 13.0f
    @JvmField internal var small = 10.5f
    @JvmField internal var height = 26.0f
    @JvmField internal var pad = 10.0f
    @JvmField internal var icon = 12.0f
    @JvmField internal var gap = 5.0f
    @JvmField internal var endPad = 3.0f
    @JvmField internal var radius = 13.0f
    @JvmField var bg = 0
    @JvmField var outline = 0
    @JvmField var text = 0
    @JvmField var dim = 0
    @JvmField var muted = 0
    @JvmField var separator = 0
    @JvmField var accent = 0
    @JvmField var shadow = 0
    @JvmField var hover = 0
    @JvmField var glassTint = 0
    @JvmField var glassRim = 0
    @JvmField var danger = 0
    @JvmField var iconColor = 0
    @JvmField var light = false
    @JvmField var glass = false
    private var shownStyle: Theme.Style? = null
    private var fade = 1.0f
    private val target = Theme.Palette()
    private val from = IntArray(10)
    private val to = IntArray(10)
    private var across = false
    private var spanX = 0.0f
    private var spanW = 1.0f
    private var global = 0
    private val accentLut = IntArray(LUT)
    private val globalLut = IntArray(LUT)

    @JvmName("size")
    internal fun size(fontSize: Float) {
        font = fontSize
        val k = fontSize / 13.0f
        small = 10.5f * k
        height = Math.round(26.0f * k).toFloat()
        pad = 10.0f * k
        icon = 12.0f * k
        gap = 5.0f * k
        endPad = 3.0f * k
        radius = height / 2.0f
    }

    fun colors(style: Theme.Style, accentColor: Int, opacity: Float, dt: Float) {
        Theme.fill(style, accentColor, target)
        val targetLight = target.light
        to[0] = ColorUtil.mulAlpha(target.panel, opacity)
        to[1] = if (target.glass) ColorUtil.withAlpha(target.glassRim, 0.28f) else target.panelBorder
        to[2] = target.text
        to[3] = target.textDim
        to[4] = target.textMuted
        to[5] = ColorUtil.withAlpha(target.text, if (targetLight) 0.16f else 0.18f)
        to[6] = readable(accentColor, targetLight, target.glass)
        to[7] = target.shadow
        to[8] = if (target.glass) {
            ColorUtil.mulAlpha(target.glassTint, Math.max(0.35f, opacity))
        } else {
            ColorUtil.withAlpha(target.panel, 0.15f + 0.5f * opacity)
        }
        to[9] = if (target.glass) target.glassRim else -1711276033
        if (shownStyle == null) {
            shownStyle = style
            System.arraycopy(to, 0, from, 0, to.size)
        } else if (style != shownStyle) {
            from[0] = bg
            from[1] = outline
            from[2] = text
            from[3] = dim
            from[4] = muted
            from[5] = separator
            from[6] = accent
            from[7] = shadow
            from[8] = glassTint
            from[9] = glassRim
            shownStyle = style
            fade = 0.0f
        }
        fade = Math.min(1.0f, fade + dt / FADE_SECONDS)
        val t = fade * fade * (3.0f - 2.0f * fade)
        bg = ColorUtil.lerp(from[0], to[0], t)
        outline = ColorUtil.lerp(from[1], to[1], t)
        text = ColorUtil.lerp(from[2], to[2], t)
        dim = ColorUtil.lerp(from[3], to[3], t)
        muted = ColorUtil.lerp(from[4], to[4], t)
        separator = ColorUtil.lerp(from[5], to[5], t)
        accent = if (fade >= 1.0f) to[6] else ColorUtil.lerp(from[6], to[6], t)
        shadow = ColorUtil.lerp(from[7], to[7], t)
        glassTint = ColorUtil.lerp(from[8], to[8], t)
        glassRim = ColorUtil.lerp(from[9], to[9], t)
        light = targetLight
        glass = target.glass
        hover = ColorUtil.withAlpha(accent, if (light) 0.14f else 0.2f)
        iconColor = ColorUtil.lerp(dim, accent, 0.55f)
        danger = target.danger
        if (fade >= 1.0f) System.arraycopy(to, 0, from, 0, to.size)
    }

    fun fading(): Boolean = fade < 1.0f

    @JvmName("palette")
    internal fun palette(accentSetting: ColorSetting?, across: Boolean, time: Double) {
        this.across = across
        val globalSetting = ColorSetting.global
        global = if (globalSetting == null) accent else readable(globalSetting.getColor(0.0f, time), light, glass)
        if (across) {
            for (i in 0 until LUT) {
                val p = i.toFloat() / LUT_LAST
                accentLut[i] = readable(accentSetting!!.getColor(p, time), light, glass)
                globalLut[i] = if (globalSetting == null) accentLut[i] else readable(globalSetting.getColor(p, time), light, glass)
            }
        }
    }

    @JvmName("span")
    internal fun span(x: Float, w: Float) {
        spanX = x
        spanW = Math.max(1.0f, w)
    }

    @JvmName("uniform")
    internal fun uniform(): Boolean = !across

    @JvmName("accentAt")
    internal fun accentAt(x: Float): Int = if (across) lut(accentLut, x) else accent

    @JvmName("globalAt")
    internal fun globalAt(x: Float): Int = if (across) lut(globalLut, x) else global

    @JvmName("paint")
    internal fun paint(p: Paint, x: Float): Int = when (p) {
        Paint.TEXT -> text
        Paint.ACCENT -> accentAt(x)
        Paint.GLOBAL -> globalAt(x)
        Paint.SOFT -> if (across) ColorUtil.lerp(dim, accentAt(x), 0.55f) else iconColor
    }

    private fun lut(lut: IntArray, x: Float): Int {
        val f = (x - spanX) / spanW * LUT_LAST
        if (f <= 0.0f) return lut[0]
        if (f >= LUT_LAST) return lut[LUT - 1]
        val i = f.toInt()
        return ColorUtil.lerp(lut[i], lut[i + 1], f - i.toFloat())
    }

    internal enum class Paint {
        TEXT,
        SOFT,
        ACCENT,
        GLOBAL
    }

    companion object {
        private const val FADE_SECONDS = 0.25f
        private const val LUT = 33
        private const val LUT_LAST = 32.0f

        @JvmStatic
        @Suppress("UNUSED_PARAMETER") // Keep the callers' existing light/glass signature.
        fun readable(color: Int, light: Boolean, glass: Boolean): Int = color or -0x1000000
    }
}
