/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.PreviewBackdrop
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class TrailPreviews(private val module: TrailsModule, private val throwing: Boolean = false) {
    private val cards = arrayOfNulls<TrailPreview>(TrailStyle.entries.size)
    private var big: TrailPreview? = null
    private val one = arrayOfNulls<TrailStyleBase>(1)
    private val bigStyles = arrayOfNulls<TrailStyleBase>(3)
    @JvmField var view = View.ORBIT
    @JvmField var day = false
    @JvmField var showOther = false
    private var bigOther: TrailPreview? = null
    @JvmField var orbitYaw = 35.0f
    @JvmField var orbitPitch = 24.0f
    @JvmField var draggedAt = 0L
    private var behindYaw = Float.NaN
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private var bigTarget: GlTarget? = null
    private var cellW = 0
    private var cellH = 0
    private val cellOwner = arrayOfNulls<TrailStyle>(CELLS)
    private val cellTaken = BooleanArray(CELLS)
    private val fresh = BooleanArray(CELLS)
    private var cardsDrawn = 0L
    private var bigDrawn = 0L
    private var failed = false
    private var drawMillis = 0.0f
    private val body = BodyProxy.Snapshot()
    private val otherBody = BodyProxy.Snapshot()
    private val parts = BodyProxy.newParts()
    private val look = BodyProxy.Look()

    fun big(): TrailPreview =
        big ?: TrailPreview(module, TrailPreview.Path.FIGURE_EIGHT, BIG_SIZE).also { big = it }

    fun drawCards(shown: List<TrailStyle>, w: Int, h: Int, cells: IntArray): Int {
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
        val now = ClientClock.nanos()
        val due = now - cardsDrawn >= FRAME
        var anyFresh = false
        for (i in 0 until n) anyFresh = anyFresh or fresh[i]
        val existing = atlas
        if (!due && !anyFresh && existing != null) return existing.texture
        val dt = elapsed(now, cardsDrawn)
        for (i in 0 until n) {
            val type = shown[i]
            val style = module.getStyle(type)
            one[0] = style
            val card = cards[type.ordinal] ?: newCard(type, style).also {
                cards[type.ordinal] = it
                warm(it, one, 1)
            }
            if (due) card.step(dt, one, 1)
        }
        if (due) cardsDrawn = now
        val start = System.nanoTime()
        begin()
        try {
            val buffer = atlas ?: GlTarget.create(width * COLS, height * ROWS, GL11.GL_RGBA8, GL11.GL_RGBA, true, true)
                .also { atlas = it }
            if (buffer == null) return fail(null)
            buffer.bind()
            prepareBody()
            for (i in 0 until n) {
                val type = shown[i]
                val cell = cells[type.ordinal]
                if (cell < 0 || !due && !fresh[i]) continue
                val style = module.getStyle(type)
                one[0] = style
                GlStateManager.viewport(cell % COLS * width, cell / COLS * height, width, height)
                val slate = module.drawsDark(style)
                if (throwing) scene(cards[type.ordinal]!!, null, one, 1, width, height, false, slate, CARD_FOV, THROW_DISTANCE, 0.0f, 12.0f, 0.0, THROW_HEIGHT, 0.0)
                else scene(cards[type.ordinal]!!, null, one, 1, width, height, false, slate, CARD_FOV, 6.6f, -35.0f, 30.0f, 0.0, 0.6, 0.0)
                cellOwner[cell] = type
            }
            return buffer.texture
        } catch (e: LinkageError) {
            return fail(e)
        } catch (e: RuntimeException) {
            return fail(e)
        } finally {
            end()
            timed(start)
        }
    }

    private fun newCard(type: TrailStyle, style: TrailStyleBase): TrailPreview {
        if (throwing) return TrailPreview(module, TrailPreview.Path.FIGURE_EIGHT, THROW_SIZE, false, 0.0, type.ordinal, ThrowDemo.OFTEN).also { it.move = TrailPreview.Move.THROW }
        return TrailPreview(module, TrailPreview.Path.LOOP, CARD_RADIUS).also {
            if (style.sprintOnly()) it.move = TrailPreview.Move.SPRINT
        }
    }

    private fun assignCells(shown: List<TrailStyle>, n: Int, cells: IntArray) {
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
        out[0] = cx / aw
        out[2] = (cx + cellW) / aw
        out[1] = (cy + cellH) / ah
        out[3] = cy / ah
        return out
    }

    fun cardForTest(type: TrailStyle): TrailPreview? = cards[type.ordinal]

    fun drawMillisForTest(): Float = drawMillis

    fun drawBig(w: Int, h: Int): Int {
        if (failed) return -1
        val width = Math.max(16, Math.min(2048, w))
        val height = Math.max(16, Math.min(2048, h))
        val sc = big()
        val throwing = sc.move == TrailPreview.Move.THROW
        val count = if (throwing) module.shotStyles(bigStyles) else module.runningStyles(bigStyles)
        val existing = bigTarget
        if (existing != null && (existing.width != width || existing.height != height)) {
            GlTarget.delete(existing)
            bigTarget = null
        }
        val now = ClientClock.nanos()
        val current = bigTarget
        if (now - bigDrawn < FRAME && current != null) return current.texture
        val dt = elapsed(now, bigDrawn)
        stepBig(sc, count, dt)
        val other = if (showOther && !throwing) updateOther(sc, count, dt) else null
        bigDrawn = now
        var fx = 0.0
        var fy = 0.85
        var fz = 0.0
        val yaw: Float
        val pitch: Float
        val dist: Float
        when (view) {
            View.SIDE -> {
                yaw = 0.0f
                pitch = 18.0f
                dist = 9.6f
            }
            View.BEHIND -> {
                val target = sc.bodyYaw + 180.0f
                if (behindYaw.isNaN()) behindYaw = target
                val d = wrap(target - behindYaw)
                behindYaw += d * Math.min(1.0f, dt * 4.0f)
                yaw = behindYaw
                pitch = 18.0f
                dist = 5.4f
                fx = sc.x
                fy = 1.0 + sc.y * 0.5
                fz = sc.z
            }
            View.ORBIT -> {
                if (now - draggedAt > 2_500_000_000L) orbitYaw += dt * 12.0f
                yaw = orbitYaw
                pitch = orbitPitch
                dist = 10.0f
            }
        }
        if (view != View.BEHIND) behindYaw = Float.NaN
        val start = System.nanoTime()
        begin()
        try {
            val buffer = bigTarget ?: GlTarget.create(width, height, GL11.GL_RGBA8, GL11.GL_RGBA, true, true)
                .also { bigTarget = it }
            if (buffer == null) return fail(null)
            buffer.bind()
            prepareBody()
            var slate = false
            for (i in 0 until count) slate = slate or module.drawsDark(bigStyles[i])
            scene(sc, other, bigStyles, count, width, height, day, slate, BIG_FOV, dist, yaw, pitch, fx, fy, fz)
            return buffer.texture
        } catch (e: LinkageError) {
            return fail(e)
        } catch (e: RuntimeException) {
            return fail(e)
        } finally {
            end()
            timed(start)
        }
    }

    private fun stepBig(preview: TrailPreview, count: Int, dt: Float) {
        if (preview.clock() == 0.0) warm(preview, bigStyles, count)
        else preview.step(dt, bigStyles, count)
    }

    private fun updateOther(sc: TrailPreview, count: Int, dt: Float): TrailPreview {
        val other = bigOther ?: TrailPreview(module, TrailPreview.Path.FIGURE_EIGHT, BIG_SIZE, true, Math.PI)
            .also { bigOther = it }
        other.move = sc.move
        other.trail.teamColor = if (module.otherColor.get() == TrailsModule.OtherColor.TEAM) DEMO_TEAM else 0
        stepBig(other, count, dt)
        return other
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
            Core.LOG.warn("Trails' previews are off: they could not be drawn", error)
        } else {
            Core.LOG.warn("Trails' previews are off: no offscreen target could be made here")
        }
        return -1
    }

    private fun timed(start: Long) {
        val ms = (System.nanoTime() - start).toFloat() / 1_000_000.0f
        drawMillis = if (drawMillis == 0.0f) ms else drawMillis + (ms - drawMillis) * 0.1f
    }

    private fun prepareBody() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val id = if (player != null) player.uniqueID else mc.session.profile.id
        val skin = SkinHooks.ownSkin()
        val slim = SkinHooks.ownSlim()
        val b = body
        b.skin = skin
        b.cape = null
        b.slim = slim
        for (i in 0 until 4) b.armor[i] = null
        b.held = null
        b.entity = null
        b.name = mc.session.username
        b.id = id
        b.entityId = -3
        b.vz = 0.0
        b.vy = 0.0
        b.vx = 0.0
        b.light = 0xF000F0
        b.valid = true
        val o = otherBody
        o.slim = !slim
        o.skin = if (o.slim) ALEX else DefaultPlayerSkin.getDefaultSkinLegacy()
        o.cape = null
        for (i in 0 until 4) o.armor[i] = null
        o.held = null
        o.entity = null
        o.name = "Other player"
        o.id = null
        o.entityId = -4
        o.vz = 0.0
        o.vy = 0.0
        o.vx = 0.0
        o.light = 0xF000F0
        o.valid = true
    }

    private fun scene(
        sc: TrailPreview, other: TrailPreview?, styles: Array<TrailStyleBase?>, count: Int,
        vw: Int, vh: Int, day: Boolean, slate: Boolean, fov: Float,
        dist: Float, yaw: Float, pitch: Float, fx: Double, fy: Double, fz: Double,
    ) {
        backdrop(day, slate)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        perspective(fov, vw.toFloat() / vh, 0.05f, 100.0f)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -dist)
        GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
        GlStateManager.translate(-fx, -fy, -fz)
        RenderState.begin()
        try {
            Vfx.setCamera(sc.frame.cam)
            sc.frame.cam.captureModelView()
            platform(sc, day)
            if (other != null) shadow(other)
            figure(body, sc)
            if (other != null) figure(otherBody, other)
            if (sc.move == TrailPreview.Move.THROW) thrown(sc)
        } finally {
            RenderState.end()
        }
        val scale = 1.0 / Math.tan(Math.toRadians(fov.toDouble()) / 2.0)
        sc.render(styles, count, vh.toFloat(), scale)
        other?.render(styles, count, vh.toFloat(), scale)
    }

    private fun figure(b: BodyProxy.Snapshot, sc: TrailPreview) {
        b.pose.mannequin((sc.clock() * 20.0).toFloat(), b.slim, sc.y)
        b.pose.x = sc.x
        b.pose.z = sc.z
        b.pose.bodyYaw = sc.bodyYaw
        b.pose.limbSwing = sc.limbSwing
        b.pose.limbSwingAmount = sc.limbAmount
        b.pose.sneaking = sc.sneaking
        b.pose.swingProgress = sc.swing
        BodyProxy.rest(b, parts)
        look.reset()
        look.lightmap = false
        look.cape = false
        BodyProxy.draw(b, parts, look, 0.0, 0.0, 0.0)
        Vfx.flush()
    }

    private fun thrown(sc: TrailPreview) {
        val cam = sc.frame.cam
        RenderState.translucent(true)
        for (i in 0 until sc.throws.size) {
            val t = sc.throws.shot(i)
            if (!t.trail.flying) continue
            val right = t.vx * cam.rightX + t.vy * cam.rightY
            val up = t.vx * cam.upX + t.vy * cam.upY
            val turn = if (t.kind == ShotKind.ARROW) (Math.atan2(up, right) - Math.PI / 4.0).toFloat() else 0.0f
            Vfx.sprite(pictureOf(t.kind), t.x, t.y, 0.0, 0.42, turn, -1)
        }
        Vfx.flush()
    }

    private fun pictureOf(kind: ShotKind): Int {
        val textures = Minecraft.getMinecraft().textureManager
        val place = ResourceLocation("textures/items/" + kind.picture + ".png")
        if (textures.getTexture(place) == null) {
            textures.bindTexture(place)
            Vfx.resetTextureBinding()
        }
        return textures.getTexture(place).glTextureId
    }

    enum class View { SIDE, BEHIND, ORBIT }

    companion object {
        private const val COLS = 6
        private const val ROWS = 4
        private const val CELLS = COLS * ROWS
        private const val FRAME = 33_000_000L
        private const val CARD_RADIUS = 1.1f
        private const val THROW_SIZE = 2.0f
        private const val THROW_DISTANCE = 6.3f
        private const val THROW_HEIGHT = 0.95
        private const val BIG_SIZE = 2.4f
        private const val CARD_FOV = 36.0f
        private const val BIG_FOV = 34.0f
        private const val DAY_TOP = -13740654
        private const val DAY_HORIZON = -5651230
        private const val DAY_PLATFORM = -9801604
        private const val DAY_RIM = -7696228
        const val DEMO_TEAM = -43691
        private val MATRIX = BufferUtils.createFloatBuffer(16)
        private val ALEX = ResourceLocation("textures/entity/alex.png")

        private fun elapsed(now: Long, previous: Long): Float =
            if (previous == 0L) 0.0f else Math.min(0.1f, (now - previous).toFloat() / 1.0E9f)

        private fun warm(sc: TrailPreview, styles: Array<TrailStyleBase?>, count: Int) {
            repeat(45) { sc.step(0.033333335f, styles, count) }
        }

        private fun wrap(degrees: Float): Float {
            val d = degrees % 360.0f
            return when {
                d > 180.0f -> d - 360.0f
                d < -180.0f -> d + 360.0f
                else -> d
            }
        }

        private fun perspective(fovY: Float, aspect: Float, near: Float, far: Float) {
            val f = (1.0 / Math.tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
            MATRIX.clear()
            MATRIX.put(f / aspect).put(0.0f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(f).put(0.0f).put(0.0f)
            MATRIX.put(0.0f).put(0.0f).put((far + near) / (near - far)).put(-1.0f)
            MATRIX.put(0.0f).put(0.0f).put(2.0f * far * near / (near - far)).put(0.0f)
            MATRIX.flip()
            GlStateManager.multMatrix(MATRIX)
        }

        private fun backdrop(day: Boolean, slate: Boolean) {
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
            if (day) {
                Vfx.quad(-1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, -1.0, 1.0, -1.0, -1.0, 1.0, DAY_TOP, DAY_TOP, DAY_HORIZON, DAY_HORIZON)
            } else {
                val n = 8
                val row = n + 1
                val c = PreviewBackdrop.corners(slate)
                for (j in 0 until n) {
                    val y0 = (-1.0f + 2.0f * j / n).toDouble()
                    val y1 = (-1.0f + 2.0f * (j + 1) / n).toDouble()
                    for (i in 0 until n) {
                        val x0 = (-1.0f + 2.0f * i / n).toDouble()
                        val x1 = (-1.0f + 2.0f * (i + 1) / n).toDouble()
                        Vfx.quad(x0, y1, 1.0, x1, y1, 1.0, x1, y0, 1.0, x0, y0, 1.0, c[(j + 1) * row + i], c[(j + 1) * row + i + 1], c[j * row + i + 1], c[j * row + i])
                    }
                }
            }
            Vfx.flush()
            GlStateManager.depthFunc(GL11.GL_LEQUAL)
        }

        private fun platform(sc: TrailPreview, day: Boolean) {
            RenderState.translucent(true)
            val fill = if (day) DAY_PLATFORM else -15065305
            val rim = if (day) DAY_RIM else PreviewBackdrop.groundEdge()
            val radius = sc.pathSize() + 0.9
            val rimIn = radius - 0.12
            val seg = 40
            for (i in 0 until seg) {
                val a0 = i * Math.PI * 2.0 / seg
                val a1 = (i + 1) * Math.PI * 2.0 / seg
                val c0 = Math.cos(a0)
                val s0 = Math.sin(a0)
                val c1 = Math.cos(a1)
                val s1 = Math.sin(a1)
                if (sc.figureEight()) {
                    Vfx.triangle(0.0, 0.0, 0.0, c0 * radius, 0.0, s0 * radius * 0.6, c1 * radius, 0.0, s1 * radius * 0.6, fill, fill, fill)
                    Vfx.quad(c0 * rimIn, 0.001, s0 * rimIn * 0.6, c0 * radius, 0.001, s0 * radius * 0.6, c1 * radius, 0.001, s1 * radius * 0.6, c1 * rimIn, 0.001, s1 * rimIn * 0.6, rim, rim, rim, rim)
                } else {
                    Vfx.triangle(0.0, 0.0, 0.0, c0 * radius, 0.0, s0 * radius, c1 * radius, 0.0, s1 * radius, fill, fill, fill)
                    Vfx.quad(c0 * rimIn, 0.001, s0 * rimIn, c0 * radius, 0.001, s0 * radius, c1 * radius, 0.001, s1 * radius, c1 * rimIn, 0.001, s1 * rimIn, rim, rim, rim, rim)
                }
            }
            Vfx.flush()
            shadow(sc)
        }

        private fun shadow(sc: TrailPreview) {
            RenderState.translucent(false)
            val lift = Math.max(0.0, sc.y).toFloat()
            Vfx.flatSprite(Textures.GLOW, sc.x, 0.004, sc.z, 0.55 * (1.0 - lift * 0.25), 0.0, (120.0f * (1.0f - lift * 0.4f)).toInt() shl 24)
            Vfx.flush()
        }
    }
}
