/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.fx.FxFrame

internal class VanillaView(private val module: WeaponsModule, private val views: ViewModels) {
    @JvmField val hand: ViewModels.Hand = views.Hand()
    private val pose = Pose()
    private var frame = -1L
    private var lastNanos = 0L
    private var lastSlot = -1
    private var lastItem: Item? = null
    private var lastSwinging = false
    private var lastSwingInt = 0
    private var depth = 0
    private val pushedProjection = BooleanArray(4)
    private val pushedModelview = BooleanArray(4)
    private var copy = false
    private val m = Mat4()
    private val proj = Mat4()
    private val q = FloatArray(4)

    private fun active(s: WeaponSettings): Boolean =
        hand.anim.inspecting() || hand.anim.inspectClip() != null || s.placement.get() != WeaponOptions.Placement.DEFAULT ||
            s.fov.getFloat() != 70.0f || s.leftHanded.get() || (s.weaponMotion?.get() == true) || module.dualWield.get()

    fun head(mc: Minecraft, held: ItemStack?, def: WeaponDef, s: WeaponSettings, pt: Float) {
        val player = mc.thePlayer
        val level = depth++
        if (level >= pushedProjection.size) return
        pushedProjection[level] = false
        pushedModelview[level] = false
        if (!copy) {
            val id = FxFrame.currentFrame()
            if (id != frame) {
                frame = id
                val now = views.nanos()
                val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
                lastNanos = now
                update(player, held, def, s, pt, dt)
            }
        }
        if (!active(s)) return
        if (s.fov.getFloat() != 70.0f) {
            GlStateManager.matrixMode(5889)
            GlStateManager.pushMatrix()
            GlStateManager.loadIdentity()
            proj.perspective(s.fov.getFloat(), mc.displayWidth.toFloat() / Math.max(1, mc.displayHeight).toFloat(), 0.05f, 400.0f)
            GlStateManager.multMatrix(proj.buffer())
            GlStateManager.matrixMode(5888)
            pushedProjection[level] = true
        }
        GlStateManager.pushMatrix()
        pushedModelview[level] = true
        transform(s, copy, m)
        GlStateManager.multMatrix(m.buffer())
        if (m.mirrored()) {
            GL11.glFrontFace(2304)
        }
    }

    fun transform(s: WeaponSettings, copy: Boolean, out: Mat4) {
        val o = ViewModels.placement(s)
        val mo = hand.motion
        val motion = s.weaponMotion?.get() == true
        out.identity()
        if (s.leftHanded.get() != copy) {
            out.scale(-1.0f, 1.0f, 1.0f)
        }
        if (copy) {
            out.translate(0.06f, -0.03f, 0.0f)
        }
        val dx = o[0] + pose.rPos[0] + pose.wPos[0] + (if (motion) mo.offset[0] else 0.0f)
        val dy = o[1] + pose.rPos[1] + pose.wPos[1] + (if (motion) mo.offset[1] else 0.0f)
        val dz = o[2] + pose.rPos[2] + pose.wPos[2] + (if (motion) mo.offset[2] else 0.0f)
        out.translate(PIVOT_X + dx, PIVOT_Y + dy, PIVOT_Z + dz)
        out.rotate(pose.rRot)
        if (motion) {
            Mat4.euler(mo.pitch, mo.yaw, mo.roll, q)
            out.rotate(q)
        }
        out.rotate(o[4], 0.0f, 1.0f, 0.0f).rotate(o[3], 1.0f, 0.0f, 0.0f).rotate(o[5], 0.0f, 0.0f, 1.0f)
        out.rotate(pose.wRot)
        out.scale(o[6], o[6], o[6])
        out.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
    }

    fun previewStep(def: WeaponDef, s: WeaponSettings, dt: Float) {
        hand.set(def, s)
        if (s.weaponMotion?.get() == true) {
            hand.motion.update(null, 1.0f, dt, s, def.mass, false)
        }
        hand.anim.setHold(floatArrayOf(PIVOT_X, PIVOT_Y, PIVOT_Z), floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f))
        hand.anim.update(dt, false, true, pose)
    }

    fun tail(mc: Minecraft, s: WeaponSettings, pt: Float) {
        if (depth <= 0) return
        val level = --depth
        if (depth >= pushedProjection.size) return
        if (pushedModelview[level]) {
            GL11.glFrontFace(2305)
            GlStateManager.popMatrix()
            pushedModelview[level] = false
        }
        if (pushedProjection[level]) {
            GlStateManager.matrixMode(5889)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(5888)
            pushedProjection[level] = false
        }
        if (level == 0 && !copy && module.dualWield.get() && s.leftWeapon.get()!! == "same") {
            copy = true
            try {
                GlStateManager.pushMatrix()
                mc.itemRenderer.renderItemInFirstPerson(pt)
            } finally {
                GlStateManager.popMatrix()
                copy = false
            }
        }
    }

    fun drawingCopy(): Boolean = copy

    fun updateOnly(mc: Minecraft, held: ItemStack?, def: WeaponDef, s: WeaponSettings, pt: Float) {
        val id = FxFrame.currentFrame()
        if (id == frame || mc.thePlayer == null) return
        frame = id
        val now = views.nanos()
        val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
        lastNanos = now
        update(mc.thePlayer, held, def, s, pt, dt)
    }

    fun pose(): Pose = pose

    private fun update(player: EntityPlayerSP?, held: ItemStack?, def: WeaponDef, s: WeaponSettings, pt: Float, dt: Float) {
        hand.set(def, s)
        val p = player!!
        val slot = p.inventory.currentItem
        val item = held?.item
        if (slot != lastSlot || item !== lastItem) {
            hand.anim.reset()
            module.inspects.cancel(hand)
        }
        lastSlot = slot
        lastItem = item
        val swinging = p.isSwingInProgress
        val si = p.swingProgressInt
        if (swinging && (!lastSwinging || si < lastSwingInt)) {
            module.inspects.cancel(hand)
            hand.motion.attacked()
        }
        lastSwinging = swinging
        lastSwingInt = si
        if (p.isUsingItem()) {
            module.inspects.cancel(hand)
        }
        if (s.weaponMotion?.get() == true) {
            hand.motion.update(p, pt, dt, s, def.mass, false)
        }
        hand.anim.setHold(floatArrayOf(PIVOT_X, PIVOT_Y, PIVOT_Z), floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f))
        hand.anim.update(dt, false, true, pose)
    }

    fun reset() {
        hand.anim.reset()
        hand.motion.reset()
        lastItem = null
        lastSlot = -1
    }

    companion object {
        const val PIVOT_X = 0.5f
        const val PIVOT_Y = -0.38f
        const val PIVOT_Z = -0.72f
    }
}
