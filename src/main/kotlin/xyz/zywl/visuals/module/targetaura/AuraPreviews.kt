/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.ParticleSystem
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class AuraPreviews(private val module: TargetAuraModule) {
    private val cards = arrayOfNulls<Card>(EffectType.entries.size)
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private var cellW = 0
    private var cellH = 0
    private val cellOwner = arrayOfNulls<EffectType>(CELLS)
    private val cellTaken = BooleanArray(CELLS)
    private val fresh = BooleanArray(CELLS)
    private var drawn = 0L
    private var drawnClock = 0L
    private var failed = false
    private var drawMillis = 0.0f
    private val body = BodyProxy.Snapshot()
    private val parts = BodyProxy.newParts()
    private val look = BodyProxy.Look()

    fun drawCards(shown: List<EffectType>, w: Int, h: Int, cells: IntArray): Int {
        cells.fill(-1)
        if (failed || shown.isEmpty()) return -1

        val width = Math.max(16, Math.min(512, w))
        val height = Math.max(16, Math.min(512, h))
        if (atlas != null && (cellW != width || cellH != height)) {
            GlTarget.delete(atlas)
            atlas = null
        }
        if (atlas == null) cellOwner.fill(null)
        cellW = width
        cellH = height
        val n = Math.min(shown.size, CELLS)
        assignCells(shown, n, cells)

        val wall = System.nanoTime()
        val due = wall - drawn >= FRAME
        var anyFresh = false
        for (i in 0 until n) anyFresh = anyFresh or fresh[i]
        val existing = atlas
        if (!due && !anyFresh && existing != null) return existing.texture

        val now = ClientClock.nanos()
        val dt = if (drawn == 0L) 0.0f else Math.min(0.1f, (now - drawnClock).toFloat() / 1.0E9f)
        if (due) {
            drawn = wall
            drawnClock = now
        }

        val start = System.nanoTime()
        begin()
        try {
            val buffer = atlas ?: GlTarget.create(width * COLS, height * ROWS, GL11.GL_RGBA8, GL11.GL_RGBA, true, true)
                .also { atlas = it }
            if (buffer == null) return fail(null)
            try {
                buffer.bind()
                prepareBody()
                for (i in 0 until n) {
                    val type = shown[i]
                    val cell = cells[type.ordinal]
                    if (cell < 0 || !due && !fresh[i]) continue
                    val card = cards[type.ordinal] ?: Card().also { cards[type.ordinal] = it }
                    GlStateManager.viewport(cell % COLS * width, cell / COLS * height, width, height)
                    scene(type, card, width, height, dt, now)
                    cellOwner[cell] = type
                }
                return buffer.texture
            } catch (error: LinkageError) {
                return fail(error)
            } catch (error: RuntimeException) {
                return fail(error)
            }
        } finally {
            end()
            val ms = (System.nanoTime() - start).toFloat() / 1_000_000.0f
            drawMillis = if (drawMillis == 0.0f) ms else drawMillis + (ms - drawMillis) * 0.1f
        }
    }

    private fun assignCells(shown: List<EffectType>, n: Int, cells: IntArray) {
        cellTaken.fill(false)
        for (i in 0 until n) {
            val type = shown[i]
            for (cell in 0 until CELLS) {
                if (cellTaken[cell] || cellOwner[cell] != type) continue
                cells[type.ordinal] = cell
                cellTaken[cell] = true
                break
            }
            fresh[i] = cells[type.ordinal] < 0
        }
        for (i in 0 until n) {
            val type = shown[i]
            if (cells[type.ordinal] >= 0) continue
            for (cell in 0 until CELLS) {
                if (cellTaken[cell]) continue
                cells[type.ordinal] = cell
                cellTaken[cell] = true
                break
            }
        }
    }

    fun cellUv(cell: Int, out: FloatArray): FloatArray {
        val aw = (cellW * COLS).toFloat()
        val ah = (cellH * ROWS).toFloat()
        val cx = cell % COLS * cellW
        val cy = cell / COLS * cellH
        out[0] = cx.toFloat() / aw
        out[2] = (cx + cellW).toFloat() / aw
        out[1] = (cy + cellH).toFloat() / ah
        out[3] = cy.toFloat() / ah
        return out
    }

    fun drawMillisForTest(): Float = drawMillis

    private fun scene(type: EffectType, card: Card, vw: Int, vh: Int, dt: Float, now: Long) {
        backdrop()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        perspective(FOV, vw.toFloat() / vh.toFloat(), 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -5.6f)
        GlStateManager.rotate(10.0f, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(-28.0f, 0.0f, 1.0f, 0.0f)
        GlStateManager.translate(0.0f, -1.12f, 0.0f)
        RenderState.begin()
        try {
            card.cam.captureModelView()
            Vfx.setCamera(card.cam)
            platform()
            figure(card.state.age(now))
        } finally {
            RenderState.end()
        }
        card.particles.update(dt)
        module.drawCard(type, card.ctx, card.state, card.particles, card.cam, dt, now)
    }

    private fun figure(time: Double) {
        val b = body
        b.pose.mannequin((time * 20.0).toFloat(), b.slim, 0.0)
        b.pose.x = 0.0
        b.pose.z = 0.0
        b.pose.bodyYaw = 0.0f
        b.pose.limbSwing = 0.0f
        b.pose.limbSwingAmount = 0.0f
        b.pose.sneaking = false
        BodyProxy.rest(b, parts)
        look.reset()
        look.lightmap = false
        look.cape = false
        BodyProxy.draw(b, parts, look, 0.0, 0.0, 0.0)
        Vfx.flush()
    }

    private fun prepareBody() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val id = if (player != null) player.uniqueID else mc.session.profile.id
        val b = body
        b.skin = SkinHooks.ownSkin()
        b.slim = SkinHooks.ownSlim()
        b.cape = null
        for (i in 0 until 4) b.armor[i] = null
        b.held = null
        b.entity = null
        b.name = mc.session.username
        b.id = id
        b.entityId = -5
        b.vz = 0.0
        b.vy = 0.0
        b.vx = 0.0
        b.light = 0xF000F0
        b.valid = true
    }

    private fun begin() {
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        save.save()
        GL20.glUseProgram(0)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        Textures.ensureLoaded()
    }

    private fun end() {
        save.restore()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.popMatrix()
    }

    private fun fail(error: Throwable?): Int {
        failed = true
        if (error != null) {
            Core.LOG.warn("Target Aura's card previews are off: they could not be drawn", error)
        } else {
            Core.LOG.warn("Target Aura's card previews are off: no offscreen target could be made here")
        }
        return -1
    }

    private class Card {
        val ctx = arrayOf(EffectContext())
        val particles = ParticleSystem(192)
        val cam = Camera()
        val state = AuraState(null, ClientClock.nanos() - 2_000_000_000L)

        init {
            state.aimed = true
            state.fade = 1.0f
            state.alpha = 1.0f
        }
    }

    private companion object {
        const val COLS = 5
        const val ROWS = 4
        const val CELLS = COLS * ROWS
        const val FRAME = 33_000_000L
        const val FOV = 34.0f
        const val STAGE_TOP = -15394262
        const val STAGE_HORIZON = -14011568
        val MATRIX = BufferUtils.createFloatBuffer(16)

        fun platform() {
            RenderState.translucent(true)
            Vfx.flatSprite(Textures.RADIAL_FILL, 0.0, 0.001, 0.0, 1.15, 0.0, -1339675848)
            Vfx.flatRing(Textures.LINE_CORE, 0.0, 0.002, 0.0, 1.12, 0.03, 64, 1614430546)
            Vfx.flush()
            RenderState.additive()
        }

        fun backdrop() {
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.disableCull()
            GlStateManager.disableBlend()
            GlStateManager.disableAlpha()
            GlStateManager.disableLighting()
            GlStateManager.disableFog()
            GlStateManager.enableTexture2D()
            GlStateManager.enableDepth()
            GlStateManager.depthFunc(GL11.GL_ALWAYS)
            GlStateManager.depthMask(true)
            GlStateManager.colorMask(true, true, true, true)
            GlStateManager.shadeModel(GL11.GL_SMOOTH)
            Vfx.resetTextureBinding()
            Vfx.quad(-1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, -1.0, 1.0, -1.0, -1.0, 1.0, STAGE_TOP, STAGE_TOP, STAGE_HORIZON, STAGE_HORIZON)
            Vfx.flush()
            GlStateManager.depthFunc(GL11.GL_LEQUAL)
        }

        fun perspective(fovY: Float, aspect: Float, near: Float, far: Float) {
            val f = (1.0 / Math.tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
            MATRIX.clear()
            MATRIX.put(f / aspect).put(0.0f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(0.0f).put((far + near) / (near - far)).put(-1.0f)
            MATRIX.put(0.0f).put(0.0f).put(2.0f * far * near / (near - far)).put(0.0f)
            MATRIX.flip()
            GlStateManager.multMatrix(MATRIX)
        }
    }
}
