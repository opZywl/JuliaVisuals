/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.Displayable

object Theme {
    @JvmField var ACCENT = 0
    @JvmField var ACCENT_HOVER = 0
    @JvmField var ACCENT_SOFT = 0
    @JvmField var ACCENT_SOFT_HOVER = 0
    @JvmField var ACCENT_FAINT = 0
    @JvmField var ACCENT_SELECTION = 0
    @JvmField var ACCENT_LINE = 0
    const val ON = -12723068
    @JvmField var OFF = 0
    @JvmField var BACKDROP_TOP = 0
    @JvmField var BACKDROP_BOTTOM = 0
    @JvmField var SHADOW = 0
    @JvmField var PANEL = 0
    @JvmField var PANEL_SHEEN = 0
    @JvmField var PANEL_BORDER = 0
    @JvmField var PANEL_RIM = 0
    @JvmField var SIDEBAR = 0
    @JvmField var SURFACE = 0
    @JvmField var SURFACE_HOVER = 0
    @JvmField var TRACK = 0
    @JvmField var DIVIDER = 0
    @JvmField var PILL = 0
    @JvmField var SCROLL_TRACK = 0
    @JvmField var TEXT = 0
    @JvmField var TEXT_DIM = 0
    @JvmField var TEXT_MUTED = 0
    @JvmField var DANGER = 0
    @JvmField var KNOB = 0
    @JvmField var OUTLINE = 0
    @JvmField var OUTLINE_HOVER = 0
    @JvmField var TOOLTIP = 0
    @JvmField var TOOLTIP_BORDER = 0
    @JvmField var PREVIEW_STAGE = 0
    @JvmField var LIGHT = false
    @JvmField var GLASS = false
    @JvmField var PANEL_RADIUS = 0.0f
    @JvmField var GLASS_TINT = 0
    @JvmField var GLASS_RIM = 0
    @JvmField var GLASS_BEVEL = 0.0f
    @JvmField var GLASS_REFRACT = 0.0f
    const val STAGE_TEXT = -920584
    const val STAGE_TEXT_DIM = -6050627
    const val PREVIEW_BACKDROP = -15723493
    const val PREVIEW_GROUND = -15065305
    const val RADIUS = 7.0f
    const val TEXT_SIZE = 10.0f
    const val SMALL = 8.5f

    private const val OPAQUE = -0x1000000
    private val active = Palette()

    init {
        apply(Style.DARK, -7635713)
    }

    @JvmStatic
    fun apply(style: Style, accent: Int) {
        val p = fill(style, accent, active)
        BACKDROP_TOP = p.backdropTop
        BACKDROP_BOTTOM = p.backdropBottom
        SHADOW = p.shadow
        PANEL = p.panel
        PANEL_SHEEN = p.panelSheen
        PANEL_BORDER = p.panelBorder
        PANEL_RIM = p.panelRim
        SIDEBAR = p.sidebar
        SURFACE = p.surface
        SURFACE_HOVER = p.surfaceHover
        TRACK = p.track
        DIVIDER = p.divider
        PILL = p.pill
        SCROLL_TRACK = p.scrollTrack
        TEXT = p.text
        TEXT_DIM = p.textDim
        TEXT_MUTED = p.textMuted
        DANGER = p.danger
        KNOB = p.knob
        OUTLINE = p.outline
        OUTLINE_HOVER = p.outlineHover
        TOOLTIP = p.tooltip
        TOOLTIP_BORDER = p.tooltipBorder
        PREVIEW_STAGE = p.previewStage
        LIGHT = p.light
        GLASS = p.glass
        PANEL_RADIUS = p.panelRadius
        GLASS_TINT = p.glassTint
        GLASS_RIM = p.glassRim
        GLASS_BEVEL = p.glassBevel
        GLASS_REFRACT = p.glassRefract
        OFF = DANGER
        ACCENT = accent or OPAQUE
        ACCENT_HOVER = hover(ACCENT)
        ACCENT_SOFT = tint(ACCENT, 0.2f)
        ACCENT_SOFT_HOVER = tint(ACCENT, 0.3f)
        ACCENT_FAINT = tint(ACCENT, 0.1f)
        ACCENT_SELECTION = tint(ACCENT, 0.35f)
        ACCENT_LINE = tint(ACCENT, 0.5f)
    }

