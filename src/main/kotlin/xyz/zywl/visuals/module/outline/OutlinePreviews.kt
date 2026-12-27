/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import kotlin.math.sin
import xyz.zywl.visuals.render.CardAtlas
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx

internal class OutlinePreviews(private val module: BlockOutlineModule) : CardAtlas<OutlineType, OutlinePreviews.Shown>("Block Outline's") {
    class Shown(@JvmField val style: OutlineStyle) {
        @JvmField val look = OutlineLook()
        @JvmField var clock = 2.0
    }

    fun draw(shown: List<Int>, w: Int, h: Int, cells: IntArray): Int = drawCards(shown, w, h, cells) { OutlineType.values()[it] }

    override fun make(key: OutlineType): Shown = Shown(module.styleOf(key))

    override fun scene(card: Card<Shown>, w: Int, h: Int) {
        val own = card.own
        own.clock += card.dt * own.style.pace()
        view(card, w, h, DISTANCE, PITCH, YAW + SWAY * sin(card.time * 0.6).toFloat(), 0.56f)
        RenderState.begin()
        try {
            Vfx.setCamera(card.camera)
            platform(1.05)
            SampleBlock.BLOCK.draw(0.88f)
            val look = own.look
            val b = SampleBlock.BLOCK.box
            look.reset()
            look.place(b[0], b[1], b[2], b[3], b[4], b[5])
            look.seenFrom(card.camera.posX, card.camera.posY, card.camera.posZ)
            look.seed = card.index.toFloat()
            module.dress(look)
            OutlineBrush.wander(look)
            OutlineBrush.draw(own.style, look, own.clock)
            RenderState.additive()
        } finally {
            RenderState.end()
        }
    }

    private companion object {
        const val DISTANCE = 3.7f
        const val PITCH = 24.0f
        const val YAW = 35.0f
        const val SWAY = 16.0f
    }
}
