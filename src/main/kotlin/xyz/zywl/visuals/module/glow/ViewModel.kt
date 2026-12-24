/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import java.lang.reflect.Field
import java.lang.reflect.Method
import java.nio.Buffer
import java.nio.FloatBuffer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.EntityRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.ItemRenderer
import net.minecraft.item.EnumAction
import net.minecraft.item.ItemMap
import net.minecraft.item.ItemStack
import net.minecraft.util.MathHelper
import org.lwjgl.BufferUtils
import xyz.zywl.visuals.compat.ReflectionHelper

internal object ViewModel {
    private lateinit var itemToRender: Field
    private lateinit var equipped: Field
    private lateinit var prevEquipped: Field
    private var looked = false
    private var available = false
    private val POINT = DoubleArray(3)
    private lateinit var fovModifier: Method
    private lateinit var hurtCamera: Method
    private lateinit var viewBobbing: Method
    private lateinit var farPlane: Field
    private lateinit var renderHandFlag: Field
    private lateinit var debugView: Field
    private var cameraLooked = false
    private var cameraAvailable = false
    private val MATRIX: FloatBuffer = BufferUtils.createFloatBuffer(16)

    private fun lookUpCamera(mc: Minecraft) {
        if (cameraLooked) return
        cameraLooked = true
        try {
            val er = mc.entityRenderer
            fovModifier = ReflectionHelper.findMethod(EntityRenderer::class.java, er,
                arrayOf("getFOVModifier", "func_78481_a"), Float::class.javaPrimitiveType!!, Boolean::class.javaPrimitiveType!!)
            hurtCamera = ReflectionHelper.findMethod(EntityRenderer::class.java, er,
                arrayOf("hurtCameraEffect", "func_78482_e"), Float::class.javaPrimitiveType!!)
            viewBobbing = ReflectionHelper.findMethod(EntityRenderer::class.java, er,
                arrayOf("setupViewBobbing", "func_78475_f"), Float::class.javaPrimitiveType!!)
            farPlane = ReflectionHelper.findField(EntityRenderer::class.java, "farPlaneDistance", "field_78530_s")
            renderHandFlag = ReflectionHelper.findField(EntityRenderer::class.java, "renderHand", "field_175074_C")
            debugView = ReflectionHelper.findField(EntityRenderer::class.java, "debugView", "field_175078_W")
            cameraAvailable = true
        } catch (e: RuntimeException) {
            cameraAvailable = false
        }
    }

    @JvmStatic
    fun handEnabled(mc: Minecraft): Boolean {
        lookUpCamera(mc)
        if (!cameraAvailable) return false
        return try {
            renderHandFlag.getBoolean(mc.entityRenderer) && !debugView.getBoolean(mc.entityRenderer)
        } catch (e: IllegalAccessException) {
            false
        } catch (e: RuntimeException) {
            false
        }
    }

    @JvmStatic
    fun pushHandCamera(mc: Minecraft, partialTicks: Float): Boolean {
        lookUpCamera(mc)
        if (!cameraAvailable) return false
        val er = mc.entityRenderer
        val fov: Float
        val far: Float
        try {
            fov = fovModifier.invoke(er, partialTicks, false) as Float
            far = farPlane.getFloat(er) * 2.0f
        } catch (e: ReflectiveOperationException) {
            cameraAvailable = false
            return false
        } catch (e: RuntimeException) {
            cameraAvailable = false
            return false
        }
        GlStateManager.matrixMode(5889)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        perspective(fov, mc.displayWidth.toFloat() / Math.max(1, mc.displayHeight).toFloat(), 0.05f, far)
        GlStateManager.matrixMode(5888)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        try {
            hurtCamera.invoke(er, partialTicks)
            if (mc.gameSettings.viewBobbing) {
                viewBobbing.invoke(er, partialTicks)
            }
        } catch (e: ReflectiveOperationException) {
            cameraAvailable = false
        } catch (e: RuntimeException) {
            cameraAvailable = false
        }
        return true
    }

    @JvmStatic
    fun popHandCamera() {
        GlStateManager.matrixMode(5888)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(5889)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(5888)
    }

    private fun perspective(fovY: Float, aspect: Float, near: Float, far: Float) {
        val f = (1.0 / Math.tan(Math.toRadians(fovY.toDouble()) / 2.0)).toFloat()
        val buffer: Buffer = MATRIX
        buffer.clear()
        MATRIX.put(f / aspect).put(0.0f).put(0.0f).put(0.0f)
        MATRIX.put(0.0f).put(f).put(0.0f).put(0.0f)
        MATRIX.put(0.0f).put(0.0f).put((far + near) / (near - far)).put(-1.0f)
        MATRIX.put(0.0f).put(0.0f).put(2.0f * far * near / (near - far)).put(0.0f)
        buffer.flip()
        GlStateManager.multMatrix(MATRIX)
    }