    @JvmStatic
    fun tint(accent: Int, amount: Float): Int {
        if (amount >= 1.0f) {
            return accent or OPAQUE
        }
        return ColorUtil.lerp(PANEL or OPAQUE, accent or OPAQUE, Math.max(0.0f, amount)) or OPAQUE
    }

    @JvmStatic
    fun hover(accent: Int): Int {
        return ColorUtil.lerp(accent or OPAQUE, if (LIGHT) -16777216 else -1, 0.12f) or OPAQUE
    }

    @JvmStatic
    fun fill(style: Style, accent: Int, p: Palette): Palette {
        p.danger = -43674
        p.knob = -526085
        p.light = false
        p.glass = false
        p.panelRim = 0
        p.panelRadius = 14.0f
        p.glassTint = 0
        p.glassRim = -1
        p.glassBevel = 0.0f
        p.glassRefract = 0.0f
        when (style) {
            Style.LIGHT -> {
                p.light = true
                p.backdropTop = 0x40000000
                p.backdropBottom = 0x73000000
                p.shadow = 0x66000000
                p.panel = -118229511
                p.panelSheen = -1711276033
                p.panelBorder = 0x1F000000
                p.sidebar = 253436467
                p.surface = 0xB000000
                p.surfaceHover = 0x16000000
                p.track = 0x21000000
                p.divider = 0x16000000
                p.pill = 0x10000000
                p.scrollTrack = 0x12000000
                p.text = -15065819
                p.textDim = -10919565
                p.textMuted = -7103832
                p.danger = -2083766
                p.knob = -1
                p.outline = 0x1C000000
                p.outlineHover = 0x38000000
                p.tooltip = -117440513
                p.tooltipBorder = 0x24000000
                p.previewStage = -350807519
            }
            Style.LIQUID_GLASS -> {
                glassCommon(p)
                p.backdropTop = 0x14000000
                p.backdropBottom = 0x47000000
                p.panel = -1944840160
                p.panelSheen = 0x24FFFFFF
                p.panelBorder = 0x33FFFFFF
                p.glassTint = ColorUtil.withAlpha(-15986922, 0.4f)
                p.glassRim = -1
                p.text = -1
                p.textDim = -1972497
                p.textMuted = -5195578
                p.tooltip = -1038475736
                p.tooltipBorder = 0x66FFFFFF
            }
            Style.TINTED_GLASS -> {
                glassCommon(p)
                val tint = accent or OPAQUE
                val rim = ColorUtil.brighten(tint, 0.55f)
                p.backdropTop = 0x1F000000
                p.backdropBottom = 0x5C000000
                p.panel = ColorUtil.withAlpha(ColorUtil.lerp(-15723750, tint, 0.3f), 0.8f)
                p.panelSheen = ColorUtil.withAlpha(ColorUtil.brighten(tint, 0.7f), 0.18f)
                p.panelBorder = ColorUtil.withAlpha(rim, 0.4f)
                p.glassTint = ColorUtil.withAlpha(ColorUtil.lerp(-15986922, tint, 0.42f), 0.52f)
                p.glassRim = rim
                p.sidebar = ColorUtil.withAlpha(ColorUtil.brighten(tint, 0.5f), 0.07f)
                p.surface = ColorUtil.withAlpha(ColorUtil.brighten(tint, 0.65f), 0.08f)
                p.surfaceHover = ColorUtil.withAlpha(ColorUtil.brighten(tint, 0.65f), 0.15f)
                p.divider = ColorUtil.withAlpha(rim, 0.2f)
                p.pill = ColorUtil.withAlpha(rim, 0.14f)
                p.text = -1
                p.textDim = ColorUtil.lerp(-1972497, rim, 0.2f)
                p.textMuted = ColorUtil.lerp(-5590334, rim, 0.3f)
                p.outline = ColorUtil.withAlpha(rim, 0.28f)
                p.outlineHover = ColorUtil.withAlpha(rim, 0.55f)
                p.tooltip = ColorUtil.withAlpha(ColorUtil.lerp(-15328992, tint, 0.22f), 0.9f)
                p.tooltipBorder = ColorUtil.withAlpha(rim, 0.5f)
            }
            Style.DARK -> {
                p.backdropTop = 0x73000000
                p.backdropBottom = -1342177280
                p.shadow = -1946157056
                p.panel = -200404970
                p.panelSheen = 0xCFFFFFF
                p.panelBorder = 0x1CFFFFFF
                p.sidebar = 0x59000000
                p.surface = 0xCFFFFFF
                p.surfaceHover = 0x16FFFFFF
                p.track = 0x26FFFFFF
                p.divider = 0x14FFFFFF
                p.pill = 0x12FFFFFF
                p.scrollTrack = 0xDFFFFFF
                p.text = -920584
                p.textDim = -6642763
                p.textMuted = -10656653
                p.outline = 0x1FFFFFFF
                p.outlineHover = 0x45FFFFFF
                p.tooltip = -233301212
                p.tooltipBorder = 0x1FFFFFFF
                p.previewStage = 0x2E000000
            }
        }
        return p
    }

