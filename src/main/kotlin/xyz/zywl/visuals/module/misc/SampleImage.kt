/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc

import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.util.Random
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.DynamicTexture
import org.lwjgl.opengl.GL11

internal object SampleImage {
    const val W = 480
    const val H = 270
    private var texture: DynamicTexture? = null

    @JvmStatic
    fun texture(): Int {
        if (texture == null) {
            texture = DynamicTexture(draw())
            GlStateManager.bindTexture(texture!!.getGlTextureId())
            GL11.glTexParameteri(3553, 10241, 9729)
            GL11.glTexParameteri(3553, 10240, 9729)
        }
        return texture!!.getGlTextureId()
    }

    private fun draw(): BufferedImage {
        val img = BufferedImage(480, 270, 2)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setPaint(GradientPaint(0.0f, 0.0f, Color(3105736), 0.0f, 140.0f, Color(11064575)))
        g.fillRect(0, 0, 480, 150)
        g.setPaint(RadialGradientPaint(372.0f, 52.0f, 60.0f, floatArrayOf(0.0f, 0.35f, 1.0f), arrayOf(Color(255, 236, 160, 255), Color(255, 214, 120, 130), Color(255, 214, 120, 0))))
        g.fill(Ellipse2D.Float(312.0f, -8.0f, 120.0f, 120.0f))
        g.setColor(Color(16773816))
        g.fill(Ellipse2D.Float(354.0f, 34.0f, 36.0f, 36.0f))
        g.setColor(Color(255, 255, 255, 225))
        cloud(g, 70.0f, 46.0f, 1.0f)
        cloud(g, 210.0f, 70.0f, 0.75f)
        hills(g, 118, 16, 0.021, Color(7248816), Color(8366524))
        hills(g, 140, 22, 0.013, Color(4098613), Color(5810502))
        g.setPaint(GradientPaint(0.0f, 150.0f, Color(5216826), 0.0f, 270.0f, Color(3108390)))
        g.fillRect(0, 168, 480, 102)
        g.setPaint(GradientPaint(0.0f, 190.0f, Color(3049176), 0.0f, 250.0f, Color(1789845)))
        g.fill(Ellipse2D.Float(-40.0f, 188.0f, 220.0f, 70.0f))
        g.setColor(Color(255, 255, 255, 70))
        g.setStroke(BasicStroke(2.0f))
        g.drawLine(20, 214, 60, 214)
        g.drawLine(70, 226, 120, 226)
        val path = Path2D.Float()
        path.moveTo(300.0, 270.0)
        path.curveTo(300.0, 230.0, 255.0, 205.0, 262.0, 172.0)
        path.lineTo(276.0, 172.0)
        path.curveTo(282.0, 205.0, 350.0, 230.0, 372.0, 270.0)
        path.closePath()
        g.setColor(Color(10262672))
        g.fill(path)
        g.setColor(Color(9067058))
        g.fillRect(330, 140, 70, 46)
        g.setColor(Color(7029283))
        for (y in 148 until 186 step 8) {
            g.drawLine(330, y, 400, y)
        }
        g.setColor(Color(11740702))
        val roof = Path2D.Float()
        roof.moveTo(322.0, 142.0)
        roof.lineTo(365.0, 112.0)
        roof.lineTo(408.0, 142.0)
        roof.closePath()
        g.fill(roof)
        g.setColor(Color(3810322))
        g.fillRect(358, 160, 14, 26)
        g.setColor(Color(16767352))
        g.fillRect(338, 152, 12, 10)
        g.setColor(Color(5978654))
        g.fillRect(438, 128, 8, 50)
        g.setColor(Color(2914858))
        g.fill(Ellipse2D.Float(414.0f, 92.0f, 56.0f, 52.0f))
        g.setColor(Color(4036152))
        g.fill(Ellipse2D.Float(422.0f, 98.0f, 34.0f, 30.0f))
        val colors = intArrayOf(15020075, 16041008, 9323721, 0xFFFFFF, 16743080)
        val r = Random(7L)
        for (i in 0 until 46) {
            val x = 190 + r.nextInt(280)
            val y = 196 + r.nextInt(70)
            if (x > 286 && x < 352 && y > 200) continue
            g.setColor(Color(colors[i % colors.size]))
            g.fill(Ellipse2D.Float(x.toFloat(), y.toFloat(), 5.0f, 5.0f))
        }
        g.dispose()
        return img
    }

    private fun cloud(g: Graphics2D, x: Float, y: Float, s: Float) {
        g.fill(Ellipse2D.Float(x, y, 46.0f * s, 22.0f * s))
        g.fill(Ellipse2D.Float(x + 22.0f * s, y - 10.0f * s, 40.0f * s, 28.0f * s))
        g.fill(Ellipse2D.Float(x + 48.0f * s, y, 40.0f * s, 20.0f * s))
    }

    private fun hills(g: Graphics2D, base: Int, height: Int, freq: Double, dark: Color, light: Color) {
        val p = Path2D.Float()
        p.moveTo(0.0, 270.0)
        for (x in 0..480 step 4) {
            val y = base.toDouble() - height.toDouble() * (0.6 * Math.sin(x.toDouble() * freq) + 0.4 * Math.sin(x.toDouble() * freq * 2.7 + 1.3))
            p.lineTo(x.toDouble(), y)
        }
        p.lineTo(480.0, 270.0)
        p.closePath()
        g.setPaint(GradientPaint(0.0f, (base - height).toFloat(), light, 0.0f, (base + height).toFloat(), dark))
        g.fill(p)
    }
}
