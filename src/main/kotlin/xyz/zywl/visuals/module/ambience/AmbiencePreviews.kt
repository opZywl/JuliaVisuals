/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.PreviewBackdrop
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.ViewFrustum

internal class AmbiencePreviews(private val module: AmbienceModule) {
    private val wind = Wind()
    private val cardEnv = previewEnv(CARD_RADIUS, CARD_CAP)
    private val bigEnv = previewEnv(BIG_RADIUS, BIG_CAP)
    private val cards = arrayOfNulls<Scene>(AmbientStyle.entries.size)
    private var big: Scene? = null
    private val versions = IntArray(AmbientStyle.entries.size)
    private var lastNanos = 0L
    private var tickAccum = 0.0f
    private var frameDt = 0.0f
    private var time = 0.0
    private val save = GlSave()
    private val camera = Camera()
    private val frustum = ViewFrustum()
    private var atlas: GlTarget? = null
    private var bigTarget: GlTarget? = null
    private var cellW = 0
    private var cellH = 0
    private val cellOwner = arrayOfNulls<AmbientStyle>(CELLS)
    private val cellTaken = BooleanArray(CELLS)
    private val fresh = BooleanArray(CELLS)
    private var cardsDrawn = 0L
    private var bigDrawn = 0L
    private var failed = false
    private var drawMillis = 0.0f
    private var draws = 0L

    fun settingsChanged(type: AmbientStyle) {
        ++versions[type.ordinal]
    }

    fun gust() {
        wind.gustNow(module.gustStrength.getFloat() / 100.0f)
    }

    fun nightOnCard(type: AmbientStyle): Boolean = module.style(type).time.get() == AmbientStyleBase.TimeRule.NIGHT

