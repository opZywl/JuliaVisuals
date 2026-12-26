/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan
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
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class CosmeticPreviews(private val module: CosmeticsModule) {
    private val cards = HashMap<CosmeticStyle, Card>()
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private var cellW = 0
    private var cellH = 0
    private var rows = 0
    private var owners = arrayOfNulls<Card>(0)
    private var taken = BooleanArray(0)
    private val turn = ArrayList<Card>()
    private var failed = false
    private var drawMillis = 0.0f
    private val body = BodyProxy.Snapshot()
    private val parts = BodyProxy.newParts()
    private val look = BodyProxy.Look()

    fun drawCards(slot: CosmeticSlot<*>, shown: List<Int>, w: Int, h: Int, cells: IntArray): Int {
        cells.fill(-1)
        if (failed || shown.isEmpty()) return -1
        val width = max(16, min(512, w))
        val height = max(16, min(512, h))
        val need = max(LEAST_ROWS, (shown.size + COLS - 1) / COLS)
        if (atlas != null && (cellW != width || cellH != height || rows < need)) {
            GlTarget.delete(atlas)
            atlas = null
        }
        if (atlas == null) {
            rows = need
            owners = arrayOfNulls(COLS * rows)
            taken = BooleanArray(COLS * rows)
        }
        cellW = width
        cellH = height
        assign(slot, shown)
        turn.sortBy { it.drawn }
        val now = ClientClock.nanos()
        val wall = System.nanoTime()
        if (atlas == null || turn.any { it.due(wall) }) {
            begin()
            try {
                val buffer = atlas ?: GlTarget.create(width * COLS, height * rows, GL11.GL_RGBA8, GL11.GL_RGBA, true, true).also { atlas = it }
                    ?: return fail(null)
                buffer.bind()
                prepareBody()
                for (card in turn) {
                    val passed = System.nanoTime() - wall
                    if (passed > (if (card.drawn == 0L) FRESH_BUDGET else BUDGET)) break
                    if (!card.due(wall)) continue
                    GlStateManager.viewport(card.cell % COLS * width, card.cell / COLS * height, width, height)
                    scene(slot, card, width, height, now)
                    card.drawn = wall
                }
            } catch (error: LinkageError) {
                return fail(error)
            } catch (error: RuntimeException) {
                return fail(error)
            } finally {
                end()
            }
        }
        for (card in turn) if (card.drawn != 0L) cells[card.index] = card.cell
        drawMillis += ((System.nanoTime() - wall) / 1.0E6f - drawMillis) * 0.1f
        return atlas?.texture ?: -1
    }

    private fun assign(slot: CosmeticSlot<*>, shown: List<Int>) {
        turn.clear()
        taken.fill(false)
        for (i in shown) {
            val style = slot.styleAt(i)
            val card = cards.getOrPut(style) { Card(style, i) }
            turn.add(card)
            if (card.cell in owners.indices && owners[card.cell] === card) taken[card.cell] = true else card.leave()
        }
        for (card in turn) {
            if (card.cell >= 0) continue
            val free = taken.indexOf(false)
            owners[free]?.leave()
            owners[free] = card
            taken[free] = true
            card.cell = free
        }
    }

    fun cellUv(cell: Int, out: FloatArray): FloatArray {
        val aw = (cellW * COLS).toFloat()
        val ah = (cellH * rows).toFloat()
        val cx = cell % COLS * cellW
        val cy = cell / COLS * cellH
        out[0] = cx / aw
        out[1] = (cy + cellH) / ah
        out[2] = (cx + cellW) / aw
        out[3] = cy / ah
        return out
    }

    fun drawMillisForTest(): Float = drawMillis

    private fun scene(slot: CosmeticSlot<*>, card: Card, vw: Int, vh: Int, now: Long) {
        val stage = slot.card
        val dt = if (card.clock == 0L) 0.0f else min(0.1f, (now - card.clock) / 1.0E9f)
        card.clock = now
        card.time += dt
        backdrop()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        perspective(FOV, vw.toFloat() / vh.toFloat(), 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -stage.distance)
        GlStateManager.rotate(stage.pitch, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(stage.yawAt(card.time), 0.0f, 1.0f, 0.0f)
        GlStateManager.translate(0.0f, -stage.focus, 0.0f)
        RenderState.begin()
        try {
            card.space.captureModelView()
            Vfx.setCamera(card.space)
            platform()
            figure()
        } finally {
            RenderState.end()
        }
        val c = card.context
        module.pose(slot, c, dt, card.time, CosmeticsModule.Act.NONE)
        c.space(card.space, 0.0, 0.0, 0.0)
        CosmeticRenderer.onMannequin(c, card.style, slot.onHead)
        if (c.flakes.isEmpty()) return
        RenderState.begin()
        try {
            Vfx.setCamera(card.space)
            c.flakes.draw(0.0, 0.0, 0.0, 1.0f, false)
            c.flakes.draw(0.0, 0.0, 0.0, 1.0f, true)
        } finally {
            RenderState.end()
        }
    }

    private fun figure() {
        val b = body
        b.pose.mannequin((ClientClock.seconds() * 20.0).toFloat(), b.slim, 0.0)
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
        val b = body
        b.skin = SkinHooks.ownSkin()
        b.slim = SkinHooks.ownSlim()
        b.cape = null
        for (i in 0 until 4) b.armor[i] = null
        b.held = null
        b.entity = null
        b.name = mc.session.username
        b.id = if (player != null) player.uniqueID else mc.session.profile.id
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
            Core.LOG.warn("The cosmetics' card previews are off: they could not be drawn", error)
        } else {
            Core.LOG.warn("The cosmetics' card previews are off: no offscreen target could be made here")
        }
        return -1
    }

    private class Card(@JvmField val style: CosmeticStyle, @JvmField val index: Int) {
        val context = CosmeticContext(64)
        val space = Camera()
        var cell = -1
        var drawn = 0L
        var clock = 0L
        var time = index * 1.31

        fun due(wall: Long): Boolean = drawn == 0L || wall - drawn >= FRAME

        fun leave() {
            cell = -1
            drawn = 0L
            clock = 0L
        }
    }

    private companion object {
        const val COLS = 5
        const val LEAST_ROWS = 4
        const val FRAME = 33_000_000L
        const val BUDGET = 3_000_000L
        const val FRESH_BUDGET = 9_000_000L
        const val FOV = 34.0f
        const val STAGE_TOP = -15394262
        const val STAGE_HORIZON = -13221010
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
            val f = (1.0 / tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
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
