/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.util.MathHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.util.glu.Project
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PoseSnapshot
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class PreviewRenderer {
    private var yaw = 28.0f
    private var pitch = PITCH
    private var distance = DISTANCE
    private var focus = FOCUS_Y
    private var stage: PreviewStage? = null
    private var stageTime = 0.0
    private var settling = false
    private var idle = 10.0f
    private var time = 0.0f
    private var dragging = false
    private var moved = false
    private var lastX = 0.0f
    private var lastY = 0.0f
    private val camera = Camera()
    private val reported = HashSet<String>()
    private var wideModel: ModelPlayer? = null
    private var slimModel: ModelPlayer? = null

    fun startDrag(mx: Float, my: Float) {
        dragging = true
        moved = false
        lastX = mx
        lastY = my
    }

    fun drag(mx: Float, my: Float) {
        if (!dragging) return
        val dx = mx - lastX
        val dy = my - lastY
        if (Math.abs(dx) + Math.abs(dy) > 0.5f) moved = true
        yaw += dx * 1.1f
        pitch = Math.max(-10.0f, Math.min(55.0f, pitch + dy * 0.6f))
        lastX = mx
        lastY = my
        idle = 0.0f
        settling = false
    }

    fun endDrag(): Boolean {
        val click = dragging && !moved
        dragging = false
        return click
    }

    fun isDragging(): Boolean = dragging

    fun render(module: Module, x: Float, y: Float, w: Float, h: Float, dt: Float) {
        val mc = Minecraft.getMinecraft()
        time += dt
        if (!dragging) idle += dt
        follow(module.previewStage, dt)
        val vx = Math.round(x * Ui.px)
        val vw = Math.round(w * Ui.px)
        val vh = Math.round(h * Ui.px)
        val vy = mc.displayHeight - Math.round((y + h + Ui.offsetY) * Ui.px)
        if (vw < 8 || vh < 8) return

        VIEWPORT.clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT)
        val oldX = VIEWPORT.get(0)
        val oldY = VIEWPORT.get(1)
        val oldW = VIEWPORT.get(2)
        val oldH = VIEWPORT.get(3)
        Ui.pushScissor(x, y, w, h)
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        GlStateManager.viewport(vx, vy, vw, vh)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        Project.gluPerspective(FOV, vw.toFloat() / vh.toFloat(), 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -distance)
        GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
        GlStateManager.translate((-module.previewFocusX).toFloat(), -focus, (-module.previewFocusZ).toFloat())
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.depthFunc(GL11.GL_LEQUAL)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        try {
            FxFrame.nextFrame()
            try {
                module.renderPreviewBackdrop(dt, yaw, pitch)
            } catch (e: LinkageError) {
                reportOnce(module, e)
            } catch (e: RuntimeException) {
                reportOnce(module, e)
            }
            drawFloor()
            val lift = module.previewModelOffsetY
            if (module.showsPreviewMannequin()) {
                drawMannequin(mc, time, lift)
            }
            try {
                module.renderPreview(dt)
            } catch (e: LinkageError) {
                reportOnce(module, e)
            } catch (e: RuntimeException) {
                reportOnce(module, e)
            }
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            GlStateManager.viewport(oldX, oldY, oldW, oldH)
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
            Ui.popScissor()
        }
    }

    private fun follow(wanted: PreviewStage?, dt: Float) {
        if (wanted !== stage) {
            if (wanted == null) settling = true
            if (wanted != null && stage == null) stageTime = 0.0
            stage = wanted
            idle = Math.max(idle, SETTLED)
        }
        distance = Easing.approach(distance, wanted?.distance ?: DISTANCE, STAGE_RATE, dt)
        focus = Easing.approach(focus, wanted?.focus ?: FOCUS_Y, STAGE_RATE, dt)
        if (wanted == null) {
            if (settling) pitch = Easing.approach(pitch, PITCH, STAGE_RATE, dt)
            if (!dragging) yaw += dt * 14.0f * Easing.smoothstep(1.5f, 3.5f, idle)
            return
        }
        stageTime += dt
        val pull = if (dragging) 0.0f else Easing.smoothstep(2.0f, SETTLED, idle)
        if (pull <= 0.0f) return
        val away = MathHelper.wrapAngleTo180_float(wanted.yawAt(stageTime) - yaw)
        yaw += away - Easing.approach(away, 0.0f, STAGE_RATE * pull, dt)
        pitch = Easing.approach(pitch, wanted.pitch, STAGE_RATE * pull, dt)
    }

    private fun reportOnce(module: Module, error: Throwable) {
        if (reported.add(module.id)) {
            Core.LOG.error("Preview of '{}' failed (further errors are not logged)", module.name, error)
        }
    }

    private fun drawFloor() {
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            Vfx.flatSprite(Textures.GLOW, 0.0, 0.0, 0.0, 1.9, 0.0, 0x2EFFFFFF)
            Vfx.flatRing(Textures.LINE_CORE, 0.0, 0.0, 0.0, 1.45, 0.015, 96, 0x1CFFFFFF)
            Vfx.flatRing(Textures.LINE_CORE, 0.0, 0.0, 0.0, 2.2, 0.012, 96, 0x10FFFFFF)
        } finally {
            RenderState.end()
        }
    }

    private fun drawMannequin(mc: Minecraft, time: Float, lift: Double) {
        val skin = SkinHooks.ownSkin()
        val slim = SkinHooks.ownSlim()
        val model = if (slim) slimModel() else wideModel()
        pose(model, time * 20.0f)
        PoseSnapshot.PREVIEW_MANNEQUIN.mannequin(time * 20.0f, slim, lift)
        GlStateManager.pushMatrix()
        GlStateManager.translate(0.0, lift, 0.0)
        GlStateManager.enableTexture2D()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        GlStateManager.disableCull()
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableColorMaterial()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        GlStateManager.disableTexture2D()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        RenderHelper.enableStandardItemLighting()
        try {
            mc.textureManager.bindTexture(skin)
            GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f)
            GlStateManager.scale(-1.0f, -1.0f, 1.0f)
            GlStateManager.scale(0.9375f, 0.9375f, 0.9375f)
            GlStateManager.translate(0.0f, -1.5078125f, 0.0f)
            val s = 0.0625f
            model.bipedHead.render(s)
            model.bipedBody.render(s)
            model.bipedRightArm.render(s)
            model.bipedLeftArm.render(s)
            model.bipedRightLeg.render(s)
            model.bipedLeftLeg.render(s)
            model.bipedHeadwear.render(s)
            model.bipedBodyWear.render(s)
            model.bipedRightArmwear.render(s)
            model.bipedLeftArmwear.render(s)
            model.bipedRightLegwear.render(s)
            model.bipedLeftLegwear.render(s)
        } finally {
            RenderHelper.disableStandardItemLighting()
            GlStateManager.disableRescaleNormal()
            GlStateManager.disableColorMaterial()
            GlStateManager.enableBlend()
            GlStateManager.popMatrix()
        }
    }

    private fun wideModel(): ModelPlayer = wideModel ?: ModelPlayer(0.0f, false).also { wideModel = it }

    private fun slimModel(): ModelPlayer = slimModel ?: ModelPlayer(0.0f, true).also { slimModel = it }

    private companion object {
        const val DISTANCE = 7.2f
        const val FOV = 30.0f
        const val FOCUS_Y = 1.3f
        const val PITCH = 12.0f
        const val STAGE_RATE = 5.0f
        const val SETTLED = 4.0f
        val VIEWPORT = BufferUtils.createIntBuffer(16)

        fun pose(m: ModelPlayer, ageInTicks: Float) {
            val parts = arrayOf(m.bipedHead, m.bipedHeadwear, m.bipedBody, m.bipedRightArm, m.bipedLeftArm, m.bipedRightLeg, m.bipedLeftLeg)
            for (part in parts) {
                part.rotateAngleX = 0.0f
                part.rotateAngleY = 0.0f
                part.rotateAngleZ = 0.0f
            }
            val sway = Math.cos((ageInTicks * 0.09f).toDouble()).toFloat() * 0.05f + 0.05f
            val swing = Math.sin((ageInTicks * 0.067f).toDouble()).toFloat() * 0.05f
            m.bipedRightArm.rotateAngleZ = sway
            m.bipedLeftArm.rotateAngleZ = -sway
            m.bipedRightArm.rotateAngleX = swing
            m.bipedLeftArm.rotateAngleX = -swing
            ModelBase.copyModelAngles(m.bipedRightArm, m.bipedRightArmwear)
            ModelBase.copyModelAngles(m.bipedLeftArm, m.bipedLeftArmwear)
            ModelBase.copyModelAngles(m.bipedRightLeg, m.bipedRightLegwear)
            ModelBase.copyModelAngles(m.bipedLeftLeg, m.bipedLeftLegwear)
            ModelBase.copyModelAngles(m.bipedBody, m.bipedBodyWear)
            ModelBase.copyModelAngles(m.bipedHead, m.bipedHeadwear)
        }
    }
}
