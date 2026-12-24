/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.fx.kit

import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.Displayable
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.GeneralPath
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

object Ink {
    const val BLOT = 0
    const val RAYS = 2
    const val DROPLETS = 4
    const val SHAPE_CELLS = 6
    const val DROP_ROUND = 0
    const val DROP_TAIL = 1
    const val DROP_CELLS = 2
    private const val OPAQUE = 0xFF000000.toInt()
    private val SEALS = KitTextures.Painted("ink seals") { paintSeals() }
    private val SPLATS = KitTextures.Painted("ink splatters") { paintSplats() }
    private val SHAPES = KitTextures.Painted("ink shapes") { paintShapes() }
    private val DROPS = KitTextures.Painted("ink drops") { paintDrops() }

    internal fun warmUp() {
        SEALS.warm()
        SPLATS.warm()
        SHAPES.warm()
        DROPS.warm()
    }

    @JvmStatic
    fun quad(tex: Int, cell: Int, cells: Int, cx: Double, cy: Double, cz: Double, ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double, w: Double, h: Double, turn: Float, color: Int) {
        val ct = cos(turn.toDouble())
        val st = sin(turn.toDouble())
        val ux = (ax * ct + bx * st) * w * 0.5
        val uy = (ay * ct + by * st) * w * 0.5
        val uz = (az * ct + bz * st) * w * 0.5
        val vx = (bx * ct - ax * st) * h * 0.5
        val vy = (by * ct - ay * st) * h * 0.5
        val vz = (bz * ct - az * st) * h * 0.5
        val u0 = (cell.toFloat() / cells.toFloat()).toDouble()
        val u1 = ((cell + 1).toFloat() / cells.toFloat()).toDouble()
        Vfx.quadUV(
            tex,
            cx - ux - vx, cy - uy - vy, cz - uz - vz, u0, 1.0, color,
            cx + ux - vx, cy + uy - vy, cz + uz - vz, u1, 1.0, color,
            cx + ux + vx, cy + uy + vy, cz + uz + vz, u1, 0.0, color,
            cx - ux + vx, cy - uy + vy, cz - uz + vz, u0, 0.0, color,
        )
    }

    @JvmStatic
    fun seals(): Int = SEALS.texture()

    private fun canvas(width: Int, height: Int, pure: Boolean): Pair<BufferedImage, Graphics2D> {
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        if (pure) {
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        }
        return img to g
    }

    private fun roundStroke(width: Float): BasicStroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

    private fun whiteMask(img: BufferedImage): Array<KitTextures.Image> {
        val w = img.width
        val h = img.height
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        for (i in px.indices) {
            px[i] = (px[i] and OPAQUE) or 0xFFFFFF
        }
        return arrayOf(KitTextures.Image.argb(px, w, h, true, false))
    }

