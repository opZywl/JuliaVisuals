/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.init.Items
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.weapons.WeaponOptions.Finish
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget
import java.util.IdentityHashMap

internal class WheelIcons(private val module: WeaponsModule, renderer: WeaponRenderer) {
    private val studio = WeaponStudio(renderer)
    private val save = GlSave()
    private var atlas: GlTarget? = null
    private var big: GlTarget? = null
    private var cell = 0
    private var bigSize = 0
    private val cellDef = arrayOfNulls<WeaponDef>(CELLS)
    private val cellFinish = arrayOfNulls<Finish>(CELLS)
    private val cellPixel = BooleanArray(CELLS)
    private val cellLook = IntArray(CELLS)
    private val cellDrawn = LongArray(CELLS)
    private var bigDef: WeaponDef? = null
    private var bigFinish: Finish? = null
    private var bigPixel = false
    private var bigLook = 0
    private var bigDrawn = 0L
    private var failed = false
    private val turn = Mat4()
    private val model = Mat4()
    private val proj = Mat4()
    private val box = FloatArray(6)
    private val frame = FloatArray(6)
    private val due = BooleanArray(CELLS)
    private val looks = IdentityHashMap<WeaponSettings, IntArray>()
    @JvmField var lastNanos = 0L
    @JvmField var lastSaveNanos = 0L
    @JvmField var lastDrawn = 0

    fun failed(): Boolean = failed

    fun atlasTexture(): Int = atlas?.texture ?: -1

    fun bigTexture(): Int = big?.texture ?: -1

    fun cellUv(c: Int, out: FloatArray): FloatArray {
        val aw = (cell * COLS).toFloat()
        val ah = (cell * ROWS).toFloat()
        val cx = c % COLS * cell
        val cy = c / COLS * cell
        out[0] = cx / aw
        out[2] = (cx + cell) / aw
        out[1] = (cy + cell) / ah
        out[3] = cy / ah
        return out
    }

    private fun look(def: WeaponDef): Int {
        val settings = module.settingsOf(def)
        val value = looks[settings]
        if (value != null) {
            return if (def.isVanilla) value[0] * 31 + System.identityHashCode(vanillaStack().item) else value[0]
        }
        val counter = intArrayOf(0)
        for (setting in settings.all) {
            if (setting.group == "Look") setting.addListener { counter[0]++ }
        }
        looks[settings] = counter
        return counter[0]
    }

    private fun holds(c: Int, r: Request, look: Int): Boolean =
        cellDef[c] === r.def && cellFinish[c] === r.finish && cellPixel[c] == r.pixel && cellLook[c] == look

