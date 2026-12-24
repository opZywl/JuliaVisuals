/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.texture.DynamicTexture
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class CrosshairPreviewWidget(private val element: CrosshairElement) : RowWidget() {
    private val st = CrosshairState()
    private val markers = HitMarkers()
    private var target = false
    private var move = false
    private var zoom = false
    private var low = false
    private var bowStart = -1L
    private val pendingHits = ArrayList<Long>()
    private val testPills = Array(TESTS.size) { Pill() }
    private val chipHover = FloatArray(CrosshairElement.COUNT)
    private val bgHover = FloatArray(BACKGROUNDS.size)
    private val chipX = FloatArray(CrosshairElement.COUNT)
    private val chipW = FloatArray(CrosshairElement.COUNT)
    private val bgX = FloatArray(BACKGROUNDS.size)
    private val bgW = FloatArray(BACKGROUNDS.size)
    private var testsH = 20.0f

    init {
        element.lastPreview = this
    }

    private fun boxY(): Float = y + CHIPS_H + 5.0f

    private fun bgY(): Float = boxY() + BOX_H + 5.0f

    private fun testsY(): Float = bgY() + BG_H + 6.0f

    override fun height(): Float = testsY() - y + testsH + 4.0f

    private fun shownDef(): CrosshairDef? {
        val e = element.editing()
        if (zoom) {
            when (element.zoom.get()) {
                CrosshairElement.ZoomUse.OWN -> return element.defs[CrosshairElement.ZOOMED]
                CrosshairElement.ZoomUse.HIDDEN -> return null
                else -> Unit
            }
        }
        return element.defs[e]
    }

    private fun update(dt: Float, now: Long) {
        st.time = ColorSetting.clock().toFloat()
        st.target = Easing.approach(st.target, if (target) 1.0f else 0.0f, 12.0f, dt)
        st.targetPlayer = background == PLAYER
        st.move = Easing.approach(st.move, if (move) 1.2f else 0.0f, if (move) 10.0f else 6.0f, dt)
        st.lowHealth = Easing.approach(st.lowHealth, if (low) 1.0f else 0.0f, 5.0f, dt)
        st.click = Math.max(0.0f, st.click - dt / 0.15f)
        st.blocking = 0.0f
        if (bowStart < 0L && element.editing() == CrosshairElement.AIMING && !zoom) {
            bowStart = now
        }
        if (bowStart >= 0L) {
            val t = (now - bowStart).toFloat() / 1.0e9f
            if (t > 1.9f) {
                bowStart = if (element.editing() == CrosshairElement.AIMING) now + 400000000L else -1L
                st.bow = -1.0f
            } else if (t >= 0.0f) {
                st.bow = Math.min(1.0f, (t * t + 2.0f * t) / 3.0f)
                st.bowFull = if (st.bow >= 1.0f) t - 1.0f else 0.0f
            } else {
                st.bow = -1.0f
            }
        } else {
            st.bow = -1.0f
        }
        for (i in pendingHits.lastIndex downTo 0) {
            if (now < pendingHits[i]) continue
            pendingHits.removeAt(i)
            markers.hit(null, false, now)
        }
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val now = ClientClock.nanos()
        update(dt, now)
        Ui.textMiddle("Editing", x, y + 10.0f, TEXT, Theme.TEXT_MUTED, false)
        var cx = x + Ui.width("Editing", TEXT) + 10.0f
        val editing = element.editing()
        for (i in 0 until CrosshairElement.COUNT) {
            chipW[i] = 0.0f
            if (!element.inUse(i)) continue
            val label = CrosshairElement.title(i)
            val cw = Ui.width(label, TEXT) + 16.0f
            if (cx + cw > x + w) break
            chipX[i] = cx
            chipW[i] = cw
            val over = mx >= cx && mx < cx + cw && my >= y && my < y + CHIPS_H
            chipHover[i] = Easing.approach(chipHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (i == editing) {
                Ui.roundRect(cx, y, cw, CHIPS_H, 10.0f, Theme.ACCENT_SOFT)
                Ui.accentOutline(cx, y, cw, CHIPS_H, 10.0f, 0.9f, accent)
            } else {
                Ui.surface(cx, y, cw, CHIPS_H, 10.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, chipHover[i]))
            }
            Ui.textMiddle(label, cx + 8.0f, y + 10.0f, TEXT, if (i == editing) Theme.TEXT else Theme.TEXT_DIM, i == editing)
            cx += cw + 5.0f
        }
        val bx = x
        val by = boxY()
        val bw = w
        val bh = BOX_H
        drawBackground(bx, by, bw, bh)
        val def = shownDef()
        Ui.pushScissor(bx, by, bw, bh)
        MenuPixels.begin(bx + bw / 2.0f, by + bh / 2.0f)
        try {
            val rx = element.reactions()
            if (def != null) {
                st.scale = CrosshairElement.scaleOf(def)
                val keep = 1.0f - markers.skullCover(element, now)
                if (def.style.get() == CrosshairStyle.VANILLA) {
                    val sf = ScaledResolution(Minecraft.getMinecraft()).scaleFactor.toFloat()
                    CrosshairRenderer.drawVanilla(-sf, -sf, sf, keep)
                } else {
                    CrosshairRenderer.draw(def, st, rx, 0.0f, 0.0f, keep, 1.0f)
                }
                CrosshairRenderer.drawExtras(def, st, rx, 0.0f, 0.0f, keep)
            }
            val markerDef = def ?: element.defs[0]
            markers.draw(
                element, 0.0f, 0.0f, CrosshairElement.scaleOf(markerDef),
                if (def != null) CrosshairRenderer.reachWithExtras(def, st, rx) else 0.0f, 0.0f, now,
            )
        } finally {
            MenuPixels.end()
            Ui.popScissor()
        }
        Ui.outline(bx, by, bw, bh, 8.0f, 0.8f, 0x30FFFFFF)
        val what = when {
            def == null -> if (zoom) "Hidden while zoomed" else "Hidden"
            zoom && element.zoom.get() == CrosshairElement.ZoomUse.OWN -> "Zoomed crosshair"
            else -> CrosshairElement.title(editing) + (if (editing == 0) " crosshair" else "")
        }
        val lw = Ui.width(what, 7.6f) + 12.0f
        Ui.roundRect(bx + 5.0f, by + 5.0f, lw, 13.0f, 6.5f, -1946157056)
        Ui.textMiddle(what, bx + 11.0f, by + 11.5f, 7.6f, -251658241, false)
        var gx = bx
        val gy = bgY()
        Ui.textMiddle("Background", gx, gy + 8.0f, 7.6f, Theme.TEXT_MUTED, false)
        gx += Ui.width("Background", 7.6f) + 8.0f
        for (i in BACKGROUNDS.indices) {
            val tw = Ui.width(BACKGROUNDS[i], 7.6f) + 12.0f
            bgX[i] = gx
            bgW[i] = tw
            val over = mx >= gx && mx < gx + tw && my >= gy && my < gy + BG_H
            bgHover[i] = Easing.approach(bgHover[i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (i == background) {
                Ui.roundRect(gx, gy, tw, BG_H, 8.0f, Theme.ACCENT_SOFT)
            } else if (bgHover[i] > 0.01f) {
                Ui.roundRect(gx, gy, tw, BG_H, 8.0f, ColorUtil.withAlpha(Theme.TEXT, 0.06f * bgHover[i]))
            }
            Ui.textMiddle(BACKGROUNDS[i], gx + 6.0f, gy + 8.0f, 7.6f, if (i == background) Theme.TEXT else Theme.TEXT_DIM, false)
            gx += tw + 2.0f
        }
        var tx = x
        var ty = testsY()
        for (i in TESTS.indices) {
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            testPills[i].layout(tx, ty, TESTS[i])
            testPills[i].draw(TESTS[i], mx, my, dt, accent, toggled(i), true)
            tx += tw + 5.0f
        }
        testsH = ty - testsY() + 20.0f
    }

    private fun toggled(test: Int): Boolean = when (test) {
        T_TARGET -> target
        T_MOVE -> move
        T_ZOOM -> zoom
        T_LOW -> low
        T_BOW -> bowStart >= 0L
        else -> false
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        val now = ClientClock.nanos()
        if (my >= y && my < y + CHIPS_H) {
            for (i in 0 until CrosshairElement.COUNT) {
                if (!(chipW[i] > 0.0f && mx >= chipX[i] && mx < chipX[i] + chipW[i])) continue
                element.edit(i)
                zoom = false
                bowStart = -1L
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            return true
        }
        val gy = bgY()
        if (my >= gy && my < gy + BG_H) {
            for (i in BACKGROUNDS.indices) {
                if (!(mx >= bgX[i]) || !(mx < bgX[i] + bgW[i])) continue
                background = i
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            return true
        }
        for (i in TESTS.indices) {
            if (!testPills[i].contains(mx, my)) continue
            test(i, now)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return true
    }

    fun test(i: Int, now: Long) {
        when (i) {
            T_TARGET -> target = !target
            T_HIT -> markers.hit(null, false, now)
            T_CRIT -> markers.hit(null, true, now)
            T_COMBO -> for (k in 0 until 4) {
                pendingHits.add(now + k.toLong() * 110000000L)
            }
            T_KILL -> markers.kill(now)
            T_MOVE -> move = !move
            T_CLICK -> st.click = 1.0f
            T_BOW -> bowStart = if (bowStart >= 0L) -1L else now
            T_ZOOM -> zoom = !zoom
            T_LOW -> low = !low
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (my >= y && my < y + CHIPS_H) {
            for (i in 0 until CrosshairElement.COUNT) {
                if (!(chipW[i] > 0.0f && mx >= chipX[i] && mx < chipX[i] + chipW[i])) continue
                return "Edit the " + CrosshairElement.title(i).lowercase(Locale.ROOT) + " crosshair (the options below change it)"
            }
            return "Situational crosshairs set to Own show here too"
        }
        for (i in TESTS.indices) {
            if (!testPills[i].contains(mx, my)) continue
            return when (i) {
                T_TARGET -> "A player (Player background) or mob under the crosshair: on and off"
                T_COMBO -> "Four quick hits"
                T_ZOOM -> "As if zoomed in: on and off"
                T_BOW -> "Draws a bow: the charge ring fills, then flashes"
                T_MOVE -> "As if moving: on and off"
                T_LOW -> "As if at low health: on and off"
                else -> null
            }
        }
        return null
    }

    private fun drawBackground(bx: Float, by: Float, bw: Float, bh: Float) {
        val tex = texture(background)
        val aspect = bw / bh
        var u0 = 0.0f
        var u1 = 1.0f
        var v0 = 0.0f
        var v1 = 1.0f
        val texAspect = 3.0f
        if (aspect >= texAspect) {
            val span = texAspect / aspect
            v0 = 0.5f - span / 2.0f
            v1 = 0.5f + span / 2.0f
        } else {
            val span = aspect / texAspect
            u0 = 0.5f - span / 2.0f
            u1 = 0.5f + span / 2.0f
        }
        Ui.roundedImage(tex.glTextureId, bx, by, bw, bh, 8.0f, u0, v0, u1, v1, -1)
        if (background == PLAYER) {
            drawFace(bx + bw / 2.0f, by + bh / 2.0f, bh * 0.78f)
        }
    }

    companion object {
        private const val CHIPS_H = 20.0f
        private const val BOX_H = 120.0f
        private const val BG_H = 16.0f
        private const val TEXT = 8.4f
        private val BACKGROUNDS = arrayOf("Sky", "Grass", "Cave", "Nether", "Snow", "Player")
        private const val PLAYER = 5
        private val TESTS = arrayOf("On Target", "Hit", "Crit", "Combo", "Kill", "Move", "Click", "Bow Charge", "Zoom", "Low Health")
        private const val T_TARGET = 0
        private const val T_HIT = 1
        private const val T_CRIT = 2
        private const val T_COMBO = 3
        private const val T_KILL = 4
        private const val T_MOVE = 5
        private const val T_CLICK = 6
        private const val T_BOW = 7
        private const val T_ZOOM = 8
        private const val T_LOW = 9
        private const val BG_WIDTH = 96
        private const val BG_HEIGHT = 32
        private var background = 0
        private var textures: Array<DynamicTexture?>? = null

        @JvmStatic
        fun backgroundForTest(which: Int) {
            background = Math.max(0, Math.min(BACKGROUNDS.size - 1, which))
        }

        private fun drawFace(cx: Float, cy: Float, size: Float) {
            val tm = Minecraft.getMinecraft().textureManager
            val skin = SkinHooks.ownSkin()
            tm.bindTexture(skin)
            val t = tm.getTexture(skin) ?: return
            val id = t.glTextureId
            val x = cx - size / 2.0f
            val y = cy - size / 2.0f
            Ui.image(id, x, y, size, size, 0.125f, 0.125f, 0.25f, 0.25f, -1)
            val hat = size * 1.125f
            Ui.image(id, cx - hat / 2.0f, cy - hat / 2.0f, hat, hat, 0.625f, 0.125f, 0.75f, 0.25f, -1)
        }

        private fun texture(which: Int): DynamicTexture {
            val cache = textures ?: arrayOfNulls<DynamicTexture>(BACKGROUNDS.size).also { textures = it }
            cache[which]?.let { return it }
            val t = DynamicTexture(BG_WIDTH, BG_HEIGHT)
            val px = t.textureData
            for (y in 0 until BG_HEIGHT) {
                for (x in 0 until BG_WIDTH) {
                    px[y * BG_WIDTH + x] = pixel(which, x, y)
                }
            }
            t.updateDynamicTexture()
            cache[which] = t
            return t
        }

        private fun pixel(which: Int, x: Int, y: Int): Int {
            val n = hash(x, y, which * 977)
            val n2 = hash(x / 3, y / 3, which * 131 + 7)
            when (which) {
                1 -> {
                    val k = 0.82f + 0.18f * n + (if (n2 > 0.86f) -0.12f else 0.0f)
                    return rgb(84.0f * k, 146.0f * k, 50.0f * k)
                }
                2 -> {
                    val k = 0.35f + 0.1f * n
                    if (n2 > 0.93f && n > 0.4f) return rgb(28.0f, 28.0f, 30.0f)
                    return rgb(125.0f * k, 125.0f * k, 130.0f * k)
                }
                3 -> {
                    val k = 0.7f + 0.3f * n
                    val glow = Math.max(0.0f, (y - 22).toFloat() / 10.0f)
                    return rgb(110.0f * k + 140.0f * glow, 38.0f * k + 70.0f * glow, 38.0f * k)
                }
                4 -> {
                    val k = 0.93f + 0.07f * n
                    return rgb(236.0f * k, 242.0f * k, 252.0f * k)
                }
            }
            val t = y.toFloat() / 31.0f
            val r = (110.0f + 60.0f * t).toInt()
            val g = (160.0f + 45.0f * t).toInt()
            val b = 255
            if (which == 0 && y in 2..12) {
                val band = 1.0f - Math.abs(y.toFloat() - 7.0f) / 6.0f
                val c = valueNoise(x.toFloat() / 10.0f, y.toFloat() / 4.0f, 41) * band
                if (c > 0.42f) {
                    val shade = if (y > 8) 0.93f else 1.0f
                    return rgb(246.0f * shade, 249.0f * shade, 255.0f * shade)
                }
            }
            return rgb(r.toFloat(), g.toFloat(), b.toFloat())
        }

        private fun valueNoise(x: Float, y: Float, seed: Int): Float {
            val xi = Math.floor(x.toDouble()).toInt()
            val yi = Math.floor(y.toDouble()).toInt()
            val fx = x - xi.toFloat()
            val fy = y - yi.toFloat()
            val sx = fx * fx * (3.0f - 2.0f * fx)
            val sy = fy * fy * (3.0f - 2.0f * fy)
            val a = hash(xi, yi, seed)
            val b = hash(xi + 1, yi, seed)
            val c = hash(xi, yi + 1, seed)
            val d = hash(xi + 1, yi + 1, seed)
            val top = a + (b - a) * sx
            val bottom = c + (d - c) * sx
            return top + (bottom - top) * sy
        }

        private fun hash(x: Int, y: Int, seed: Int): Float {
            var h = x * 374761393 + y * 668265263 + seed * Int.MAX_VALUE
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            return (h and 0xFFFF).toFloat() / 65535.0f
        }

        private fun rgb(r: Float, g: Float, b: Float): Int {
            val ri = Math.max(0, Math.min(255, Math.round(r)))
            val gi = Math.max(0, Math.min(255, Math.round(g)))
            val bi = Math.max(0, Math.min(255, Math.round(b)))
            return -0x1000000 or (ri shl 16) or (gi shl 8) or bi
        }
    }
}
