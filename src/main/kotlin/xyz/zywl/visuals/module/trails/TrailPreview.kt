/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.FxPasses
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting

class TrailPreview internal constructor(
    private val module: TrailsModule,
    private val path: Path,
    private val size: Float,
    other: Boolean,
    private val startAt: Double,
    turn: Int = 0,
    every: Double = ThrowDemo.SELDOM,
) {
    constructor(module: TrailsModule, path: Path, size: Float) : this(module, path, size, false, 0.0)

    @JvmField val trail = PlayerTrail(if (other) -2 else -1, !other)
    @JvmField val frame = TrailFrame()
    @JvmField var move = Move.WALK
    private var clock = 0.0
    private var t = startAt
    private var speed = 0.0f
    private var jumpStart = -1.0
    private var nextJump = 0.6
    private var updates = 0L
    @JvmField var x = 0.0
    @JvmField var y = 0.0
    @JvmField var z = 0.0
    @JvmField var bodyYaw = 0.0f
    @JvmField var limbSwing = 0.0f
    @JvmField var limbAmount = 0.0f
    @JvmField var sneaking = false
    @JvmField var swing = 0.0f
    internal val throws = ThrowDemo(module, size * 0.92, turn, every)
    private var throwing = false
    private val items = ArrayList<PreviewItem>()
    private var itemPool = emptyArray<PreviewItem?>()

    init {
        frame.preview = true
        frame.fog = false
        frame.pieceCapacity = 160
        place()
    }

    fun restart() {
        trail.reset()
        frame.clearPieces(null)
        clock = 0.0
        t = startAt
        speed = 0.0f
        jumpStart = -1.0
        nextJump = 0.6
        throwing = false
        place()
    }

    fun clock(): Double = clock

    fun pathSize(): Float = size

    fun figureEight(): Boolean = path == Path.FIGURE_EIGHT

    fun step(dt: Float, styles: Array<TrailStyleBase?>, count: Int) {
        if (dt <= 0.0f) return
        val clampedDt = Math.min(dt, 0.1f)
        clock += clampedDt
        if (throwing != (move == Move.THROW)) changeAct()
        if (throwing) {
            throwStep(clampedDt, styles, count)
            return
        }
        val target = move.speed
        val rate = 14.0f * clampedDt
        speed += Math.max(-rate, Math.min(rate, target - speed))
        advancePath((speed * clampedDt).toDouble())
        val jy = jumpHeight()
        val oldX = x
        val oldY = y
        val oldZ = z
        place()
        y = jy
        sneaking = move == Move.SNEAK
        val amount = Math.min(1.0f, 4.0f * speed / 20.0f)
        limbAmount += (amount - limbAmount) * Math.min(1.0f, clampedDt * 8.0f)
        limbSwing += limbAmount * clampedDt * 20.0f
        updatePose()
        val dx = x - oldX
        val dy = y - oldY
        val dz = z - oldZ
        val perTick = Math.sqrt(dx * dx + dy * dy + dz * dz) / clampedDt * 0.05
        val state = (if (jumpStart >= 0.0) 0 else 1) or (if (move == Move.SPRINT) 2 else 0) or (if (sneaking) 4 else 0)
        module.advance(trail, true, perTick, false, state, clock, clampedDt, styles, count, ++updates)
        frame.dt = clampedDt
        frame.now = clock
        for (k in 0 until count) styles[k]!!.update(frame)
    }

    private fun changeAct() {
        throwing = move == Move.THROW
        trail.reset()
        frame.clearPieces(null)
        throws.restart(clock)
        t = -Math.PI / 2.0
        speed = 0.0f
        limbAmount = 0.0f
        swing = 0.0f
        sneaking = false
        jumpStart = -1.0
        y = 0.0
        place()
        if (throwing) {
            x = throws.startX
            z = 0.0
            bodyYaw = ThrowDemo.FACING
        }
    }

    private fun throwStep(dt: Float, styles: Array<TrailStyleBase?>, count: Int) {
        throws.step(clock, dt, styles, count)
        swing = throws.swing
        frame.dt = dt
        frame.now = clock
        for (k in 0 until count) styles[k]!!.update(frame)
    }

    private fun jumpHeight(): Double {
        if (move == Move.JUMP && speed > 1.0f && jumpStart < 0.0 && clock >= nextJump) jumpStart = clock
        if (jumpStart >= 0.0) {
            val u = (clock - jumpStart) / 0.6
            if (u >= 1.0) {
                jumpStart = -1.0
                nextJump = clock + 0.4
            } else {
                return 5.0 * u * (1.0 - u)
            }
        }
        return 0.0
    }

    private fun updatePose() {
        val pose = trail.pose
        pose.x = x
        pose.y = y
        pose.z = z
        pose.bodyYaw = bodyYaw
        pose.sneaking = sneaking
        pose.riding = false
        pose.other = false
        pose.limbSwing = limbSwing
        pose.limbAmount = limbAmount
        pose.swing = 0.0f
        pose.pitch = 0.0f
        pose.age = (clock * 20.0).toFloat()
        pose.held = 0
    }

    fun render(styles: Array<TrailStyleBase?>, count: Int, viewportHeight: Float, projectionScaleY: Double) {
        val f = frame
        RenderState.begin()
        try {
            f.cam.captureModelView()
            Vfx.setCamera(f.cam)
            f.viewZ = 0.0
            f.viewY = 0.0
            f.viewX = 0.0
            f.eyeX = f.cam.posX
            f.eyeY = f.cam.posY
            f.eyeZ = f.cam.posZ
            f.colorTime = ColorSetting.clock()
            f.nearOuter = 0.0f
            f.pixelsPerBlock = (viewportHeight * projectionScaleY * 0.5).toFloat()
            var passStyles = 0
            for (k in 0 until count) {
                val style = styles[k]!!
                if (style.passes() != 0) {
                    ++passStyles
                    continue
                }
                if (throwing) {
                    for (i in 0 until throws.size) module.draw(f, throws.shot(i).trail, style, clock, 1.0f)
                } else {
                    module.draw(f, trail, style, clock, 1.0f)
                }
                style.renderPieces(f)
                RenderState.additive()
            }
            if (passStyles > 0) {
                items.clear()
                for (k in 0 until count) {
                    val style = styles[k]!!
                    if (style.passes() == 0) continue
                    if (throwing) {
                        for (i in 0 until throws.size) items.add(item(items.size, style, throws.shot(i).trail))
                    } else {
                        items.add(item(items.size, style, trail))
                    }
                    items.add(item(items.size, style, null))
                }
                FxPasses.drawNow(items)
            }
        } finally {
            RenderState.end()
        }
    }

    private fun item(i: Int, style: TrailStyleBase, of: PlayerTrail?): PreviewItem {
        if (i >= itemPool.size) itemPool = itemPool.copyOf(i + 4)
        val entry = itemPool[i] ?: PreviewItem().also { itemPool[i] = it }
        entry.style = style
        entry.trail = of
        return entry
    }

    private fun advancePath(ds: Double) {
        if (path == Path.LOOP) {
            t += ds / size
            return
        }
        val sub = ds / 4.0
        repeat(4) {
            val vx = size * Math.cos(t)
            val vz = size * Math.cos(2.0 * t)
            t += sub / Math.max(0.2, Math.sqrt(vx * vx + vz * vz))
        }
    }

    private fun place() {
        val tx: Double
        val tz: Double
        if (path == Path.LOOP) {
            x = size * Math.sin(t)
            z = size * Math.cos(t)
            tx = Math.cos(t)
            tz = -Math.sin(t)
        } else {
            x = size * Math.sin(t)
            z = size * Math.sin(t) * Math.cos(t)
            tx = Math.cos(t)
            tz = Math.cos(2.0 * t)
        }
        bodyYaw = Math.toDegrees(Math.atan2(-tx, tz)).toFloat()
    }

    enum class Path { LOOP, FIGURE_EIGHT }

    enum class Move(@JvmField val speed: Float) {
        WALK(4.3f),
        SPRINT(5.6f),
        JUMP(4.3f),
        SNEAK(1.3f),
        STOP(0.0f),
        THROW(0.0f),
    }

    private inner class PreviewItem : PassItem {
        lateinit var style: TrailStyleBase
        var trail: PlayerTrail? = null

        override fun passes(): Int = style.passes()

        override fun drawPass(pass: FxPass) {
            module.drawInPass(frame, trail, style, clock, pass)
        }

        override fun passDistanceSq(): Double = 0.0
    }
}