    private fun advance(now: Long): Int {
        val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0e9f)
        lastNanos = now
        frameDt = dt
        time += dt.toDouble()
        tickAccum += dt * 20.0f
        val ticks = tickAccum.toInt()
        tickAccum -= ticks.toFloat()
        return Math.min(3, ticks)
    }

    private fun tickWind() {
        wind.tick(
            0.05f,
            if (module.windMode.get() == AmbienceModule.WindMode.FIXED) module.windDirection.getFloat() else Float.NaN,
            module.windStrength.getFloat() / 100.0f,
            module.gustFrequency.getFloat() / 100.0f,
            module.gustStrength.getFloat() / 100.0f,
            module.turbulence.getFloat() / 100.0f
        )
    }

    private fun sync(sc: Scene) {
        val version = versions[sc.type.ordinal]
        if (sc.version == version) return
        sc.version = version
        val real = module.style(sc.type)
        val from = real.getSettings()
        val to = sc.twin.getSettings()
        for (i in 0 until minOf(from.size, to.size)) {
            val a = from[i]
            val b = to[i]
            if (!a.isSaved || a.id != b.id) continue
            b.fromJson(a.toJson())
        }
        sc.twin.on.fromJson(real.on.toJson())
    }

    private fun tickScene(sc: Scene, reseed: Boolean, refill: Boolean) {
        light(sc)
        sc.twin.tick(sc.env, if (sc.env === cardEnv) CARD_DENSITY else BIG_DENSITY, reseed, refill)
    }

    private fun warm(sc: Scene) {
        if (sc.warmed) return
        sc.warmed = true
        sync(sc)
        for (i in 0 until WARM_TICKS) {
            ++sc.env.tickCount
            tickScene(sc, i == 0, true)
        }
    }

    fun drawCards(shown: List<AmbientStyle>, w: Int, h: Int, cells: IntArray): Int {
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
        cellTaken.fill(false)
        val n = Math.min(shown.size, CELLS)
        for (i in 0 until n) {
            val type = shown[i]
            for (k in 0 until CELLS) {
                if (cellTaken[k] || cellOwner[k] != type) continue
                cells[type.ordinal] = k
                cellTaken[k] = true
                break
            }
            fresh[i] = cells[type.ordinal] < 0
        }
        for (i in 0 until n) {
            val type = shown[i]
            if (cells[type.ordinal] >= 0) continue
            for (k in 0 until CELLS) {
                if (cellTaken[k]) continue
                cells[type.ordinal] = k
                cellTaken[k] = true
                break
            }
        }
        val now = ClientClock.nanos()
        val due = now - cardsDrawn >= FRAME
        var anyFresh = false
        for (i in 0 until n) anyFresh = anyFresh or fresh[i]
        val existing = atlas
        if (!due && !anyFresh && existing != null) return existing.texture
        for (i in 0 until n) {
            val type = shown[i]
            val sc = cards[type.ordinal] ?: Scene(type, cardEnv).also { cards[type.ordinal] = it }
            sc.dark = true
            sc.night = nightOnCard(type)
            sync(sc)
            warm(sc)
        }
        if (due) {
            val ticks = advance(now)
            for (k in 0 until ticks) {
                tickWind()
                ++cardEnv.tickCount
                for (i in 0 until n) tickScene(cards[shown[i].ordinal]!!, false, false)
            }
            cardsDrawn = now
        }
        val start = System.nanoTime()
        if (!begin()) return -1
        try {
            val target = atlas ?: GlTarget.create(width * COLS, height * ROWS, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                .also { atlas = it }
            if (target == null) {
                fail(null)
                return -1
            }
            target.bind()
            var captured = false
            for (i in 0 until n) {
                val type = shown[i]
                val cell = cells[type.ordinal]
                if (cell < 0 || !due && !fresh[i]) continue
                captured = render(cards[type.ordinal]!!, cell % COLS * width, cell / COLS * height, width, height, captured)
                cellOwner[cell] = type
            }
            return target.texture
        } catch (e: LinkageError) {
            fail(e)
            return -1
        } catch (e: RuntimeException) {
            fail(e)
            return -1
        } finally {
            end()
            timed(start)
        }
    }

    private fun timed(start: Long) {
        val ms = (System.nanoTime() - start).toFloat() / 1000000.0f
        drawMillis = if (drawMillis == 0.0f) ms else drawMillis + (ms - drawMillis) * 0.1f
        ++draws
    }

    fun drawMillisForTest(): Float = drawMillis

    fun drawsForTest(): Long = draws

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

    fun drawBig(type: AmbientStyle, w: Int, h: Int, day: Boolean): Int {
        if (failed) return -1
        val width = Math.max(16, Math.min(2048, w))
        val height = Math.max(16, Math.min(2048, h))
        val existing = big?.takeIf { it.type == type }
        val fresh = existing == null
        val sc = existing ?: Scene(type, bigEnv).also { big = it }
        sc.dark = !day
        sc.night = !day && nightOnCard(type)
        sync(sc)
        warm(sc)
        val previousTarget = bigTarget
        if (previousTarget != null && (previousTarget.width != width || previousTarget.height != height)) {
            GlTarget.delete(previousTarget)
            bigTarget = null
        }
        val now = ClientClock.nanos()
        val due = now - bigDrawn >= FRAME
        val currentTarget = bigTarget
        if (!due && !fresh && currentTarget != null) return currentTarget.texture
        if (due) {
            val ticks = advance(now)
            for (k in 0 until ticks) {
                tickWind()
                ++bigEnv.tickCount
                tickScene(sc, false, false)
            }
            bigDrawn = now
        }
        val start = System.nanoTime()
        if (!begin()) return -1
        try {
            val target = bigTarget ?: GlTarget.create(width, height, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                .also { bigTarget = it }
            if (target == null) {
                fail(null)
                return -1
            }
            target.bind()
            render(sc, 0, 0, width, height, false)
            return target.texture
        } catch (e: LinkageError) {
            fail(e)
            return -1
        } catch (e: RuntimeException) {
            fail(e)
            return -1
        } finally {
            end()
            timed(start)
        }
    }

    fun bigCountForTest(): Int = big?.twin?.count() ?: 0

    fun bigPresenceForTest(): Float = big?.twin?.presence ?: 0.0f

    fun cardCountForTest(type: AmbientStyle): Int = cards[type.ordinal]?.twin?.count() ?: 0

    fun twinSettingForTest(type: AmbientStyle, bigOne: Boolean, id: String?): String? {
        val sc = (if (bigOne) big?.takeIf { it.type == type } else cards[type.ordinal]) ?: return null
        for (s in sc.twin.getSettings()) {
            if (s.id == id) return s.toJson().toString()
        }
        return null
    }

    fun windSpeedForTest(): Float = wind.speed

    private fun begin(): Boolean {
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        save.save()
        GL20.glUseProgram(0)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        Textures.ensureAmbienceLoaded()
        return true
    }

    private fun end() {
        save.restore()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.popMatrix()
    }

    private fun fail(e: Throwable?) {
        failed = true
        if (e != null) {
            Core.LOG.warn("Ambience's previews are off: they could not be drawn", e)
        } else {
            Core.LOG.warn("Ambience's previews are off: no offscreen target could be made here")
        }
    }

    private fun render(sc: Scene, vx: Int, vy: Int, vw: Int, vh: Int, captured: Boolean): Boolean {
        GlStateManager.viewport(vx, vy, vw, vh)
        backdrop(sc.dark)
        lens(vw, vh)
        ground(sc.dark)
        if (sc.dark) {
            groundEdge(vh)
            lens(vw, vh)
        }
        if (!captured) {
            camera.captureModelView()
            frustum.capture()
        }
        val env = sc.env
        light(sc)
        env.cam = camera
        env.frustum = frustum
        env.partialTicks = tickAccum
        env.eyeX = CAM_X
        env.viewX = CAM_X
        env.eyeY = EYE
        env.viewY = EYE
        env.eyeZ = CAM_Z
        env.viewZ = CAM_Z
        env.frameDt = frameDt
        env.time = time
        env.skyPass = true
        env.fogColor = if (sc.dark) -15723493 else DAY_HORIZON
        RenderState.begin()
        try {
            Vfx.setCamera(camera)
            val style = sc.twin
            if (!style.spec.volume) {
                if (style.presence > 0.0f) style.drawSky(env)
            } else if (style.count() > 0) {
                style.draw(env)
            }
            Vfx.flush()
        } finally {
            RenderState.end()
        }
        return true
    }

    private inner class Scene(val type: AmbientStyle, val env: AmbientEnv) {
        val twin = type.create(module)
        var version = -1
        var dark = true
        var night = false
        var warmed = false

        init {
            twin.getSettings()
        }
    }

    private companion object {
        const val COLS = 4
        const val ROWS = 4
        const val CELLS = 16
        const val FRAME = 33000000L
        const val GROUND = 64.0
        const val EYE = 65.62
        const val CAM_X = 0.5
        const val CAM_Z = 0.5
        const val PITCH = 12.0f
        const val FOV = 48.0f
        const val CARD_RADIUS = 11.0f
        const val BIG_RADIUS = 16.0f
        const val CARD_CAP = 260
        const val BIG_CAP = 1400
        const val CARD_DENSITY = 2.8f
        const val BIG_DENSITY = 3.2f
        const val WARM_TICKS = 70
        const val DAY_TOP = -13873268
        const val DAY_HORIZON = -6440486
        const val DAY_GROUND = -12820940
        const val DAY_FAR = -7428724
        val MATRIX = BufferUtils.createFloatBuffer(16)
        val EDGE_Y = edgeY()

        fun previewEnv(radius: Float, cap: Int) = AmbientEnv().apply {
            preview = true
            flatGround = GROUND
            this.radius = radius
            previewCap = cap
            previewFar = 64.0f
            camX = CAM_X
            camY = EYE
            camZ = CAM_Z
            outdoorsOnly = true
            dayCycle = true
            globalAlpha = 1.0f
            fogStart = 1.0e9f
            fogEnd = 2.0e9f
        }

        fun light(sc: Scene) {
            sc.env.daylight = if (sc.night) 0.0f else 1.0f
            sc.env.light = if (sc.night) 0.36f else 1.0f
        }

        fun lens(vw: Int, vh: Int) {
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            perspective(FOV, vw.toFloat() / vh.toFloat(), 0.05f, 400.0f)
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.rotate(-PITCH, 1.0f, 0.0f, 0.0f)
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

        fun backdrop(dark: Boolean) {
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.disableTexture2D()
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.disableLighting()
            GlStateManager.disableFog()
            GlStateManager.shadeModel(GL11.GL_SMOOTH)
            GlStateManager.disableBlend()
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            if (dark) {
                val n = 8
                val row = n + 1
                val colors = PreviewBackdrop.corners(false)
                for (j in 0 until n) {
                    val y0 = -1.0f + 2.0f * j.toFloat() / n.toFloat()
                    val y1 = -1.0f + 2.0f * (j + 1).toFloat() / n.toFloat()
                    for (i in 0 until n) {
                        val x0 = -1.0f + 2.0f * i.toFloat() / n.toFloat()
                        val x1 = -1.0f + 2.0f * (i + 1).toFloat() / n.toFloat()
                        color(wr.pos(x0.toDouble(), y0.toDouble(), 0.0), colors[j * row + i])
                        color(wr.pos(x1.toDouble(), y0.toDouble(), 0.0), colors[j * row + i + 1])
                        color(wr.pos(x1.toDouble(), y1.toDouble(), 0.0), colors[(j + 1) * row + i + 1])
                        color(wr.pos(x0.toDouble(), y1.toDouble(), 0.0), colors[(j + 1) * row + i])
                    }
                }
            } else {
                val hy = (-Math.tan(Math.toRadians(12.0)) / Math.tan(Math.toRadians(24.0))).toFloat().toDouble()
                color(wr.pos(-1.0, hy, 0.0), DAY_HORIZON)
                color(wr.pos(1.0, hy, 0.0), DAY_HORIZON)
                color(wr.pos(1.0, 1.0, 0.0), DAY_TOP)
                color(wr.pos(-1.0, 1.0, 0.0), DAY_TOP)
                color(wr.pos(-1.0, -1.0, 0.0), DAY_HORIZON)
                color(wr.pos(1.0, -1.0, 0.0), DAY_HORIZON)
                color(wr.pos(1.0, hy, 0.0), DAY_HORIZON)
                color(wr.pos(-1.0, hy, 0.0), DAY_HORIZON)
            }
            t.draw()
            GlStateManager.enableTexture2D()
        }

        fun ground(dark: Boolean) {
            val near: Int
            val far: Int
            val mid: Int
            if (dark) {
                near = ColorUtil.shade(-15065305, 0.85f)
                far = -15065305
                mid = -15065305
            } else {
                near = DAY_GROUND
                far = DAY_FAR
                mid = ColorUtil.lerp(near, far, 0.35f)
            }
            val y = (-1.62f).toDouble()
            GlStateManager.disableTexture2D()
            GlStateManager.disableBlend()
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            color(wr.pos(-400.0, y, 2.0), near)
            color(wr.pos(400.0, y, 2.0), near)
            color(wr.pos(400.0, y, -30.0), mid)
            color(wr.pos(-400.0, y, -30.0), mid)
            color(wr.pos(-400.0, y, -30.0), mid)
            color(wr.pos(400.0, y, -30.0), mid)
            color(wr.pos(400.0, y, -390.0), far)
            color(wr.pos(-400.0, y, -390.0), far)
            t.draw()
            GlStateManager.enableTexture2D()
        }

        fun edgeY(): Float {
            val p = Math.toRadians(12.0)
            val y = -1.6200000000000045
            val z = -390.0
            val ry = y * Math.cos(p) + z * Math.sin(p)
            val rz = -y * Math.sin(p) + z * Math.cos(p)
            return (ry / -rz / Math.tan(Math.toRadians(24.0))).toFloat()
        }

        fun groundEdge(vh: Int) {
            val px = 2.0f / vh.toFloat()
            val top = EDGE_Y
            val line = top - px
            val bottom = top - 3.0f * px
            val edge = PreviewBackdrop.groundEdge()
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.disableTexture2D()
            GlStateManager.disableBlend()
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            color(wr.pos(-1.0, line.toDouble(), 0.0), edge)
            color(wr.pos(1.0, line.toDouble(), 0.0), edge)
            color(wr.pos(1.0, top.toDouble(), 0.0), edge)
            color(wr.pos(-1.0, top.toDouble(), 0.0), edge)
            color(wr.pos(-1.0, bottom.toDouble(), 0.0), -15065305)
            color(wr.pos(1.0, bottom.toDouble(), 0.0), -15065305)
            color(wr.pos(1.0, line.toDouble(), 0.0), edge)
            color(wr.pos(-1.0, line.toDouble(), 0.0), edge)
            t.draw()
            GlStateManager.enableTexture2D()
        }

        fun color(wr: WorldRenderer, argb: Int) {
            wr.color(argb shr 16 and 0xff, argb shr 8 and 0xff, argb and 0xff, argb ushr 24 and 0xff).endVertex()
        }
    }
}
