/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.player.EnumPlayerModelParts
import net.minecraft.util.BlockPos
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget

internal class FirstPersonRenderer(private val renderer: WeaponRenderer) {
    private val arms = ArmRenderer()
    private val ssaa = SsaaBuffer()
    @JvmField val light = WeaponLight()
    @JvmField val fx = WeaponFx()
    private val save = GlSave()
    private val projection = Mat4()
    private val projRight = Mat4()
    private val projLeft = Mat4()
    private val drawProj = Mat4()
    private val items = Array(12) { Item() }
    private var count = 0
    private val corner = FloatArray(4)
    private var lastNanos = 0L
    private var failed = false
    private var failure: String? = null
    @JvmField var mosaic = 0.0f
    @JvmField var pixelDrawn = false
    private var pixelFx: GlTarget? = null
    private var pixelPx = 8
    private var fxW = 0
    private var fxH = 0
    private var pixelFxSmallSince = 0L
    private val camera = Mat4()

    fun clear() {
        count = 0
        mosaic = 0.0f
        pixelDrawn = false
        fx.drawSide = 0
    }

    fun studioStyle(pixel: Boolean) {
        for (i in 0 until count) {
            val it = items[i]
            if (it.arm) continue
            it.look.pixel = pixel || it.assets?.pixelImport() == true
        }
        fx.drawSide = if (pixel) 2 else 1
    }

    fun addWeapon(a: WeaponAssets, leftAnchored: Boolean, mirrored: Boolean): Item? {
        val it = next() ?: return null
        it.arm = false
        it.ghost = false
        it.assets = a
        it.left = leftAnchored
        it.mirrored = mirrored
        val b = a.def.bounds
        val m = a.mesh(0)
        if (m != null) {
            System.arraycopy(m.min, 0, it.bounds, 0, 3)
            System.arraycopy(m.max, 0, it.bounds, 3, 3)
        } else {
            System.arraycopy(b, 0, it.bounds, 0, 6)
        }
        return it
    }

    fun addArm(slim: Boolean, right: Boolean, sleeve: Boolean, leftAnchored: Boolean, mirrored: Boolean): Item? {
        val it = next() ?: return null
        it.arm = true
        it.ghost = false
        it.assets = null
        it.slim = slim
        it.rightArm = right
        it.sleeve = sleeve
        it.left = leftAnchored
        it.mirrored = mirrored
        val x0 = if (right) (if (slim) -2.0f else -3.0f) else -1.0f
        val x1 = if (right) 1.0f else (if (slim) 2.0f else 3.0f)
        it.bounds[0] = x0 - 0.3f
        it.bounds[1] = -30.3f
        it.bounds[2] = -2.3f
        it.bounds[3] = x1 + 0.3f
        it.bounds[4] = 10.3f
        it.bounds[5] = 2.3f
        return it
    }

    private fun next(): Item? = if (count < items.size) items[count++] else null

    fun failure(): String? = failure

    fun draw(mc: Minecraft, pt: Float, fov: Float, aa: WeaponOptions.AntiAliasing, mask: Boolean, time: Float, now: Long) {
        val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
        if (!mask) lastNanos = now
        renderer.setTime(time)
        WeaponAssets.pump()
        val w = mc.displayWidth
        val h = mc.displayHeight
        setProjection(fov, w, h)
        if (!mask) {
            light.updateFirstPerson(mc, pt, dt)
            fx.update(dt)
        }
        val simple = failed || WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null
        GlStateManager.matrixMode(5889)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(5888)
        GlStateManager.pushMatrix()
        save.save()
        try {
            if (mask) drawMask() else if (simple) drawSimple(mc) else drawShaded(mc, w, h, aa, time)
        } catch (e: LinkageError) {
            switchToSimple(e)
        } catch (e: RuntimeException) {
            switchToSimple(e)
        } finally {
            save.restore()
            GlStateManager.matrixMode(5889)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(5888)
            GlStateManager.popMatrix()
        }
    }

    private fun switchToSimple(e: Throwable) {
        if (failed) return
        failed = true
        failure = "The weapons' shader failed on this graphics driver ($e); they are drawn the simple way."
        Core.LOG.error("The first-person weapon renderer failed; switching to the simple path", e)
    }

