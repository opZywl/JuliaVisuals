/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.post.PostProgram

internal object OutlineShader {
    private const val FOLDER = "outline/"
    private val NAMES = arrayOf(
        "uOrigin", "uSize", "uEye", "uColA", "uColB", "uColC", "uLine", "uFace", "uState", "uAim", "uAimSide", "uOpt", "uTime", "uSeed",
    )

    private class Linked(val program: PostProgram) {
        val at = IntArray(NAMES.size) { program.uniform(NAMES[it]) }
    }

    private val linked = HashMap<String, Linked?>()
    private var plain = false

    fun forcePlainForTest(on: Boolean) {
        plain = on
    }

    fun usable(style: String): Boolean =
        !plain && OpenGlHelper.shadersSupported && !OptiFineCompat.shadersActive() && of(style) != null

    fun draw(style: String, look: OutlineLook) {
        val ready = of(style) ?: return
        Vfx.flush()
        val before = GlSave.boundProgram()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.depthMask(false)
        ready.program.use()
        try {
            send(ready.at, look)
            OutlineMesh.draw(look)
        } finally {
            GL20.glUseProgram(before)
        }
    }

    private fun send(at: IntArray, look: OutlineLook) {
        PostProgram.set(at[0], look.x.toFloat(), look.y.toFloat(), look.z.toFloat())
        PostProgram.set(at[1], look.sizeX, look.sizeY, look.sizeZ)
        PostProgram.set(at[2], look.eyeX, look.eyeY, look.eyeZ)
        color(at[3], look.colorA)
        color(at[4], look.colorB)
        color(at[5], look.colorC)
        PostProgram.set(at[6], look.line, look.reach, look.power, look.opacity)
        PostProgram.set(at[7], look.fill, if (look.onlySide) 1.0f else 0.0f, if (look.calm) 1.0f else 0.0f, 0.0f)
        PostProgram.set(at[8], look.grown, look.broken, look.breaking.ordinal.toFloat(), look.burst)
        PostProgram.set(at[9], look.aimX, look.aimY, look.aimZ, look.aim)
        val axis = look.side shr 1
        val sign = if (look.side and 1 == 1) 1.0f else -1.0f
        PostProgram.set(at[10], if (axis == 2) sign else 0.0f, if (axis == 0) sign else 0.0f, if (axis == 1) sign else 0.0f)
        PostProgram.set(at[11], look.option[0], look.option[1], look.option[2], look.option[3])
        PostProgram.set(at[12], look.time)
        PostProgram.set(at[13], look.seed)
    }

    private fun color(at: Int, c: Int) {
        PostProgram.set(at, ((c shr 16) and 0xFF) / 255.0f, ((c shr 8) and 0xFF) / 255.0f, (c and 0xFF) / 255.0f)
    }

    private fun of(style: String): Linked? {
        if (linked.containsKey(style)) return linked[style]
        val before = GlSave.boundProgram()
        val made = try {
            val fragment = ShaderFiles.require(FOLDER + "head.glsl") + "\n" +
                ShaderFiles.require(FOLDER + "styles/" + style + ".glsl") + "\n" + ShaderFiles.require(FOLDER + "tail.glsl")
            Linked(PostProgram.linkBoth("block outline $style", ShaderFiles.require(FOLDER + "outline.vsh"), fragment))
        } catch (e: LinkageError) {
            failed(style, e)
        } catch (e: RuntimeException) {
            failed(style, e)
        } finally {
            GL20.glUseProgram(before)
        }
        linked[style] = made
        return made
    }

    private fun failed(style: String, error: Throwable): Linked? {
        Core.LOG.warn("Block Outline: the {} shader is off; a plain line stands in", style, error)
        return null
    }

    fun forgetForTest() {
        for (one in linked.values) one?.program?.delete()
        linked.clear()
    }
}