    fun prepare(slots: Array<Request>, count: Int, center: Request?, cellPx: Int, bigPx: Int, live: Boolean) {
        val start = System.nanoTime()
        lastDrawn = 0
        lastSaveNanos = 0L
        if (failed) return
        val cellSize = Math.max(48, Math.min(256, (cellPx + 15) / 16 * 16))
        val largeSize = Math.max(64, Math.min(512, (bigPx + 15) / 16 * 16))
        val now = ClientClock.nanos()
        val resized = atlas != null && cell != cellSize
        var any = false
        var fresh = 4
        for (i in 0 until count) {
            val r = slots[i]
            due[i] = false
            val def = r.def
            if (def == null) {
                r.ready = false
                continue
            }
            val look = look(def)
            val same = !resized && atlas != null && holds(r.cell, r, look)
            r.ready = same
            if (!same && fresh > 0) {
                due[i] = true
                fresh--
                any = true
                continue
            }
            if (!same || !live || !r.lit || now - cellDrawn[r.cell] < LIT_INTERVAL) continue
            due[i] = true
            any = true
        }
        if (live) {
            for (budget in PER_FRAME downTo 1) {
                var oldest = -1
                var age = UNLIT_INTERVAL
                for (i in 0 until count) {
                    val r = slots[i]
                    if (due[i] || !r.ready || r.lit || now - cellDrawn[r.cell] < age) continue
                    age = now - cellDrawn[r.cell]
                    oldest = i
                }
                if (oldest < 0) break
                due[oldest] = true
                any = true
            }
        }
        val centerDef = center?.def
        val centerDue = if (center != null && centerDef != null) {
            val look = look(centerDef)
            val same = big != null && bigSize == largeSize && bigDef === centerDef && bigFinish === center.finish &&
                bigPixel == center.pixel && bigLook == look
            center.ready = same
            !same || now - bigDrawn >= LIT_INTERVAL
        } else false
        if (!any && !centerDue) {
            lastNanos = System.nanoTime() - start
            return
        }

        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        val saving = System.nanoTime()
        save.save()
        lastSaveNanos += System.nanoTime() - saving
        try {
            GL20.glUseProgram(0)
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            if (resized) {
                GlTarget.delete(atlas)
                atlas = null
            }
            val target = atlas ?: run {
                val created = GlTarget.create(cellSize * COLS, cellSize * ROWS, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                if (created == null) {
                    failed = true
                    return
                }
                atlas = created
                cell = cellSize
                cellDef.fill(null)
                created.bind()
                GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
                GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
                created
            }
            for (i in 0 until count) {
                if (!due[i]) continue
                val r = slots[i]
                val angle = if (live) r.angle else 28.0f
                if (!drawOne(r, angle, cellSize, target, r.cell % COLS * cellSize, r.cell / COLS * cellSize)) continue
                cellDef[r.cell] = r.def
                cellFinish[r.cell] = r.finish
                cellPixel[r.cell] = r.pixel
                cellLook[r.cell] = look(r.def!!)
                cellDrawn[r.cell] = now
                r.ready = true
                lastDrawn++
            }
            if (centerDue && center != null) drawCenter(center, largeSize, now)
        } catch (e: LinkageError) {
            renderFailed(e)
        } catch (e: RuntimeException) {
            renderFailed(e)
        } finally {
            val restoring = System.nanoTime()
            save.restore()
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            lastSaveNanos += System.nanoTime() - restoring
            lastNanos = System.nanoTime() - start
        }
    }

    private fun renderFailed(e: Throwable) {
        failed = true
        Core.LOG.warn("The weapon wheel's pictures are off: they could not be drawn", e)
    }

    private fun drawCenter(center: Request, px: Int, now: Long) {
        if (big != null && bigSize != px) {
            GlTarget.delete(big)
            big = null
        }
        if (big == null) {
            big = GlTarget.create(px, px, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
            bigSize = px
            bigDef = null
        }
        val target = big ?: return
        if (drawOne(center, center.angle, px, target, 0, 0)) {
            bigDef = center.def
            bigFinish = center.finish
            bigPixel = center.pixel
            bigLook = look(center.def!!)
            bigDrawn = now
            center.ready = true
            lastDrawn++
        }
    }

    private fun drawOne(r: Request, angle: Float, px: Int, dest: GlTarget, x: Int, y: Int): Boolean {
        val w = px * 2
        val def = r.def!!
        if (def.isVanilla) {
            if (!studio.begin(w, w)) return false
            val rock = Math.sin(Math.toRadians(angle.toDouble())).toFloat() * 38.0f
            turn.identity().rotate(-45.0f, 0.0f, 0.0f, 1.0f)
            studio.fit(ITEM_BOX, turn, FOV, 1.0f, 0.95f, model)
            model.rotate(rock, 0.0f, 1.0f, 0.0f)
            model.rotate(45.0f, 0.0f, 0.0f, 1.0f)
            drawItem(vanillaStack(), FOV)
            studio.finish(dest, x, y, px, px, w, w)
            return true
        }
        val asset = WeaponAssets.of(def, WeaponAssets.Tier.CARD)
        asset.request(256)
        if (!asset.ready()) return false
        if (r.pixel && asset.pixelTwin().loading()) {
            asset.pixelTwin().request(0)
            return false
        }
        if (!asset.frame(1, frame) || !studio.begin(w, w)) return false
        val cx = (frame[0] + frame[3]) / 2.0f
        val cy = (frame[1] + frame[4]) / 2.0f
        val cz = (frame[2] + frame[5]) / 2.0f
        val rx = (frame[3] - frame[0]) / 2.0f
        val rz = (frame[5] - frame[2]) / 2.0f
        val rad = Math.sqrt((rx * rx + rz * rz).toDouble()).toFloat()
        box[0] = -rad
        box[1] = frame[1] - cy
        box[2] = -rad
        box[3] = rad
        box[4] = frame[4] - cy
        box[5] = rad
        turn.identity().rotate(-45.0f, 0.0f, 0.0f, 1.0f)
        studio.fit(box, turn, FOV, 1.0f, 0.97f, model)
        model.rotate(angle, 0.0f, 1.0f, 0.0f)
        model.translate(-cx, -cy, -cz)
        studio.light.studio(0.0f, 180.0f)
        val look = WeaponRenderer.Look().set(module.settingsOf(def))
        look.finish = r.finish
        look.pixel = r.pixel
        look.chainPhase = module.clientTime() * 0.12f
        studio.draw(asset, look, 1, model, FOV, w, w, module.clientTime())
        studio.finish(dest, x, y, px, px, w, w)
        return true
    }

    private fun vanillaStack(): ItemStack {
        val held = Minecraft.getMinecraft().thePlayer?.heldItem
        val rule = module.wheelContent.targetRule()
        return if (held != null && rule != null && rule.matches(held)) held else DIAMOND_SWORD
    }

    private fun drawItem(stack: ItemStack, fov: Float) {
        val mc = Minecraft.getMinecraft()
        GL20.glUseProgram(0)
        proj.perspective(fov, 1.0f, 0.05f, 50.0f)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(proj.buffer())
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        RenderHelper.enableGUIStandardItemLighting()
        GlStateManager.multMatrix(model.buffer())
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
        GlStateManager.disableTexture2D()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.enableAlpha()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        val before = WeaponsModule.itemsAsThemselves
        WeaponsModule.itemsAsThemselves = true
        try {
            mc.renderItem.renderItem(stack, ItemCameraTransforms.TransformType.NONE)
        } finally {
            WeaponsModule.itemsAsThemselves = before
            RenderHelper.disableStandardItemLighting()
        }
    }

    fun idle() = Unit

    fun release() {
        GlTarget.delete(atlas)
        GlTarget.delete(big)
        atlas = null
        big = null
        cellDef.fill(null)
        bigDef = null
        studio.release()
    }

    class Request {
        @JvmField var def: WeaponDef? = null
        @JvmField var finish: Finish? = null
        @JvmField var pixel = false
        @JvmField var angle = 0.0f
        @JvmField var lit = false
        @JvmField var cell = 0
        @JvmField var ready = false
    }

    companion object {
        const val COLS = 8
        const val ROWS = 4
        const val CELLS = 32
        const val LIVE_FPS = 12.0f
        const val LIT_FPS = 30.0f
        private const val PER_FRAME = 2
        private const val FOV = 18.0f
        private const val UNLIT_INTERVAL = 83333333L
        private const val LIT_INTERVAL = 33333333L
        private val ITEM_BOX = floatArrayOf(-0.12f, -0.62f, -0.12f, 0.12f, 0.62f, 0.12f)
        private val DIAMOND_SWORD = ItemStack(Items.diamond_sword)
    }
}
