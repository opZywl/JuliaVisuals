/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.min
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx

internal class OutlineStage(private val module: BlockOutlineModule) {
    private val camera = Camera()
    private val motion = BoxMotion()
    private val look = OutlineLook()
    private var shape = SampleBlock.BLOCK
    private var clock = 2.0
    private var digging = -1.0f
    private var gone = 0.0f
    private var burst: Burst? = null

    val view: PreviewStage
        get() = shape.stage

    fun run(index: Int) {
        if (index < SampleBlock.values().size) {
            shape = SampleBlock.values()[index]
            digging = -1.0f
            gone = 0.0f
        } else if (gone <= 0.0f) {
            digging = 0.0f
        }
    }

    fun restart() {
        motion.clear()
        digging = -1.0f
        gone = 0.0f
        burst = null
    }

    fun draw(dt: Float) {
        val style = module.selected
        clock += dt * style.pace()
        dig(dt)
        motion.step(dt, if (gone > 0.0f) null else shape.box, shape.ordinal.toLong(), module.between.get(), module.slide.getFloat())
        if (burst?.step(dt) == false) burst = null
        Textures.ensureLoaded()
        RenderState.begin()
        try {
            camera.captureModelView()
            Vfx.setCamera(camera)
            if (gone <= 0.0f) shape.draw(0.92f)
            for (ghost in motion.leaving) paint(style, ghost.box, ghost.alpha, 1.0f, ghost.seed)
            burst?.let {
                look.reset()
                module.dress(look)
                it.place(look, 0.0, 0.0, 0.0)
                finish(style)
            }
            if (motion.alpha > 0.0f) paint(style, motion.box, motion.alpha, motion.grown, motion.seed)
            RenderState.additive()
        } finally {
            RenderState.end()
        }
    }

    private fun dig(dt: Float) {
        if (gone > 0.0f) {
            gone -= dt
            return
        }
        if (digging < 0.0f) return
        digging += dt / DIG_SECONDS
        if (digging < 1.0f) return
        digging = -1.0f
        gone = GONE_SECONDS
        if (module.burst.get()) burst = Burst(shape.box, motion.seed)
        motion.drop()
    }

    private fun paint(style: OutlineStyle, b: DoubleArray, alpha: Float, grown: Float, seed: Float) {
        look.reset()
        module.dress(look)
        look.place(b[0], b[1], b[2], b[3], b[4], b[5])
        look.opacity *= alpha
        look.grown = grown
        look.seed = seed
        look.broken = if (digging < 0.0f) 0.0f else min(1.0f, digging)
        finish(style)
    }

    private fun finish(style: OutlineStyle) {
        look.seenFrom(camera.posX, camera.posY, camera.posZ)
        OutlineBrush.wander(look)
        OutlineBrush.draw(style, look, clock)
    }

    companion object {
        private const val DIG_SECONDS = 1.3f
        private const val GONE_SECONDS = 0.7f

        @JvmField
        val CHIPS: Array<String> = (SampleBlock.values().map { it.title } + "Break").toTypedArray()

        fun tip(index: Int): String = if (index < SampleBlock.values().size) SampleBlock.values()[index].about else "See what happens while a block breaks"
    }
}
