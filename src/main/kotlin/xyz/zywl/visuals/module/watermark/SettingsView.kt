/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing

internal class SettingsView(private val wm: WaterMarkModule) {
    private val sections = ArrayList<Module>()
    private val labels = ArrayList<String>()
    private val icons = ArrayList<IslandIcons.Icon>()
    private val labelW = FloatArray(IDS.size)
    private val chipGlow = FloatArray(IDS.size)
    private var allKnob = -1.0f
    private var measuredPx = 0
    private var narrowMode = false
    private var allLabelW = 0.0f
    private var modulesLabelW = 0.0f
    private var allEnd = 0.0f
    private var themesStart = 0.0f
    private var themesEnd = 0.0f
    private var posStart = 0.0f
    private var soundStart = 0.0f
    private var modulesStart = 0.0f
    private var width = 0.0f
    private val chipX = FloatArray(IDS.size)
    private val chipW = FloatArray(IDS.size)

    private fun collect() {
        if (sections.isNotEmpty()) return
        for (i in IDS.indices) {
            val module = Core.instance!!.modules.get(IDS[i]) ?: continue
            sections.add(module)
            labels.add(SHORT[i])
            icons.add(ICONS[i])
        }
    }

    @JvmName("sections")
    internal fun sections(): List<Module> {
        collect()
        return sections
    }

    @JvmName("setNarrow")
    internal fun setNarrow(narrow: Boolean) {
        narrowMode = narrow
    }

    private fun chipIcon(s: IslandStyle): Float = s.icon * 0.95f
    private fun swatch(s: IslandStyle): Float = s.icon * 0.42f
    private fun screenW(s: IslandStyle): Float = s.icon * 2.1f
    private fun switchW(s: IslandStyle): Float = s.icon * 1.9f

    @JvmName("measure")
    internal fun measure(d: IslandDraw, s: IslandStyle, asNarrow: Boolean): Float {
        collect()
        val px = d.pixels(s.small)
        if (px != measuredPx) {
            measuredPx = px
            for (i in labels.indices) labelW[i] = d.width(false, s.small, labels[i])
            allLabelW = d.width(true, s.small, "All")
            modulesLabelW = d.width(false, s.small, MODULES)
        }
        var w = s.pad + switchW(s) + s.gap + allLabelW + s.pad
        for (i in sections.indices) {
            w += chipWidth(s, i, asNarrow) + (if (i == 0) s.pad * 0.6f else s.gap * 0.6f)
        }
        w += s.pad * 0.6f
        w += s.pad + STYLES.size * swatch(s) * 2.0f + (STYLES.size - 1) * s.gap + s.pad
        w += s.pad + screenW(s) + s.pad
        w += s.pad + s.icon + s.pad
        return w + (s.pad * 0.6f + modulesChipWidth(s, asNarrow) + s.pad * 0.6f)
    }

    private fun chipWidth(s: IslandStyle, i: Int, asNarrow: Boolean): Float {
        var w = s.gap * 1.2f + chipIcon(s) + s.gap * 1.2f
        if (!asNarrow) w += labelW[i] + s.gap * 0.3f
        return w
    }

    private fun modulesChipWidth(s: IslandStyle, asNarrow: Boolean): Float {
        var w = s.gap * 1.2f + chipIcon(s) + s.gap * 0.5f + s.icon * 0.6f + s.gap * 0.9f
        if (!asNarrow) w += s.gap * 0.3f + modulesLabelW
        return w
    }