    private fun setProjection(fov: Float, w: Int, h: Int) {
        val aspect = w.toFloat() / Math.max(1, h).toFloat()
        projection.perspective(fov, aspect, NEAR, FAR)
        val shift = 1.0f - REFERENCE_ASPECT / aspect
        projRight.set(projection).screenAdjust(shift, 0.0f, 1.0f, 1.0f)
        projLeft.set(projection).screenAdjust(-shift, 0.0f, 1.0f, 1.0f)
    }

    private fun load(it: Item, rect: Mat4?, camera: Mat4) {
        drawProj.set(if (it.left) projLeft else projRight)
        if (rect != null) drawProj.premul(rect)
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(drawProj.buffer())
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(camera.buffer())
        GlStateManager.multMatrix(it.matrix.buffer())
    }

    private fun captureCamera() {
        MATRIX.clear()
        GL11.glGetFloat(2982, MATRIX)
        MATRIX.get(camera.m)
    }

    private fun drawShaded(mc: Minecraft, w: Int, h: Int, aa: WeaponOptions.AntiAliasing, time: Float) {
        captureCamera()
        val r = screenRect(w, h, 3)
        var buffered = false
        var rect: Mat4? = null
        val useBuffer = aa != WeaponOptions.AntiAliasing.OFF || mosaic > 0.0f
        val factor = if (aa == WeaponOptions.AntiAliasing.OFF) 2 else aa.factor()
        val pixelEffects = pixelDrawn && fx.hasAnything() && renderer.module?.pixelEffects?.get() == true && renderer.shaders().pixelFx() != null
        if (r != null && useBuffer && ssaa.begin(r[0], r[1], r[2], r[3], factor)) {
            buffered = true
            val x0 = r[0].toFloat() / w.toFloat() * 2.0f - 1.0f
            val x1 = (r[0] + r[2]).toFloat() / w.toFloat() * 2.0f - 1.0f
            val y0 = r[1].toFloat() / h.toFloat() * 2.0f - 1.0f
            val y1 = (r[1] + r[3]).toFloat() / h.toFloat() * 2.0f - 1.0f
            rect = RECT.identity().screenAdjust(-(x0 + x1) / 2.0f, -(y0 + y1) / 2.0f, 2.0f / (x1 - x0), 2.0f / (y1 - y0))
        } else if (r == null) {
            return
        }
        if (!buffered) drawShimmer()
        GlStateManager.enableDepth()
        GlStateManager.depthFunc(515)
        GlStateManager.depthMask(true)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.disableLighting()
        GlStateManager.shadeModel(7425)
        if (buffered) {
            GlStateManager.disableBlend()
        } else {
            GlStateManager.clear(256)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        }
        if (!renderer.beginShaded(light, false, time)) throw IllegalStateException("no weapon shader")
        renderer.setBaseBlend(!buffered)
        renderer.setClearStrings(true)
        val p = renderer.program()
        val player = mc.thePlayer
        for (i in 0 until count) {
            val it = items[i]
            load(it, rect, camera)
            if (it.arm) {
                p!!.set1f("uMat", 30.0f)
                p.set1f("uAlpha", 1.0f)
                mc.textureManager.bindTexture(player.locationSkin)
                if (it.mirrored) GL11.glFrontFace(2304)
                arms.draw(it.slim, it.rightArm, it.sleeve)
                if (it.mirrored) GL11.glFrontFace(2305)
            } else if (it.ghost) {
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
                GlStateManager.depthMask(false)
                renderer.draw(it.assets!!, 1, it.look, WeaponRenderer.Mode.SHADED, it.mirrored)
                GlStateManager.depthMask(true)
                if (buffered) GlStateManager.disableBlend()
            } else {
                renderer.draw(it.assets!!, 0, it.look, WeaponRenderer.Mode.SHADED, it.mirrored)
            }
        }
        renderer.setClearStrings(false)
        renderer.endShaded()
        if (!pixelEffects) drawFx(rect)
        if (buffered) {
            save.bindTarget()
            drawShimmer()
            val c = renderer.shaders().composite()
            if (c != null) {
                GlStateManager.matrixMode(5889)
                GlStateManager.loadIdentity()
                GlStateManager.matrixMode(5888)
                GlStateManager.loadIdentity()
                val vp = save.viewport()
                val block = if (mosaic > 0.0f) 1.0f + mosaic * Math.max(pixelPx.toFloat() * 1.6f, h.toFloat() / 40.0f) else 0.0f
                ssaa.composite(c, vp[2], vp[3], -1, 0.0f, block)
            }
        }
        if (pixelEffects) drawPixelFx(w, h)
    }

