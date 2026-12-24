/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.itemhud

import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.PathIterator
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO

class HudIconsExport private constructor() {
    companion object {
        private val NAMES = arrayOf("Heart", "Rounded square", "Hexagon", "Circle", "Drumstick", "Energy bolt", "Food circle", "Shield", "Chestplate", "Bubble", "Popping bubble")
        private val TINT = intArrayOf(-50354, -50354, -50354, -50354, -875952, -875952, -875952, -2235414, -2235414, -6301441, -6301441)
        private val STATE = intArrayOf(-8535477, -11908526, -10934, -50354, -7617718, -875952, -875952, -2235414, -2235414, -6301441, -6301441)
        private val STATE_NAME = arrayOf("poison", "wither", "absorption", "half", "hunger effect", "half", "half", "half", "half", "", "")
        private val HALF = booleanArrayOf(false, false, false, true, false, true, true, true, true, false, false)
        private val DARK = Look("Dark", -15395043, -1642850272, 952749526, 0.45f, 0.28f, 0.42f, false, false, -5656643)
        private val LIGHT = Look("Light", -1446670, -1191905542, 0x33000000, 0.5f, 0.25f, 0.22f, false, true, -11906976)
        private val GLASS = Look("Liquid Glass", -14011568, 0x57FFFFFF, -1711276033, 0.6f, 0.3f, 0.4f, true, false, -2695958)
        private const val OPAQUE = 0xFF000000.toInt()

        @JvmStatic
        @Throws(IOException::class)
        fun export(dir: File): String {
            if (!dir.isDirectory && !dir.mkdirs()) {
                throw IOException("could not make $dir")
            }
            val png = File(dir, "hud-icons.png")
            ImageIO.write(sheet(108), "png", png)
            val svgFile = File(dir, "hud-icons.svg")
            OutputStreamWriter(Files.newOutputStream(svgFile.toPath()), StandardCharsets.UTF_8).use { writer ->
                writer.write(svg())
            }
            return "${png.name} (${png.length() / 1024L} KB), ${svgFile.name} (${svgFile.length() / 1024L} KB)"
        }

        private fun sheet(px: Int): BufferedImage {
            val icons = HudIcons.Icon.entries
            val cell = px + 44
            val left = 170
            val top = 60
            val looks = arrayOf(DARK, LIGHT, GLASS)
            val rows = 2 + looks.size
            val w = left + cell * icons.size + 20
            val h = top + cell * rows + 30
            val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            val g = img.createGraphics()
            hints(g)
            g.color = Color(DARK.background, true)
            g.fillRect(0, 0, w, h)
            for (i in icons.indices) {
                g.color = Color(15922424)
                g.font = Font("SansSerif", Font.BOLD, 13)
                center(g, NAMES[i], left + i * cell + 22 + px / 2, top - 22)
            }
            for (r in 0 until rows) {
                val y = top + r * cell
                val look = if (r == 0) DARK else if (r <= looks.size) looks[r - 1] else DARK
                if (r >= 1 && r <= looks.size) {
                    g.paint = if (look === GLASS) {
                        GradientPaint(0.0f, y.toFloat(), Color(-10798452, true), w.toFloat(), (y + cell).toFloat(), Color(-14913649, true))
                    } else {
                        Color(look.background, true)
                    }
                    g.fillRect(0, y + 4, w, cell - 8)
                }
                val label = if (r == 0) "Shape" else if (r <= looks.size) look.name else "States"
                g.color = Color(if (r >= 1 && r <= looks.size) look.label else -5656643, true)
                g.font = Font("SansSerif", Font.BOLD, 15)
                g.drawString(label, 20, y + cell / 2 + 5)
                for (i in icons.indices) {
                    val icon = icons[i]
                    val bubble = icon == HudIcons.Icon.BUBBLE || icon == HudIcons.Icon.BUBBLE_POP
                    val x = left + i * cell + 22
                    val iy = y + 22
                    if (r == 0) {
                        put(img, HudIcons.mask(icon, HudIcons.Layer.FILL, px), x, iy, px, -1, -1, 0.0f, 1.0f, false)
                        continue
                    }
                    val states = r > looks.size
                    if (!bubble) {
                        put(img, HudIcons.mask(icon, HudIcons.Layer.FILL, px), x, iy, px, look.slot, look.slot, 0.0f, 1.0f, false)
                        put(img, HudIcons.mask(icon, HudIcons.Layer.RIM, px), x, iy, px, look.slotRim, look.slotRim, 0.0f, 1.0f, false)
                    }
                    var c = if (states) STATE[i] else TINT[i]
                    if (look.light && c == -2235414) {
                        c = -7363649
                    }
                    val half = states && HALF[i]
                    val food = icon.name.startsWith("FOOD")
                    val from = if (half && food) 0.5f else 0.0f
                    val to = if (half && !food) 0.5f else 1.0f
                    filled(img, icon, x, iy, px, look, c, from, to)
                    if (!states) continue
                    g.color = Color(8423066)
                    g.font = Font("SansSerif", Font.PLAIN, 12)
                    center(g, STATE_NAME[i], x + px / 2, y + cell + 6)
                }
            }
            g.dispose()
            return img
        }

        private fun filled(img: BufferedImage, icon: HudIcons.Icon, x: Int, y: Int, px: Int, look: Look, color: Int, from: Float, to: Float) {
            val c = color or OPAQUE
            if (look.glow > 0.0f) {
                put(img, HudIcons.mask(icon, HudIcons.Layer.GLOW, px), x, y, px, alpha(c, look.glow), alpha(c, look.glow), from, to, true)
            }
            put(img, HudIcons.mask(icon, HudIcons.Layer.FILL, px), x, y, px, lerp(c, -1, look.lighten), shade(c, 0.8f), from, to, false)
            if (HudIcons.hasDetail(icon)) {
                val bone = icon == HudIcons.Icon.FOOD_DRUMSTICK
                put(img, HudIcons.mask(icon, HudIcons.Layer.DETAIL, px), x, y, px,
                    if (bone) -265242 else alpha(shade(c, 0.7f), 0.8f),
                    if (bone) -1517116 else alpha(shade(c, 0.62f), 0.8f), from, to, false)
            }
            put(img, HudIcons.mask(icon, HudIcons.Layer.GLOSS, px), x, y, px, alpha(-1, look.gloss), alpha(-1, look.gloss), from, to, false)
            val rim = if (look.glassEdge) -1275068417 else alpha(lerp(c, -1, 0.65f), 0.75f)
            put(img, HudIcons.mask(icon, HudIcons.Layer.RIM, px), x, y, px, rim, rim, from, to, false)
        }

        private fun hints(g: Graphics2D) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        }

