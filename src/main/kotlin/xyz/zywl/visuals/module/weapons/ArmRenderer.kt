/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.nio.ByteBuffer
import java.nio.ByteOrder
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.render.PlayerModel

internal class ArmRenderer {
    private val first = Array(2) { Array(2) { IntArray(4) } }
    private var vbo = -1

    private fun build() {
        val data = ByteBuffer.allocateDirect(16 * VERTS_PER_BOX * VERTEX_STRIDE).order(ByteOrder.nativeOrder())
        val point = FloatArray(3)
        val uv = FloatArray(4)
        val order = intArrayOf(0, 1, 2, 0, 2, 3)
        var vertex = 0
        for (slim in first.indices) {
            for (side in first[slim].indices) {
                val part = if (side == 0) 2 else 3
                for (range in first[slim][side].indices) {
                    val box = if (range % 2 == 0) PlayerModel.base(part, slim == 1) else PlayerModel.wear(part, slim == 1)
                    first[slim][side][range] = vertex
                    writeBox(data, box, range >= 2, point, uv, order)
                    vertex += VERTS_PER_BOX
                }
            }
        }
        data.flip()
        vbo = OpenGlHelper.glGenBuffers()
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        OpenGlHelper.glBufferData(OpenGlHelper.GL_ARRAY_BUFFER, data, OpenGlHelper.GL_STATIC_DRAW)
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
    }

    fun draw(slim: Boolean, right: Boolean, sleeve: Boolean) {
        if (vbo < 0) build()
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, vbo)
        GL11.glVertexPointer(3, GL11.GL_FLOAT, VERTEX_STRIDE, 0L)
        GL11.glNormalPointer(GL11.GL_SHORT, VERTEX_STRIDE, 12L)
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, VERTEX_STRIDE, 20L)
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY)
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
        try {
            val ranges = first[if (slim) 1 else 0][if (right) 0 else 1]
            GL11.glDrawArrays(GL11.GL_TRIANGLES, ranges[0], VERTS_PER_BOX)
            GL11.glDrawArrays(GL11.GL_TRIANGLES, ranges[2], VERTS_PER_BOX)
            if (sleeve) {
                GL11.glDrawArrays(GL11.GL_TRIANGLES, ranges[1], VERTS_PER_BOX)
                GL11.glDrawArrays(GL11.GL_TRIANGLES, ranges[3], VERTS_PER_BOX)
            }
        } finally {
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
            GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY)
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
        }
    }

    companion object {
        private const val VERTS_PER_BOX = 36
        private const val VERTEX_STRIDE = 28
        const val EXTENSION = 28.0f
        const val FIST_Z = 0.0f

        @JvmField
        var FIST_Y = 9.0f

        @JvmStatic
        fun fistX(slim: Boolean, right: Boolean): Float = PlayerModel.base(if (right) 2 else 3, slim).cx()

        private fun writeBox(
            data: ByteBuffer,
            box: PlayerModel.Box,
            extension: Boolean,
            point: FloatArray,
            uv: FloatArray,
            order: IntArray,
        ) {
            val top = box.y - box.inflate
            for (face in 0 until 6) {
                val corners = PlayerModel.FACE_CORNERS[face]
                PlayerModel.faceUV(box, face, uv)
                if (extension && face != 2 && face != 3) uv[3] = uv[1] + 1.0f
                val nx = if (face == 0) 1 else if (face == 1) -1 else 0
                val ny = if (face == 2) -1 else if (face == 3) 1 else 0
                val nz = if (face == 4) -1 else if (face == 5) 1 else 0
                for (k in order) {
                    val corner = corners[k]
                    PlayerModel.corner(box, corner, point)
                    if (extension) {
                        val handEnd = corner == 2 || corner == 3 || corner == 6 || corner == 7
                        point[1] = if (handEnd) top else top - EXTENSION
                    }
                    data.putFloat(point[0]).putFloat(point[1]).putFloat(point[2])
                    data.putShort((nx * 32767).toShort()).putShort((ny * 32767).toShort())
                        .putShort((nz * 32767).toShort()).putShort(0)
                    val u = uv[if (k == 0 || k == 3) 2 else 0]
                    val v = uv[if (k < 2) 1 else 3]
                    data.putFloat(u / box.texW).putFloat(v / box.texH)
                }
            }
        }
    }
}
