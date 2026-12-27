/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core

internal abstract class CardAtlas<K : Any, T>(private val what: String) {
    protected class Card<T>(@JvmField val index: Int, @JvmField val own: T) {
        @JvmField val camera = Camera()
        @JvmField var time = index * 1.31
        @JvmField var dt = 0.0f
        internal var cell = -1
        internal var drawn = 0L
        internal var clock = 0L

        internal fun due(wall: Long): Boolean = drawn == 0L || wall - drawn >= FRAME

        internal fun leave() {
            cell = -1
            drawn = 0L
            clock = 0L
        }

        internal fun tick(now: Long) {
            dt = if (clock == 0L) 0.0f else min(0.1f, (now - clock) / 1.0E9f)
            clock = now
            time += dt
        }
    }

    private val cards = HashMap<K, Card<T>>()
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private var cellW = 0
    private var cellH = 0
    private var rows = 0
    private var owners = arrayOfNulls<Card<T>>(0)
    private var taken = BooleanArray(0)
    private val turn = ArrayList<Card<T>>()
    private var failed = false
    private var drawMillis = 0.0f

    protected abstract fun make(key: K): T

    protected abstract fun scene(card: Card<T>, w: Int, h: Int)

    protected open fun prepare() {
    }

    protected fun drawCards(shown: List<Int>, w: Int, h: Int, cells: IntArray, key: (Int) -> K): Int {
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
        assign(shown, key)
        turn.sortBy { it.drawn }
        val now = ClientClock.nanos()
        val wall = System.nanoTime()
        if (atlas == null || turn.any { it.due(wall) }) {
            begin()
            try {
                val buffer = atlas ?: GlTarget.create(width * COLS, height * rows, GL11.GL_RGBA8, GL11.GL_RGBA, true, true).also { atlas = it }
                    ?: return fail(null)
                buffer.bind()
                prepare()
                for (card in turn) {
                    val passed = System.nanoTime() - wall
                    if (passed > (if (card.drawn == 0L) FRESH_BUDGET else BUDGET)) break
                    if (!card.due(wall)) continue
                    GlStateManager.viewport(card.cell % COLS * width, card.cell / COLS * height, width, height)
                    card.tick(now)
                    scene(card, width, height)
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

    private fun assign(shown: List<Int>, key: (Int) -> K) {
        turn.clear()
        taken.fill(false)
        for (i in shown) {
            val of = key(i)
            val card = cards[of] ?: Card(i, make(of)).also { cards[of] = it }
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
            Core.LOG.warn("{} card previews are off: they could not be drawn", what, error)
        } else {
            Core.LOG.warn("{} card previews are off: no offscreen target could be made here", what)
        }
        return -1
    }

    protected fun view(card: Card<T>, w: Int, h: Int, distance: Float, pitch: Float, yaw: Float, focus: Float) {
        backdrop()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        perspective(FOV, w.toFloat() / h.toFloat(), 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -distance)
        GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
        GlStateManager.translate(0.0f, -focus, 0.0f)
        card.camera.captureModelView()
        card.camera.projectionScaleY = SCALE_Y
    }

    protected companion object {
        const val COLS = 5
        const val LEAST_ROWS = 4
        const val FRAME = 33_000_000L
        const val BUDGET = 3_000_000L
        const val FRESH_BUDGET = 9_000_000L
        const val FOV = 34.0f
        const val STAGE_TOP = -15394262
        const val STAGE_HORIZON = -13221010
        private val SCALE_Y = 1.0 / tan(Math.toRadians(FOV.toDouble()) / 2.0)
        private val MATRIX = BufferUtils.createFloatBuffer(16)

        fun platform(radius: Double) {
            RenderState.translucent(true)
            Vfx.flatSprite(Textures.RADIAL_FILL, 0.0, 0.001, 0.0, radius, 0.0, -1339675848)
            Vfx.flatRing(Textures.LINE_CORE, 0.0, 0.002, 0.0, radius * 0.974, 0.03, 64, 1614430546)
            Vfx.flush()
            RenderState.additive()
        }

        private fun backdrop() {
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

        private fun perspective(fovY: Float, aspect: Float, near: Float, far: Float) {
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