    @JvmName("draw")
    internal fun draw(d: IslandDraw, s: IslandStyle, start: Float, cy: Float, dt: Float) {
        collect()
        var x = start + s.pad
        var anyOn = false
        var allOn = sections.isNotEmpty()
        for (module in sections) {
            anyOn = anyOn or module.isEnabled
            allOn = allOn and module.isEnabled
        }
        val target = if (allOn) 1.0f else 0.0f
        allKnob = if (allKnob < 0.0f) target else Easing.approach(allKnob, target, 18.0f, dt)
        val sw = switchW(s)
        val sh = s.icon * 1.05f
        ModulesPanel.control(d, x, cy - sh / 2.0f, sw, sh, "quick All")
        val track = ColorUtil.lerp(ColorUtil.withAlpha(s.text, 0.2f), s.accentAt(x + sw / 2.0f), allKnob)
        d.roundRect(x, cy - sh / 2.0f, sw, sh, sh / 2.0f, track)
        val r = sh / 2.0f - 1.6f
        val kx = x + 1.6f + r + (sw - 3.2f - 2.0f * r) * allKnob
        d.circle(kx, cy, r, -1)
        if (anyOn && !allOn) d.circle(x + sw * 0.5f, cy, 1.2f, s.text)
        x += sw + s.gap
        d.textMiddle(true, s.small, "All", x, cy, s.text)
        x += allLabelW + s.pad
        allEnd = x - start
        separator(d, s, x, cy)

        for (i in sections.indices) {
            val f = if (i == 0) s.pad * 0.6f else s.gap * 0.6f
            val module = sections[i]
            val cw = chipWidth(s, i, narrowMode)
            x += f
            chipX[i] = x - start
            chipW[i] = cw
            chipGlow[i] = Easing.approach(chipGlow[i], if (module.isEnabled) 1.0f else 0.0f, 14.0f, dt)
            val ch = s.height * 0.72f
            val accent = s.accentAt(x + cw / 2.0f)
            ModulesPanel.control(d, x, cy - ch / 2.0f, cw, ch, "quick ${labels[i]}")
            if (chipGlow[i] > 0.01f) {
                d.roundRect(x, cy - ch / 2.0f, cw, ch, ch / 2.0f, ColorUtil.withAlpha(accent, (if (s.light) 0.16f else 0.22f) * chipGlow[i]))
            }
            val ic = chipIcon(s)
            val color = ColorUtil.lerp(s.muted, accent, chipGlow[i])
            d.icon(icons[i], x + s.gap * 1.2f, cy - ic / 2.0f, ic, color)
            if (!narrowMode) {
                d.textMiddle(false, s.small, labels[i], x + s.gap * 1.2f + ic + s.gap * 0.3f, cy, ColorUtil.lerp(s.muted, s.text, chipGlow[i]))
            }
            x += cw
        }
        x += s.pad * 0.6f
        separator(d, s, x, cy)
        themesStart = x - start
        x += s.pad
        val current = Core.instance!!.theme.get()
        val sr = swatch(s)
        for (style in STYLES) {
            val cx = x + sr
            ModulesPanel.control(d, cx - sr, cy - sr, sr * 2.0f, sr * 2.0f, "quick theme ${style.name}")
            if (style == current) {
                d.outline(cx - sr - 2.2f, cy - sr - 2.2f, sr * 2.0f + 4.4f, sr * 2.0f + 4.4f, sr + 2.2f, 1.2f, s.accentAt(cx))
            }
            swatchFill(d, s, style, cx, cy, sr)
            x += sr * 2.0f + s.gap
        }
        x += s.pad - s.gap
        themesEnd = x - start
        separator(d, s, x, cy)
        posStart = x - start
        val scrW = screenW(s)
        val scrH = s.icon * 1.3f
        val sy = cy - scrH / 2.0f
        x += s.pad
        ModulesPanel.control(d, x, sy, scrW, scrH, "quick position")
        d.outline(x, sy, scrW, scrH, 2.5f, 1.0f, ColorUtil.withAlpha(s.text, 0.55f))
        val at = wm.anchor.get()
        for (a in ANCHORS) {
            val dx = x + scrW * dotX(a)
            val dy = sy + scrH * dotY(a)
            if (a == at) d.circle(dx, dy, 2.1f, s.accentAt(dx))
            else d.circle(dx, dy, 1.4f, ColorUtil.withAlpha(s.text, 0.5f))
        }
        x += scrW + s.pad
        separator(d, s, x, cy)
        soundStart = x - start
        val muted = Core.instance!!.sounds.mute.get()
        x += s.pad
        ModulesPanel.control(d, x, cy - s.icon / 2.0f, s.icon, s.icon, "quick sounds")
        d.icon(if (muted) IslandIcons.Icon.SPEAKER_OFF else IslandIcons.Icon.SPEAKER, x, cy - s.icon / 2.0f, s.icon, if (muted) s.muted else s.text)
        x += s.icon + s.pad
        separator(d, s, x, cy)
        modulesStart = x - start
        val mw = modulesChipWidth(s, narrowMode)
        val mh = s.height * 0.72f
        x += s.pad * 0.6f
        ModulesPanel.control(d, x, cy - mh / 2.0f, mw, mh, "quick Modules")
        d.roundRect(x, cy - mh / 2.0f, mw, mh, mh / 2.0f, ColorUtil.withAlpha(s.text, if (s.light) 0.08f else 0.1f))
        val ic = chipIcon(s)
        var mx = x + s.gap * 1.2f
        d.icon(IslandIcons.Icon.LIST, mx, cy - ic / 2.0f, ic, s.text)
        mx += ic
        if (!narrowMode) {
            mx += s.gap * 0.3f
            d.textMiddle(false, s.small, MODULES, mx, cy, s.text)
            mx += modulesLabelW
        }
        val ai = s.icon * 0.6f
        d.icon(IslandIcons.Icon.FORWARD, mx + s.gap * 0.5f, cy - ai / 2.0f, ai, ColorUtil.withAlpha(s.text, 0.6f))
        x += mw + s.pad * 0.6f
        width = x - start
    }

