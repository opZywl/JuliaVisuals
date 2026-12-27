/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.Textures

internal object CapybaraArt {
    const val SIDE = 256
    private const val U = SIDE / 100.0
    private var head = 0
    private var phones = 0
    private var failed = false

    fun ready(): Boolean {
        if (head != 0) return true
        if (failed) return false
        try {
            head = Textures.uploadImage(pixels(::face), SIDE, SIDE, true, false)
            phones = Textures.uploadImage(pixels(::headphones), SIDE, SIDE, true, false)
        } catch (e: RuntimeException) {
            failed = true
            Core.LOG.warn("Could not draw the capybara", e)
        }
        return head != 0
    }

    fun head(): Int = head

    fun phones(): Int = phones

    private fun pixels(painter: (Graphics2D) -> Unit): IntArray = paint(painter).getRGB(0, 0, SIDE, SIDE, null, 0, SIDE)

    private fun paint(painter: (Graphics2D) -> Unit): BufferedImage {
        val image = BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.scale(U, U)
        painter(g)
        g.dispose()
        return image
    }

    fun picture(): BufferedImage = paint {
        face(it)
        headphones(it)
    }

    private fun oval(g: Graphics2D, color: Int, x: Double, y: Double, w: Double, h: Double) {
        g.color = Color(color)
        g.fill(Ellipse2D.Double(x, y, w, h))
    }

    private fun box(g: Graphics2D, color: Int, x: Double, y: Double, w: Double, h: Double, r: Double) {
        g.color = Color(color)
        g.fill(RoundRectangle2D.Double(x, y, w, h, r, r))
    }

    private fun face(g: Graphics2D) {
        oval(g, 0x8A4A33, 19.0, 15.0, 19.0, 20.0)
        oval(g, 0x8A4A33, 62.0, 15.0, 19.0, 20.0)
        oval(g, 0xE59A76, 23.5, 20.0, 10.0, 11.0)
        oval(g, 0xE59A76, 66.5, 20.0, 10.0, 11.0)
        val skull = Path2D.Double()
        skull.moveTo(50.0, 19.0)
        skull.curveTo(70.0, 19.0, 80.0, 29.0, 81.0, 47.0)
        skull.curveTo(88.0, 58.0, 87.0, 76.0, 77.0, 85.0)
        skull.curveTo(68.0, 92.0, 32.0, 92.0, 23.0, 85.0)
        skull.curveTo(13.0, 76.0, 12.0, 58.0, 19.0, 47.0)
        skull.curveTo(20.0, 29.0, 30.0, 19.0, 50.0, 19.0)
        skull.closePath()
        g.color = Color(0xD97757)
        g.fill(skull)
        g.clip(skull)
        oval(g, 0xE68F6D, 26.0, 14.0, 48.0, 26.0)
        box(g, 0xB95F43, 24.0, 58.0, 52.0, 42.0, 34.0)
        box(g, 0xC76C4E, 26.0, 58.0, 48.0, 24.0, 26.0)
        g.clip = null
        g.color = Color(0x3A1C12)
        val nose = Path2D.Double()
        nose.moveTo(38.0, 63.0)
        nose.curveTo(43.0, 60.5, 57.0, 60.5, 62.0, 63.0)
        nose.curveTo(62.0, 70.0, 55.0, 73.0, 50.0, 73.0)
        nose.curveTo(45.0, 73.0, 38.0, 70.0, 38.0, 63.0)
        nose.closePath()
        g.fill(nose)
        g.stroke = BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val mouth = Path2D.Double()
        mouth.moveTo(50.0, 73.0)
        mouth.lineTo(50.0, 78.0)
        mouth.moveTo(40.0, 80.0)
        mouth.quadTo(45.5, 84.0, 50.0, 78.5)
        mouth.quadTo(54.5, 84.0, 60.0, 80.0)
        g.draw(mouth)
        g.color = Color(0x17141F)
        g.fill(RoundRectangle2D.Double(17.0, 38.0, 66.0, 6.0, 4.0, 4.0))
        lens(g, 20.0)
        lens(g, 52.0)
    }

    private fun lens(g: Graphics2D, x: Double) {
        val glass = Path2D.Double()
        glass.moveTo(x, 39.0)
        glass.lineTo(x + 28.0, 39.0)
        glass.curveTo(x + 28.5, 51.0, x + 22.0, 57.0, x + 14.0, 57.0)
        glass.curveTo(x + 6.0, 57.0, x - 0.5, 51.0, x, 39.0)
        glass.closePath()
        g.color = Color(0x17141F)
        g.fill(glass)
        g.clip(glass)
        g.color = Color(255, 255, 255, 215)
        g.stroke = BasicStroke(3.4f)
        g.draw(java.awt.geom.Line2D.Double(x + 5.0, 54.0, x + 14.0, 40.0))
        g.color = Color(255, 255, 255, 120)
        g.stroke = BasicStroke(2.0f)
        g.draw(java.awt.geom.Line2D.Double(x + 11.0, 55.0, x + 19.0, 42.0))
        g.clip = null
    }

    private fun headphones(g: Graphics2D) {
        g.color = Color.WHITE
        g.stroke = BasicStroke(7.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Arc2D.Double(12.0, 9.0, 76.0, 84.0, 8.0, 164.0, Arc2D.OPEN))
        g.fill(RoundRectangle2D.Double(3.0, 38.0, 17.0, 30.0, 13.0, 13.0))
        g.fill(RoundRectangle2D.Double(80.0, 38.0, 17.0, 30.0, 13.0, 13.0))
        g.color = Color(196, 192, 208)
        g.fill(RoundRectangle2D.Double(15.5, 42.0, 5.5, 22.0, 5.0, 5.0))
        g.fill(RoundRectangle2D.Double(79.0, 42.0, 5.5, 22.0, 5.0, 5.0))
    }
}
