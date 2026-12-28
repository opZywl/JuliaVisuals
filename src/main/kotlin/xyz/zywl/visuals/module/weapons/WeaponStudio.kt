/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.render.GlTarget

internal class WeaponStudio(private val renderer: WeaponRenderer) {
    private var work: GlTarget? = null
    @JvmField val light = WeaponLight()
    private val proj = Mat4()
    private val c = FloatArray(4)

    fun begin(w: Int, h: Int): Boolean {
        val previous = work
        if (previous != null && (previous.width < w || previous.height < h)) {
            GlTarget.delete(previous)
            work = null
        }
        if (work == null) {
            work = GlTarget.create(Math.max(w, 256), Math.max(h, 256), GL11.GL_RGBA8, GL11.GL_RGBA, true, true)
        }
        val target = work ?: return false
        target.bind()
        GlStateManager.viewport(0, 0, w, h)
        GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
        GlStateManager.depthMask(true)
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
        return true
    }

    fun draw(a: WeaponAssets, look: WeaponRenderer.Look, lod: Int, model: Mat4, fov: Float, w: Int, h: Int, time: Float) {
        proj.perspective(fov, w.toFloat() / Math.max(1, h).toFloat(), 0.05f, 50.0f)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(proj.buffer())
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(model.buffer())
        GlStateManager.enableDepth()
        GlStateManager.depthFunc(GL11.GL_LEQUAL)
        GlStateManager.depthMask(true)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.disableLighting()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        if (WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null) {
            renderer.setTime(time)
            renderer.draw(a, lod, look, WeaponRenderer.Mode.SIMPLE, model.mirrored())
        } else if (renderer.beginShaded(light, false, time)) {
            renderer.draw(a, lod, look, WeaponRenderer.Mode.SHADED, model.mirrored())
            renderer.endShaded()
        }
        if (a.def.glow != null && renderer.module?.softGlow(look) != false) {
            GL20.glUseProgram(0)
            val s = look.settings
            WeaponFx.drawGlowHere(a.def, s?.accent?.getColor(0.5f) ?: a.def.accentColor, s?.glow?.getFloat() ?: 1.0f)
        }
        if (a.def.arcs != null && time > 0.0f) {
            GL20.glUseProgram(0)
            val s = look.settings
            WeaponFx.drawArcsHere(
                a.arcs(look.pixel),
                s?.accent?.getColor(0.5f) ?: a.def.accentColor,
                s?.glow?.getFloat() ?: 1.0f,
                2,
                (time.toDouble() * 1000.0).toLong(),
            )
        }
    }

    fun finish(dest: GlTarget?, x: Int, y: Int, w: Int, h: Int, workW: Int, workH: Int) {
        finish(dest, x, y, w, h, workW, workH, 0.0f)
    }

    fun finish(dest: GlTarget?, x: Int, y: Int, w: Int, h: Int, workW: Int, workH: Int, outline: Float) {
        val p = renderer.shaders().composite()
        if (p == null || dest == null) return

        dest.bind()
        GlStateManager.viewport(x, y, w, h)
        p.use()
        val target = work!!
        p.set2f("uTexel", 1.0f / target.width.toFloat(), 1.0f / target.height.toFloat())
        p.set1f("uTaps", 1.0f)
        p.set1f("uBloom", 0.0f)
        p.set1f("uOutline", outline)
        p.set1f("uMosaic", 0.0f)
        GlStateManager.bindTexture(target.texture)
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.disableBlend()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        val u1 = workW.toFloat() / target.width.toFloat()
        val v1 = workH.toFloat() / target.height.toFloat()
        val t = Tessellator.getInstance()
        val wr = t.worldRenderer
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        wr.pos(-1.0, -1.0, 0.0).tex(0.0, 0.0).endVertex()
        wr.pos(1.0, -1.0, 0.0).tex(u1.toDouble(), 0.0).endVertex()
        wr.pos(1.0, 1.0, 0.0).tex(u1.toDouble(), v1.toDouble()).endVertex()
        wr.pos(-1.0, 1.0, 0.0).tex(0.0, v1.toDouble()).endVertex()
        t.draw()
    }

    fun fit(def: WeaponDef, mesh: WeaponMesh?, turn: Mat4, fov: Float, fill: Float, out: Mat4): Mat4 {
        val b = if (mesh != null) {
            floatArrayOf(mesh.min[0], mesh.min[1], mesh.min[2], mesh.max[0], mesh.max[1], mesh.max[2])
        } else {
            def.bounds
        }
        return fit(b, turn, fov, 1.0f, fill, out)
    }

    fun fit(b: FloatArray, turn: Mat4, fov: Float, aspect: Float, fill: Float, out: Mat4): Mat4 {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE
        for (k in 0 until 8) {
            val x = if ((k and 1) == 0) b[0] else b[3]
            val y = if ((k and 2) == 0) b[1] else b[4]
            val z = if ((k and 4) == 0) b[2] else b[5]
            turn.transform(x, y, z, c)
            minX = Math.min(minX, c[0])
            maxX = Math.max(maxX, c[0])
            minY = Math.min(minY, c[1])
            maxY = Math.max(maxY, c[1])
            minZ = Math.min(minZ, c[2])
            maxZ = Math.max(maxZ, c[2])
        }
        val half = Math.max((maxX - minX) / Math.max(0.1f, aspect), maxY - minY) / 2.0f / fill
        val dist = half / Math.tan(Math.toRadians(fov.toDouble()) / 2.0).toFloat() + (maxZ - minZ) / 2.0f
        out.identity()
        out.translate(-(minX + maxX) / 2.0f, -(minY + maxY) / 2.0f, -dist - (minZ + maxZ) / 2.0f)
        out.mul(turn)
        return out
    }

    fun release() {
        GlTarget.delete(work)
        work = null
    }
}