    private fun drawPixelFx(w: Int, h: Int) {
        val k = weaponPixelOnScreen(w, h)
        pixelPx = k
        val r = screenRect(w, h, 3) ?: return
        val lw = Math.max(1, (r[2] + k - 1) / k)
        val lh = Math.max(1, (r[3] + k - 1) / k)
        val now = System.nanoTime()
        var target = pixelFx
        if (target != null && (target.width < lw || target.height < lh)) {
            GlTarget.delete(target)
            target = null
            pixelFx = null
        }
        if (target != null && lw * 2 < target.width && lh * 2 < target.height) {
            if (pixelFxSmallSince == 0L) {
                pixelFxSmallSince = now
            } else if (now - pixelFxSmallSince > 5000000000L) {
                GlTarget.delete(target)
                target = null
                pixelFx = null
            }
        } else {
            pixelFxSmallSince = 0L
        }
        if (target == null) {
            target = GlTarget.create(lw + 8, lh + 8, 32856, 6408, false, true)
            pixelFx = target
            pixelFxSmallSince = 0L
            if (target == null) return
        }
        fxW = lw
        fxH = lh
        val rw = lw * k
        val rh = lh * k
        val x0 = r[0].toFloat() / w.toFloat() * 2.0f - 1.0f
        val x1 = (r[0] + rw).toFloat() / w.toFloat() * 2.0f - 1.0f
        val y0 = r[1].toFloat() / h.toFloat() * 2.0f - 1.0f
        val y1 = (r[1] + rh).toFloat() / h.toFloat() * 2.0f - 1.0f
        val rect = RECT.identity().screenAdjust(-(x0 + x1) / 2.0f, -(y0 + y1) / 2.0f, 2.0f / (x1 - x0), 2.0f / (y1 - y0))
        target.bind()
        GlStateManager.viewport(0, 0, lw, lh)
        GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
        GlStateManager.depthMask(true)
        GlStateManager.clear(16640)
        GL20.glUseProgram(0)
        GlStateManager.enableDepth()
        GlStateManager.depthFunc(515)
        GlStateManager.colorMask(false, false, false, false)
        for (i in 0 until count) {
            val it = items[i]
            if (it.ghost) continue
            load(it, rect, camera)
            if (it.arm) {
                arms.draw(it.slim, it.rightArm, false)
            } else {
                renderer.draw(it.assets!!, 0, it.look, WeaponRenderer.Mode.MASK, it.mirrored)
            }
        }
        GlStateManager.colorMask(true, true, true, true)
        drawFx(rect)
        save.bindTarget()
        val vp = save.viewport()
        GlStateManager.viewport(vp[0], vp[1], vp[2], vp[3])
        val c = renderer.shaders().pixelFx() ?: return
        c.use()
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.enableTexture2D()
        GlStateManager.bindTexture(target.texture)
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        val u1 = (lw.toFloat() / target.width.toFloat()).toDouble()
        val v1 = (lh.toFloat() / target.height.toFloat()).toDouble()
        val t = Tessellator.getInstance()
        val wr = t.worldRenderer
        wr.begin(7, DefaultVertexFormats.POSITION_TEX)
        wr.pos(x0.toDouble(), y0.toDouble(), 0.0).tex(0.0, 0.0).endVertex()
        wr.pos(x1.toDouble(), y0.toDouble(), 0.0).tex(u1, 0.0).endVertex()
        wr.pos(x1.toDouble(), y1.toDouble(), 0.0).tex(u1, v1).endVertex()
        wr.pos(x0.toDouble(), y1.toDouble(), 0.0).tex(0.0, v1).endVertex()
        t.draw()
        GL20.glUseProgram(0)
        GlStateManager.depthMask(true)
        GlStateManager.enableDepth()
    }

