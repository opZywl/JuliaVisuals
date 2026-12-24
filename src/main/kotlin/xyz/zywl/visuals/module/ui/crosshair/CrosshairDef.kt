/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import com.google.gson.JsonObject
import java.util.Collections
import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class CrosshairDef internal constructor(
    @JvmField val kind: Kind,
    prefix: String,
    initialStyle: ModeSetting<CrosshairStyle>,
) {
    private val all = ArrayList<Setting>()
    private val aiming = kind == Kind.AIMING
    private val zoomed = kind == Kind.ZOOMED
    @JvmField val style = add(initialStyle, "Style")

    private val basics = BooleanSupplier { style.get().usesBasics() }
    private val classic = forStyle(CrosshairStyle.CLASSIC)
    private val notVanilla = BooleanSupplier { style.get() != CrosshairStyle.VANILLA }

    @JvmField val color = add(ColorSetting(prefix + "color", "Color", "The crosshair's color.", ColorSetting.Mode.STATIC, if (zoomed) -49088 else -1, -9806593, 1.0).visible(notVanilla).terms("crosshair color", "colour"), "Color")
    @JvmField val opacity = add(SliderSetting(prefix + "opacity", "Opacity", "How solid the crosshair is.", 0.05, 1.0, 1.0, 0.05).visible(notVanilla), "Look")
    @JvmField val size = add(SliderSetting(prefix + "size", "Size", "How big it is (pixels at 1080p).", 1.0, 40.0, if (aiming || zoomed) 14.0 else 6.0, 0.5).unit(" px").visible(basics).terms("length", "scale"), "Look")
    @JvmField val thickness = add(SliderSetting(prefix + "thickness", "Thickness", "How thick its lines are.", 0.5, 8.0, if (zoomed) 1.0 else if (aiming) 1.5 else 2.0, 0.5).unit(" px").visible(basics), "Look")
    @JvmField val gap = add(SliderSetting(prefix + "gap", "Gap", "The empty space in the middle (where it applies).", -5.0, 30.0, 3.0, 0.5).unit(" px").visible(basics), "Look")
    @JvmField val sizeMode = add(ModeSetting(prefix + "sizeMode", "Size Mode", "Whether it keeps its pixel size or grows with the screen.", SizeMode::class.java, SizeMode.FIXED).visible(notVanilla).terms("resolution", "scale"), "Look")
    @JvmField val pixelPerfect = add(BooleanSetting(prefix + "pixelPerfect", "Pixel-Perfect", "Thin lines snap to whole pixels so they stay crisp (off: smooth, anti-aliased).", true).visible(notVanilla).terms("crisp", "sharp", "antialias"), "Look")
    @JvmField val blend = add(ModeSetting(prefix + "blend", "Blend", "How it mixes with what is behind it.", Blend::class.java, Blend.NORMAL).visible(notVanilla).terms("invert", "additive"), "Look")
    @JvmField val outline = add(BooleanSetting(prefix + "outline", "Outline", "A thin border around it, so it shows on any background.", !zoomed).visible(notVanilla).terms("border", "stroke"), "Outline")
    private val outlined = BooleanSupplier { outline.get() && style.get() != CrosshairStyle.VANILLA }
    @JvmField val outlineThickness = add(SliderSetting(prefix + "outlineThickness", "Outline Thickness", "How thick the border is.", 0.5, 3.0, 1.0, 0.5).unit(" px").visible(outlined), "Outline")
    @JvmField val outlineOpacity = add(SliderSetting(prefix + "outlineOpacity", "Outline Opacity", "How solid the border is.", 0.05, 1.0, 0.6, 0.05).visible(outlined), "Outline")
    @JvmField val outlineColor = add(ColorSetting(prefix + "outlineColor", "Outline Color", "The border's color.", ColorSetting.Mode.STATIC, -16777216, -16777216, 1.0).skipSetAll().visible(outlined), "Outline")

    @JvmField val dot = add(BooleanSetting(prefix + "dot", "Center Dot", "A dot in the middle.", zoomed).visible(notVanilla).terms("center dot", "middle"), "Center Dot")
    private val dotted = BooleanSupplier { dot.get() && style.get() != CrosshairStyle.VANILLA }
    @JvmField val dotSize = add(SliderSetting(prefix + "dotSize", "Dot Size", "How big the dot is.", 1.0, 10.0, if (zoomed) 1.5 else 2.0, 0.5).unit(" px").visible(dotted), "Center Dot")
    @JvmField val dotOpacity = add(SliderSetting(prefix + "dotOpacity", "Dot Opacity", "How solid the dot is.", 0.05, 1.0, 1.0, 0.05).visible(dotted), "Center Dot")
    @JvmField val dotShape = add(ModeSetting(prefix + "dotShape", "Dot Shape", "Square or round.", Ends::class.java, Ends.ROUNDED).visible(dotted), "Center Dot")
    @JvmField val glow = add(BooleanSetting(prefix + "glow", "Glow", "A soft glow around it.", false).visible(notVanilla).terms("bloom", "neon"), "Glow")
    @JvmField val glowStrength = add(SliderSetting(prefix + "glowStrength", "Glow Strength", "How bright the glow is.", 0.05, 1.0, 0.5, 0.05).visible { glow.get() && style.get() != CrosshairStyle.VANILLA }, "Glow")

    @JvmField val rotation = add(SliderSetting(prefix + "rotation", "Rotation", "A fixed angle.", -180.0, 180.0, 0.0, 1.0).unit("\u00b0").visible(notVanilla).terms("angle", "tilt"), "Motion")
    @JvmField val spinSpeed = add(SliderSetting(prefix + "spinSpeed", "Spin Speed", "How fast it turns (0: still).", 0.0, 720.0, 0.0, 5.0).unit("\u00b0/s").visible(notVanilla).terms("rotate", "spin"), "Motion")
    @JvmField val spinDirection = add(ModeSetting(prefix + "spinDirection", "Spin Direction", "Which way it turns.", Spin::class.java, Spin.CLOCKWISE).visible { spinSpeed.get() > 0.0 && style.get() != CrosshairStyle.VANILLA }, "Motion")
    @JvmField val pulseAmount = add(SliderSetting(prefix + "pulseAmount", "Pulse", "How much its size and opacity breathe (0: steady).", 0.0, 1.0, 0.0, 0.05).visible(notVanilla).terms("breathe", "breathing"), "Motion")
    @JvmField val pulseSpeed = add(SliderSetting(prefix + "pulseSpeed", "Pulse Speed", "Breaths a second.", 0.2, 4.0, 1.0, 0.1).unit(" Hz").visible { pulseAmount.get() > 0.0 && style.get() != CrosshairStyle.VANILLA }, "Motion")
    @JvmField val segments = add(SliderSetting(prefix + "segments", "Segments", "How many arcs the spinner has.", 3.0, 6.0, 4.0, 1.0).visible(forStyle(CrosshairStyle.SPINNER)), "Look")
    @JvmField val orbiters = add(SliderSetting(prefix + "orbiters", "Orbiting Dots", "How many dots orbit.", 2.0, 3.0, 3.0, 1.0).visible(forStyle(CrosshairStyle.ORBIT)), "Look")
    @JvmField val inner = LineSet(this, prefix + "inner", "Inner Lines", true, 1.0, if (aiming) 8.0 else 5.0, 2.0, 3.0, "FPS Builder \u00b7 Inner Lines")
    @JvmField val outer = LineSet(this, prefix + "outer", "Outer Lines", false, 0.5, 3.0, 2.0, 12.0, "FPS Builder \u00b7 Outer Lines")

    init {
        for (set in arrayOf(inner, outer)) {
            for (s in arrayOf<Setting>(set.show, set.opacity, set.length, set.linked, set.lengthV, set.thickness, set.offset, set.moveError, set.moveMult, set.clickError, set.clickMult, set.fade)) {
                s.visible(classic)
            }
        }
    }

    @JvmField val top = add(BooleanSetting(prefix + "top", "Top Line", "The line above the center (off: T-style).", true).visible(classic).terms("t-style", "t style"), "FPS Builder \u00b7 Lines")
    @JvmField val bottom = add(BooleanSetting(prefix + "bottom", "Bottom Line", "The line below the center.", true).visible(classic), "FPS Builder \u00b7 Lines")
    @JvmField val left = add(BooleanSetting(prefix + "left", "Left Line", "The line left of the center.", true).visible(classic), "FPS Builder \u00b7 Lines")
    @JvmField val right = add(BooleanSetting(prefix + "right", "Right Line", "The line right of the center.", true).visible(classic), "FPS Builder \u00b7 Lines")
    @JvmField val ends = add(ModeSetting(prefix + "ends", "Line Ends", "Square or rounded.", Ends::class.java, Ends.SQUARE).visible(classic), "FPS Builder \u00b7 Lines")
    @JvmField val split = add(BooleanSetting(prefix + "split", "Split", "When you move or click, the outer part of each line breaks away and drifts out (like CS2's dynamic crosshair).", false).visible(classic).terms("dynamic", "cs2"), "FPS Builder \u00b7 Split")
    private val splitOn = BooleanSupplier { split.get() && style.get() == CrosshairStyle.CLASSIC }
    @JvmField val splitDistance = add(SliderSetting(prefix + "splitDistance", "Split Distance", "How far the broken-off parts drift.", 1.0, 30.0, 8.0, 0.5).unit(" px").visible(splitOn), "FPS Builder \u00b7 Split")
    @JvmField val splitInner = add(SliderSetting(prefix + "splitInner", "Inner Opacity", "How solid the inner part stays while split.", 0.0, 1.0, 1.0, 0.05).visible(splitOn), "FPS Builder \u00b7 Split")
    @JvmField val splitOuter = add(SliderSetting(prefix + "splitOuter", "Outer Opacity", "How solid the broken-off part is.", 0.0, 1.0, 0.5, 0.05).visible(splitOn), "FPS Builder \u00b7 Split")
    @JvmField val splitRatio = add(SliderSetting(prefix + "splitRatio", "Split Ratio", "How much of each line breaks away.", 0.1, 0.9, 0.35, 0.05).visible(splitOn), "FPS Builder \u00b7 Split")

    private fun forStyle(s: CrosshairStyle): BooleanSupplier = BooleanSupplier { style.get() == s }

    @JvmName("add")
    internal fun <S : Setting> add(s: S, group: String): S {
        all.add(s.group<Setting>(group))
        return s
    }

    fun all(): List<Setting> = Collections.unmodifiableList(all)

    fun toJson(): JsonObject {
        val o = JsonObject()
        for (s in all) {
            o.add(s.id, s.toJson())
        }
        return o
    }

    fun fromJson(o: JsonObject?): Boolean {
        for (s in all) {
            val e = o?.get(s.id)
            if (e != null) s.fromJson(e) else s.reset()
        }
        if (wasImage(o)) {
            style.set(CrosshairStyle.CLASSIC)
            return true
        }
        return false
    }

    fun reset() {
        for (s in all) s.reset()
    }

    fun copyFrom(from: CrosshairDef) {
        for (i in all.indices) {
            all[i].fromJson(from.all[i].toJson())
        }
    }

    enum class Kind { MAIN, ITEM, AIMING, ZOOMED }

    enum class SizeMode(private val label: String, private val help: String) : Displayable {
        FIXED("Fixed Pixels", "The same size at every resolution and GUI scale"),
        SCALED("Scale with Resolution", "Bigger on bigger screens (sizes are for 1080p)");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Blend(private val label: String, private val help: String) : Displayable {
        NORMAL("Normal", "Drawn over the world as it is"),
        INVERT("Invert", "Like vanilla: the colors under it inverted, visible on any background"),
        ADDITIVE("Additive", "Adds light: bright and glowing, softer on light backgrounds");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Spin(private val label: String, private val help: String) : Displayable {
        CLOCKWISE("Clockwise", "Turns to the right"),
        COUNTER("Counter-clockwise", "Turns to the left");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    enum class Ends(private val label: String, private val help: String) : Displayable {
        SQUARE("Square", "Crisp square ends"),
        ROUNDED("Rounded", "Soft round ends");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    class LineSet internal constructor(
        d: CrosshairDef, p: String, name: String, showOn: Boolean,
        defaultOpacity: Double, defaultLength: Double, defaultThickness: Double, defaultOffset: Double, group: String,
    ) {
        private val ofWhat = name.lowercase(Locale.ROOT)
        @JvmField val show = d.add(BooleanSetting(p + "Show", "Show " + name, "The " + ofWhat + " set of four lines.", showOn), group)
        private val on = BooleanSupplier { show.get() }
        @JvmField val opacity = d.add(SliderSetting(p + "Opacity", "Opacity", "How solid the " + ofWhat + " are.", 0.0, 1.0, defaultOpacity, 0.05).visible(on), group)
        @JvmField val length = d.add(SliderSetting(p + "Length", "Length", "How long each line is (pixels at 1080p; the horizontal lines when not linked).", 0.0, 30.0, defaultLength, 0.5).unit(" px").visible(on), group)
        @JvmField val linked = d.add(BooleanSetting(p + "Linked", "Link Lengths", "The vertical lines as long as the horizontal ones.", true).visible(on), group)
        @JvmField val lengthV = d.add(SliderSetting(p + "LengthV", "Vertical Length", "How long the top and bottom lines are.", 0.0, 30.0, defaultLength, 0.5).unit(" px").visible(on).visible { !linked.get() }, group)
        @JvmField val thickness = d.add(SliderSetting(p + "Thickness", "Thickness", "How thick the lines are.", 0.5, 10.0, defaultThickness, 0.5).unit(" px").visible(on), group)
        @JvmField val offset = d.add(SliderSetting(p + "Offset", "Offset", "How far from the center the lines start (below 0 they overlap into a solid plus).", -10.0, 40.0, defaultOffset, 0.5).unit(" px").visible(on).terms("gap"), group)
        @JvmField val moveError = d.add(BooleanSetting(p + "MoveError", "Movement Error", "Spreads while you move, sprint or jump.", false).visible(on).terms("dynamic", "spread"), group)
        @JvmField val moveMult = d.add(SliderSetting(p + "MoveMult", "Movement Multiplier", "How far moving spreads it.", 0.1, 3.0, 1.0, 0.1).unit("\u00d7").visible(on).visible { moveError.get() }, group)
        @JvmField val clickError = d.add(BooleanSetting(p + "ClickError", "Click Error", "Spreads on each attack click and recovers in about 150 ms.", false).visible(on).terms("firing error", "dynamic", "spread"), group)
        @JvmField val clickMult = d.add(SliderSetting(p + "ClickMult", "Click Multiplier", "How far a click spreads it.", 0.1, 3.0, 1.0, 0.1).unit("\u00d7").visible(on).visible { clickError.get() }, group)
        @JvmField val fade = d.add(BooleanSetting(p + "Fade", "Fade with Error", "Fades as it spreads.", false).visible(on).visible { moveError.get() || clickError.get() }, group)
    }

    companion object {
        @JvmStatic
        fun stored(kind: Kind): CrosshairDef =
            CrosshairDef(kind, "", ModeSetting("style", "Style", "What the crosshair looks like.", CrosshairStyle::class.java, defaultStyle(kind)))

        @JvmStatic
        fun defaultStyle(kind: Kind?): CrosshairStyle =
            if (kind == Kind.AIMING || kind == Kind.ZOOMED) CrosshairStyle.RETICLE else CrosshairStyle.CLASSIC

        @JvmStatic
        fun wasImage(o: JsonObject?): Boolean {
            val st = o?.get("style")
            return st != null && st.isJsonPrimitive && "IMAGE".equals(st.asString, ignoreCase = true)
        }
    }
}

private fun <S : Setting> S.visible(condition: BooleanSupplier): S = visibleWhen(condition)

private fun <S : Setting> S.terms(vararg words: String): S = keywords(*words)