        private fun center(g: Graphics2D, text: String, cx: Int, y: Int) {
            g.drawString(text, cx - g.fontMetrics.stringWidth(text) / 2, y)
        }

        private fun put(dst: BufferedImage, mask: FloatArray, x: Int, y: Int, px: Int, top: Int, bottom: Int, from: Float, to: Float, glow: Boolean) {
            val pad = HudIcons.pad(px)
            val n = px + pad * 2
            val m = if (glow) 1.6f * px.toFloat() / 9.0f else 0.0f
            val l = if (from <= 0.0f) -m else px.toFloat() * from
            val r = if (to >= 1.0f) px.toFloat() + m else px.toFloat() * to
            for (j in 0 until n) {
                val yy = (j - pad).toFloat()
                if (yy < -m || yy >= px.toFloat() + m) continue
                val c = lerp(top, bottom, (yy + m) / (px.toFloat() + 2.0f * m))
                val ca = (c ushr 24).toFloat() / 255.0f
                for (i in 0 until n) {
                    val xx = (i - pad).toFloat()
                    val a = mask[j * n + i] * ca
                    if (xx < l || xx >= r || a <= 0.0f) continue
                    val dx = x + i - pad
                    val dy = y + j - pad
                    if (dx < 0 || dy < 0 || dx >= dst.width || dy >= dst.height) continue
                    val d = dst.getRGB(dx, dy)
                    val rr = Math.round(((c shr 16) and 0xFF).toFloat() * a + ((d shr 16) and 0xFF).toFloat() * (1.0f - a))
                    val gg = Math.round(((c shr 8) and 0xFF).toFloat() * a + ((d shr 8) and 0xFF).toFloat() * (1.0f - a))
                    val bb = Math.round((c and 0xFF).toFloat() * a + (d and 0xFF).toFloat() * (1.0f - a))
                    dst.setRGB(dx, dy, OPAQUE or (rr shl 16) or (gg shl 8) or bb)
                }
            }
        }

        private fun lerp(a: Int, b: Int, t: Float): Int {
            val aa = a ushr 24
            val ar = (a shr 16) and 0xFF
            val ag = (a shr 8) and 0xFF
            val ab = a and 0xFF
            val ba = b ushr 24
            val br = (b shr 16) and 0xFF
            val bg = (b shr 8) and 0xFF
            val bb = b and 0xFF
            return (Math.round(aa.toFloat() + (ba - aa).toFloat() * t) shl 24) or
                (Math.round(ar.toFloat() + (br - ar).toFloat() * t) shl 16) or
                (Math.round(ag.toFloat() + (bg - ag).toFloat() * t) shl 8) or
                Math.round(ab.toFloat() + (bb - ab).toFloat() * t)
        }

