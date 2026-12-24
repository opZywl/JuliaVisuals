/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudGlint
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.watermark.IslandGlass
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.module.weapons.WeaponOptions.WheelIcons as WheelPictures
import xyz.zywl.visuals.module.weapons.WeaponOptions.WheelLabels
import xyz.zywl.visuals.module.weapons.WeaponOptions.WheelTheme
import xyz.zywl.visuals.module.weapons.WeaponWheel.State
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import java.util.Locale

internal class WheelRenderer(
    private val wheel: WeaponWheel,
    private val s: WheelSettings,
    private val content: WheelContent
) {
    private val look = HudLook()
    private val shine = HudGlint.Shine()
    private val shown = IntArray(24)
    private val lit = FloatArray(48)
    private var lastNanos = 0L
    private var dt = 0.0f
    private var pageFrom = -1
    private var pageDir = 0
    private var pageAt = 0L
    private var selectorShown = 0.0f
    @JvmField var sw = 0.0f
    @JvmField var sh = 0.0f
    @JvmField var cx = 0.0f
    @JvmField var cy = 0.0f
    @JvmField var radius = 0.0f
    @JvmField var inner = 0.0f
    private var fitShrunk = false
    private var iconPx = 0.0f
    private var bigPx = 0.0f
    private var picturesNanos = 0L
    private var backdropNanos = 0L
    private var costPictures = 0L
    private var costBackdrop = 0L
    private var costWheel = 0L
    private var costMax = 0L
    private var costFrames = 0L
    private var bg = 0
    private var slotFill = 0
    private var slotEdge = 0
    private var outline = 0
    private var accent = 0
    private var text = 0
    private var dim = 0
    private var muted = 0
    private var glassTint = 0
    private var glass = false
    private var border = false
    private var shadow = false
    private var glint = false
    private var minimal = false

    fun opened() {
        lit.fill(0.0f)
        lastNanos = 0L
        pageFrom = -1
        selectorShown = 0.0f
    }

    fun closed() {
        content.idle()
    }

    fun pageTurn(from: Int, to: Int, dir: Int) {
        pageFrom = from
        pageDir = dir
        pageAt = ClientClock.nanos()
    }

    fun visibility(): Float {
        val now = ClientClock.nanos()
        val open = Math.min(1.0f, (now - wheel.openedAt).toFloat() / OPEN_NANOS)
        var v = Easing.outCubic(Math.max(0.0f, open))
        if (wheel.state == State.CLOSING) {
            val c = Math.min(1.0f, (now - wheel.closedAt).toFloat() / CLOSE_NANOS)
            v *= 1.0f - Easing.inCubic(c)
        } else if (wheel.state == State.CLOSED || wheel.state == State.PENDING) {
            v = 0.0f
        }
        return v
    }

    private fun scale(): Float {
        val now = ClientClock.nanos()
        val open = Math.min(1.0f, Math.max(0.0f, (now - wheel.openedAt).toFloat() / OPEN_NANOS))
        var k = 0.84f + 0.16f * Easing.outBack(open)
        if (wheel.state == State.CLOSING) {
            val c = Math.min(1.0f, (now - wheel.closedAt).toFloat() / CLOSE_NANOS)
            k *= if (wheel.picked >= 0) 1.0f + 0.05f * Easing.outCubic(c) else 1.0f - 0.08f * Easing.inCubic(c)
        }
        return k
    }

    private fun popIn(k: Int, n: Int): Float {
        val since = ClientClock.nanos() - wheel.openedAt - if (n <= 1) 0L else STAGGER_NANOS * k / n
        return Math.max(0.0f, Math.min(1.0f, since.toFloat() / 1.52E8f))
    }

    private fun layout(w: Float, h: Float, inGame: Boolean) {
        sw = w
        sh = h
        cx = w / 2.0f
        cy = h / 2.0f
        var r = s.size.getFloat() / 100.0f * h / 2.0f
        fitShrunk = false
        if (inGame) {
            val max = roomInGame(r)
            if (max < r) {
                r = Math.max(MIN_RADIUS, max)
                fitShrunk = true
            }
        }
        radius = r
        inner = r * s.hole.getFloat() / 100.0f
    }

    private fun roomInGame(wanted: Float): Float {
        val mc = Minecraft.getMinecraft()
        val sf = scaleFactor(mc)
        val k = sf / Ui.px
        var best = Math.min(Float.MAX_VALUE, clearOf(hotbarGui(mc, sf), k, if (wheel.pages() > 1) 34.0f else 16.0f))
        val island = Core.instance!!.waterMark?.islandBounds()
        if (island != null) best = Math.min(best, clearOf(island, k, 16.0f))
        return if (best == Float.MAX_VALUE) wanted else best
    }

    private fun clearOf(gui: FloatArray, k: Float, margin: Float): Float {
        val x0 = gui[0] * k
        val y0 = gui[1] * k
        val x1 = (gui[0] + gui[2]) * k
        val y1 = (gui[1] + gui[3]) * k
        val dx = Math.max(x0 - cx, Math.max(0.0f, cx - x1))
        val dy = Math.max(y0 - cy, Math.max(0.0f, cy - y1))
        val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        return (d - margin) / 1.1f
    }

    private fun slotIcon(r0: Float, r1: Float, n: Int): Float {
        val ring = r1 - r0
        val mid = r0 + ring / 2.0f
        val chord = (2.0 * mid * Math.sin(Math.PI / Math.max(2, n))).toFloat()
        val size = Math.max(14.0f, Math.min(ring * 0.86f, chord * 0.85f))
        return if (s.labels.get() == WheelLabels.UNDER) size * 0.78f else size
    }

    private fun discOf(r0: Float, r1: Float): Float {
        val pad = Math.max(3.0f, r1 * 0.035f)
        return Math.max(10.0f, r0 - pad - Math.max(4.0f, s.gap.getFloat() * 0.9f + 2.0f))
    }

    fun prepare() {
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val px = mc.displayHeight / 1080.0f
        if (px <= 0.0f) return
        val saved = Ui.px
        Ui.px = px
        try {
            layout(mc.displayWidth / px, mc.displayHeight / px, !wheel.inMenu)
        } finally {
            Ui.px = saved
        }
        var n = 0
        val live = s.icons.get() == WheelPictures.LIVE
        iconPx = slotIcon(inner, radius, wheel.pageCount(wheel.page)) * 1.15f * px
        val pages = if (pageFrom >= 0 && pageFrom != wheel.page && ClientClock.nanos() - pageAt < PAGE_NANOS) {
            intArrayOf(wheel.page, pageFrom)
        } else intArrayOf(wheel.page)
        for (p in pages) {
            val first = wheel.pageStart(p)
            val count = wheel.pageCount(p)
            var i = 0
            while (i < count && n < shown.size) {
                shown[n++] = first + i
                i++
            }
        }
        val middle = if (s.labels.get() == WheelLabels.CENTER) selectedOrNone() else -2
        bigPx = discOf(inner, radius) * 0.95f * px
        content.prepare(shown, n, wheel.selected, middle, Math.round(iconPx), Math.round(bigPx), live, ClientClock.seconds())
        picturesNanos = System.nanoTime() - start
    }

    fun drawBackdropHud() {
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val px = mc.displayHeight / 1080.0f
        val savedPx = Ui.px
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.ortho(0.0, mc.displayWidth.toDouble(), mc.displayHeight.toDouble(), 0.0, 1000.0, 3000.0)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -2000.0f)
        GlStateManager.scale(px, px, 1.0f)
        Ui.px = px
        Ui.beginFrameQuick(HudGl.program())
        try {
            setHudState()
            backdrop(mc.displayWidth / px, mc.displayHeight / px, visibility())
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            GlStateManager.depthFunc(GL11.GL_LEQUAL)
            restoreHudState()
        }
        backdropNanos = System.nanoTime() - start
    }

    fun drawHud() {
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val px = mc.displayHeight / 1080.0f
        val sf = scaleFactor(mc)
        val savedPx = Ui.px
        GlStateManager.pushMatrix()
        GlStateManager.scale(px / sf, px / sf, 1.0f)
        Ui.px = px
        Ui.ensureFonts()
        Ui.beginFrameQuick(HudGl.program())
        try {
            setHudState()
            layout(mc.displayWidth / px, mc.displayHeight / px, true)
            drawWheel(visibility())
        } finally {
            Ui.endFrame()
            Ui.px = savedPx
            GlStateManager.popMatrix()
            GlStateManager.depthFunc(GL11.GL_LEQUAL)
            restoreHudState()
        }
        noteCost(System.nanoTime() - start)
    }

    fun drawInMenu(menuPx: Float) {
        val start = System.nanoTime()
        val mc = Minecraft.getMinecraft()
        val px = mc.displayHeight / 1080.0f
        val savedPx = Ui.px
        GlStateManager.pushMatrix()
        GlStateManager.scale(px / menuPx, px / menuPx, 1.0f)
        Ui.px = px
        try {
            val w = mc.displayWidth / px
            val h = mc.displayHeight / px
            val v = visibility()
            val b = System.nanoTime()
            backdrop(w, h, Math.max(v, 1.0E-4f))
            backdropNanos = System.nanoTime() - b
            layout(w, h, false)
            drawWheel(v)
        } finally {
            Ui.px = savedPx
            GlStateManager.popMatrix()
        }
        noteCost(System.nanoTime() - start - backdropNanos)
    }

    private fun noteCost(wheelNanos: Long) {
        val total = picturesNanos + backdropNanos + wheelNanos
        costPictures += picturesNanos
        costBackdrop += backdropNanos
        costWheel += wheelNanos
        costMax = Math.max(costMax, total)
        costFrames++
        backdropNanos = 0L
        picturesNanos = 0L
    }

    private fun backdrop(w: Float, h: Float, v: Float) {
        if (v <= 0.002f) return
        if (!s.blur.get()) {
            Ui.rect(0.0f, 0.0f, w, h, ColorUtil.withAlpha(OPAQUE, 0.16f * v))
            return
        }
        val strength = s.blurStrength.getFloat() / 100.0f
        if (!IslandGlass.hasScreen()) IslandGlass.captureScreen()
        val drawn = IslandGlass.hasScreen() &&
            IslandGlass.draw(0.0f, 0.0f, w, h, 0.0f, ColorUtil.withAlpha(-16382198, 0.5f), 0, v * strength)
        if (!drawn) Ui.rect(0.0f, 0.0f, w, h, ColorUtil.withAlpha(OPAQUE, 0.4f * strength * v))
    }

    private fun colors(dtSec: Float) {
        val theme = s.theme.get()
        look.update(HudLook.Mode.SAME, true, 1.0f, 0.0f, true, WaterMarkModule.GlassMode.AUTO, HudLook.Glint.SAME, Ui.px, dtSec)
        text = look.colors.text
        dim = look.colors.dim
        muted = look.colors.muted
        minimal = theme == WheelTheme.MINIMAL
        if (theme == WheelTheme.CUSTOM) {
            val opacity = s.backgroundOpacity.getFloat() / 100.0f
            bg = ColorUtil.withAlpha(s.background.getColor(0.0f), opacity)
            val slot = s.slotColor.getColor(0.0f)
            slotFill = ColorUtil.withAlpha(slot, Math.max(0.35f, Math.min(1.0f, opacity + 0.12f)))
            slotEdge = ColorUtil.withAlpha(ColorUtil.lerp(slot, -1, 0.25f), 0.5f)
            accent = s.highlight.getColor(0.0f) or OPAQUE
            outline = look.colors.outline
            border = s.border.get()
            glass = s.glass.get()
            glassTint = ColorUtil.withAlpha(s.background.getColor(0.0f), Math.max(0.3f, opacity))
            shadow = true
            glint = false
        } else {
            bg = look.colors.bg
            val solid = bg or OPAQUE
            val a = ColorUtil.alpha(bg) / 255.0f
            slotFill = ColorUtil.withAlpha(
                ColorUtil.lerp(solid, text, if (look.colors.light) 0.06f else 0.1f),
                Math.min(1.0f, a * 0.85f + 0.12f)
            )
            slotEdge = ColorUtil.withAlpha(look.colors.outline, 0.7f)
            accent = look.colors.accent
            outline = look.colors.outline
            border = look.outline
            glass = look.glass
            glassTint = look.colors.glassTint
            shadow = look.shadow
            glint = look.glint
        }
    }

    private fun accentAt(fraction: Float): Int {
        return if (s.theme.get() == WheelTheme.CUSTOM && s.highlight.mode != ColorSetting.Mode.STATIC) {
            s.highlight.getColor(fraction) or OPAQUE
        } else accent
    }

    private fun drawWheel(v: Float) {
        val now = ClientClock.nanos()
        dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
        lastNanos = now
        if (v <= 0.002f || !WheelShapes.ready()) return
        colors(dt)
        val k = scale()
        val r1 = radius * k
        val r0 = inner * k
        val pad = Math.max(3.0f, r1 * 0.035f)
        val ringIn = r0 - pad
        val ringOut = r1 + pad
        val disc = discOf(r0, r1)
        val gap = s.gap.getFloat() * k
        val round = Math.max(2.0f, Math.min(12.0f, (r1 - r0) * 0.14f))
        Ui.pushAlphaAbsolute(1.0f)
        try {
            if (!minimal) {
                if (shadow) {
                    val color = ColorUtil.withAlpha(OPAQUE, (if (look.colors.light) 0.18f else 0.38f) * v)
                    wholeRing(ringIn, ringOut, WheelShapes.GLOW, 22.0f * k, color)
                }
                panel(ringIn, ringOut, v)
                panel(0.0f, disc, v)
                if (glint) glintOver(ringIn, ringOut, disc, v)
                if (border) {
                    val line = ColorUtil.mulAlpha(outline, v)
                    wholeRing(ringIn, ringOut, WheelShapes.BORDER, 1.0f / Ui.px, line)
                    wholeRing(0.0f, disc, WheelShapes.BORDER, 1.0f / Ui.px, line)
                }
            } else {
                val line = ColorUtil.withAlpha(text, 0.3f * v)
                wholeRing(r1 - 0.75f, r1 + 0.75f, WheelShapes.FILL, 0.0f, line)
                wholeRing(r0 - 0.75f, r0 + 0.75f, WheelShapes.FILL, 0.0f, line)
            }
            val turn = if (pageFrom >= 0 && pageFrom != wheel.page) {
                Math.min(1.0f, (now - pageAt).toFloat() / PAGE_NANOS)
            } else 1.0f
            if (turn < 1.0f) {
                val e = Easing.inOutCubic(turn)
                slotsOf(pageFrom, r1, r0, gap, round, v * (1.0f - e), pageDir.toFloat() * e * PAGE_TURN)
                slotsOf(wheel.page, r1, r0, gap, round, v * e, (-pageDir).toFloat() * (1.0f - e) * PAGE_TURN)
            } else {
                pageFrom = -1
                slotsOf(wheel.page, r1, r0, gap, round, v, 0.0f)
            }
            selector(ringIn, v)
            middle(disc, v)
            if (wheel.pages() > 1) dots(ringOut, v)
        } finally {
            Ui.popAlpha()
        }
    }

    private fun wholeRing(r0: Float, r1: Float, mode: Int, extra: Float, color: Int) {
        WheelShapes.draw(cx, cy, r0, r1, 0.0, 0.0, 0.0f, 0.0f, 0.0f, 0.0f, mode, extra, color)
    }

    private fun panel(r0: Float, r1: Float, v: Float) {
        val drawn = glass && WheelShapes.glass(cx, cy, r0, r1, 0.0, 0.0, 0.0f, 0.0f, 0.0f, 0.0f, glassTint, v)
        if (!drawn) wholeRing(r0, r1, WheelShapes.FILL, 0.0f, ColorUtil.mulAlpha(bg, v))
    }

    private fun glintOver(ringIn: Float, ringOut: Float, disc: Float, v: Float) {
        val px = Ui.px
        if (!HudGlint.shine(
                cx * px, cy * px, ringOut * 2.0f * px, ringOut * 2.0f * px,
                look.colors.accent, look.global, look.colors.light, 1.6f, shine
            )
        ) return
        val color = ColorUtil.mulAlpha(shine.color, v)
        WheelShapes.glint(cx, cy, ringIn, ringOut, 0.0, 0.0, 0.0f, 0.0f, shine.band, shine.halfWidth, shine.angle, shine.trail, color)
        WheelShapes.glint(cx, cy, 0.0f, disc, 0.0, 0.0, 0.0f, 0.0f, shine.band, shine.halfWidth, shine.angle, shine.trail, color)
    }

    private fun slotsOf(page: Int, r1: Float, r0: Float, gap: Float, round: Float, v: Float, rotation: Float) {
        val first = wheel.pageStart(page)
        val n = wheel.pageCount(page)
        if (n <= 0 || v <= 0.002f) return
        val step = Math.PI * 2 / n
        val half = if (n == 1) 0.0 else step / 2.0
        val ring = r1 - r0
        val icon = slotIcon(r0, r1, n)
        val under = s.labels.get() == WheelLabels.UNDER
        val ts = textSize((radius - inner) * 0.1f, 7.5f, 11.0f)
        for (i in 0 until n) {
            val index = first + i
            val on = (index == wheel.selected && wheel.state != State.CLOSING) || index == wheel.picked
            lit[index] = Easing.approach(lit[index], if (on) 1.0f else 0.0f, 18.0f, dt)
            val light = lit[index]
            val pop = popIn(i, n)
            val pv = v * Easing.outCubic(pop)
            if (pv <= 0.002f) continue
            val mid = i * step + rotation
            val dx = Math.sin(mid).toFloat()
            val dy = (-Math.cos(mid)).toFloat()
            val lift = light * ring * 0.08f - (1.0f - Easing.outBack(pop)) * ring * 0.18f
            val lx = dx * lift
            val ly = dy * lift
            val hl = accentAt(i.toFloat() / n)
            if (!minimal) {
                if (light > 0.01f) {
                    val glow = ColorUtil.withAlpha(hl, 0.55f * light * pv)
                    WheelShapes.draw(cx, cy, r0, r1, mid, half, gap, round, lx, ly, WheelShapes.GLOW, 16.0f, glow)
                }
                val raised = ColorUtil.withAlpha(
                    ColorUtil.lerp(slotFill or OPAQUE, hl, 0.32f),
                    Math.max(ColorUtil.alpha(slotFill) / 255.0f, 0.85f)
                )
                val fill = ColorUtil.lerp(slotFill, raised, light)
                val edge = if (light > 0.01f) ColorUtil.lerp(if (border) slotEdge else slotEdge and 0xFFFFFF, hl, light)
                else if (border) slotEdge else 0
                val width = if (light > 0.01f) Math.max(1.0f, Math.round(2.0f * Ui.px).toFloat()) / Ui.px else 1.0f / Ui.px
                WheelShapes.fillBorder(
                    cx, cy, r0, r1, mid, half, gap, round, lx, ly,
                    ColorUtil.mulAlpha(fill, pv), width, ColorUtil.mulAlpha(edge, pv)
                )
            } else {
                if (n > 1) {
                    val b = mid - half
                    val bx = Math.sin(b).toFloat()
                    val by = (-Math.cos(b)).toFloat()
                    Ui.line(
                        cx + bx * (r0 + 2.0f), cy + by * (r0 + 2.0f), cx + bx * (r1 - 2.0f), cy + by * (r1 - 2.0f),
                        1.2f, true, ColorUtil.withAlpha(text, 0.28f * pv)
                    )
                }
                if (light > 0.01f) {
                    val glow = ColorUtil.withAlpha(hl, 0.18f * light * pv)
                    WheelShapes.draw(cx, cy, r0, r1, mid, half, gap, round, lx, ly, WheelShapes.GLOW, 14.0f, glow)
                    val sweep = Math.toDegrees(step).toFloat() - 6.0f
                    Ui.arc(
                        cx + lx, cy + ly, r1 + 3.0f, 3.0f, Math.toDegrees(mid).toFloat() - sweep / 2.0f, sweep,
                        true, ColorUtil.withAlpha(hl, light * pv)
                    )
                }
            }
            val rad = r0 + ring * 0.5f + lift
            val ix = cx + dx * rad
            var iy = cy + dy * rad
            if (under) iy -= ts * 0.6f
            val size = icon * (1.0f + 0.12f * light) * (0.6f + 0.4f * Easing.outBack(pop))
            picture(index, ix, iy, size, pv)
            if (!under) continue
            val fullName = content.name(index)
            val chord = (2.0 * rad * Math.sin(Math.max(half, 0.2))).toFloat() * 0.82f
            val name = Ui.ellipsize(fullName, ts, Math.max(20.0f, chord), false)
            val nw = Ui.width(name, ts)
            Ui.textMiddle(
                name, ix - nw / 2.0f, iy + icon * 0.5f + ts * 0.55f, ts,
                ColorUtil.mulAlpha(ColorUtil.lerp(dim, text, light), pv), false
            )
        }
    }

    private fun picture(index: Int, x: Float, y: Float, size: Float, a: Float) {
        if (content.picture(index, x, y, size, a)) return
        val name: String? = content.name(index)
        Ui.circle(x, y, size * 0.22f, ColorUtil.withAlpha(text, 0.12f * a))
        val letter = if (name.isNullOrEmpty()) "?" else name.substring(0, 1)
        val ts = textSize((radius - inner) * 0.16f, 9.0f, 16.0f)
        Ui.textMiddle(letter, x - Ui.width(letter, ts) / 2.0f, y, ts, ColorUtil.withAlpha(dim, a), false)
    }

    private fun selector(ringIn: Float, v: Float) {
        val len = Math.sqrt((wheel.selX * wheel.selX + wheel.selY * wheel.selY).toDouble()).toFloat()
        val mouse = s.freezeCamera.get() || wheel.inMenu
        val target = if (mouse && wheel.state == State.OPEN) Math.min(1.0f, len / 0.34f) else 0.0f
        selectorShown = Easing.approach(selectorShown, target, 20.0f, dt)
        if (selectorShown < 0.02f) return
        val deg = Math.toDegrees(Math.atan2(wheel.selX.toDouble(), (-wheel.selY).toDouble())).toFloat()
        val color = ColorUtil.withAlpha(
            if (wheel.selected >= 0) accentAt(0.0f) else text,
            (if (wheel.selected >= 0) 0.95f else 0.45f) * selectorShown * v
        )
        val r = Math.max(6.0f, ringIn - 3.5f)
        Ui.arc(cx, cy, r, 2.6f, deg - 13.0f, 26.0f, true, color)
    }

    private fun middle(disc: Float, v: Float) {
        val steady = discOf(inner, radius)
        val target = "\u2192 " + content.target()
        val rs = textSize(steady * 0.12f, 8.0f, 11.0f)
        val rule = Ui.ellipsize(target, rs, steady * 1.5f, false)
        if (s.labels.get() != WheelLabels.CENTER) {
            Ui.textMiddle(rule, cx - Ui.width(rule, rs) / 2.0f, cy, rs, ColorUtil.mulAlpha(muted, v), false)
            return
        }
        val sel = selectedOrNone()
        val current = sel < 0
        val a = if (current) 0.6f else 1.0f
        val big = disc * 1.02f
        content.bigPicture(sel, cx, cy - disc * 0.3f, big, v * a)
        val fullName = content.name(sel)
        val ns = textSize(steady * 0.2f, 11.0f, 20.0f)
        val name = Ui.ellipsize(fullName, ns, steady * 1.6f, true)
        val ny = cy + steady * 0.3f
        Ui.textMiddle(name, cx - Ui.widthBold(name, ns) / 2.0f, ny, ns, ColorUtil.mulAlpha(text, v * (if (current) 0.75f else 1.0f)), true)
        val detail = content.detail(sel)
        val ss = textSize(steady * 0.13f, 8.0f, 12.0f)
        val sub = Ui.ellipsize(if (current) "Now: $detail" else detail, ss, steady * 1.6f, false)
        Ui.textMiddle(sub, cx - Ui.width(sub, ss) / 2.0f, ny + ns * 0.95f, ss, ColorUtil.mulAlpha(dim, v), false)
        Ui.textMiddle(rule, cx - Ui.width(rule, rs) / 2.0f, cy + steady * 0.74f, rs, ColorUtil.mulAlpha(muted, v), false)
    }

    private fun selectedOrNone(): Int = if (wheel.selected >= 0 && wheel.selected < wheel.size()) wheel.selected else -1

    private fun dots(ringOut: Float, v: Float) {
        val n = wheel.pages()
        val y = cy + ringOut + 16.0f
        var w = 0.0f
        for (i in 0 until n) {
            w += (if (i == wheel.page) 18.0f else 7.0f) + (if (i > 0) 6.0f else 0.0f)
        }
        var x = cx - w / 2.0f
        for (i in 0 until n) {
            val on = i == wheel.page
            val dw = if (on) 18.0f else 7.0f
            val color = if (on) ColorUtil.withAlpha(accentAt(0.0f), v) else ColorUtil.withAlpha(text, 0.35f * v)
            Ui.roundRect(x, y - 3.5f, dw, 7.0f, 3.5f, color)
            x += dw + 6.0f
        }
    }

    fun layoutForTest(): String = String.format(
        Locale.ROOT, "radius %.0f, hole %.0f, middle at %.0f,%.0f of %.0fx%.0f, shrunk %s, picture %.0f px, middle %.0f px",
        radius, inner, cx, cy, sw, sh, if (fitShrunk) "yes" else "no", iconPx, bigPx
    )

    fun costForTest(): String {
        val f = Math.max(1L, costFrames).toDouble()
        val out = String.format(
            Locale.ROOT, "%.3f ms a frame (pictures %.3f, backdrop %.3f, wheel %.3f; max %.3f, %d frames)",
            if (costFrames == 0L) 0.0 else (costPictures + costBackdrop + costWheel).toDouble() / 1000000.0 / f,
            costPictures.toDouble() / 1000000.0 / f, costBackdrop.toDouble() / 1000000.0 / f,
            costWheel.toDouble() / 1000000.0 / f, costMax.toDouble() / 1000000.0, costFrames
        )
        costFrames = 0L
        costMax = 0L
        costWheel = 0L
        costBackdrop = 0L
        costPictures = 0L
        return out
    }

    companion object {
        const val OPEN_NANOS = 190000000L
        const val CLOSE_NANOS = 150000000L
        const val STAGGER_NANOS = 150000000L
        const val PAGE_NANOS = 260000000L
        private const val PAGE_TURN = 0.75f
        private const val MIN_RADIUS = 70.0f
        private const val OPAQUE = -0x1000000

        private fun textSize(size: Float, min: Float, max: Float): Float =
            Math.round(Math.max(min, Math.min(max, size)) * 2.0f) / 2.0f

        private fun hotbarGui(mc: Minecraft, sf: Float): FloatArray {
            val hud = Core.instance!!.ui?.itemHud()
            if (hud != null && hud.on()) hud.boundsGui()?.let { return it }
            val gw = mc.displayWidth / sf
            val gh = mc.displayHeight / sf
            val tall = if (mc.playerController?.shouldDrawHUD() == true) 29.0f else 22.0f
            return floatArrayOf((gw.toInt() / 2).toFloat() - 91.0f, gh - tall, 182.0f, tall)
        }

        private fun scaleFactor(mc: Minecraft): Float {
            val limit = if (mc.gameSettings.guiScale == 0) 1000 else mc.gameSettings.guiScale
            var f = 1
            while (f < limit && mc.displayWidth / (f + 1) >= 320 && mc.displayHeight / (f + 1) >= 240) f++
            if (mc.isUnicode && f % 2 != 0 && f != 1) f--
            return f.toFloat()
        }

        private fun setHudState() {
            GlStateManager.disableAlpha()
            GlStateManager.depthFunc(GL11.GL_ALWAYS)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        }

        private fun restoreHudState() {
            GlStateManager.enableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }
}