    private fun lookUp() {
        if (looked) return
        looked = true
        try {
            itemToRender = ReflectionHelper.findField(ItemRenderer::class.java, "itemToRender", "field_78453_b")
            equipped = ReflectionHelper.findField(ItemRenderer::class.java, "equippedProgress", "field_78454_c")
            prevEquipped = ReflectionHelper.findField(ItemRenderer::class.java, "prevEquippedProgress", "field_78451_d")
            available = true
        } catch (e: RuntimeException) {
            available = false
        }
    }

    @JvmStatic
    fun stack(mc: Minecraft): ItemStack? {
        lookUp()
        if (available) {
            try {
                return itemToRender.get(mc.itemRenderer) as ItemStack?
            } catch (e: IllegalAccessException) {
                // Fall back to the currently held item.
            } catch (e: RuntimeException) {
                // Fall back to the currently held item.
            }
        }
        return mc.thePlayer?.heldItem
    }

    @JvmStatic
    fun lowered(mc: Minecraft, partialTicks: Float): Float {
        lookUp()
        if (!available) return 0.0f
        return try {
            val r = mc.itemRenderer
            val prev = prevEquipped.getFloat(r)
            val now = equipped.getFloat(r)
            1.0f - (prev + (now - prev) * partialTicks)
        } catch (e: IllegalAccessException) {
            0.0f
        } catch (e: RuntimeException) {
            0.0f
        }
    }

    @JvmStatic
    fun switching(mc: Minecraft): Boolean {
        lookUp()
        if (!available) return false
        return try {
            val r = mc.itemRenderer
            equipped.getFloat(r) < 1.0f || prevEquipped.getFloat(r) < 1.0f
        } catch (e: IllegalAccessException) {
            false
        } catch (e: RuntimeException) {
            false
        }
    }

    @JvmStatic
    fun center(mc: Minecraft, pt: Float): DoubleArray {
        val p = mc.thePlayer
        val out = POINT
        if (p == null) {
            out[0] = 0.5
            out[1] = -0.5
            out[2] = -0.75
            return out
        }
        val held = stack(mc)
        val down = lowered(mc, pt)
        val swing = p.getSwingProgress(pt)
        val root = MathHelper.sqrt_float(swing)
        val pi = Math.PI.toFloat()
        val x: Double
        val y: Double
        val z: Double
        if (held == null) {
            x = 0.58 - 0.3 * MathHelper.sin(root * pi).toDouble()
            y = -0.6 + 0.4 * MathHelper.sin(root * pi * 2.0f).toDouble() - 0.6 * down.toDouble()
            z = -0.72 - 0.4 * MathHelper.sin(swing * pi).toDouble()
        } else if (held.item is ItemMap) {
            x = 0.0
            y = -0.34 - 0.5 * down.toDouble()
            z = -0.7
        } else if (p.itemInUseCount > 0) {
            when (held.itemUseAction!!) {
                EnumAction.EAT, EnumAction.DRINK -> {
                    x = 0.3
                    y = -0.4
                }
                EnumAction.BOW -> {
                    x = 0.32
                    y = -0.34
                }
                EnumAction.BLOCK -> {
                    x = 0.4
                    y = -0.44
                }
                else -> {
                    x = 0.46
                    y = -0.44
                }
            }
            z = -0.74
        } else {
            x = 0.6 - 0.4 * MathHelper.sin(root * pi).toDouble()
            y = -0.22 + 0.2 * MathHelper.sin(root * pi * 2.0f).toDouble() - 0.6 * down.toDouble()
            z = -0.84 - 0.2 * MathHelper.sin(swing * pi).toDouble()
        }
        val armPitch = p.prevRenderArmPitch + (p.renderArmPitch - p.prevRenderArmPitch) * pt
        val armYaw = p.prevRenderArmYaw + (p.renderArmYaw - p.prevRenderArmYaw) * pt
        val pitch = p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt
        val yaw = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt
        val ax = Math.toRadians(((pitch - armPitch) * 0.1f).toDouble())
        val ay = Math.toRadians(((yaw - armYaw) * 0.1f).toDouble())
        val cy = Math.cos(ay)
        val sy = Math.sin(ay)
        val x1 = x * cy + z * sy
        val z1 = -x * sy + z * cy
        val cx = Math.cos(ax)
        val sx = Math.sin(ax)
        val y2 = y * cx - z1 * sx
        val z2 = y * sx + z1 * cx
        out[0] = x1
        out[1] = y2
        out[2] = z2
        return out
    }
}
