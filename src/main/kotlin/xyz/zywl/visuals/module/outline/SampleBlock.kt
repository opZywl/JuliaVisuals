/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.renderer.texture.TextureMap
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.module.PreviewStage
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx

internal enum class SampleBlock(
    val title: String, val about: String, private val top: String, private val side: String, private val upper: String?,
    x: Double, val height: Double, z: Double, val stage: PreviewStage,
) {
    BLOCK("Block", "A whole block", "stone", "stone", null, 1.0, 1.0, 1.0, PreviewStage(35f, 18f, 22f, 6.9f, 0.5f)),
    SLAB("Slab", "The outline fits smaller blocks too", "stone_slab_top", "stone_slab_side", null, 1.0, 0.5, 1.0, PreviewStage(35f, 18f, 24f, 6.7f, 0.25f)),
    DOOR("Door", "Doors, beds and big chests share one outline", "door_wood_lower", "door_wood_lower", "door_wood_upper", 1.0, 2.0, 0.1875, PreviewStage(32f, 22f, 14f, 7.6f, 1.0f));

    val box = doubleArrayOf(-x / 2, 0.0, -z / 2, x / 2, height, z / 2)

    fun draw(shade: Float) {
        val mc = Minecraft.getMinecraft()
        val atlas = BodyProxy.texture(TextureMap.locationBlocksTexture)
        val map = mc.textureMapBlocks
        val lid = map.getAtlasSprite(PATH + top)
        val wall = map.getAtlasSprite(PATH + side)
        RenderState.translucent(true)
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.5f)
        val floor = if (upper == null) 1 else 2
        for (k in 0 until floor) {
            val s = if (k == 0) wall else map.getAtlasSprite(PATH + upper)
            walls(atlas, s, box[1] + k, box[1] + if (floor == 2) k + 1.0 else height, shade)
        }
        val c = gray(shade)
        val deep = (box[5] - box[2]) * 16.0
        level(atlas, lid, box[4], c, deep)
        level(atlas, lid, box[1], gray(shade * 0.5f), deep)
        Vfx.flush()
        GlStateManager.disableAlpha()
    }

    private fun walls(atlas: Int, s: TextureAtlasSprite, y0: Double, y1: Double, shade: Float) {
        val low = 16.0
        val high = 16.0 - (y1 - y0) * 16.0
        val deep = (box[5] - box[2]) * 16.0
        val front = gray(shade * 0.8f)
        val flank = gray(shade * 0.6f)
        for (z in doubleArrayOf(box[2], box[5])) {
            Vfx.quadUV(
                atlas, box[0], y0, z, u(s, 0.0), v(s, low), front, box[3], y0, z, u(s, 16.0), v(s, low), front,
                box[3], y1, z, u(s, 16.0), v(s, high), front, box[0], y1, z, u(s, 0.0), v(s, high), front,
            )
        }
        for (x in doubleArrayOf(box[0], box[3])) {
            Vfx.quadUV(
                atlas, x, y0, box[2], u(s, 0.0), v(s, low), flank, x, y0, box[5], u(s, deep), v(s, low), flank,
                x, y1, box[5], u(s, deep), v(s, high), flank, x, y1, box[2], u(s, 0.0), v(s, high), flank,
            )
        }
    }

    private fun level(atlas: Int, s: TextureAtlasSprite, y: Double, c: Int, deep: Double) {
        Vfx.quadUV(
            atlas, box[0], y, box[2], u(s, 0.0), v(s, 0.0), c, box[3], y, box[2], u(s, 16.0), v(s, 0.0), c,
            box[3], y, box[5], u(s, 16.0), v(s, deep), c, box[0], y, box[5], u(s, 0.0), v(s, deep), c,
        )
    }

    private fun u(s: TextureAtlasSprite, at: Double): Double = s.getInterpolatedU(at).toDouble()

    private fun v(s: TextureAtlasSprite, at: Double): Double = s.getInterpolatedV(at).toDouble()

    private fun gray(k: Float): Int {
        val v = Math.round(255.0f * k)
        return 0xFF000000.toInt() or (v shl 16) or (v shl 8) or v
    }

    private companion object {
        const val PATH = "minecraft:blocks/"
    }
}