    @JvmName("hit")
    internal fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: IslandItem.Hit): Boolean {
        val lx = mx - x
        val top = cy - s.height / 2.0f
        if (lx < 0.0f || lx > width) return false
        if (lx < allEnd) {
            val tip = if (allEnabled()) "Turn every visual section off" else "Turn every visual section on"
            hit.set(null, x + s.pad * 0.5f, top + 3.0f, allEnd - s.pad, s.height - 6.0f, ACT_ALL, tip, true)
            return true
        }
        for (i in sections.indices) {
            if (lx >= chipX[i] && lx < chipX[i] + chipW[i]) {
                val module = sections[i]
                val tip = module.name + if (module.isEnabled) ": on (click to turn off)" else ": off (click to turn on)"
                hit.set(null, x + chipX[i], cy - s.height * 0.36f, chipW[i], s.height * 0.72f, ACT_CHIP + i, tip, true)
                return true
            }
        }
        if (lx >= themesStart && lx < themesEnd) {
            val sr = swatch(s)
            val sx = x + themesStart + s.pad
            for (i in STYLES.indices) {
                val cx = sx + sr + i * (sr * 2.0f + s.gap)
                if (Math.abs(mx - cx) <= sr + s.gap / 2.0f) {
                    hit.set(null, cx - sr - 3.0f, cy - sr - 3.0f, sr * 2.0f + 6.0f, sr * 2.0f + 6.0f, ACT_THEME + i, "Theme: ${STYLES[i].displayName()}", true)
                    return true
                }
            }
            return false
        }
        if (lx >= modulesStart) {
            hit.set(
                null, x + modulesStart + s.pad * 0.6f, cy - s.height * 0.36f, modulesChipWidth(s, narrowMode), s.height * 0.72f,
                ACT_MODULES, "The island's modules: every one by name, to turn on or off", true
            )
            return true
        }
        if (lx >= soundStart) {
            val tip = if (Core.instance!!.sounds.mute.get()) "Mod sounds: off (click to turn on)" else "Mod sounds"
            hit.set(null, x + soundStart + s.pad * 0.5f, cy - s.icon * 0.8f, s.icon + s.pad, s.icon * 1.6f, ACT_SOUND, tip, true)
            return true
        }
        if (lx >= posStart) {
            val scrW = screenW(s)
            val scrH = s.icon * 1.3f
            val sx = x + posStart + s.pad
            val sy = cy - scrH / 2.0f
            var best: WaterMarkModule.Anchor? = null
            var bestD = Float.MAX_VALUE
            for (a in ANCHORS) {
                val dx = sx + scrW * dotX(a) - mx
                val dy = sy + scrH * dotY(a) - my
                val dd = dx * dx + dy * dy
                if (dd < bestD) {
                    bestD = dd
                    best = a
                }
            }
            if (best != null) {
                hit.set(null, sx - 3.0f, sy - 3.0f, scrW + 6.0f, scrH + 6.0f, ACT_POS + best.ordinal, "Move the island: ${best.displayName()}", true)
                return true
            }
        }
        return false
    }

    @JvmName("chipCenterForTest")
    internal fun chipCenterForTest(n: Int): FloatArray? =
        if (n in sections.indices) floatArrayOf(chipX[n] + chipW[n] / 2.0f) else null

    @JvmName("click")
    internal fun click(action: Int) {
        when (action) {
            ACT_ALL -> {
                val on = !allEnabled()
                wm.setAllSections(on)
                wm.islandToggle(on)
            }
            in ACT_CHIP until ACT_CHIP + sections.size -> {
                val module = sections[action - ACT_CHIP]
                module.isEnabled = !module.isEnabled
                wm.islandToggle(module.isEnabled)
            }
            in ACT_THEME until ACT_THEME + STYLES.size -> {
                Core.instance!!.theme.set(STYLES[action - ACT_THEME])
                wm.islandClick()
            }
            in ACT_POS until ACT_POS + ANCHORS.size -> {
                wm.anchor.set(ANCHORS[action - ACT_POS])
                wm.islandClick()
            }
            ACT_SOUND -> {
                Core.instance!!.toggleSoundMute()
                wm.islandToggle(!Core.instance!!.sounds.mute.get())
            }
            ACT_MODULES -> wm.openModulesRow(true)
        }
    }

    private fun allEnabled(): Boolean {
        var enabled = sections.isNotEmpty()
        for (module in sections) enabled = enabled and module.isEnabled
        return enabled
    }

    companion object {
        const val ACT_ALL = 100
        const val ACT_CHIP = 200
        const val ACT_THEME = 300
        const val ACT_POS = 400
        const val ACT_SOUND = 450
        const val ACT_MODULES = 460
        private const val MODULES = "Modules"
        private val IDS = arrayOf(
            "target_aura", "hit_effect", "kill_effects", "landing_impact", "trails", "weapons",
            "glow", "cosmetics", "particles", "ambience", "dynamic_skies", "motion_blur", "block_outline", "ui"
        )
        private val SHORT = arrayOf("Aura", "Hit", "Kills", "Landing", "Trails", "Weapons", "Glow", "Cosmetics", "Particles", "Ambience", "Sky", "Blur", "Outline", "UI")
        private val ICONS = arrayOf(
            IslandIcons.Icon.AURA, IslandIcons.Icon.HIT, IslandIcons.Icon.SKULL, IslandIcons.Icon.LANDING, IslandIcons.Icon.TRAIL, IslandIcons.Icon.SWORD,
            IslandIcons.Icon.GLOW, IslandIcons.Icon.WINGS, IslandIcons.Icon.PARTICLES, IslandIcons.Icon.WIND, IslandIcons.Icon.SKY, IslandIcons.Icon.MOTION, IslandIcons.Icon.BLOCK, IslandIcons.Icon.UI
        )
        private val STYLES = Theme.Style.values()
        private val ANCHORS = WaterMarkModule.Anchor.values()

        private fun separator(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
            d.hairline(x, cy - s.height * 0.25f, s.height * 0.5f, s.separator)
        }

        private fun swatchFill(d: IslandDraw, s: IslandStyle, style: Theme.Style, cx: Float, cy: Float, r: Float) {
            when (style) {
                Theme.Style.LIGHT -> {
                    d.circle(cx, cy, r, -788999)
                    d.outline(cx - r, cy - r, r * 2.0f, r * 2.0f, r, 0.8f, 0x33000000)
                }
                Theme.Style.LIQUID_GLASS -> {
                    d.circle(cx, cy, r, -6310186)
                    d.circle(cx - r * 0.3f, cy - r * 0.3f, r * 0.45f, -855638017)
                }
                Theme.Style.TINTED_GLASS -> {
                    d.circle(cx, cy, r, s.accentAt(cx))
                    d.circle(cx - r * 0.3f, cy - r * 0.3f, r * 0.45f, -1711276033)
                }
                else -> {
                    d.circle(cx, cy, r, -15329249)
                    d.outline(cx - r, cy - r, r * 2.0f, r * 2.0f, r, 0.8f, 0x55FFFFFF)
                }
            }
        }

        private fun dotX(a: WaterMarkModule.Anchor): Float = when (a) {
            WaterMarkModule.Anchor.TOP_LEFT, WaterMarkModule.Anchor.BOTTOM_LEFT -> 0.2f
            WaterMarkModule.Anchor.TOP_RIGHT, WaterMarkModule.Anchor.BOTTOM_RIGHT -> 0.8f
            else -> 0.5f
        }

        private fun dotY(a: WaterMarkModule.Anchor): Float =
            if (a == WaterMarkModule.Anchor.BOTTOM_LEFT || a == WaterMarkModule.Anchor.BOTTOM_RIGHT) 0.74f else 0.26f
    }
}