    private fun weaponPixelOnScreen(w: Int, h: Int): Int {
        for (i in 0 until count) {
            val it = items[i]
            if (it.arm || it.ghost) continue
            val full = TMP.set(if (it.left) projLeft else projRight).mul(camera).mul(it.matrix)
            full.transform(0.0f, 0.0f, 0.0f, corner)
            if (corner[3] < 0.01f) continue
            val ax = corner[0] / corner[3] * 0.5f * w.toFloat()
            val ay = corner[1] / corner[3] * 0.5f * h.toFloat()
            full.transform(0.0f, 0.03125f, 0.0f, corner)
            if (corner[3] < 0.01f) continue
            val bx = corner[0] / corner[3] * 0.5f * w.toFloat()
            val by = corner[1] / corner[3] * 0.5f * h.toFloat()
            val d = Math.sqrt(((bx - ax) * (bx - ax) + (by - ay) * (by - ay)).toDouble()).toFloat()
            return Math.max(2, Math.min(64, Math.round(d)))
        }
        return pixelPx
    }

    private fun drawFx(rect: Mat4?) {
        if (!fx.hasAnything()) return
        GL20.glUseProgram(0)
        drawProj.set(projRight)
        if (rect != null) drawProj.premul(rect)
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(drawProj.buffer())
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(camera.buffer())
        fx.draw(light.light)
    }

    private fun drawShimmer() {
        if (!fx.hasShimmer()) return
        GL20.glUseProgram(0)
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(projRight.buffer())
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(camera.buffer())
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.disableCull()
        GlStateManager.disableAlpha()
        GlStateManager.disableFog()
        GlStateManager.disableLighting()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        fx.drawShimmer()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
    }

    private fun screenRect(w: Int, h: Int, pad: Int): IntArray? {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        if (fx.hasAnything()) {
            val box = floatArrayOf(minX, minY, maxX, maxY)
            fx.bounds(TMP.set(projRight).mul(camera), box)
            minX = box[0]
            minY = box[1]
            maxX = box[2]
            maxY = box[3]
        }
        val full = TMP
        for (i in 0 until count) {
            val it = items[i]
            full.set(if (it.left) projLeft else projRight).mul(camera).mul(it.matrix)
            val b = it.bounds
            for (k in 0 until 8) {
                val x = if ((k and 1) == 0) b[0] else b[3]
                val y = if ((k and 2) == 0) b[1] else b[4]
                val z = if ((k and 4) == 0) b[2] else b[5]
                full.transform(x, y, z, corner)
                val cw = corner[3]
                if (cw < 0.01f) {
                    minX = -1.0f
                    minY = -1.0f
                    maxX = 1.0f
                    maxY = 1.0f
                    continue
                }
                val nx = corner[0] / cw
                val ny = corner[1] / cw
                minX = Math.min(minX, nx)
                minY = Math.min(minY, ny)
                maxX = Math.max(maxX, nx)
                maxY = Math.max(maxY, ny)
            }
        }
        if (minX > maxX) return null
        var x0 = Math.floor(((minX * 0.5f + 0.5f) * w.toFloat()).toDouble()).toInt() - pad
        var x1 = Math.ceil(((maxX * 0.5f + 0.5f) * w.toFloat()).toDouble()).toInt() + pad
        var y0 = Math.floor(((minY * 0.5f + 0.5f) * h.toFloat()).toDouble()).toInt() - pad
        var y1 = Math.ceil(((maxY * 0.5f + 0.5f) * h.toFloat()).toDouble()).toInt() + pad
        x0 = Math.max(0, x0)
        y0 = Math.max(0, y0)
        x1 = Math.min(w, x1)
        y1 = Math.min(h, y1)
        if (x1 - x0 < 2 || y1 - y0 < 2) return null
        return intArrayOf(x0, y0, x1 - x0, y1 - y0)
    }

    private fun drawMask() {
        captureCamera()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.depthFunc(515)
        GlStateManager.disableCull()
        for (pass in 0 until 2) {
            for (i in 0 until count) {
                val it = items[i]
                if (it.arm != (pass == 0) || it.ghost) continue
                load(it, null, camera)
                if (it.arm) {
                    GlStateManager.colorMask(false, false, false, false)
                    arms.draw(it.slim, it.rightArm, false)
                    GlStateManager.colorMask(true, true, true, true)
                } else {
                    renderer.draw(it.assets!!, 0, it.look, WeaponRenderer.Mode.MASK, it.mirrored)
                }
            }
        }
    }

