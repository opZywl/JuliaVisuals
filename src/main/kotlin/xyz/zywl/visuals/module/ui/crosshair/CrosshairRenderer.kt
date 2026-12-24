/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.crosshair

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.render.ColorUtil

internal object CrosshairRenderer {
    private const val MAX = 96
    private const val LINE = 0
    private const val ARC = 1
    private const val DOT_ROUND = 2
    private const val DOT_SQUARE = 3
    private const val OPAQUE = -0x1000000
    private val type = IntArray(MAX)
    private val a = FloatArray(MAX)
    private val b = FloatArray(MAX)
    private val c = FloatArray(MAX)
    private val d = FloatArray(MAX)
    private val e = FloatArray(MAX)
    private val f = FloatArray(MAX)
    private val alpha = FloatArray(MAX)
    private val round = BooleanArray(MAX)
    private var n = 0

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, th: Float, roundEnds: Boolean, al: Float) {
        if (n == MAX || al <= 0.002f) return
        type[n] = LINE
        a[n] = x0
        b[n] = y0
        c[n] = x1
        d[n] = y1
        e[n] = th
        round[n] = roundEnds
        alpha[n] = al
        ++n
    }

    private fun arc(r: Float, th: Float, start: Float, sweep: Float, roundEnds: Boolean, al: Float) =
        putArc(0.0f, 0.0f, r, th, start, sweep, roundEnds, al)

    private fun putArc(x: Float, y: Float, r: Float, th: Float, start: Float, sweep: Float, roundEnds: Boolean, al: Float) {
        if (n == MAX || al <= 0.002f) return
        type[n] = ARC
        a[n] = x
        b[n] = y
        c[n] = r
        d[n] = th
        e[n] = start
        f[n] = sweep
        round[n] = roundEnds
        alpha[n] = al
        ++n
    }

    private fun dot(x: Float, y: Float, diameter: Float, roundDot: Boolean, al: Float) {
        if (n == MAX || al <= 0.002f || diameter <= 0.0f) return
        type[n] = if (roundDot) DOT_ROUND else DOT_SQUARE
        a[n] = x
        b[n] = y
        c[n] = diameter
        alpha[n] = al
        ++n
    }

    @JvmStatic
    fun draw(def: CrosshairDef, st: CrosshairState, rx: Reactions, cx: Float, cy: Float, opacity: Float, morph: Float) {
        draw(def, def.style.get(), st, rx, cx, cy, opacity, morph)
    }

    @JvmStatic
    fun draw(def: CrosshairDef, style: CrosshairStyle, st: CrosshairState, rx: Reactions, cx: Float, cy: Float, opacity: Float, morph: Float) {
        if (opacity <= 0.003f) return
        val k = st.scale * morph
        val t = st.time
        val pulse = def.pulseAmount.getFloat()
        val wave = if (pulse > 0.0f) Math.sin(t.toDouble() * Math.PI * 2.0 * def.pulseSpeed.get()).toFloat() else 0.0f
        var sizeK = 1.0f + pulse * 0.22f * wave
        val alphaK = 1.0f - pulse * 0.3f * (0.5f + 0.5f * wave)
        val onTarget = if (rx.target) st.target * rx.targetStrength else 0.0f
        val clickBump = if (rx.clickPulse && style != CrosshairStyle.CLASSIC) st.click * rx.clickStrength else 0.0f
        val moveSpread = if (rx.moveSpread && style != CrosshairStyle.CLASSIC) Math.min(1.4f, st.move) * rx.moveStrength else 0.0f
        val lowPulse = if (rx.lowHealth) {
            st.lowHealth * rx.lowHealthStrength * (0.75f + 0.25f * Math.sin(t.toDouble() * 9.0).toFloat())
        } else {
            0.0f
        }
        val baseSize = def.size.getFloat() * k
        sizeK *= 1.0f + clickBump * 0.18f + lowPulse * 0.08f
        val s = baseSize * sizeK
        val th = def.thickness.getFloat() * k
        val g = (def.gap.getFloat() * (1.0f - 0.5f * onTarget) + 6.0f * moveSpread) * k * sizeK
        val time = t.toDouble()
        var base = def.color.getColor(0.5f, time)
        if (onTarget > 0.0f) {
            val targetColor = if (st.targetPlayer) rx.targetPlayerColor else rx.targetMobColor
            base = ColorUtil.lerp(base, targetColor, Math.min(1.0f, onTarget))
        }
        if (moveSpread > 0.0f) base = ColorUtil.lerp(base, rx.moveColor, Math.min(1.0f, moveSpread) * 0.6f)
        if (clickBump > 0.0f) base = ColorUtil.lerp(base, rx.clickColor, Math.min(1.0f, clickBump))
        if (lowPulse > 0.0f) base = ColorUtil.lerp(base, rx.lowHealthColor, Math.min(1.0f, lowPulse))
        val alphaAll = opacity * def.opacity.getFloat() * alphaK
        val blend = def.blend.get()
        val spin = def.spinSpeed.getFloat() * (if (def.spinDirection.get() == CrosshairDef.Spin.CLOCKWISE) 1.0f else -1.0f)
        var rot = def.rotation.getFloat() + spin * t
        if (style == CrosshairStyle.HEX) rot += 20.0f * t
        val snap = def.pixelPerfect.get() && rot % 360.0f == 0.0f
        n = 0

        when (style) {
            CrosshairStyle.VANILLA -> Unit
            CrosshairStyle.CLASSIC -> classic(def, st, k, snap)
            CrosshairStyle.DOT -> dot(0.0f, 0.0f, s, true, 1.0f)
            CrosshairStyle.CIRCLE -> arc(s, th, 0.0f, 360.0f, false, 1.0f)
            CrosshairStyle.CIRCLE_CROSS -> {
                arc(s, th, 0.0f, 360.0f, false, 1.0f)
                val l0 = s - s * 0.55f
                val l1 = s + s * 0.55f
                line(l0, 0.0f, l1, 0.0f, th, false, 1.0f)
                line(-l0, 0.0f, -l1, 0.0f, th, false, 1.0f)
                line(0.0f, l0, 0.0f, l1, th, false, 1.0f)
                line(0.0f, -l0, 0.0f, -l1, th, false, 1.0f)
            }
            CrosshairStyle.BRACKETS -> {
                val ext = s * 0.55f + g * (1.0f - 0.6f * onTarget) + 2.0f * k
                val arm = s * 0.6f
                for (sx in -1..1 step 2) {
                    for (sy in -1..1 step 2) {
                        val px = sx.toFloat() * ext
                        val py = sy.toFloat() * ext
                        line(px, py, px - sx.toFloat() * arm, py, th, true, 1.0f)
                        line(px, py, px, py - sy.toFloat() * arm, th, true, 1.0f)
                    }
                }
            }
            CrosshairStyle.CHEVRON -> {
                val arm = s * 1.1f
                line(0.0f, 0.0f, -arm, arm, th, true, 1.0f)
                line(0.0f, 0.0f, arm, arm, th, true, 1.0f)
            }
            CrosshairStyle.TRIANGLE -> {
                for (i in 0 until 3) {
                    val ang = Math.toRadians((-90 + i * 120).toDouble())
                    val cs = Math.cos(ang).toFloat()
                    val sn = Math.sin(ang).toFloat()
                    val r0 = g + 1.0f * k
                    val r1 = g + s
                    line(cs * r1, sn * r1, cs * r0, sn * r0, th, true, 1.0f)
                }
            }
            CrosshairStyle.TRI_DOT -> {
                for (i in 0 until 3) {
                    val ang = Math.toRadians((-90 + i * 120).toDouble())
                    val r = g + s * 0.5f
                    dot(Math.cos(ang).toFloat() * r, Math.sin(ang).toFloat() * r, Math.max(2.0f * k, th * 1.6f), true, 1.0f)
                }
            }
            CrosshairStyle.DIAMOND -> {
                val r = s
                line(0.0f, -r, r, 0.0f, th, true, 1.0f)
                line(r, 0.0f, 0.0f, r, th, true, 1.0f)
                line(0.0f, r, -r, 0.0f, th, true, 1.0f)
                line(-r, 0.0f, 0.0f, -r, th, true, 1.0f)
                if (!def.dot.get()) dot(0.0f, 0.0f, Math.max(2.0f * k, th * 1.4f), true, 1.0f)
            }
            CrosshairStyle.HEX -> {
                val r = s
                for (i in 0 until 6) {
                    val a0 = Math.toRadians((i * 60 - 90).toDouble())
                    val a1 = Math.toRadians((i * 60 - 30).toDouble())
                    line(Math.cos(a0).toFloat() * r, Math.sin(a0).toFloat() * r, Math.cos(a1).toFloat() * r, Math.sin(a1).toFloat() * r, th, true, 1.0f)
                }
                if (!def.dot.get()) dot(0.0f, 0.0f, Math.max(2.0f * k, th * 1.4f), true, 1.0f)
            }
            CrosshairStyle.SHOTGUN -> {
                val r = s * 1.8f + g
                arc(r, Math.max(0.75f * k, th * 0.75f), 0.0f, 360.0f, false, 1.0f)
                val tick = 3.5f * k
                line(r - tick, 0.0f, r + tick, 0.0f, th, false, 1.0f)
                line(-r + tick, 0.0f, -r - tick, 0.0f, th, false, 1.0f)
                line(0.0f, r - tick, 0.0f, r + tick, th, false, 1.0f)
                line(0.0f, -r + tick, 0.0f, -r - tick, th, false, 1.0f)
            }
            CrosshairStyle.RED_DOT -> {
                arc(s * 1.5f, Math.max(0.75f * k, th * 0.6f), 0.0f, 360.0f, false, 0.35f)
                dot(0.0f, 0.0f, Math.max(3.0f * k, s * 0.75f), true, 1.0f)
            }
            CrosshairStyle.SPINNER -> {
                val segs = def.segments.getInt()
                val turn = (120.0f + 360.0f * onTarget) * t
                val each = 360.0f / segs.toFloat()
                for (i in 0 until segs) arc(s, th, turn + i.toFloat() * each, each * 0.62f, true, 1.0f)
            }
            CrosshairStyle.ORBIT -> {
                dot(0.0f, 0.0f, Math.max(2.0f * k, th * 1.4f), true, 1.0f)
                val dots = def.orbiters.getInt()
                val r = s * (1.0f - 0.45f * onTarget)
                val base0 = 200.0f * t
                for (i in 0 until dots) {
                    val ang = Math.toRadians((base0 + i.toFloat() * 360.0f / dots.toFloat()).toDouble())
                    dot(Math.cos(ang).toFloat() * r, Math.sin(ang).toFloat() * r, Math.max(1.5f * k, th * 1.2f), true, 0.9f)
                }
            }
            CrosshairStyle.PULSE -> {
                dot(0.0f, 0.0f, Math.max(2.0f * k, th * 1.4f), true, 1.0f)
                val phase = t * 0.8f % 1.0f
                arc(Math.max(0.5f, s * 2.0f * phase), Math.max(0.75f * k, th * 0.8f), 0.0f, 360.0f, false, (1.0f - phase) * 0.9f)
            }
            CrosshairStyle.RETICLE -> {
                val l0 = g + 1.0f * k
                val l1 = g + s * 2.6f
                line(l0, 0.0f, l1, 0.0f, th, false, 1.0f)
                line(-l0, 0.0f, -l1, 0.0f, th, false, 1.0f)
                line(0.0f, l0, 0.0f, l1, th, false, 1.0f)
                line(0.0f, -l0, 0.0f, -l1, th, false, 1.0f)
                arc(s * 1.3f, Math.max(0.75f * k, th * 0.75f), 0.0f, 360.0f, false, 0.8f)
            }
        }
        if (def.dot.get() && style != CrosshairStyle.CLASSIC && style != CrosshairStyle.VANILLA) {
            dot(0.0f, 0.0f, def.dotSize.getFloat() * k, def.dotShape.get() == CrosshairDef.Ends.ROUNDED, def.dotOpacity.getFloat())
        }

        GlStateManager.pushMatrix()
        GlStateManager.translate(cx, cy, 0.0f)
        if (rot % 360.0f != 0.0f) GlStateManager.rotate(rot, 0.0f, 0.0f, 1.0f)
        GlStateManager.disableTexture2D()
        if (def.glow.get() || style == CrosshairStyle.RED_DOT) {
            val gs = if (def.glow.get()) def.glowStrength.getFloat() else 0.45f
            setBlend(CrosshairDef.Blend.ADDITIVE)
            for (layer in 0 until 2) {
                val grow = (if (layer == 0) 3.0f else 7.0f) * k
                val ga = alphaAll * gs * (if (layer == 0) 0.4f else 0.18f)
                emit(base, ga, grow, snap)
            }
        }
        if (def.outline.get()) {
            setBlend(CrosshairDef.Blend.NORMAL)
            val oc = def.outlineColor.getColor(0.5f, time)
            val ot = def.outlineThickness.getFloat() * k
            emit(oc, alphaAll * def.outlineOpacity.getFloat(), ot * 2.0f, snap)
        }
        setBlend(blend)
        emit(if (blend == CrosshairDef.Blend.INVERT) ColorUtil.lerp(base, -1, 0.0f) else base, alphaAll, 0.0f, snap)
        GlStateManager.enableTexture2D()
        GlStateManager.popMatrix()
        Ui.premultiplied(false)
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
    }

    @JvmStatic
    fun drawExtras(def: CrosshairDef, st: CrosshairState, rx: Reactions, cx: Float, cy: Float, opacity: Float) {
        val k = st.scale
        GlStateManager.pushMatrix()
        GlStateManager.translate(cx, cy, 0.0f)
        GlStateManager.disableTexture2D()
        setBlend(CrosshairDef.Blend.NORMAL)
        val ring = Math.max(10.0f, extent(def) + 6.0f) * k
        if (rx.bowCharge && st.bow >= 0.0f) {
            val strength = rx.bowStrength
            Ui.arc(0.0f, 0.0f, ring, 2.5f * k, 0.0f, 360.0f, false, ColorUtil.mulAlpha(OPAQUE, 0.35f * opacity * strength))
            Ui.arc(0.0f, 0.0f, ring, 1.6f * k, 0.0f, 360.0f, false, ColorUtil.mulAlpha(rx.bowColor, 0.22f * opacity * strength))
            if (st.bow > 0.001f) {
                Ui.arc(
                    0.0f, 0.0f, ring, 1.6f * k, 0.0f, 360.0f * Math.min(1.0f, st.bow), true,
                    ColorUtil.mulAlpha(rx.bowColor, opacity * strength)
                )
            }
            if (st.bow >= 1.0f) {
                val flash = Math.max(0.0f, 1.0f - st.bowFull / 0.35f)
                if (flash > 0.0f) {
                    Ui.arc(
                        0.0f, 0.0f, ring + 2.0f * k * flash, (1.6f + 4.0f * flash) * k, 0.0f, 360.0f, false,
                        ColorUtil.mulAlpha(-1, flash * 0.8f * opacity * strength)
                    )
                }
            }
        }
        if (rx.blocking && st.blocking > 0.01f) {
            val top = (extent(def) + 5.0f) * k
            val w = 5.0f * k
            val mid = top + 6.0f * k
            val bottom = top + 11.0f * k
            val col = ColorUtil.mulAlpha(rx.blockColor, st.blocking * opacity * rx.blockStrength)
            val th = 1.5f * k
            Ui.line(-w, top, w, top, th, true, col)
            Ui.line(-w, top, -w, mid, th, true, col)
            Ui.line(w, top, w, mid, th, true, col)
            Ui.line(-w, mid, 0.0f, bottom, th, true, col)
            Ui.line(w, mid, 0.0f, bottom, th, true, col)
        }
        GlStateManager.enableTexture2D()
        GlStateManager.popMatrix()
    }

    @JvmStatic
    fun extent(def: CrosshairDef): Float = extent(def, def.style.get())

    @JvmStatic
    fun reachWithExtras(def: CrosshairDef, st: CrosshairState, rx: Reactions): Float {
        val r = extent(def)
        return if (rx.bowCharge && st.bow >= 0.0f) Math.max(r, Math.max(10.0f, r + 6.0f) + 4.0f) else r
    }

    @JvmStatic
    fun extent(def: CrosshairDef, style: CrosshairStyle): Float = when (style) {
        CrosshairStyle.CLASSIC -> {
            var r = 0.0f
            if (def.inner.show.get()) r = Math.max(r, def.inner.offset.getFloat() + def.inner.length.getFloat())
            if (def.outer.show.get()) r = Math.max(r, def.outer.offset.getFloat() + def.outer.length.getFloat())
            Math.max(4.0f, r)
        }
        CrosshairStyle.VANILLA -> 8.0f
        CrosshairStyle.SHOTGUN -> def.size.getFloat() * 1.8f + def.gap.getFloat() + 3.5f
        CrosshairStyle.RETICLE -> def.gap.getFloat() + def.size.getFloat() * 2.6f
        CrosshairStyle.RED_DOT -> def.size.getFloat() * 1.5f
        CrosshairStyle.PULSE -> def.size.getFloat() * 2.0f
        else -> def.size.getFloat() + Math.max(0.0f, def.gap.getFloat())
    }

    private fun classic(def: CrosshairDef, st: CrosshairState, k: Float, snap: Boolean) {
        val rounded = def.ends.get() == CrosshairDef.Ends.ROUNDED
        for (set in 0 until 2) {
            val ls = if (set == 0) def.inner else def.outer
            if (!ls.show.get()) continue
            var err = 0.0f
            var spread = 0.0f
            if (ls.moveError.get()) {
                val m = Math.min(1.4f, st.move)
                err += m
                spread += 8.0f * k * m * ls.moveMult.getFloat()
            }
            if (ls.clickError.get()) {
                err += st.click
                spread += 6.0f * k * st.click * ls.clickMult.getFloat()
            }
            err = Math.min(1.0f, err)
            val al = ls.opacity.getFloat() * (if (ls.fade.get()) 1.0f - 0.65f * err else 1.0f)
            var off = ls.offset.getFloat() * k + spread
            var len = ls.length.getFloat() * k
            var lenV = if (ls.linked.get()) len else ls.lengthV.getFloat() * k
            var lt = ls.thickness.getFloat() * k
            if (snap) {
                lt = Math.max(1.0f, Math.round(lt).toFloat())
                off = Math.round(off).toFloat()
                len = Math.max(0.0f, Math.round(len).toFloat())
                lenV = Math.max(0.0f, Math.round(lenV).toFloat())
            }
            val split = set == 0 && def.split.get() && err > 0.01f
            val drift = if (split) def.splitDistance.getFloat() * k * err else 0.0f
            val ratio = def.splitRatio.getFloat()
            for (dir in 0 until 4) {
                val show = when (dir) {
                    0 -> def.right.get()
                    1 -> def.left.get()
                    2 -> def.bottom.get()
                    else -> def.top.get()
                }
                if (!show) continue
                val l = if (dir < 2) len else lenV
                if (l <= 0.0f) continue
                val sx = if (dir == 0) 1.0f else if (dir == 1) -1.0f else 0.0f
                val sy = if (dir == 2) 1.0f else if (dir == 3) -1.0f else 0.0f
                if (split) {
                    val innerLen = l * (1.0f - ratio)
                    seg(sx, sy, off, off + innerLen, lt, rounded, al * lerp(1.0f, def.splitInner.getFloat(), err))
                    seg(sx, sy, off + innerLen + drift, off + l + drift, lt, rounded, al * def.splitOuter.getFloat())
                } else {
                    seg(sx, sy, off, off + l, lt, rounded, al)
                }
            }
        }
        if (def.dot.get()) {
            var ds = def.dotSize.getFloat() * k
            if (snap) ds = Math.max(1.0f, Math.round(ds).toFloat())
            dot(0.0f, 0.0f, ds, def.dotShape.get() == CrosshairDef.Ends.ROUNDED, def.dotOpacity.getFloat())
        }
    }

    private fun seg(sx: Float, sy: Float, r0: Float, r1: Float, th: Float, roundEnds: Boolean, al: Float) {
        if (r1 <= r0) return
        line(sx * r0, sy * r0, sx * r1, sy * r1, th, roundEnds, al)
    }

    private fun lerp(x: Float, y: Float, t: Float): Float = x + (y - x) * t

    private fun emit(color: Int, alphaAll: Float, grow: Float, snap: Boolean) {
        for (i in 0 until n) {
            val col = ColorUtil.mulAlpha(color or OPAQUE, Math.min(1.0f, alphaAll * alpha[i]))
            if ((col ushr 24) == 0) continue
            when (type[i]) {
                LINE -> {
                    val th = e[i] + grow
                    var x0 = a[i]
                    var y0 = b[i]
                    var x1 = c[i]
                    var y1 = d[i]
                    if (grow > 0.0f) {
                        val dx = x1 - x0
                        val dy = y1 - y0
                        val l = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                        if (l > 0.0f) {
                            val ex = dx / l * grow / 2.0f
                            val ey = dy / l * grow / 2.0f
                            x0 -= ex
                            y0 -= ey
                            x1 += ex
                            y1 += ey
                        }
                    }
                    if (snap && (y0 == y1 || x0 == x1) && !round[i]) {
                        val lx = Math.min(x0, x1)
                        val rx = Math.max(x0, x1)
                        val ty = Math.min(y0, y1)
                        val by = Math.max(y0, y1)
                        if (y0 == y1) {
                            val y = Math.round(y0 - th / 2.0f).toFloat()
                            Ui.rect(
                                Math.round(lx).toFloat(), y, Math.max(1.0f, (Math.round(rx) - Math.round(lx)).toFloat()),
                                Math.max(1.0f, Math.round(th).toFloat()), col
                            )
                        } else {
                            val x = Math.round(x0 - th / 2.0f).toFloat()
                            Ui.rect(
                                x, Math.round(ty).toFloat(), Math.max(1.0f, Math.round(th).toFloat()),
                                Math.max(1.0f, (Math.round(by) - Math.round(ty)).toFloat()), col
                            )
                        }
                    } else {
                        Ui.line(x0, y0, x1, y1, th, round[i], col)
                    }
                }
                ARC -> {
                    val translated = a[i] != 0.0f || b[i] != 0.0f
                    if (translated) {
                        GlStateManager.pushMatrix()
                        GlStateManager.translate(a[i], b[i], 0.0f)
                    }
                    Ui.arc(0.0f, 0.0f, c[i], d[i] + grow, e[i], f[i], round[i], col)
                    if (translated) GlStateManager.popMatrix()
                }
                DOT_ROUND -> {
                    val r = (c[i] + grow) / 2.0f
                    Ui.roundRect(a[i] - r, b[i] - r, r * 2.0f, r * 2.0f, r, col)
                }
                else -> {
                    val h = (c[i] + grow) / 2.0f
                    var x = a[i] - h
                    var y = b[i] - h
                    var w = h * 2.0f
                    if (snap) {
                        x = Math.round(x).toFloat()
                        y = Math.round(y).toFloat()
                        w = Math.max(1.0f, Math.round(w).toFloat())
                    }
                    Ui.rect(x, y, w, w, col)
                }
            }
        }
    }

    private fun setBlend(blend: CrosshairDef.Blend) {
        GlStateManager.enableBlend()
        Ui.premultiplied(true)
        when (blend) {
            CrosshairDef.Blend.INVERT -> GlStateManager.tryBlendFuncSeparate(775, 771, 1, 771)
            CrosshairDef.Blend.ADDITIVE -> GlStateManager.tryBlendFuncSeparate(1, 1, 1, 771)
            else -> GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        }
    }

    @JvmStatic
    fun drawVanilla(cx: Float, cy: Float, scale: Float, opacity: Float) {
        Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0)
        GlStateManager.enableAlpha()
        GlStateManager.color(1.0f, 1.0f, 1.0f, opacity)
        val x = cx - 7.0f * scale
        val y = cy - 7.0f * scale
        val s = 16.0f * scale
        val u0 = 0.0
        val v0 = 0.0
        val u1 = 0.0625
        val v1 = 0.0625
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(7, DefaultVertexFormats.POSITION_TEX)
        wr.pos(x.toDouble(), (y + s).toDouble(), 0.0).tex(u0, v1).endVertex()
        wr.pos((x + s).toDouble(), (y + s).toDouble(), 0.0).tex(u1, v1).endVertex()
        wr.pos((x + s).toDouble(), y.toDouble(), 0.0).tex(u1, v0).endVertex()
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(u0, v0).endVertex()
        tess.draw()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
    }

    class Reactions {
        @JvmField var target = true
        @JvmField var clickPulse = true
        @JvmField var bowCharge = true
        @JvmField var moveSpread = false
        @JvmField var lowHealth = false
        @JvmField var blocking = false
        @JvmField var targetPlayerColor = -50373
        @JvmField var targetMobColor = -20165
        @JvmField var clickColor = -1
        @JvmField var bowColor = -1
        @JvmField var moveColor = -1
        @JvmField var lowHealthColor = -57312
        @JvmField var blockColor = -7351297
        @JvmField var targetStrength = 1.0f
        @JvmField var clickStrength = 0.6f
        @JvmField var bowStrength = 1.0f
        @JvmField var moveStrength = 1.0f
        @JvmField var lowHealthStrength = 1.0f
        @JvmField var blockStrength = 1.0f
    }
}
