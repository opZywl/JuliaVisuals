/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.LinearGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import xyz.zywl.visuals.media.Cover
import xyz.zywl.visuals.media.Song

internal object ExampleSong {
    private const val LENGTH_MS = 225_000L
    private const val START_MS = 83_000L
    private const val SIDE = 256
    private var startedAt = 0L
    private var song: Song? = null
    private var cover: Cover? = null

    fun song(now: Long): Song {
        val known = song
        if (known != null && now - startedAt in 0L until LENGTH_MS - START_MS) return known
        startedAt = now
        return Song("Spotify.exe", "Night Drive", "Julia", "Peach Sky", true, LENGTH_MS, START_MS, now, 1.0, true, true, true).also { song = it }
    }

    fun cover(): Cover = cover ?: Cover.of(paint()).also { cover = it }

    fun paint(): BufferedImage {
        val image = BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.scale(SIDE / 100.0, SIDE / 100.0)
        g.paint = LinearGradientPaint(
            0.0f, 0.0f, 0.0f, 64.0f, floatArrayOf(0.0f, 0.45f, 0.78f, 1.0f),
            arrayOf(Color(0x2A1B52), Color(0x8C3E9E), Color(0xF56C97), Color(0xFFC08A))
        )
        g.fill(Rectangle2D.Double(0.0, 0.0, 100.0, 64.0))
        g.color = Color(255, 255, 255, 210)
        for (star in STARS) g.fill(Ellipse2D.Double(star[0], star[1], star[2], star[2]))
        g.paint = RadialGradientPaint(50.0f, 50.0f, 40.0f, floatArrayOf(0.0f, 1.0f), arrayOf(Color(255, 214, 160, 150), Color(255, 150, 160, 0)))
        g.fill(Ellipse2D.Double(10.0, 10.0, 80.0, 80.0))
        val sky = g.clip
        g.clip(Rectangle2D.Double(0.0, 0.0, 100.0, 63.0))
        g.paint = GradientPaint(0.0f, 26.0f, Color(0xFFF0C2), 0.0f, 66.0f, Color(0xFF7FA0))
        g.fill(Ellipse2D.Double(28.0, 25.0, 44.0, 44.0))
        g.clip = sky
        hills(g, 0x6A2F86, 56.0, 9.0, 0.7)
        hills(g, 0x40205F, 61.0, 6.0, 2.4)
        g.paint = GradientPaint(0.0f, 64.0f, Color(0x2A1547), 0.0f, 100.0f, Color(0x140A26))
        g.fill(Rectangle2D.Double(0.0, 64.0, 100.0, 36.0))
        val road = Path2D.Double()
        road.moveTo(48.4, 64.0)
        road.lineTo(51.6, 64.0)
        road.lineTo(84.0, 100.0)
        road.lineTo(16.0, 100.0)
        road.closePath()
        g.paint = GradientPaint(0.0f, 64.0f, Color(0x6E3B7E), 0.0f, 100.0f, Color(0x2B1C40))
        g.fill(road)
        g.color = Color(0xFF8FB4)
        g.stroke = BasicStroke(0.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Double(48.4, 64.0, 16.0, 100.0))
        g.draw(Line2D.Double(51.6, 64.0, 84.0, 100.0))
        g.color = Color(0xFFE3B8)
        for (dash in DASHES) {
            val path = Path2D.Double()
            path.moveTo(50.0 - dash[2], dash[0])
            path.lineTo(50.0 + dash[2], dash[0])
            path.lineTo(50.0 + dash[3], dash[1])
            path.lineTo(50.0 - dash[3], dash[1])
            path.closePath()
            g.fill(path)
        }
        g.dispose()
        return image
    }

    private fun hills(g: java.awt.Graphics2D, color: Int, base: Double, height: Double, phase: Double) {
        val hill = Path2D.Double()
        hill.moveTo(0.0, 66.0)
        var x = 0.0
        while (x <= 100.0) {
            hill.lineTo(x, base - height * (0.5 + 0.5 * Math.sin(x * 0.085 + phase)) * (0.7 + 0.3 * Math.sin(x * 0.21 + phase * 2.0)) + 3.0)
            x += 2.0
        }
        hill.lineTo(100.0, 66.0)
        hill.closePath()
        g.color = Color(color)
        g.fill(hill)
    }

    private val STARS = arrayOf(
        doubleArrayOf(12.0, 10.0, 1.4), doubleArrayOf(27.0, 18.0, 0.9), doubleArrayOf(41.0, 7.0, 1.1), doubleArrayOf(58.0, 14.0, 0.8),
        doubleArrayOf(71.0, 6.0, 1.3), doubleArrayOf(86.0, 17.0, 1.0), doubleArrayOf(93.0, 7.0, 0.8), doubleArrayOf(8.0, 27.0, 0.8), doubleArrayOf(80.0, 28.0, 0.8)
    )
    private val DASHES = arrayOf(
        doubleArrayOf(67.0, 69.5, 0.3, 0.45), doubleArrayOf(73.0, 78.5, 0.6, 0.95), doubleArrayOf(84.5, 94.0, 1.2, 1.9)
    )
}
