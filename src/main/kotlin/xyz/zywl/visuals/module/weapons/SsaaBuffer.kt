/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.render.GlTarget

internal class SsaaBuffer {
    private var target: GlTarget? = null
    private var maxSize = -1
    private var smallSince = 0L

    @JvmField var factor = 0
    @JvmField var rx = 0
    @JvmField var ry = 0
    @JvmField var rw = 0
    @JvmField var rh = 0
    @JvmField var bw = 0
    @JvmField var bh = 0

    fun begin(x: Int, y: Int, w: Int, h: Int, wantFactor: Int): Boolean {
        if (maxSize < 0) maxSize = Math.max(1024, GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE))
        var f = wantFactor
        while (f > 1 && exceedsTarget(w, h, f)) f /= 2
        if (f < 2) return false
        val needW = w * f
        val needH = h * f
        val buffer = targetFor(needW, needH) ?: return false
        factor = f
        rx = x
        ry = y
        rw = w
        rh = h
        bw = needW
        bh = needH
        buffer.bind()
        GlStateManager.viewport(0, 0, bw, bh)
        GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
        GlStateManager.depthMask(true)
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
        return true
    }

    private fun exceedsTarget(w: Int, h: Int, f: Int): Boolean =
        w.toLong() * f * h * f > MAX_PIXELS || w * f > maxSize || h * f > maxSize

    private fun targetFor(needW: Int, needH: Int): GlTarget? {
        val now = System.nanoTime()
        val current = target
        if (current != null && (current.width < needW || current.height < needH)) delete()
        val usable = target
        if (usable != null && needW < usable.width / 2 && needH < usable.height / 2) {
            if (smallSince == 0L) smallSince = now
            else if (now - smallSince > SHRINK_NANOS) delete()
        } else {
            smallSince = 0L
        }
        if (target == null) {
            val tw = Math.min(maxSize, Math.ceil(needW * 1.2).toInt() + 8)
            val th = Math.min(maxSize, Math.ceil(needH * 1.2).toInt() + 8)
            target = GlTarget.create(tw, th, GL11.GL_RGBA8, GL11.GL_RGBA, true, true) ?: return null
            smallSince = 0L
        }
        return target
    }

    fun composite(p: WeaponShader.Program, screenW: Int, screenH: Int, bloomTexture: Int, bloom: Float) {
        composite(p, screenW, screenH, bloomTexture, bloom, 0.0f)
    }

    fun composite(p: WeaponShader.Program, screenW: Int, screenH: Int, bloomTexture: Int, bloom: Float, block: Float) {
        p.use()
        val buffer = target!!
        p.set2f("uTexel", 1.0f / buffer.width, 1.0f / buffer.height)
        p.set1f("uTaps", if (factor >= 4) 2.0f else 1.0f)
        p.set1f("uMosaic", if (block > 1.0f) block * factor else 0.0f)
        p.set2f("uUsed", bw.toFloat() / buffer.width, bh.toFloat() / buffer.height)
        p.set1f("uBloom", if (bloomTexture >= 0) bloom else 0.0f)
        p.set1f("uOutline", 0.0f)
        p.set4f("uBloomRect", 0.0f, 0.0f, 1.0f, 1.0f)
        if (bloomTexture >= 0) {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.bindTexture(bloomTexture)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        }
        GlStateManager.bindTexture(buffer.texture)
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        val x0 = rx.toFloat() / screenW * 2.0f - 1.0f
        val x1 = (rx + rw).toFloat() / screenW * 2.0f - 1.0f
        val y0 = ry.toFloat() / screenH * 2.0f - 1.0f
        val y1 = (ry + rh).toFloat() / screenH * 2.0f - 1.0f
        val u1 = bw.toFloat() / buffer.width
        val v1 = bh.toFloat() / buffer.height
        val tessellator = Tessellator.getInstance()
        val renderer = tessellator.worldRenderer
        renderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        renderer.pos(x0.toDouble(), y0.toDouble(), 0.0).tex(0.0, 0.0).endVertex()
        renderer.pos(x1.toDouble(), y0.toDouble(), 0.0).tex(u1.toDouble(), 0.0).endVertex()
        renderer.pos(x1.toDouble(), y1.toDouble(), 0.0).tex(u1.toDouble(), v1.toDouble()).endVertex()
        renderer.pos(x0.toDouble(), y1.toDouble(), 0.0).tex(0.0, v1.toDouble()).endVertex()
        tessellator.draw()
    }

    fun texture(): Int = target?.texture ?: -1

    fun delete() {
        GlTarget.delete(target)
        target = null
    }

    companion object {
        private const val MAX_PIXELS = 16_000_000L
        private const val SHRINK_NANOS = 5_000_000_000L
    }
}
