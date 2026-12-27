/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.watermark.IslandDraw
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.render.ColorUtil

internal class MusicArt(private val d: IslandDraw, view: MusicView) {
    private val m = view.motion
    private val colors = view.colors
    private val covers = view.covers

    fun draw(look: MusicLook, x: Float, cy: Float, size: Float) {
        val w = size * look.wide
        val cx = x + w / 2.0f
        when (look) {
            MusicLook.BARS -> bars(x, cy, w, size)
            MusicLook.VOICE -> voice(x, cy, w, size)
            MusicLook.WAVE -> wave(x, cy, w, size)
            MusicLook.LED -> lamps(x, cy, size)
            MusicLook.COVER -> cover(cx, cy, size * (1.0f + 0.04f * m.bass), size * 0.27f)
            MusicLook.VINYL -> vinyl(cx, cy, size * 0.55f)
            MusicLook.PULSE -> pulse(cx, cy, size)
            MusicLook.HALO -> halo(cx, cy, size)
            MusicLook.CASSETTE -> cassette(x, cy, w, size)
            MusicLook.NOTES -> notes(cx, cy, size)
            MusicLook.HEART -> heart(cx, cy, size)
            MusicLook.CAPYBARA -> capybara(cx, cy, size)
        }
    }

    fun bars(x: Float, cy: Float, w: Float, size: Float) {
        val n = 5
        val gap = w * 0.088f
        val bw = (w - gap * (n - 1)) / n
        val base = cy + size * 0.42f
        for (i in 0 until n) {
            val h = Math.max(bw, size * 0.84f * m.bar(i, n))
            d.roundRect(x + i * (bw + gap), base - h, bw, h, bw / 2.0f, colors.at(i / (n - 1.0f)))
        }
    }

    fun voice(x: Float, cy: Float, w: Float, size: Float) {
        val gap = w * 0.072f
        val bw = (w - gap * (ORDER.size - 1)) / ORDER.size
        for (i in ORDER.indices) {
            val h = Math.max(bw, size * 0.94f * m.bar(ORDER[i], ORDER.size))
            d.roundRect(x + i * (bw + gap), cy - h / 2.0f, bw, h, bw / 2.0f, colors.at(i / (ORDER.size - 1.0f)))
        }
    }

    private fun wave(x: Float, cy: Float, w: Float, size: Float) {
        val low = m.bar(0, 3)
        val high = (m.bar(1, 3) + m.bar(2, 3)) / 2.0f
        ribbon(x, cy, w, size * (0.05f + 0.34f * high), 2.6, -m.time * 7.0 + 1.7, size * 0.075f, 0.42f)
        ribbon(x, cy, w, size * (0.06f + 0.38f * low), 1.55, m.time * 5.0, size * 0.105f, 1.0f)
    }

