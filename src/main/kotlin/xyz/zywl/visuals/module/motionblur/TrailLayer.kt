/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.post.PostFrame
import xyz.zywl.visuals.render.post.PostProgram

internal class TrailLayer {
    private var blend: PostProgram? = null
    private var out: PostProgram? = null
    private var uBlendSize = 0
    private var uParams = 0
    private var uStep = 0
    private var uOutSize = 0
    private var uLinear = 0
    private var a: GlTarget? = null
    private var b: GlTarget? = null
    private var sizeVersion = -1
    private var high = false
    private var storedLinear = false
    private var empty = true
    private var highRefused = false
    private var triedHigh = false

    fun run(frame: PostFrame, keep: Float, phosphor: Boolean, naturalLight: Boolean, wantHigh: Boolean, hold: Boolean) {
        prepare(frame, wantHigh)
        val linear = naturalLight && high
        if (linear != storedLinear) {
            storedLinear = linear
            empty = true
        }
        if (empty || !hold) {
            val scene = frame.scene()
            val history = a!!
            val next = b!!
            next.bind()
            blend!!.use()
            PostProgram.set(uBlendSize, frame.width().toFloat(), frame.height().toFloat())
            PostProgram.set(uParams, if (empty) 0.0f else keep, flag(phosphor), flag(linear), flag(empty))
            PostProgram.set(uStep, if (high) 0.0f else 0.003921569f, if (high) 9.765625E-4f else 0.0f)
            PostFrame.bind(1, history.texture)
            PostFrame.bind(0, scene)
            PostFrame.quad()
            a = next
            b = history
            empty = false
        }
        frame.bindTarget()
        GlStateManager.colorMask(true, true, true, false)
        out!!.use()
        PostProgram.set(uOutSize, frame.width().toFloat(), frame.height().toFloat())
        PostProgram.set(uLinear, flag(linear))
        PostFrame.bind(0, a!!.texture)
        PostFrame.quad()
        GlStateManager.colorMask(true, true, true, true)
    }

    private fun flag(on: Boolean): Float = if (on) 1.0f else 0.0f

    private fun prepare(frame: PostFrame, wantHigh: Boolean) {
        if (blend == null) {
            val linkedBlend = PostProgram.linkFile("motion blur trail", BLEND, "uCur", "uHist")
            blend = linkedBlend
            uBlendSize = linkedBlend.uniform("uSize")
            uParams = linkedBlend.uniform("uParams")
            uStep = linkedBlend.uniform("uStep")
            val linkedOut = PostProgram.linkFile("motion blur output", OUT, "uHist")
            out = linkedOut
            uOutSize = linkedOut.uniform("uSize")
            uLinear = linkedOut.uniform("uLinear")
        }
        val wantNow = wantHigh && !highRefused
        if (a != null && (frame.sizeVersion() != sizeVersion || wantNow != high)) {
            deleteTargets()
        }
        if (a != null) {
            return
        }
        sizeVersion = frame.sizeVersion()
        high = false
        if (wantNow) {
            allocate(frame, true)
            if (a == null) {
                highRefused = true
                Core.LOG.info("Motion Blur: high-precision (16-bit float) history refused by the driver; Standard is used")
            } else {
                high = true
            }
            triedHigh = true
        }
        if (a == null) {
            allocate(frame, false)
            if (a == null) {
                throw IllegalStateException("the history framebuffer is incomplete")
            }
        }
        empty = true
    }

    private fun allocate(frame: PostFrame, high: Boolean) {
        val first = target(frame, high)
        val second = if (first == null) null else target(frame, high)
        if (first == null || second == null) {
            GlTarget.delete(first)
            GlTarget.delete(second)
            a = null
            b = null
        } else {
            a = first
            b = second
        }
    }

    fun reset() {
        empty = true
    }

    fun high(): Boolean = high

    fun highRefused(): Boolean = highRefused && triedHigh

    private fun deleteTargets() {
        GlTarget.delete(a)
        GlTarget.delete(b)
        a = null
        b = null
        empty = true
    }

    fun release() {
        deleteTargets()
    }

    fun allocated(): Boolean = a != null

    private companion object {
        private const val BLEND = "motionblur/trail_blend.fsh"
        private const val OUT = "motionblur/trail_out.fsh"

        private fun target(frame: PostFrame, high: Boolean): GlTarget? {
            if (high && !PostFrame.floatTextures()) {
                return null
            }
            return GlTarget.create(frame.width(), frame.height(), if (high) GL30.GL_RGBA16F else GL11.GL_RGBA8, GL11.GL_RGBA, false, false)
        }
    }
}
