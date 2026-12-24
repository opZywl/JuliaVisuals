/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.module.weapons.WeaponOptions.Finish
import java.nio.Buffer
import java.nio.ByteBuffer

internal class PixelIcons {
    private var texture = -1
    private val cells = LinkedHashMap<String, Int>(16, 0.75f, true)
    private val upload = BufferUtils.createByteBuffer(CELL * CELL * 4)

    fun draw(
        p: WeaponShader.Program, def: WeaponDef, s: WeaponSettings?, ruleFinish: Finish?,
        x: Int, y: Int, zLevel: Float, enchant: Int, time: Float
    ): Boolean {
        val mc = Minecraft.getMinecraft()
        val scale = guiScale(mc)
        val slotPx = 16 * scale
        val small = slotPx % CELL != 0
        val n = if (small) 16 else CELL
        val k = Math.max(1, slotPx / n)
        val cell = cellOf(def, s, ruleFinish, small)
        if (cell < 0) return false
        val size = (n * k).toFloat() / scale
        val x0 = x + (16.0f - size) / 2.0f
        val y0 = y + (16.0f - size) / 2.0f
        val cx = cell % COLS * CELL
        val cy = cell / COLS * CELL
        val u0 = cx.toFloat() / SIZE
        val v0 = cy.toFloat() / SIZE
        val u1 = (cx + n).toFloat() / SIZE
        val v1 = (cy + n).toFloat() / SIZE
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        GlStateManager.bindTexture(texture)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.disableLighting()
        GlStateManager.disableAlpha()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        p.use()
        p.set4f("uCell", u0, v0, u1, v1)
        p.set1f("uSheen", enchant.toFloat())
        p.set1f("uTime", time)
        p.set3f("uSheenColor", 0.55f, 0.32f, 1.0f)
        p.set1f("uPixels", n.toFloat())
        try {
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            val z = (zLevel + 50.0f).toDouble()
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
            wr.pos(x0.toDouble(), (y0 + size).toDouble(), z).tex(u0.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x0 + size).toDouble(), (y0 + size).toDouble(), z).tex(u1.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x0 + size).toDouble(), y0.toDouble(), z).tex(u1.toDouble(), v0.toDouble()).endVertex()
            wr.pos(x0.toDouble(), y0.toDouble(), z).tex(u0.toDouble(), v0.toDouble()).endVertex()
            t.draw()
        } finally {
            p.set1f("uPixels", 0.0f)
            GL20.glUseProgram(previous)
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            mc.textureManager.bindTexture(TextureMap.locationBlocksTexture)
        }
        return true
    }

    fun iconOf(def: WeaponDef, s: WeaponSettings?, finish: Finish?): FloatArray? {
        val cell = cellOf(def, s, finish, false)
        if (cell < 0) return null
        val cx = cell % COLS * CELL
        val cy = cell / COLS * CELL
        return floatArrayOf(texture.toFloat(), cx.toFloat() / SIZE, cy.toFloat() / SIZE, (cx + CELL).toFloat() / SIZE, (cy + CELL).toFloat() / SIZE)
    }

    private fun cellOf(def: WeaponDef, s: WeaponSettings?, ruleFinish: Finish?, small: Boolean): Int {
        val px = WeaponAssets.of(def, WeaponAssets.Tier.PIXEL)
        px.request(0, true)
        val model = px.pixelModel
        if (!px.ready() || model == null) return -1
        val icon = (if (small) model.icon16 else model.icon) ?: return -1
        val finish = ruleFinish ?: (if (s != null) s.effectiveFinish() else Finish.of(def.finish)) ?: Finish.STEEL_POLISHED
        val key = "${def.id}|${System.identityHashCode(model)}|${s?.version() ?: 0}|$finish|$small"
        cells[key]?.let { return it }
        val cell = if (cells.size >= CELLS) {
            val entries = cells.entries.iterator()
            val oldestCell = entries.next().value
            entries.remove()
            oldestCell
        } else cells.size
        val palette = px.palette(finish)
        palette.update(def, model, s, finish, FxFrame.currentFrame())
        val n = if (small) 16 else CELL
        val wear = s?.wear?.getFloat()?.div(100.0f) ?: 0.0f
        val seed = def.id.hashCode() and 0x3FF
        (upload as Buffer).clear()
        for (y in 0 until CELL) {
            for (x in 0 until CELL) {
                var argb = 0
                val slot = if (x < n && y < n) icon[y * n + x].toInt() and 0xFF else 0
                if (slot != 0) {
                    val edge = empty(icon, n, x - 1, y) || empty(icon, n, x + 1, y) ||
                        empty(icon, n, x, y - 1) || empty(icon, n, x, y + 1)
                    val along = Math.max(0.0f, Math.min(0.999f, (x + (n - 1 - y)).toFloat() / (2.0f * (n - 1))))
                    argb = 0xFF000000.toInt() or palette.color(slot, x, n - 1 - y, 0, 2, edge, true, along, wear, seed)
                }
                upload.put((argb shr 16).toByte()).put((argb shr 8).toByte()).put(argb.toByte()).put((argb ushr 24).toByte())
            }
        }
        (upload as Buffer).flip()
        if (texture < 0) {
            texture = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(texture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP)
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, SIZE, SIZE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null as ByteBuffer?)
        }
        GlStateManager.bindTexture(texture)
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, cell % COLS * CELL, cell / COLS * CELL, CELL, CELL, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, upload)
        cells[key] = cell
        return cell
    }

    fun clear() {
        cells.clear()
    }

    fun release() {
        if (texture >= 0) {
            TextureUtil.deleteTexture(texture)
            texture = -1
        }
        cells.clear()
    }

    companion object {
        private const val CELL = 32
        private const val COLS = 16
        private const val CELLS = 256
        private const val SIZE = 512

        private fun empty(icon: ByteArray, n: Int, x: Int, y: Int): Boolean =
            x < 0 || y < 0 || x >= n || y >= n || icon[y * n + x] == 0.toByte()

        @JvmStatic
        fun guiScale(mc: Minecraft): Int {
            val want = if (mc.gameSettings.guiScale == 0) 1000 else mc.gameSettings.guiScale
            var scale = 1
            while (scale < want && mc.displayWidth / (scale + 1) >= 320 && mc.displayHeight / (scale + 1) >= 240) scale++
            if (mc.isUnicode && scale % 2 != 0 && scale != 1) scale--
            return scale
        }
    }
}
