/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.OptiFineCompat
import java.lang.reflect.Field

object HudGl {
    private const val FIRST_CHECKS = 30
    private const val CHECK_MS = 2000L
    private var looked = false
    private var tracker: Field? = null
    private var checks = 0
    private var nextCheck = 0L
    private var askDriver = false
    private var shadeRecord: Field? = null
    private var shadeLooked = false

    @JvmStatic
    fun program(): Int {
        if (askDriver || OptiFineCompat.shadersActive()) {
            return GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        }
        val known = known()
        val now = System.currentTimeMillis()
        if (checks < FIRST_CHECKS || now >= nextCheck) {
            checks++
            nextCheck = now + CHECK_MS
            val real = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            if (real != known) {
                askDriver = true
                Core.LOG.info("UI: the HUD's shader program is asked from the driver from now on (expected {}, found {})", known, real)
                return real
            }
        }
        return known
    }

    @JvmStatic
    fun bindTexture(id: Int) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id)
        GlStateManager.bindTexture(id)
    }

    @JvmStatic
    fun set(cap: Int, on: Boolean) {
        if (on) {
            GL11.glEnable(cap)
        } else {
            GL11.glDisable(cap)
        }
        when (cap) {
            GL11.GL_BLEND -> if (on) GlStateManager.enableBlend() else GlStateManager.disableBlend()
            GL11.GL_DEPTH_TEST -> if (on) GlStateManager.enableDepth() else GlStateManager.disableDepth()
            GL11.GL_ALPHA_TEST -> if (on) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
            GL11.GL_TEXTURE_2D -> if (on) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            GL11.GL_LIGHTING -> if (on) GlStateManager.enableLighting() else GlStateManager.disableLighting()
        }
    }

    @JvmStatic
    fun recordedShadeModel(): Int {
        if (!shadeLooked) {
            shadeLooked = true
            for (name in arrayOf("activeShadeModel", "field_179173_q")) {
                try {
                    val field = GlStateManager::class.java.getDeclaredField(name)
                    field.isAccessible = true
                    field.getInt(null)
                    shadeRecord = field
                    break
                } catch (ignored: Exception) {
                }
            }
        }
        val record = shadeRecord
        if (record != null) {
            try {
                return record.getInt(null)
            } catch (e: Exception) {
                shadeRecord = null
            }
        }
        return GL11.GL_FLAT
    }

    @JvmStatic
    fun colorMask(on: Boolean) {
        GL11.glColorMask(on, on, on, on)
        GlStateManager.colorMask(on, on, on, on)
    }

    @JvmStatic
    fun depthMask(on: Boolean) {
        GL11.glDepthMask(on)
        GlStateManager.depthMask(on)
    }

    @JvmStatic
    fun blendFunc(src: Int, dst: Int, srcAlpha: Int, dstAlpha: Int) {
        GL14.glBlendFuncSeparate(src, dst, srcAlpha, dstAlpha)
        GlStateManager.tryBlendFuncSeparate(src, dst, srcAlpha, dstAlpha)
    }

    @JvmStatic
    fun describeState(): String {
        return try {
            "program ${GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)} (known ${known()}), " +
                "blend ${GL11.glIsEnabled(GL11.GL_BLEND)} ${GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB)}/${GL11.glGetInteger(GL14.GL_BLEND_DST_RGB)}, " +
                "depth test ${GL11.glIsEnabled(GL11.GL_DEPTH_TEST)} mask ${GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)} func ${GL11.glGetInteger(GL11.GL_DEPTH_FUNC)}, " +
                "alpha test ${GL11.glIsEnabled(GL11.GL_ALPHA_TEST)}, " +
                "texture unit ${GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) - GL13.GL_TEXTURE0} 2D ${GL11.glIsEnabled(GL11.GL_TEXTURE_2D)} bound ${GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)}"
        } catch (e: LinkageError) {
            "unknown ($e)"
        } catch (e: RuntimeException) {
            "unknown ($e)"
        }
    }

    private fun known(): Int {
        if (!looked) {
            looked = true
            tracker = try {
                val type = Class.forName("net.labymod.core.laby3d.opengl.GlStateTracker", false, HudGl::class.java.classLoader)
                type.getDeclaredField("currentProgram").also {
                    it.isAccessible = true
                    it.getInt(null)
                }
            } catch (e: LinkageError) {
                null
            } catch (e: Exception) {
                null
            }
        }
        val field = tracker
        if (field != null) {
            try {
                return field.getInt(null)
            } catch (e: Exception) {
                tracker = null
            }
        }
        return 0
    }
}
