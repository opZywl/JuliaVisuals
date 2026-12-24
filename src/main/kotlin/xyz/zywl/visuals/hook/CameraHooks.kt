/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import kotlin.math.asin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.util.MathHelper
import net.minecraft.util.MouseHelper
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.weapons.WeaponHooks

object CameraHooks {
    private const val PI_F = Math.PI.toFloat()
    private const val HURT_SCALE = 100000
    private var hurtEntity: EntityLivingBase? = null
    private var savedHurt = 0
    private var savedMaxHurt = 0
    private var handPaused = false
    private var failed = false

    internal fun install() {
        val mc = Minecraft.getMinecraft()
        val f = Swap.upgrade(mc.mouseHelper, MouseHelper::class.java, FvMouseHelper::class.java)
        if (f != null) {
            mc.mouseHelper = f
            Hooks.on("turn")
        }
        Hooks.on("hurtShake")
    }

    internal fun uninstall() {
        val mc = Minecraft.getMinecraft()
        hurtRestore()
        if (Swap.ours(mc.mouseHelper, FvMouseHelper::class.java)) {
            mc.mouseHelper = Swap.downgrade(mc.mouseHelper, MouseHelper::class.java)
        }
        Hooks.off("turn", "hurtShake")
    }

    internal fun hurtApply() {
        if (hurtEntity != null || !Bridge.active() || !Hooks.has("hurtShake")) {
            return
        }
        try {
            val e = Minecraft.getMinecraft().renderViewEntity as? EntityLivingBase ?: return
            val pt = Bridge.partialTicks()
            val f = e.hurtTime.toFloat() - pt
            if (f < 0.0f || e.maxHurtTime <= 0) {
                return
            }
            val k = MiscHooks.hurtShake(14.0f) / 14.0f
            if (k >= 0.9999f) {
                return
            }
            val x = f / e.maxHurtTime.toFloat()
            val want = max(0.0f, k * MathHelper.sin(x * x * x * x * PI_F))
            hurtEntity = e
            savedHurt = e.hurtTime
            savedMaxHurt = e.maxHurtTime
            if (want <= 0.0f) {
                e.hurtTime = 0
                return
            }
            val x4 = asin(min(1.0, want.toDouble())) / Math.PI
            e.maxHurtTime = HURT_SCALE
            e.hurtTime = Math.round(x4.pow(0.25) * HURT_SCALE + pt.toDouble()).toInt()
        } catch (t: Throwable) {
            fail(t)
        }
    }

    internal fun hurtRestore() {
        val e = hurtEntity ?: return
        hurtEntity = null
        e.hurtTime = savedHurt
        e.maxHurtTime = savedMaxHurt
    }

    internal fun handItemStart() {
        if (hurtEntity != null) {
            handPaused = true
            hurtRestore()
        }
    }

    internal fun handItemEnd() {
        if (handPaused) {
            handPaused = false
            hurtApply()
        }
    }

    private fun fail(t: Throwable) {
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a camera hook threw; it is logged once", t)
        }
    }

    class FvMouseHelper : MouseHelper() {
        override fun mouseXYChange() {
            super.mouseXYChange()
            val mc = Minecraft.getMinecraft()
            if (!Bridge.active() || mc.thePlayer == null || deltaX == 0 && deltaY == 0) {
                return
            }
            try {
                val f = mc.gameSettings.mouseSensitivity * 0.6f + 0.2f
                val f1 = f * f * f * 8.0f
                val yaw = deltaX.toFloat() * f1
                val pitch = deltaY.toFloat() * f1 * (if (mc.gameSettings.invertMouse) -1.0f else 1.0f)
                if (WeaponHooks.turn(mc.thePlayer, yaw, pitch)) {
                    deltaX = 0
                    deltaY = 0
                }
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }
}