    private fun ribbon(x: Float, cy: Float, w: Float, amp: Float, turns: Double, phase: Double, thick: Float, strength: Float) {
        val steps = 18
        val base = d.getAlpha()
        var px = 0.0f
        var py = 0.0f
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val envelope = sin(PI * t).toFloat()
            val nx = x + thick / 2.0f + (w - thick) * t
            val ny = cy + (sin(turns * 2.0 * PI * t + phase) * amp * envelope).toFloat()
            if (i > 0) line(px, py, nx, ny, thick, ColorUtil.mulAlpha(colors.at(t), strength), base)
            px = nx
            py = ny
        }
    }

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, thick: Float, color: Int, alpha: Float) {
        val f = d.windowAt((x0 + x1) / 2.0f) * alpha
        if (f > 0.0f) Ui.line(d.X(x0), d.Y(y0), d.X(x1), d.Y(y1), d.L(thick), true, ColorUtil.mulAlpha(color, f))
    }

    private fun lamps(x: Float, cy: Float, size: Float) {
        val n = MusicMotion.LAMPS
        val gap = size * 0.045f
        val cell = (size * 0.98f - gap * (n - 1)) / n
        val ch = cell * 0.80f
        val base = cy + (n * ch + (n - 1) * gap) / 2.0f
        for (i in 0 until n) {
            val lit = Math.round(m.bar(i, n) * n)
            val top = Math.min(n - 1, Math.round(m.peak(i) * n) - 1)
            for (r in 0 until n) {
                val color = colors.at(r / (n - 1.0f))
                val on = r < lit || r == top
                d.roundRect(x + i * (cell + gap), base - (r + 1) * ch - r * gap, cell, ch, cell * 0.22f, if (on) color else ColorUtil.withAlpha(colors.ink, 0.13f))
            }
        }
    }

    fun cover(cx: Float, cy: Float, side: Float, radius: Float) {
        val x = cx - side / 2.0f
        val y = cy - side / 2.0f
        val texture = covers.current()
        val before = covers.previous()
        val mix = covers.mix()
        if (texture == 0 || before == 0 && mix < 1.0f) blank(x, y, side, radius)
        if (before != 0 && mix < 1.0f) d.roundedImage(before, x, y, side, side, radius, 0.0f, 0.0f, 1.0f, 1.0f, if (texture != 0) -1 else ColorUtil.withAlpha(-1, 1.0f - mix))
        if (texture != 0) d.roundedImage(texture, x, y, side, side, radius, 0.0f, 0.0f, 1.0f, 1.0f, if (mix < 1.0f) ColorUtil.withAlpha(-1, mix) else -1)
        d.outline(x, y, side, side, radius, Math.max(0.5f, side * 0.022f), 0x2EFFFFFF)
    }

    private fun blank(x: Float, y: Float, side: Float, radius: Float) {
        d.roundRect(x, y, side, side, radius, colors.dark)
        d.roundRect(x, y, side, side, radius, ColorUtil.withAlpha(colors.at(0.0f), 0.34f))
        if (side < 16.0f) return
        note(x + side * 0.24f, y + side * 0.24f, side * 0.52f, ColorUtil.withAlpha(-1, 0.92f))
    }

    private fun note(x: Float, y: Float, size: Float, color: Int) {
        val f = d.getAlpha() * d.windowAt(x + size / 2.0f)
        if (f > 0.0f) IslandIcons.draw(IslandIcons.Icon.NOTE, d.X(x), d.Y(y), d.L(size), ColorUtil.mulAlpha(color, f))
    }

    private inline fun turned(cx: Float, cy: Float, degrees: Float, draw: () -> Unit) {
        GlStateManager.pushMatrix()
        GlStateManager.translate(d.X(cx), d.Y(cy), 0.0f)
        GlStateManager.rotate(degrees, 0.0f, 0.0f, 1.0f)
        GlStateManager.translate(-d.X(cx), -d.Y(cy), 0.0f)
        draw()
        GlStateManager.popMatrix()
    }

    fun vinyl(cx: Float, cy: Float, r: Float) {
        d.circle(cx, cy, r, 0xFF0E0C13.toInt())
        d.circle(cx, cy, r * 0.965f, 0xFF211D2B.toInt())
        ring(cx, cy, r * 0.88f, r * 0.030f, 0.0f, 360.0f, 0x30FFFFFF)
        ring(cx, cy, r * 0.77f, r * 0.030f, 0.0f, 360.0f, 0x24FFFFFF)
        ring(cx, cy, r * 0.66f, r * 0.030f, 0.0f, 360.0f, 0x24FFFFFF)
        ring(cx, cy, r * 0.76f, r * 0.34f, 292.0f, 44.0f, 0x2CFFFFFF)
        ring(cx, cy, r * 0.76f, r * 0.34f, 112.0f, 44.0f, 0x2CFFFFFF)
        turned(cx, cy, m.spin) { cover(cx, cy, r * 1.08f, r * 0.54f) }
        ring(cx, cy, r * 0.56f, r * 0.055f, 0.0f, 360.0f, colors.at(0.0f))
        d.circle(cx, cy, r * 0.095f, 0xFF0E0C13.toInt())
    }

    private fun ring(cx: Float, cy: Float, radius: Float, thick: Float, start: Float, sweep: Float, color: Int) {
        val f = d.getAlpha() * d.windowAt(cx)
        if (f > 0.0f) Ui.arc(d.X(cx), d.Y(cy), d.L(radius), d.L(thick), start, sweep, false, ColorUtil.mulAlpha(color, f))
    }

    private fun pulse(cx: Float, cy: Float, size: Float) {
        for (k in 0 until 2) {
            val t = fraction(m.time * 1.15 + k * 0.5)
            val strength = (1.0f - t) * (0.22f + 0.78f * m.bass) * m.playing
            if (strength > 0.01f) ring(cx, cy, size * (0.36f + 0.22f * t), size * 0.075f, 0.0f, 360.0f, ColorUtil.withAlpha(colors.at(t), strength))
        }
        cover(cx, cy, size * (0.74f + 0.07f * m.bass), size * 0.41f)
    }

    private fun halo(cx: Float, cy: Float, size: Float) {
        val n = 22
        val inner = size * 0.375f
        val thick = size * 0.052f
        val base = d.getAlpha()
        for (i in 0 until n) {
            val angle = 2.0 * PI * i / n - PI / 2.0
            val side = if (i <= n / 2) i else n - i
            val level = m.bar(side, n / 2 + 1)
            val far = inner + size * (0.018f + 0.245f * level)
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            line(cx + c * inner, cy + s * inner, cx + c * far, cy + s * far, thick, colors.at(side / (n / 2.0f)), base)
        }
        cover(cx, cy, size * 0.62f, size * 0.31f)
    }

    private fun cassette(x: Float, cy: Float, w: Float, size: Float) {
        val h = size * 0.92f
        val y = cy - h / 2.0f
        d.roundRect(x, y, w, h, size * 0.13f, colors.at(0.0f))
        d.roundRect(x + w * 0.09f, y + h * 0.12f, w * 0.82f, h * 0.56f, size * 0.07f, 0xFFFFF4EA.toInt())
        d.roundRect(x + w * 0.09f, y + h * 0.12f, w * 0.82f, h * 0.13f, size * 0.05f, colors.at(1.0f))
        d.roundRect(x + w * 0.20f, y + h * 0.31f, w * 0.60f, h * 0.30f, h * 0.15f, 0xFF211D2B.toInt())
        reel(x + w * 0.325f, y + h * 0.46f, h * 0.115f)
        reel(x + w * 0.675f, y + h * 0.46f, h * 0.115f)
        d.roundRect(x + w * 0.26f, y + h * 0.79f, w * 0.48f, h * 0.21f, size * 0.05f, 0x55000000)
    }

    private fun reel(cx: Float, cy: Float, r: Float) {
        d.circle(cx, cy, r, 0xFFFFF4EA.toInt())
        val base = d.getAlpha()
        for (k in 0 until 3) {
            val angle = Math.toRadians((m.spin + k * 60.0f).toDouble())
            val c = (cos(angle) * r * 0.80).toFloat()
            val s = (sin(angle) * r * 0.80).toFloat()
            line(cx - c, cy - s, cx + c, cy + s, r * 0.24f, 0xFF211D2B.toInt(), base)
        }
    }

    private fun notes(cx: Float, cy: Float, size: Float) {
        if (m.playing < 1.0f) note(cx - size * 0.34f, cy - size * 0.34f, size * 0.68f, ColorUtil.withAlpha(colors.at(0.0f), 1.0f - m.playing))
        if (m.playing <= 0.0f) return
        for (k in 0 until 3) {
            val t = fraction(m.time * 0.52 + k / 3.0)
            val fade = Math.min(1.0f, sin(PI * t).toFloat() * 1.7f) * m.playing
            val side = size * (0.54f + 0.12f * m.bass)
            val sway = (sin(m.time * 3.1 + k * 2.1) * size * 0.10).toFloat()
            val x = cx + (k - 1) * size * 0.27f + sway - side / 2.0f
            note(x, cy + size * (0.40f - 0.80f * t) - side / 2.0f, side, ColorUtil.withAlpha(colors.at(k / 2.0f), fade))
        }
    }

    private fun heart(cx: Float, cy: Float, size: Float) {
        val side = size * (0.80f + 0.22f * m.bass)
        if (m.bass > 0.02f) d.glow(cx, cy, size * 1.9f, ColorUtil.withAlpha(colors.at(0.0f), 0.42f * m.bass))
        val f = d.getAlpha() * d.windowAt(cx)
        if (f > 0.0f) IslandIcons.draw(IslandIcons.Icon.HEART, d.X(cx - side / 2.0f), d.Y(cy - side / 2.0f), d.L(side), ColorUtil.mulAlpha(colors.at(0.0f), f))
    }

    private fun capybara(cx: Float, cy: Float, size: Float) {
        if (!CapybaraArt.ready()) return
        val side = size * 1.22f
        val y = cy + size * (0.02f - 0.075f * m.bass)
        val tilt = (sin(m.time * 2.0 * PI) * 5.0).toFloat() * m.playing
        val x = cx - side / 2.0f
        turned(cx, y + side * 0.4f, tilt) {
            d.roundedImage(CapybaraArt.head(), x, y - side / 2.0f, side, side, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, -1)
            d.roundedImage(CapybaraArt.phones(), x, y - side / 2.0f, side, side, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, colors.at(0.0f))
        }
    }

    private companion object {
        val ORDER = intArrayOf(5, 3, 1, 0, 2, 4, 6)

        fun fraction(v: Double): Float = (v - Math.floor(v)).toFloat()
    }
}