    private fun glassCommon(p: Palette) {
        p.glass = true
        p.panelRadius = 28.0f
        p.glassBevel = 28.0f
        p.glassRefract = 20.0f
        p.shadow = 0x59000000
        p.panelRim = 0x1AFFFFFF
        p.sidebar = 0xDFFFFFF
        p.surface = 0x12FFFFFF
        p.surfaceHover = 0x24FFFFFF
        p.track = 0x38FFFFFF
        p.divider = 0x26FFFFFF
        p.pill = 0x1CFFFFFF
        p.scrollTrack = 0x1AFFFFFF
        p.knob = -1
        p.outline = 0x33FFFFFF
        p.outlineHover = 0x6BFFFFFF
        p.previewStage = 1795491595
    }

    @JvmStatic
    fun readableAccent(color: Int): Int {
        return color or OPAQUE
    }

    enum class Style(private val displayName: String, private val description: String) : Displayable {
        DARK("Dark Mode", "Deep, solid and calm"),
        LIGHT("Light Mode", "Bright paper-white panels"),
        LIQUID_GLASS("Liquid Glass", "Frosted glass that bends the light"),
        TINTED_GLASS("Tinted Glass", "Liquid glass in your effect color");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    class Palette {
        @JvmField var backdropTop = 0
        @JvmField var backdropBottom = 0
        @JvmField var shadow = 0
        @JvmField var panel = 0
        @JvmField var panelSheen = 0
        @JvmField var panelBorder = 0
        @JvmField var panelRim = 0
        @JvmField var sidebar = 0
        @JvmField var surface = 0
        @JvmField var surfaceHover = 0
        @JvmField var track = 0
        @JvmField var divider = 0
        @JvmField var pill = 0
        @JvmField var scrollTrack = 0
        @JvmField var text = 0
        @JvmField var textDim = 0
        @JvmField var textMuted = 0
        @JvmField var danger = 0
        @JvmField var knob = 0
        @JvmField var outline = 0
        @JvmField var outlineHover = 0
        @JvmField var tooltip = 0
        @JvmField var tooltipBorder = 0
        @JvmField var previewStage = 0
        @JvmField var light = false
        @JvmField var glass = false
        @JvmField var panelRadius = 0.0f
        @JvmField var glassTint = 0
        @JvmField var glassRim = 0
        @JvmField var glassBevel = 0.0f
        @JvmField var glassRefract = 0.0f
    }
}