    private fun paintSeals(): Array<KitTextures.Image> {
        val cell = 256
        val (img, g) = canvas(cell * 4, cell, true)
        for (d in 0 until 4) {
            val x0 = (d * cell).toDouble()
            g.composite = AlphaComposite.Src
            g.color = Color.WHITE
            g.fill(RoundRectangle2D.Double(x0 + 22.0, 22.0, (cell - 44).toDouble(), (cell - 44).toDouble(), 26.0, 26.0))
            g.composite = AlphaComposite.Clear
            g.stroke = roundStroke(9f)
            g.draw(RoundRectangle2D.Double(x0 + 40.0, 40.0, (cell - 80).toDouble(), (cell - 80).toDouble(), 16.0, 16.0))
            val cx = x0 + cell.toDouble() / 2.0
            val cy = cell.toDouble() / 2.0
            when (d) {
                0 -> {
                    g.stroke = roundStroke(11f)
                    g.draw(Ellipse2D.Double(cx - 46.0, cy - 66.0, 92.0, 92.0))
                    g.fill(Ellipse2D.Double(cx - 18.0, cy - 38.0, 36.0, 36.0))
                    g.draw(Line2D.Double(cx - 72.0, cy + 48.0, cx + 72.0, cy + 48.0))
                    g.draw(Line2D.Double(cx - 50.0, cy + 74.0, cx + 50.0, cy + 74.0))
                }
                1 -> {
                    g.stroke = roundStroke(11f)
                    for (w in 0 until 3) {
                        val y = cy - 52.0 + (w * 50).toDouble()
                        val p = Path2D.Double()
                        p.moveTo(cx - 74.0, y + 10.0)
                        p.curveTo(cx - 50.0, y - 24.0, cx - 22.0, y - 24.0, cx, y + 4.0)
                        p.curveTo(cx + 22.0, y + 30.0, cx + 50.0, y + 30.0, cx + 74.0, y - 4.0)
                        g.draw(p)
                    }
                }
                2 -> {
                    g.stroke = roundStroke(10f)
                    for (b in 0 until 3) {
                        val y = cy - 64.0 + (b * 40).toDouble()
                        val half = (28 + b * 20).toDouble()
                        val p = GeneralPath()
                        p.moveTo(cx, y)
                        p.lineTo(cx + half, y + 40.0)
                        p.lineTo(cx - half, y + 40.0)
                        p.closePath()
                        g.draw(p)
                    }
                    g.draw(Line2D.Double(cx, cy + 56.0, cx, cy + 82.0))
                }
                else -> {
                    g.clip = RoundRectangle2D.Double(x0 + 62.0, 62.0, (cell - 124).toDouble(), (cell - 124).toDouble(), 8.0, 8.0)
                    g.stroke = roundStroke(8f)
                    for (k in -2..2) {
                        g.draw(Line2D.Double(cx - 70.0 + (k * 36).toDouble(), cy - 70.0, cx + 70.0 + (k * 36).toDouble(), cy + 70.0))
                        g.draw(Line2D.Double(cx + 70.0 + (k * 36).toDouble(), cy - 70.0, cx - 70.0 + (k * 36).toDouble(), cy + 70.0))
                    }
                    g.clip = null
                }
            }
        }
        g.dispose()
        val w = cell * 4
        val h = cell
        val px = img.getRGB(0, 0, w, h, null, 0, w)
        val r = Random(24225L)
        val speck = FloatArray(w * h) { r.nextFloat() }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                var a = (px[i] ushr 24).toFloat() / 255f
                if (a > 0f) {
                    var n = speck[i]
                    if (x > 0) {
                        n += speck[i - 1]
                    }
                    if (y > 0) {
                        n += speck[i - w]
                    }
                    n /= 3f
                    if (n > 0.83f) {
                        a *= 0.25f
                    } else if (n > 0.76f) {
                        a *= 0.7f
                    }
                }
                px[i] = (Math.round(a * 255f) shl 24) or 0xFFFFFF
            }
        }
        return arrayOf(KitTextures.Image.argb(px, w, h, true, false))
    }

    @JvmStatic
    fun splats(): Int = SPLATS.texture()

    private fun paintSplats(): Array<KitTextures.Image> {
        val cell = 128
        val (img, g) = canvas(cell * 4, cell, false)
        g.color = Color.WHITE
        val r = Random(6743L)
        for (d in 0 until 4) {
            val cx = (d * cell).toDouble() + cell.toDouble() / 2.0
            val cy = cell.toDouble() / 2.0
            val p = Path2D.Double()
            val steps = 24
            val base = 18.0 + r.nextDouble() * 8.0
            for (i in 0..steps) {
                val a = i.toDouble() * PI * 2.0 / steps.toDouble()
                val rr = base * (0.8 + 0.4 * r.nextDouble())
                val x = cx + cos(a) * rr
                val y = cy + sin(a) * rr
                if (i == 0) {
                    p.moveTo(x, y)
                } else {
                    p.lineTo(x, y)
                }
            }
            p.closePath()
            g.fill(p)
            for (k in 0 until 9) {
                val a = r.nextDouble() * PI * 2.0
                val dist = base + 6.0 + r.nextDouble() * 34.0
                val s = max(2.0, 9.0 * (1.0 - (dist - base) / 42.0)) * (0.6 + 0.6 * r.nextDouble())
                g.fill(Ellipse2D.Double(cx + cos(a) * dist - s / 2.0, cy + sin(a) * dist - s / 2.0, s, s))
            }
        }
        g.dispose()
        return whiteMask(img)
    }

    @JvmStatic
    fun shapes(): Int = SHAPES.texture()

    private fun paintShapes(): Array<KitTextures.Image> {
        val cell = 256
        val (img, g) = canvas(cell * SHAPE_CELLS, cell, true)
        g.color = Color.WHITE
        val r = Random(6919L)
        for (d in 0 until SHAPE_CELLS) {
            val cx = (d * cell).toDouble() + cell.toDouble() / 2.0
            val cy = cell.toDouble() / 2.0
            if (d < 2) {
                blot(g, r, cx, cy, 52.0 + r.nextDouble() * 10.0, 5 + r.nextInt(3))
                droplets(g, r, cx, cy, 70.0, 118.0, 7, 9.0)
            } else if (d < 4) {
                blot(g, r, cx, cy, 30.0 + r.nextDouble() * 6.0, 0)
                rays(g, r, cx, cy, 30.0, 9 + r.nextInt(4))
            } else {
                droplets(g, r, cx, cy, 6.0, 118.0, 22, 15.0)
            }
        }
        g.dispose()
        return whiteMask(img)
    }

    @JvmStatic
    fun drops(): Int = DROPS.texture()

    private fun paintDrops(): Array<KitTextures.Image> {
        val cell = 128
        val (img, g) = canvas(cell * DROP_CELLS, cell, true)
        g.color = Color.WHITE
        val cy = cell.toDouble() / 2.0
        val round = Path2D.Double()
        for (i in 0..48) {
            val a = i.toDouble() * PI * 2.0 / 48.0
            val radius = 44.0 * (1.0 + 0.04 * sin(a) + 0.02 * sin(a * 3.0 + 1.1))
            val x = cell.toDouble() / 2.0 + cos(a) * radius
            val y = cy + sin(a) * radius
            if (i == 0) {
                round.moveTo(x, y)
            } else {
                round.lineTo(x, y)
            }
        }
        round.closePath()
        g.fill(round)
        val hx = cell.toDouble() + cell.toDouble() * 0.7
        val r = 24.0
        val tail = (cell + 6).toDouble()
        val p = GeneralPath()
        p.moveTo(tail, cy)
        p.curveTo(tail + 34.0, cy - 3.0, hx - r * 1.3, cy - r, hx, cy - r)
        p.curveTo(hx + r * 0.56, cy - r, hx + r, cy - r * 0.56, hx + r, cy)
        p.curveTo(hx + r, cy + r * 0.56, hx + r * 0.56, cy + r, hx, cy + r)
        p.curveTo(hx - r * 1.3, cy + r, tail + 34.0, cy + 3.0, tail, cy)
        p.closePath()
        g.fill(p)
        g.dispose()
        return whiteMask(img)
    }

    private fun blot(g: Graphics2D, r: Random, cx: Double, cy: Double, base: Double, fingers: Int) {
        val p = Path2D.Double()
        val steps = 120
        val fa = DoubleArray(fingers)
        val fl = DoubleArray(fingers)
        for (f in 0 until fingers) {
            fa[f] = r.nextDouble() * PI * 2.0
            fl[f] = 0.25 + r.nextDouble() * 0.45
        }
        val p1 = r.nextDouble() * 6.28
        val p2 = r.nextDouble() * 6.28
        val p3 = r.nextDouble() * 6.28
        for (i in 0..steps) {
            val a = i.toDouble() * PI * 2.0 / steps.toDouble()
            var rr = base * (1.0 + 0.1 * sin(a * 3.0 + p1) + 0.07 * sin(a * 5.0 + p2) + 0.04 * sin(a * 11.0 + p3))
            for (f in 0 until fingers) {
                val d = abs(atan2(sin(a - fa[f]), cos(a - fa[f])))
                rr += base * fl[f] * exp(-(d / 0.11) * (d / 0.11))
            }
            val x = cx + cos(a) * rr
            val y = cy + sin(a) * rr
            if (i == 0) {
                p.moveTo(x, y)
            } else {
                p.lineTo(x, y)
            }
        }
        p.closePath()
        g.fill(p)
    }

    private fun rays(g: Graphics2D, r: Random, cx: Double, cy: Double, from: Double, count: Int) {
        for (k in 0 until count) {
            val a = (k.toDouble() + 0.5 * r.nextDouble()) * PI * 2.0 / count.toDouble()
            val len = 40.0 + r.nextDouble() * 52.0
            val w = 5.0 + r.nextDouble() * 5.0
            val ca = cos(a)
            val sa = sin(a)
            val bx = cx + ca * (from - 4.0)
            val by = cy + sa * (from - 4.0)
            val tx = cx + ca * (from + len)
            val ty = cy + sa * (from + len)
            val p = GeneralPath()
            p.moveTo(bx - sa * w, by + ca * w)
            p.quadTo(bx + ca * len * 0.5 - sa * w * 0.4, by + sa * len * 0.5 + ca * w * 0.4, tx, ty)
            p.quadTo(bx + ca * len * 0.5 + sa * w * 0.4, by + sa * len * 0.5 - ca * w * 0.4, bx + sa * w, by - ca * w)
            p.closePath()
            g.fill(p)
            if (r.nextDouble() < 0.7) {
                val s = 4.0 + r.nextDouble() * 6.0
                val d = from + len + 6.0 + r.nextDouble() * 10.0
                g.fill(Ellipse2D.Double(cx + ca * d - s / 2.0, cy + sa * d - s / 2.0, s, s))
            }
        }
    }

    private fun droplets(g: Graphics2D, r: Random, cx: Double, cy: Double, inner: Double, outer: Double, count: Int, big: Double) {
        for (k in 0 until count) {
            val a = r.nextDouble() * PI * 2.0
            val dist = inner + r.nextDouble() * (outer - inner)
            val t = (dist - inner) / max(1.0, outer - inner)
            val s = max(2.5, big * (1.0 - 0.7 * t) * (0.55 + 0.6 * r.nextDouble()))
            val x = cx + cos(a) * dist
            val y = cy + sin(a) * dist
            g.fill(Ellipse2D.Double(x - s / 2.0, y - s / 2.0, s, s))
            if (r.nextDouble() < 0.4) {
                val tl = s * (1.2 + r.nextDouble())
                val p = GeneralPath()
                val ca = cos(a)
                val sa = sin(a)
                p.moveTo(x - sa * s * 0.42, y + ca * s * 0.42)
                p.lineTo(x - ca * tl, y - sa * tl)
                p.lineTo(x + sa * s * 0.42, y - ca * s * 0.42)
                p.closePath()
                g.fill(p)
            }
        }
    }

    enum class SealDesign(private val displayName: String, private val description: String) : Displayable {
        SUN("Sun", "A sun over a horizon"),
        WAVES("Waves", "Three rolling waves"),
        PINE("Pine", "A pine of stacked boughs"),
        LATTICE("Lattice", "A diamond lattice");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }
}
