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
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.item.ItemStack
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.weapons.WeaponOptions.Finish
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO

internal class WeaponIcons(private val module: WeaponsModule, private val renderer: WeaponRenderer) {
    private val studio = WeaponStudio(renderer)
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private val cells = LinkedHashMap<String, Int>(16, 0.75f, true)
    private val turn = Mat4()
    private val model = Mat4()
    private var failed = false
    private val pixels = PixelIcons()

    fun draw(stack: ItemStack?, x: Int, y: Int, zLevel: Float): Boolean {
        if (failed || !module.icons.get()) return false
        val def = module.weaponFor(stack) ?: return false
        if (def.isVanilla) return false
        val icon = renderer.shaders().icon()
        if (icon == null || renderer.shaders().composite() == null) return false
        if (module.pixelFor(stack, def) && pixels.draw(
                icon, def, module.settingsOf(def), module.ruleFinish(stack, def), x, y, zLevel,
                module.enchantMode(stack), module.clientTime()
            )
        ) return true

        val asset = card(def) ?: return false
        val settings = module.settingsOf(def)
        val finish = module.ruleFinish(stack, def)
        val key = key(def, asset, settings, finish)
        val cell = cells[key] ?: render(asset, settings, finish, key) ?: return false
        drawCell(icon, cell, x, y, zLevel, module.enchantMode(stack))
        return true
    }

    fun iconOf(def: WeaponDef): FloatArray? = iconOf(def, null)

    fun iconOf(def: WeaponDef, finish: Finish?): FloatArray? {
        if (failed || def.isVanilla || renderer.shaders().composite() == null) return null
        if (module.pixelOf(def, WeaponOptions.StyleChoice.SECTION)) {
            pixels.iconOf(def, module.settingsOf(def), finish)?.let { return it }
        }
        val asset = card(def) ?: return null
        val settings = module.settingsOf(def)
        val key = key(def, asset, settings, finish)
        val cell = cells[key] ?: render(asset, settings, finish, key) ?: return null
        val cx = cell % COLS * CELL
        val cy = cell / COLS * CELL
        return floatArrayOf(atlas!!.texture.toFloat(), cx.toFloat() / SIZE, (cy + CELL).toFloat() / SIZE, (cx + CELL).toFloat() / SIZE, cy.toFloat() / SIZE)
    }

    private fun card(def: WeaponDef): WeaponAssets? {
        val asset = WeaponAssets.of(def, WeaponAssets.Tier.CARD)
        asset.request(STUDIO_SIZE)
        if (!asset.ready()) {
            WeaponAssets.pump()
            if (!asset.ready()) return null
        }
        return if (asset.pixelImport()) null else asset
    }

    private fun render(a: WeaponAssets, s: WeaponSettings, finish: Finish?, key: String): Int? {
        val cell = if (cells.size >= CELLS) {
            val iterator = cells.entries.iterator()
            val oldest = iterator.next().value
            iterator.remove()
            oldest
        } else cells.size
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        save.save()
        try {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            val target = atlas ?: run {
                val created = GlTarget.create(SIZE, SIZE, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                if (created == null) {
                    failed = true
                    return null
                }
                atlas = created
                created.bind()
                GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
                GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
                created
            }
            if (!studio.begin(STUDIO_SIZE, STUDIO_SIZE)) {
                failed = true
                return null
            }
            turn.identity()
            turn.rotate(-45.0f, 0.0f, 0.0f, 1.0f)
            turn.rotate(18.0f, 0.0f, 1.0f, 0.0f)
            turn.rotate(-8.0f, 1.0f, 0.0f, 0.0f)
            studio.fit(a.def, a.mesh(1), turn, 12.0f, 0.92f, model)
            studio.light.studio(0.0f, 0.0f)
            val look = WeaponRenderer.Look().set(s)
            look.finish = finish
            studio.draw(a, look, 1, model, 12.0f, STUDIO_SIZE, STUDIO_SIZE, 0.0f)
            studio.finish(target, cell % COLS * CELL, cell / COLS * CELL, CELL, CELL, STUDIO_SIZE, STUDIO_SIZE, 6.0f)
            cells[key] = cell
            return cell
        } catch (e: LinkageError) {
            renderFailed(e)
            return null
        } catch (e: RuntimeException) {
            renderFailed(e)
            return null
        } finally {
            save.restore()
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
        }
    }

    private fun renderFailed(e: Throwable) {
        failed = true
        Core.LOG.warn("Weapon icons are off: they could not be drawn", e)
    }

    private fun drawCell(p: WeaponShader.Program, cell: Int, x: Int, y: Int, zLevel: Float, enchant: Int) {
        val cx = cell % COLS * CELL
        val cy = cell / COLS * CELL
        val u0 = cx.toFloat() / SIZE
        val u1 = (cx + CELL).toFloat() / SIZE
        val v0 = (cy + CELL).toFloat() / SIZE
        val v1 = cy.toFloat() / SIZE
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        GlStateManager.bindTexture(atlas!!.texture)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.disableLighting()
        GlStateManager.disableAlpha()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        p.use()
        p.set4f("uCell", u0, v1, u1, v0)
        p.set1f("uSheen", enchant.toFloat())
        p.set1f("uTime", module.clientTime())
        p.set3f("uSheenColor", 0.55f, 0.32f, 1.0f)
        try {
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            val z = (zLevel + 50.0f).toDouble()
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
            wr.pos(x.toDouble(), (y + 16).toDouble(), z).tex(u0.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x + 16).toDouble(), (y + 16).toDouble(), z).tex(u1.toDouble(), v1.toDouble()).endVertex()
            wr.pos((x + 16).toDouble(), y.toDouble(), z).tex(u1.toDouble(), v0.toDouble()).endVertex()
            wr.pos(x.toDouble(), y.toDouble(), z).tex(u0.toDouble(), v0.toDouble()).endVertex()
            t.draw()
        } finally {
            GL20.glUseProgram(previous)
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            Minecraft.getMinecraft().textureManager.bindTexture(TextureMap.locationBlocksTexture)
        }
    }

    fun clear() {
        cells.clear()
        pixels.clear()
    }

    @Throws(IOException::class)
    fun saveForTest(file: File) {
        val target = atlas ?: return
        val px = BufferUtils.createByteBuffer(SIZE * SIZE * 4)
        GlStateManager.bindTexture(target.texture)
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px)
        val img = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val i = ((SIZE - 1 - y) * SIZE + x) * 4
                val r = px.get(i).toInt() and 0xFF
                val g = px.get(i + 1).toInt() and 0xFF
                val b = px.get(i + 2).toInt() and 0xFF
                val a = px.get(i + 3).toInt() and 0xFF
                img.setRGB(x, y, (a shl 24) or (r shl 16) or (g shl 8) or b)
            }
        }
        ImageIO.write(img, "png", file)
    }

    fun release() {
        GlTarget.delete(atlas)
        atlas = null
        studio.release()
        cells.clear()
        pixels.release()
    }

    private companion object {
        const val CELL = 128
        const val COLS = 8
        const val CELLS = 64
        const val SIZE = CELL * COLS
        const val STUDIO_SIZE = 256

        fun lookKey(s: WeaponSettings): String {
            val sb = StringBuilder()
            for (setting in s.all) {
                if (setting.group == "Look") sb.append(setting.toJson()).append(';')
            }
            return Integer.toHexString(sb.toString().hashCode())
        }

        fun key(def: WeaponDef, asset: WeaponAssets, s: WeaponSettings, finish: Finish?): String =
            "${def.id}|${System.identityHashCode(asset)}|${lookKey(s)}|$finish"
    }
}