    private fun drawSimple(mc: Minecraft) {
        captureCamera()
        GlStateManager.clear(256)
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.disableCull()
        GlStateManager.enableRescaleNormal()
        val player = mc.thePlayer
        val combined = mc.theWorld.getCombinedLight(BlockPos(player.posX, player.posY + player.eyeHeight.toDouble(), player.posZ), 0)
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (combined and 0xFFFF).toFloat(), (combined shr 16).toFloat())
        for (i in 0 until count) {
            val it = items[i]
            if (it.ghost) continue
            load(it, null, camera)
            if (it.arm) {
                mc.textureManager.bindTexture(player.locationSkin)
                RenderHelper.enableStandardItemLighting()
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                arms.draw(it.slim, it.rightArm, it.sleeve)
                RenderHelper.disableStandardItemLighting()
            } else {
                renderer.draw(it.assets!!, 1, it.look, WeaponRenderer.Mode.SIMPLE, it.mirrored)
            }
        }
        drawFx(null)
    }

    fun drawStudio(mc: Minecraft, skin: ResourceLocation?, fov: Float, w: Int, h: Int, time: Float) {
        renderer.setTime(time)
        setProjection(fov, w, h)
        camera.identity()
        light.studio(0.0f, 180.0f)
        val simple = failed || WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null
        GlStateManager.enableDepth()
        GlStateManager.depthFunc(515)
        GlStateManager.depthMask(true)
        GlStateManager.disableCull()
        GlStateManager.disableLighting()
        GlStateManager.shadeModel(7425)
        if (simple) {
            GlStateManager.disableBlend()
            GlStateManager.enableAlpha()
            GlStateManager.enableRescaleNormal()
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f)
            for (i in 0 until count) {
                val it = items[i]
                if (it.ghost) continue
                load(it, null, camera)
                if (it.arm) {
                    mc.textureManager.bindTexture(skin)
                    RenderHelper.enableStandardItemLighting()
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                    arms.draw(it.slim, it.rightArm, it.sleeve)
                    RenderHelper.disableStandardItemLighting()
                } else {
                    renderer.draw(it.assets!!, 1, it.look, WeaponRenderer.Mode.SIMPLE, it.mirrored)
                }
            }
            drawFx(null)
            return
        }
        GlStateManager.disableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        if (!renderer.beginShaded(light, false, time)) return
        val p = renderer.program()
        for (i in 0 until count) {
            val it = items[i]
            load(it, null, camera)
            if (it.arm) {
                p!!.set1f("uMat", 30.0f)
                p.set1f("uAlpha", 1.0f)
                mc.textureManager.bindTexture(skin)
                arms.draw(it.slim, it.rightArm, it.sleeve)
            } else if (it.ghost) {
                GlStateManager.depthMask(false)
                renderer.draw(it.assets!!, 1, it.look, WeaponRenderer.Mode.SHADED, it.mirrored)
                GlStateManager.depthMask(true)
            } else {
                renderer.draw(it.assets!!, 0, it.look, WeaponRenderer.Mode.SHADED, it.mirrored)
            }
        }
        renderer.endShaded()
        drawFx(null)
    }

    fun loadStudioProjection() {
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(projRight.buffer())
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
    }

    fun release() {
        ssaa.delete()
        fx.release()
        fx.clear()
    }

    class Item {
        @JvmField val matrix = Mat4()
        @JvmField var left = false
        @JvmField var arm = false
        @JvmField var slim = false
        @JvmField var rightArm = false
        @JvmField var sleeve = false
        @JvmField var assets: WeaponAssets? = null
        @JvmField var look = WeaponRenderer.Look()
        @JvmField var mirrored = false
        @JvmField var ghost = false
        @JvmField val bounds = FloatArray(6)
    }

    companion object {
        const val REFERENCE_ASPECT = 1.7777778f
        private const val NEAR = 0.02f
        private const val FAR = 8.0f
        private val MATRIX = BufferUtils.createFloatBuffer(16)
        private val RECT = Mat4()
        private val TMP = Mat4()

        @JvmStatic
        fun sleeve(p: AbstractClientPlayer, right: Boolean): Boolean =
            p.isWearing(if (right) EnumPlayerModelParts.RIGHT_SLEEVE else EnumPlayerModelParts.LEFT_SLEEVE)
    }
}
