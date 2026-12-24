/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.nio.Buffer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class SkinPreviews {
    private val save = GlSave()
    private val cam = Camera()
    private val body = BodyProxy.Snapshot()
    private val parts = BodyProxy.newParts()
    private val look = BodyProxy.Look()
    private val pictures = HashMap<String?, Picture>()
    private var bigTarget: GlTarget? = null
    private var cardTarget: GlTarget? = null
    private var bigDrawn = 0L
    private var frameNanos = 0L
    private var drawnThisFrame = 0
    private var failed = false
    private val liveTargets = arrayOfNulls<GlTarget>(2)
    private val liveKeys = arrayOfNulls<String>(2)
    private val liveDrawn = LongArray(2)

    fun failed(): Boolean = failed

    fun drawBig(skin: ResourceLocation?, slim: Boolean, w: Int, h: Int, yaw: Float, walk: Boolean, time: Double): Int {
        if (failed || skin == null) return -1
        val width = Math.max(16, Math.min(2048, w))
        val height = Math.max(16, Math.min(2048, h))
        var target = bigTarget
        if (target != null && (target.width != width || target.height != height)) {
            GlTarget.delete(target)
            bigTarget = null
            target = null
        }
        val now = ClientClock.nanos()
        if (target != null && now - bigDrawn < FRAME) return target.texture
        bigDrawn = now
        begin()
        try {
            if (target == null) {
                target = GlTarget.create(width, height, 32856, 6408, true, true)
                bigTarget = target
                if (target == null) {
                    fail(null)
                    return -1
                }
            }
            target.bind()
            scene(skin, slim, width, height, yaw, walk, time, 4.6f, true)
            return target.texture
        } catch (e: LinkageError) {
            fail(e)
            return -1
        } catch (e: RuntimeException) {
            fail(e)
            return -1
        } finally {
            end()
        }
    }

    fun drawLive(slot: Int, key: String?, skin: ResourceLocation?, slim: Boolean, w: Int, h: Int, time: Double): Int {
        if (failed || skin == null) return -1
        val width = Math.max(16, Math.min(1024, w))
        val height = Math.max(16, Math.min(1024, h))
        var target = liveTargets[slot]
        if (target != null && (target.width != width || target.height != height)) {
            GlTarget.delete(target)
            liveTargets[slot] = null
            target = null
        }
        val now = ClientClock.nanos()
        if (target != null && key!!.equals(liveKeys[slot]) && now - liveDrawn[slot] < FRAME) return target.texture
        liveDrawn[slot] = now
        liveKeys[slot] = key
        begin()
        try {
            if (target == null) {
                target = GlTarget.create(width, height, 32856, 6408, true, true)
                liveTargets[slot] = target
                if (target == null) {
                    fail(null)
                    return -1
                }
            }
            target.bind()
            scene(skin, slim, width, height, CARD_YAW + (time * 40.0 % 360.0).toFloat(), false, time, 4.4f, false)
            return target.texture
        } catch (e: LinkageError) {
            fail(e)
            return -1
        } catch (e: RuntimeException) {
            fail(e)
            return -1
        } finally {
            end()
        }
    }

    fun card(key: String?, skin: ResourceLocation?, slim: Boolean, version: Int, ready: Boolean, w: Int, h: Int): Int {
        val width = Math.max(16, Math.min(512, w))
        val height = Math.max(16, Math.min(512, h))
        var p = pictures[key]
        val now = System.nanoTime()
        if (p != null) {
            p.usedAt = now
            if (p.w == width && p.h == height && p.version == version && p.slim == slim) return p.texture
        }
        if (failed || !ready || skin == null) return p?.texture ?: -1
        if (now - frameNanos > FRAME_BUDGET) {
            frameNanos = now
            drawnThisFrame = 0
        }
        if (drawnThisFrame >= PER_FRAME) return p?.texture ?: -1
        ++drawnThisFrame
        if (p == null) {
            if (pictures.size >= KEEP) forgetOldest()
            p = Picture()
            pictures[key] = p
        }
        begin()
        try {
            var target = cardTarget
            if (target != null && (target.width != width || target.height != height)) {
                GlTarget.delete(target)
                cardTarget = null
                target = null
            }
            if (target == null) {
                target = GlTarget.create(width, height, 32856, 6408, true, true)
                cardTarget = target
                if (target == null) {
                    fail(null)
                    return -1
                }
            }
            target.bind()
            scene(skin, slim, width, height, CARD_YAW, false, 0.0, 4.4f, false)
            if (p.texture < 0) p.texture = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(p.texture)
            GL11.glTexParameteri(3553, 10241, 9729)
            GL11.glTexParameteri(3553, 10240, 9728)
            GL11.glTexParameteri(3553, 10242, 33071)
            GL11.glTexParameteri(3553, 10243, 33071)
            GL11.glCopyTexImage2D(3553, 0, 32856, 0, 0, width, height, 0)
            p.w = width
            p.h = height
            p.version = version
            p.slim = slim
            p.usedAt = now
            return p.texture
        } catch (e: LinkageError) {
            fail(e)
            return -1
        } catch (e: RuntimeException) {
            fail(e)
            return -1
        } finally {
            end()
        }
    }

    fun cardFresh(key: String?, version: Int, slim: Boolean, w: Int, h: Int): Boolean {
        val p = pictures[key] ?: return false
        return p.w == Math.max(16, Math.min(512, w)) && p.h == Math.max(16, Math.min(512, h)) && p.version == version && p.slim == slim
    }

    fun forget(key: String?) {
        val p = pictures.remove(key)
        if (p != null && p.texture > 0) TextureUtil.deleteTexture(p.texture)
    }

    private fun forgetOldest() {
        var oldest: String? = null
        var at = Long.MAX_VALUE
        for ((key, value) in pictures) {
            if (value.usedAt >= at) continue
            at = value.usedAt
            oldest = key
        }
        if (oldest != null) forget(oldest)
    }

    fun trim() {
        val now = System.nanoTime()
        val it = pictures.entries.iterator()
        while (it.hasNext()) {
            val p = it.next().value
            if (now - p.usedAt <= TRIM_AFTER) continue
            if (p.texture > 0) TextureUtil.deleteTexture(p.texture)
            it.remove()
        }
    }

    private fun scene(skin: ResourceLocation, slim: Boolean, w: Int, h: Int, yaw: Float, walk: Boolean, time: Double, dist: Float, floor: Boolean) {
        backdrop()
        GlStateManager.matrixMode(5889)
        GlStateManager.loadIdentity()
        perspective(FOV, w.toFloat() / h.toFloat(), 0.05f, 50.0f)
        GlStateManager.matrixMode(5888)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -dist)
        GlStateManager.rotate(7.0f, 1.0f, 0.0f, 0.0f)
        GlStateManager.translate(0.0f, -0.93f, 0.0f)
        RenderState.begin()
        try {
            Vfx.setCamera(cam)
            cam.captureModelView()
            if (floor) {
                RenderState.translucent(false)
                Vfx.flatSprite(Textures.GLOW, 0.0, 0.004, 0.0, 0.62, 0.0, 0x6E000000)
                Vfx.flush()
            }
            val b = body
            b.skin = skin
            b.cape = null
            b.slim = slim
            for (i in 0 until 4) {
                b.armor[i] = null
            }
            b.held = null
            b.entity = null
            b.name = ""
            b.id = null
            b.entityId = -5
            b.vz = 0.0
            b.vy = 0.0
            b.vx = 0.0
            b.light = 0xF000F0
            b.valid = true
            b.pose.mannequin((time * 20.0).toFloat(), slim, 0.0)
            b.pose.bodyYaw = yaw
            if (walk) {
                b.pose.limbSwing = (time * 13.0).toFloat()
                b.pose.limbSwingAmount = 0.75f
            }
            BodyProxy.rest(b, parts)
            look.reset()
            look.lightmap = false
            look.cape = false
            BodyProxy.draw(b, parts, look, 0.0, 0.0, 0.0)
            Vfx.flush()
        } finally {
            RenderState.end()
        }
    }

    private fun begin() {
        GlStateManager.matrixMode(5889)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(5888)
        GlStateManager.pushMatrix()
        save.save()
        GL20.glUseProgram(0)
        GL11.glDisable(3089)
        Textures.ensureLoaded()
    }

    private fun end() {
        save.restore()
        GlStateManager.matrixMode(5889)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(5888)
        GlStateManager.popMatrix()
    }

    private fun fail(e: Throwable?) {
        failed = true
        if (e != null) {
            Core.LOG.warn("Skins' previews are off: they could not be drawn", e)
        } else {
            Core.LOG.warn("Skins' previews are off: no offscreen target could be made here")
        }
    }

    class Picture {
        @JvmField var texture = -1
        @JvmField var w = 0
        @JvmField var h = 0
        @JvmField var version = 0
        @JvmField var slim = false
        @JvmField var usedAt = 0L
    }

    companion object {
        private const val FRAME = 33000000L
        private const val FRAME_BUDGET = 8000000L
        private const val TRIM_AFTER = 60000000000L
        private const val TOP = -13881285
        private const val BOTTOM = -15460836
        private const val FOV = 30.0f
        private const val PER_FRAME = 2
        private const val KEEP = 160
        private val MATRIX = BufferUtils.createFloatBuffer(16)
        const val HOVER = 0
        const val SEARCH = 1
        const val CARD_YAW = 22.0f

        private fun backdrop() {
            GlStateManager.matrixMode(5889)
            GlStateManager.loadIdentity()
            GlStateManager.matrixMode(5888)
            GlStateManager.loadIdentity()
            GlStateManager.disableCull()
            GlStateManager.disableBlend()
            GlStateManager.disableAlpha()
            GlStateManager.disableLighting()
            GlStateManager.disableFog()
            GlStateManager.enableTexture2D()
            GlStateManager.enableDepth()
            GlStateManager.depthFunc(519)
            GlStateManager.depthMask(true)
            GlStateManager.colorMask(true, true, true, true)
            GlStateManager.shadeModel(7425)
            Vfx.resetTextureBinding()
            Vfx.quad(-1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, -1.0, 1.0, -1.0, -1.0, 1.0, TOP, TOP, BOTTOM, BOTTOM)
            Vfx.flush()
            GlStateManager.depthFunc(515)
        }

        private fun perspective(fovY: Float, aspect: Float, near: Float, far: Float) {
            val f = (1.0 / Math.tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
            (MATRIX as Buffer).clear()
            MATRIX.put(f / aspect).put(0.0f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(0.0f).put((far + near) / (near - far)).put(-1.0f)
            MATRIX.put(0.0f).put(0.0f).put(2.0f * far * near / (near - far)).put(0.0f)
            (MATRIX as Buffer).flip()
            GlStateManager.multMatrix(MATRIX)
        }
    }
}