        private fun alpha(c: Int, a: Float): Int =
            (Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, a))) shl 24) or (c and 0xFFFFFF)

        private fun shade(c: Int, k: Float): Int {
            val r = Math.round(((c shr 16) and 0xFF).toFloat() * k)
            val g = Math.round(((c shr 8) and 0xFF).toFloat() * k)
            val b = Math.round((c and 0xFF).toFloat() * k)
            return (c and OPAQUE) or (r shl 16) or (g shl 8) or b
        }

        private fun svg(): String {
            val icons = HudIcons.Icon.entries
            val cell = 14
            val w = cell * icons.size + 2
            val h = cell * 2 + 2
            val sb = StringBuilder()
            sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            sb.append("<!-- Julia: the Item HUD's themed icon set. Each shape is on vanilla's 9 x 9 icon grid. Row 1: the shapes;\n")
            sb.append("     row 2: as in game on the Dark theme: the empty slot (the theme's panel color, its edge lit from above), then\n")
            sb.append("     the filled icon (a soft glow, a gradient of its color, the drumstick's bone, a gloss across the top with a\n")
            sb.append("     highlight spot, and a light edge just inside, lit from above). -->\n")
            sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" viewBox=\"0 0 ").append(w).append(' ').append(h).append("\" width=\"").append(w * 40).append("\" height=\"").append(h * 40).append("\">\n")
            sb.append("  <defs>\n")
            sb.append("    <filter id=\"glow\" x=\"-50%\" y=\"-50%\" width=\"200%\" height=\"200%\"><feGaussianBlur stdDeviation=\"0.8\"/></filter>\n")
            sb.append("    <linearGradient id=\"gloss\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"0.55\">").append("<stop offset=\"0\" stop-color=\"#ffffff\" stop-opacity=\"0.59\"/><stop offset=\"1\" stop-color=\"#ffffff\" stop-opacity=\"0\"/>").append("</linearGradient>\n")
            sb.append("    <linearGradient id=\"bone\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">").append("<stop offset=\"0\" stop-color=\"#").append(hex(-265242)).append("\"/><stop offset=\"1\" stop-color=\"#").append(hex(-1517116)).append("\"/></linearGradient>\n")
            for (i in icons.indices) {
                val icon = icons[i]
                val id = svgId(icon)
                val s = HudIcons.shape(icon)
                val b = s.bounds2D
                val rule = if (s.getPathIterator(null).windingRule == PathIterator.WIND_EVEN_ODD) "evenodd" else "nonzero"
                sb.append("    <path id=\"").append(id).append("\" fill-rule=\"").append(rule).append("\" d=\"").append(path(s)).append("\"/>\n")
                sb.append("    <clipPath id=\"clip-").append(id).append("\"><use xlink:href=\"#").append(id).append("\"/></clipPath>\n")
                val c = TINT[i]
                sb.append("    <linearGradient id=\"fill-").append(id).append("\" gradientUnits=\"userSpaceOnUse\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"9\">").append("<stop offset=\"0\" stop-color=\"#").append(hex(lerp(c, -1, DARK.lighten))).append("\"/>").append("<stop offset=\"1\" stop-color=\"#").append(hex(shade(c, 0.8f))).append("\"/></linearGradient>\n")
                sb.append("    <linearGradient id=\"rim-").append(id).append("\" gradientUnits=\"userSpaceOnUse\" x1=\"0\" y1=\"").append(f(b.y)).append("\" x2=\"0\" y2=\"").append(f(b.maxY)).append("\">").append("<stop offset=\"0\" stop-color=\"#").append(hex(lerp(c, -1, 0.65f))).append("\" stop-opacity=\"0.75\"/>").append("<stop offset=\"1\" stop-color=\"#").append(hex(lerp(c, -1, 0.65f))).append("\" stop-opacity=\"0.21\"/></linearGradient>\n")
                sb.append("    <linearGradient id=\"slotrim-").append(id).append("\" gradientUnits=\"userSpaceOnUse\" x1=\"0\" y1=\"").append(f(b.y)).append("\" x2=\"0\" y2=\"").append(f(b.maxY)).append("\">").append("<stop offset=\"0\" stop-color=\"#").append(hex(DARK.slotRim)).append("\" stop-opacity=\"").append(f((DARK.slotRim ushr 24).toDouble() / 255.0)).append("\"/><stop offset=\"1\" stop-color=\"#").append(hex(DARK.slotRim)).append("\" stop-opacity=\"").append(f((DARK.slotRim ushr 24).toDouble() / 255.0 * 0.27)).append("\"/></linearGradient>\n")
            }
            sb.append("  </defs>\n")
            sb.append("  <rect width=\"").append(w).append("\" height=\"").append(h).append("\" fill=\"#15171d\"/>\n")
            for (i in icons.indices) {
                val icon = icons[i]
                val id = svgId(icon)
                val bubble = icon == HudIcons.Icon.BUBBLE
                val pop = icon == HudIcons.Icon.BUBBLE_POP
                val b = HudIcons.shape(icon).bounds2D
                val x = 2.5 + (i * cell).toDouble()
                sb.append("  <g transform=\"translate(").append(f(x)).append(" 2.5)\"><use xlink:href=\"#").append(id).append("\" fill=\"#ffffff\"/></g>\n")
                sb.append("  <g transform=\"translate(").append(f(x)).append(' ').append(f(2.5 + cell.toDouble())).append(")\">")
                val fill = "url(#fill-" + id + ")"
                val clip = "url(#clip-" + id + ")"
                val color = "#" + hex(TINT[i])
                if (!pop) {
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"").append(color).append("\" opacity=\"").append(f(DARK.glow.toDouble())).append("\" filter=\"url(#glow)\"/>")
                }
                if (bubble) {
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"").append(fill).append("\" fill-opacity=\"0.31\" stroke=\"").append(fill).append("\" stroke-width=\"0.9\"/><ellipse cx=\"3.5\" cy=\"3.1\" rx=\"0.95\" ry=\"0.65\" fill=\"#ffffff\" fill-opacity=\"0.85\"/>")
                } else if (pop) {
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"").append(fill).append("\"/>")
                } else {
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"#").append(hex(DARK.slot)).append("\" fill-opacity=\"").append(f((DARK.slot ushr 24).toDouble() / 255.0)).append("\"/>")
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"").append(fill).append("\"/>")
                    val detail = HudIcons.detailShape(icon)
                    if (detail != null) {
                        sb.append("<path d=\"").append(path(detail)).append("\" fill=\"").append(if (icon == HudIcons.Icon.FOOD_DRUMSTICK) "url(#bone)" else "#" + hex(shade(TINT[i], 0.66f)) + "\" fill-opacity=\"0.8").append("\"/>")
                    }
                    sb.append("<rect x=\"").append(f(b.x)).append("\" y=\"").append(f(b.y)).append("\" width=\"").append(f(b.width)).append("\" height=\"").append(f(b.height)).append("\" fill=\"url(#gloss)\" opacity=\"").append(f(DARK.gloss.toDouble())).append("\" clip-path=\"").append(clip).append("\"/>")
                    sb.append("<path d=\"").append(path(HudIcons.spotShape(icon))).append("\" fill=\"#ffffff\" fill-opacity=\"").append(f(DARK.gloss.toDouble())).append("\"/>")
                    sb.append("<use xlink:href=\"#").append(id).append("\" fill=\"none\" stroke=\"url(#rim-").append(id).append(")\" stroke-width=\"1\" clip-path=\"").append(clip).append("\"/>")
                }
                sb.append("</g>\n")
            }
            sb.append("</svg>\n")
            return sb.toString()
        }

        private fun svgId(icon: HudIcons.Icon): String = icon.name.lowercase(Locale.ROOT).replace('_', '-')

        private fun path(shape: Shape): String {
            val sb = StringBuilder()
            val c = DoubleArray(6)
            val it = shape.getPathIterator(AffineTransform())
            while (!it.isDone) {
                when (it.currentSegment(c)) {
                    PathIterator.SEG_MOVETO -> sb.append('M').append(f(c[0])).append(' ').append(f(c[1]))
                    PathIterator.SEG_LINETO -> sb.append('L').append(f(c[0])).append(' ').append(f(c[1]))
                    PathIterator.SEG_QUADTO -> sb.append('Q').append(f(c[0])).append(' ').append(f(c[1])).append(' ').append(f(c[2])).append(' ').append(f(c[3]))
                    PathIterator.SEG_CUBICTO -> sb.append('C').append(f(c[0])).append(' ').append(f(c[1])).append(' ').append(f(c[2])).append(' ').append(f(c[3])).append(' ').append(f(c[4])).append(' ').append(f(c[5]))
                    else -> sb.append('Z')
                }
                it.next()
            }
            return sb.toString()
        }

        private fun f(v: Double): String {
            val s = String.format(Locale.ROOT, "%.4f", v).replace(Regex("0+$"), "")
            return if (s.endsWith(".")) s.dropLast(1) else s
        }

        private fun hex(rgb: Int): String = String.format(Locale.ROOT, "%06x", rgb and 0xFFFFFF)
    }

    private class Look(
        val name: String,
        val background: Int,
        val slot: Int,
        val slotRim: Int,
        val gloss: Float,
        val lighten: Float,
        val glow: Float,
        val glassEdge: Boolean,
        val light: Boolean,
        val label: Int
    )
}
