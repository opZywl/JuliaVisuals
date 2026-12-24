/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.glow

import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Locale
import javax.imageio.ImageIO
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ShaderFiles
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.weapons.WeaponHooks
import xyz.zywl.visuals.render.GlTarget
import xyz.zywl.visuals.render.GpuTimer

internal class GlowRenderer {
    private var compiled = false
    private var filesGeneration = -1
    private var broken = false
    private var brokenReason: String? = null
    private var maskP: Program? = null
    private var downP: Program? = null
    private var blurP: Program? = null
    private var rowsP: Program? = null
    private var colsP: Program? = null
    private var trailP: Program? = null
    private var compositeP: Program? = null
    private var tintP: Program? = null
    private var momentsP: Program? = null
    private var totalP: Program? = null
    private var rg = false
    private var fmtR = 0
    private var pixR = 0
    private var fmtRG = 0
    private var pixRG = 0
    private var maxTexture = 0
    private var screenW = 0
    private var screenH = 0
    private var maskScale = 1
    private var mask: GlTarget? = null
    private var rows: GlTarget? = null
    private var dist: GlTarget? = null
    private val levels = arrayOfNulls<GlTarget>(LEVELS)
    private var haloA: GlTarget? = null
    private var haloB: GlTarget? = null
    private var haloLevel = -1
    private var trailA: GlTarget? = null
    private var trailB: GlTarget? = null
    private var trailLevel = -1
    private var trailOnA = false
    private var trailClean = true
    private var shapeA: GlTarget? = null
    private var shapeB: GlTarget? = null
    private var shapeTotal: GlTarget? = null
    private var shapeFailed = false
    private var lutTexture = -1
    private var noiseTexture = -1
    private var maskDrawn = false
    private var maskFilled = false
    private var hasShape = false
    private var centerX = 0.0f
    private var centerY = 0.0f
    private var motionX = 0.0f
    private var motionY = 0.0f
    private var hadCenter = false
    private val modelView = FloatArray(16)
    private val projection = FloatArray(16)
    private var smokeClock = 0.0f
    private val maskTimer = GpuTimer()
    private val glowTimer = GpuTimer()
    private var measuring = false
    private var cpuMillis = 0.0f
    private val partTimers = arrayOfNulls<GpuTimer>(PARTS.size)
    private var profiling = false
    private val passState = State()
    private val utilState = State()

    @JvmName("unavailableReason")
    internal fun unavailableReason(): String? = when {
        !OpenGlHelper.framebufferSupported -> "Your graphics driver has no framebuffer support, which the glow needs."
        !OpenGlHelper.shadersSupported || !openGl20() -> "Your graphics driver has no shader support (OpenGL 2.0), which the glow needs."
        broken -> "The glow could not start on this graphics driver ($brokenReason; see the log)."
        else -> null
    }

    @JvmName("isBroken")
    internal fun isBroken(): Boolean = broken

    @JvmName("renderMask")
    internal fun renderMask(mc: Minecraft, partialTicks: Float, fill: Boolean, cutoff: Float, quality: Int) {
        maskDrawn = false
        if (broken || !prepare(mc.displayWidth, mc.displayHeight, quality)) return
        val start = System.nanoTime()
        if (measuring) maskTimer.begin()
        partBegin(0)
        val saved = passState.save(false)
        try {
            FLOATS.clear()
            GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, FLOATS)
            val cr = FLOATS.get(0)
            val cg = FLOATS.get(1)
            val cb = FLOATS.get(2)
            val ca = FLOATS.get(3)
            mask!!.bind()
            GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
            GlStateManager.depthMask(true)
            GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
            GlStateManager.clearColor(cr, cg, cb, ca)
            var drawn = false
            if (fill && ViewModel.pushHandCamera(mc, partialTicks)) {
                try {
                    val pass = maskP!!
                    pass.use()
                    pass.set1f("uCutoff", cutoff)
                    WeaponHooks.maskPass(true)
                    try {
                        mc.itemRenderer.renderItemInFirstPerson(partialTicks)
                    } finally {
                        WeaponHooks.maskPass(false)
                    }
                    val lastX = centerX
                    val lastY = centerY
                    findCenter(mc, partialTicks)
                    val limit = 0.15f * screenH
                    motionX = if (hadCenter && Math.abs(lastX - centerX) < limit) lastX - centerX else 0.0f
                    motionY = if (hadCenter && Math.abs(lastY - centerY) < limit) lastY - centerY else 0.0f
                    hadCenter = true
                    drawn = true
                } finally {
                    ViewModel.popHandCamera()
                }
            }
            if (!drawn) {
                hadCenter = false
                motionY = 0.0f
                motionX = 0.0f
            }
            maskDrawn = true
            maskFilled = drawn
        } catch (e: LinkageError) {
            fail("the mask pass failed", e)
        } catch (e: RuntimeException) {
            fail("the mask pass failed", e)
        } finally {
            saved.restore()
            partEnd(0)
            if (measuring) maskTimer.end()
        }
        cpuMillis = (System.nanoTime() - start).toFloat() / 1000000.0f
    }

    private fun findCenter(mc: Minecraft, partialTicks: Float) {
        FLOATS.clear()
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, FLOATS)
        FLOATS.get(modelView)
        FLOATS.clear()
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, FLOATS)
        FLOATS.get(projection)
        val p = ViewModel.center(mc, partialTicks)
        val m = modelView
        val ex = m[0].toDouble() * p[0] + m[4].toDouble() * p[1] + m[8].toDouble() * p[2] + m[12].toDouble()
        val ey = m[1].toDouble() * p[0] + m[5].toDouble() * p[1] + m[9].toDouble() * p[2] + m[13].toDouble()
        val ez = m[2].toDouble() * p[0] + m[6].toDouble() * p[1] + m[10].toDouble() * p[2] + m[14].toDouble()
        val ew = m[3].toDouble() * p[0] + m[7].toDouble() * p[1] + m[11].toDouble() * p[2] + m[15].toDouble()
        val q = projection
        val cx = q[0].toDouble() * ex + q[4].toDouble() * ey + q[8].toDouble() * ez + q[12].toDouble() * ew
        val cy = q[1].toDouble() * ex + q[5].toDouble() * ey + q[9].toDouble() * ez + q[13].toDouble() * ew
        val cw = q[3].toDouble() * ex + q[7].toDouble() * ey + q[11].toDouble() * ez + q[15].toDouble() * ew
        if (cw > 1.0E-4) {
            centerX = ((cx / cw * 0.5 + 0.5) * screenW.toDouble()).toFloat()
            centerY = ((cy / cw * 0.5 + 0.5) * screenH.toDouble()).toFloat()
        }
    }

    @JvmName("takeMask")
    internal fun takeMask(): Boolean {
        val drawn = maskDrawn
        maskDrawn = false
        return drawn
    }

    @JvmName("maskFilled")
    internal fun maskFilled(): Boolean = maskFilled

    @JvmName("centerX")
    internal fun centerX(): Float = centerX

    @JvmName("centerY")
    internal fun centerY(): Float = centerY

    @JvmName("renderGlow")
    internal fun renderGlow(p: GlowParams, dt: Float, quality: Int) {
        if (broken || mask == null) return
        val start = System.nanoTime()
        val filled = maskFilled
        val trailOn = p.trailSeconds > 0.0f && (filled || !trailClean)
        if (!filled && !trailOn) return
        if (measuring) glowTimer.begin()
        val saved = passState.save(true)
        try {
            GlStateManager.disableBlend()
            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            val base = if (quality == 0) 2 else if (quality == 1) 1 else 0
            val sigma = p.haloRadius * 0.5f
            var halo = base
            while (halo < LEVELS - 1 && sigma / (1 shl halo) > MAX_SIGMA) ++halo
            val rimReach = p.rimWidth * (1.0f + 1.2f * p.rimSoftness) + 2.0f
            val flag = Math.max(2, Math.min(6, 32 - Integer.numberOfLeadingZeros(Math.ceil(rimReach.toDouble()).toInt())))
            val shape = rg && !shapeFailed && (p.direction != 0 || p.flowAmount > 0.0f && p.flowDirection == 1 || p.shimmerStrength > 0.0f)
            var haloTexture = -1
            hasShape = false
            if (filled) {
                var deepest = Math.max(halo, if (p.rimWidth > 0.0f) flag else 0)
                if (trailOn) deepest = Math.max(deepest, base)
                if (shape) deepest = Math.max(deepest, SHAPE_LEVEL)
                partBegin(1)
                buildLevels(deepest)
                partEnd(1)
                if (p.rimWidth > 0.0f) {
                    partBegin(2)
                    distanceField(flag, rimReach)
                    partEnd(2)
                }
                partBegin(3)
                haloTexture = if (sigma > 0.05f) blurHalo(halo, sigma) else coverage(halo)
                partEnd(3)
                if (shape) {
                    partBegin(5)
                    measureShape()
                    partEnd(5)
                }
            }
            if (trailOn) {
                partBegin(4)
                updateTrail(p, dt, base, if (filled) haloTexture else -1)
                partEnd(4)
            }
            partBegin(6)
            uploadLut(p)
            saved.bindTarget()
            if (filled && p.itemTint > 0.001f) tint(p)
            composite(p, filled, haloTexture, trailOn)
            partEnd(6)
        } catch (e: LinkageError) {
            fail("the glow pass failed", e)
        } catch (e: RuntimeException) {
            fail("the glow pass failed", e)
        } finally {
            saved.restore()
            if (measuring) glowTimer.end()
        }
        cpuMillis += (System.nanoTime() - start).toFloat() / 1000000.0f
    }

    private fun buildLevels(deepest: Int) {
        val down = downP!!
        down.use()
        val fromLevel = if (maskScale == 2) 0 else 1
        for (k in fromLevel..deepest) {
            val target = level(k)
            val source = if (k == 0) mask!!.texture else coverage(k - 1)
            val fromMask = k == 0 || k == 1 && maskScale == 1
            val sizeSource = if (fromMask) mask!! else levels[k - 1]!!
            down.set2f("uTexel", 1.0f / sizeSource.width, 1.0f / sizeSource.height)
            down.set1f("uFromMask", if (fromMask) 1.0f else 0.0f)
            target.bind()
            bindTexture(0, source)
            quad()
        }
    }

    private fun coverage(k: Int): Int =
        if (k == 0 && maskScale == 1) mask!!.texture else levels[k]!!.texture

    private fun level(k: Int): GlTarget {
        val existing = levels[k]
        if (existing != null) return existing
        val value = target(Math.max(1, (screenW + (1 shl k) - 1) shr k), Math.max(1, (screenH + (1 shl k) - 1) shr k), true)
        levels[k] = value
        return value
    }

    private fun measureShape() {
        if (shapeTotal == null) {
            shapeA = GlTarget.create(SHAPE_W, SHAPE_H, 34836, 6408, false, false)
            shapeB = GlTarget.create(SHAPE_W, SHAPE_H, 34836, 6408, false, false)
            shapeTotal = GlTarget.create(2, 1, 34836, 6408, false, false)
            if (shapeA == null || shapeB == null || shapeTotal == null) {
                GlTarget.delete(shapeA)
                GlTarget.delete(shapeB)
                GlTarget.delete(shapeTotal)
                shapeTotal = null
                shapeB = null
                shapeA = null
                shapeFailed = true
                return
            }
        }
        val source = levels[SHAPE_LEVEL]!!
        val bw = Math.ceil((source.width / SHAPE_W.toFloat()).toDouble()).toFloat()
        val bh = Math.ceil((source.height / SHAPE_H.toFloat()).toDouble()).toFloat()
        val moments = momentsP!!
        moments.use()
        moments.set2f("uLevelSize", source.width.toFloat(), source.height.toFloat())
        moments.set2f("uBlock", Math.min(16.0f, bw), Math.min(16.0f, bh))
        bindTexture(0, source.texture)
        moments.set1f("uSecond", 0.0f)
        val first = shapeA!!
        first.bind()
        quad()
        moments.set1f("uSecond", 1.0f)
        val second = shapeB!!
        second.bind()
        quad()
        val total = totalP!!
        total.use()
        total.set2f("uSize", SHAPE_W.toFloat(), SHAPE_H.toFloat())
        shapeTotal!!.bind()
        bindTexture(0, first.texture)
        bindTexture(1, second.texture)
        quad()
        hasShape = true
    }

    private fun distanceField(flag: Int, reachPx: Float) {
        val radius = Math.min(32.0f, Math.ceil((reachPx * maskScale).toDouble()).toFloat())
        val near = levels[flag]?.texture ?: coverage(flag)
        val horiz = rowsP!!
        val source = mask!!
        horiz.use()
        horiz.set2f("uTexel", 1.0f / source.width, 1.0f / source.height)
        horiz.set1f("uRadius", radius)
        val rowsTarget = rows!!
        rowsTarget.bind()
        bindTexture(0, source.texture)
        bindTexture(1, near)
        quad()
        val vert = colsP!!
        vert.use()
        vert.set2f("uTexel", 1.0f / source.width, 1.0f / source.height)
        vert.set1f("uRadius", radius)
        dist!!.bind()
        bindTexture(0, rowsTarget.texture)
        bindTexture(1, near)
        quad()
    }

    private fun blurHalo(k: Int, sigmaPx: Float): Int {
        val w = if (k == 0 && maskScale == 1) screenW else level(k).width
        val h = if (k == 0 && maskScale == 1) screenH else level(k).height
        val current = haloA
        if (haloLevel != k || current == null || current.width != w || current.height != h) {
            GlTarget.delete(haloA)
            GlTarget.delete(haloB)
            haloA = target(w, h, false)
            haloB = target(w, h, false)
            haloLevel = k
        }
        val sigma = Math.max(0.3f, sigmaPx / (1 shl k))
        val pairs = Math.min(16, Math.ceil((sigma * 1.25f).toDouble()).toInt())
        val blur = blurP!!
        blur.use()
        blur.set1f("uSigma", sigma)
        blur.set1i("uPairs", pairs)
        blur.set2f("uStep", 1.0f / w, 0.0f)
        val first = haloA!!
        first.bind()
        bindTexture(0, coverage(k))
        quad()
        blur.set2f("uStep", 0.0f, 1.0f / h)
        val second = haloB!!
        second.bind()
        bindTexture(0, first.texture)
        quad()
        return second.texture
    }

    private fun updateTrail(p: GlowParams, dt: Float, k: Int, haloTexture: Int) {
        val w = if (k == 0 && maskScale == 1) screenW else level(k).width
        val h = if (k == 0 && maskScale == 1) screenH else level(k).height
        val current = trailA
        if (trailLevel != k || current == null || current.width != w || current.height != h) {
            GlTarget.delete(trailA)
            GlTarget.delete(trailB)
            trailA = target(w, h, true)
            trailB = target(w, h, true)
            trailLevel = k
            clearTrailTargets()
        }
        val capture = p.trailCapture && haloTexture >= 0
        val from = (if (trailOnA) trailA else trailB)!!
        val to = (if (trailOnA) trailB else trailA)!!
        val tau = Math.max(0.01f, p.trailSeconds / 3.0f)
        var spread = 0.0f
        var grow = 0.0f
        if (!p.trailEcho && p.trailSpread > 0.0f) {
            smokeClock += dt
            val steps = Math.min(3, (smokeClock * 60.0f).toInt())
            smokeClock = Math.min(0.016666668f, smokeClock - steps / 60.0f)
            if (steps > 0) {
                val stepPx = 5.0f * p.trailSpread * (screenH / 1080.0f)
                spread = stepPx / (1 shl k) * Math.sqrt(steps.toDouble()).toFloat()
                grow = Math.min(1.0f, 0.45f * p.trailSpread * steps)
            }
        }
        val trail = trailP!!
        trail.use()
        trail.set2f("uTexel", 1.0f / w, 1.0f / h)
        trail.set1f("uFade", Math.exp((-dt / tau).toDouble()).toFloat())
        trail.set1f("uCapture", if (capture) 1.0f else 0.0f)
        trail.set1f("uSpread", spread)
        trail.set1f("uGrow", grow)
        trail.set1f("uEcho", if (p.trailEcho) 1.0f else 0.0f)
        trail.set2f("uMotion", if (p.trailEcho) 0.0f else motionX / screenW, if (p.trailEcho) 0.0f else motionY / screenH)
        to.bind()
        bindTexture(0, from.texture)
        bindTexture(1, if (capture) coverage(k) else from.texture)
        bindTexture(2, if (capture) haloTexture else from.texture)
        quad()
        trailOnA = !trailOnA
        trailClean = false
    }

    @JvmName("clearTrail")
    internal fun clearTrail() {
        if (trailClean || trailA == null) {
            trailClean = true
            return
        }
        val saved = utilState.save(false)
        try {
            clearTrailTargets()
        } catch (e: LinkageError) {
            fail("clearing the trail failed", e)
        } catch (e: RuntimeException) {
            fail("clearing the trail failed", e)
        } finally {
            saved.restore()
        }
    }

    private fun clearTrailTargets() {
        FLOATS.clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, FLOATS)
        val r = FLOATS.get(0)
        val g = FLOATS.get(1)
        val b = FLOATS.get(2)
        val a = FLOATS.get(3)
        GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
        trailA!!.bind()
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
        trailB!!.bind()
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
        GlStateManager.clearColor(r, g, b, a)
        trailClean = true
        smokeClock = 0.0f
    }

    @JvmName("isTrailClean")
    internal fun isTrailClean(): Boolean = trailClean

    private fun tint(p: GlowParams) {
        val tint = tintP!!
        tint.use()
        common(tint, p)
        tint.set1f("uTint", p.itemTint)
        tint.set1f("uOpacity", p.opacity)
        bindTexture(0, mask!!.texture)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(774, 771, 0, 1)
        quad()
        GlStateManager.disableBlend()
    }

    private fun composite(p: GlowParams, filled: Boolean, haloTexture: Int, trailOn: Boolean) {
        val c = compositeP!!
        c.use()
        common(c, p)
        c.set1f("uHasMask", if (filled) 1.0f else 0.0f)
        c.set1f("uMaskScale", maskScale.toFloat())
        c.set1f("uPx", screenH / 1080.0f)
        c.set4f("uRim", p.rimWidth, p.rimSoftness, p.rimIntensity, p.hotCore)
        c.set3f("uHaloP", p.haloIntensity, p.haloFalloff.toFloat(), Math.max(0.05f, p.haloCurve))
        c.set2f("uHaloSize", p.haloRadius, p.haloRadius * 0.5f)
        c.set1f("uHaloShape", if (p.haloRadius > 0.1f) 1.0f else 0.0f)
        val rimReach = p.rimWidth * (1.0f + 1.2f * p.rimSoftness) + 2.0f
        c.set1f("uHaloCovers", if (filled && p.haloRadius > 0.1f && p.haloRadius >= rimReach) 1.0f else 0.0f)
        c.set1f("uReach", Math.max(1.0f, p.gradientReach))
        c.set2f("uInside", p.innerGlow, p.itemTint)
        c.set3f("uTrailP", p.trailIntensity, if (trailOn) 1.0f else 0.0f, if (p.trailColorByAge) 1.0f else 0.0f)
        c.set1f("uEcho", if (p.trailEcho) 1.0f else 0.0f)
        c.set4f("uFlow", p.flowAmount, Math.max(1.0f, p.flowCell), p.flowTravel, p.flowDirection.toFloat())
        c.set4f("uShimmer", p.shimmerPos, Math.max(0.01f, p.shimmerWidth), p.shimmerStrength, 0.0f)
        c.set3f("uLook", p.gain, p.flash, p.opacity)
        c.set1i("uBlend", p.blend)
        val trail = if (trailOnA) trailA else trailB
        bindTexture(0, mask!!.texture)
        bindTexture(1, if (filled && p.rimWidth > 0.0f) dist!!.texture else noise())
        bindTexture(2, if (filled) haloTexture else mask!!.texture)
        bindTexture(3, if (trailOn && trail != null) trail.texture else noise())
        bindTexture(5, noise())
        if (filled && p.rimWidth <= 0.0f) c.set4f("uRim", 0.0f, p.rimSoftness, 0.0f, 0.0f)
        if (!trailOn) c.set3f("uTrailP", 0.0f, 0.0f, 0.0f)
        GlStateManager.enableBlend()
        if (p.blend == 1) GlStateManager.tryBlendFuncSeparate(1, 769, 0, 1)
        else GlStateManager.tryBlendFuncSeparate(1, 771, 0, 1)
        quad()
        GlStateManager.disableBlend()
    }

    private fun common(prog: Program, p: GlowParams) {
        prog.set2f("uScreen", screenW.toFloat(), screenH.toFloat())
        prog.set2f("uCenter", centerX, centerY)
        prog.set1f("uHasShape", if (hasShape) 1.0f else 0.0f)
        prog.set1i("uDirection", p.direction)
        prog.set1f("uMirror", if (p.mirror) 1.0f else 0.0f)
        bindTexture(4, lutTexture)
        bindTexture(6, if (hasShape) shapeTotal!!.texture else lutTexture)
    }

    private fun uploadLut(p: GlowParams) {
        if (lutTexture < 0) {
            lutTexture = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(lutTexture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071)
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 64, 2, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null as ByteBuffer?)
        }
        LUT_BYTES.clear()
        put(p.glowColors)
        put(p.rimColors)
        LUT_BYTES.flip()
        GlStateManager.bindTexture(lutTexture)
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 64, 2, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, LUT_BYTES)
    }

    private fun noise(): Int {
        if (noiseTexture >= 0) return noiseTexture
        val data = BufferUtils.createByteBuffer(65536)
        var x = 625341585
        repeat(16384) {
            x = x xor (x shl 13)
            x = x xor (x ushr 17)
            x = x xor (x shl 5)
            data.put(x.toByte()).put((x ushr 8).toByte()).put(0.toByte()).put((-1).toByte())
        }
        data.flip()
        noiseTexture = TextureUtil.glGenTextures()
        GlStateManager.bindTexture(noiseTexture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT)
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 128, 128, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, data)
        return noiseTexture
    }

    private fun prepare(w: Int, h: Int, quality: Int): Boolean {
        if (w < 16 || h < 16) return false
        if (!compiled || filesGeneration != AssetSource.generation()) {
            if (compiled) {
                deletePrograms()
                broken = false
                brokenReason = null
            }
            compile()
        }
        if (broken) return false
        val scale = if (quality == 2 && w.toLong() * h.toLong() * 4L <= MAX_MASK_PIXELS && 2 * Math.max(w, h) <= maxTexture) 2 else 1
        if (mask != null && w == screenW && h == screenH && scale == maskScale) return true
        val saved = utilState.save(false)
        try {
            deleteTargets()
            screenW = w
            screenH = h
            maskScale = scale
            val mw = w * scale
            val mh = h * scale
            mask = GlTarget.create(mw, mh, fmtR, pixR, true, true)
            rows = target(mw, mh, true)
            dist = target(mw, mh, true)
            if (mask == null) {
                fail("the mask framebuffer is incomplete", null)
                return false
            }
            return true
        } catch (e: LinkageError) {
            fail("making the framebuffers failed", e)
            return false
        } catch (e: RuntimeException) {
            fail("making the framebuffers failed", e)
            return false
        } finally {
            saved.restore()
        }
    }

    private fun target(w: Int, h: Int, twoChannels: Boolean): GlTarget =
        GlTarget.create(w, h, if (twoChannels) fmtRG else fmtR, if (twoChannels) pixRG else pixR, true, false)
            ?: throw IllegalStateException("framebuffer ${w}x$h is incomplete")

    private fun deletePrograms() {
        for (program in arrayOf(maskP, downP, blurP, rowsP, colsP, trailP, compositeP, tintP, momentsP, totalP)) {
            if (program != null) GL20.glDeleteProgram(program.id)
        }
        totalP = null
        momentsP = null
        tintP = null
        compositeP = null
        trailP = null
        colsP = null
        rowsP = null
        blurP = null
        downP = null
        maskP = null
    }

    private fun compile() {
        compiled = true
        filesGeneration = AssetSource.generation()
        if (!AssetSource.ready()) {
            broken = true
            brokenReason = "its files aren't here yet (the visuals' pack)"
            return
        }
        val previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        try {
            val caps = GLContext.getCapabilities()
            rg = caps.OpenGL30
            fmtR = if (rg) 33321 else 32856
            pixR = if (rg) 6403 else 6408
            fmtRG = if (rg) 33323 else 32856
            pixRG = if (rg) 33319 else 6408
            maxTexture = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE)
            val common = read("common.glsl")
            val pass = read("pass.vsh")
            maskP = Program.link("mask", read("mask.vsh"), read("mask.fsh"), "uTex")
            downP = Program.link("down", pass, read("down.fsh"), "uTex")
            blurP = Program.link("blur", pass, read("blur.fsh"), "uTex")
            rowsP = Program.link("edt_h", pass, read("edt_h.fsh"), "uMask", "uNear")
            colsP = Program.link("edt_v", pass, read("edt_v.fsh"), "uRows", "uNear")
            trailP = Program.link("trail", pass, read("trail.fsh"), "uPrev", "uCover", "uHalo")
            compositeP = Program.link("composite", pass, common + read("composite.fsh"), "sMask", "sDist", "sHalo", "sTrail", "sLut", "sNoise", "sShape")
            tintP = Program.link("tint", pass, common + read("tint.fsh"), "sMask", null, null, null, "sLut", null, "sShape")
            if (rg) {
                momentsP = Program.link("moments", pass, read("moments.fsh"), "uTex")
                totalP = Program.link("total", pass, read("total.fsh"), "uA", "uB")
            } else {
                shapeFailed = true
            }
        } catch (e: LinkageError) {
            fail(e.message ?: "the shaders did not compile", e)
        } catch (e: RuntimeException) {
            fail(e.message ?: "the shaders did not compile", e)
        } finally {
            GL20.glUseProgram(previous)
        }
    }

    private fun deleteTargets() {
        GlTarget.delete(mask)
        GlTarget.delete(rows)
        GlTarget.delete(dist)
        for (k in levels.indices) {
            GlTarget.delete(levels[k])
            levels[k] = null
        }
        GlTarget.delete(haloA)
        GlTarget.delete(haloB)
        GlTarget.delete(trailA)
        GlTarget.delete(trailB)
        GlTarget.delete(shapeA)
        GlTarget.delete(shapeB)
        GlTarget.delete(shapeTotal)
        shapeTotal = null
        shapeB = null
        shapeA = null
        trailB = null
        trailA = null
        haloB = null
        haloA = null
        dist = null
        rows = null
        mask = null
        hasShape = false
        trailLevel = -1
        haloLevel = -1
        trailClean = true
        maskDrawn = false
    }

    @JvmName("release")
    internal fun release() {
        if (mask == null && lutTexture < 0 && noiseTexture < 0) return
        val saved = utilState.save(false)
        try {
            deleteTargets()
            if (lutTexture >= 0) {
                TextureUtil.deleteTexture(lutTexture)
                lutTexture = -1
            }
            if (noiseTexture >= 0) {
                TextureUtil.deleteTexture(noiseTexture)
                noiseTexture = -1
            }
        } catch (e: LinkageError) {
            Core.LOG.warn("Freeing the glow's framebuffers failed", e)
        } catch (e: RuntimeException) {
            Core.LOG.warn("Freeing the glow's framebuffers failed", e)
        } finally {
            saved.restore()
        }
    }

    private fun fail(reason: String, error: Throwable?) {
        if (!broken) {
            broken = true
            brokenReason = reason
            if (error != null) Core.LOG.warn("Glow switched off ({})", reason, error)
            else Core.LOG.warn("Glow switched off ({})", reason)
        }
        maskDrawn = false
    }

    @JvmName("setMeasuring")
    internal fun setMeasuring(on: Boolean) {
        if (on && !measuring) {
            maskTimer.reset()
            glowTimer.reset()
        }
        measuring = on && !profiling
    }

    @JvmName("setProfiling")
    internal fun setProfiling(on: Boolean) {
        profiling = on
        if (on) {
            measuring = false
            for (i in PARTS.indices) {
                if (partTimers[i] == null) partTimers[i] = GpuTimer()
                partTimers[i]!!.reset()
            }
        }
    }

    @JvmName("partReport")
    internal fun partReport(): String {
        val sb = StringBuilder()
        var total = 0.0f
        for (i in PARTS.indices) {
            val ms = partTimers[i]?.millis() ?: 0.0f
            total += ms
            sb.append(PARTS[i]).append(String.format(Locale.ROOT, " %.3f  ", ms))
        }
        return sb.append(String.format(Locale.ROOT, "= %.3f ms GPU", total)).toString()
    }

    private fun partBegin(i: Int) {
        if (profiling) partTimers[i]!!.begin()
    }

    private fun partEnd(i: Int) {
        if (profiling) partTimers[i]!!.end()
    }

    @JvmName("gpuMillis")
    internal fun gpuMillis(): Float = maskTimer.millis() + glowTimer.millis()

    @JvmName("cpuMillis")
    internal fun cpuMillis(): Float = cpuMillis

    @JvmName("maskScale")
    internal fun maskScale(): Int = maskScale

    @JvmName("dump")
    internal fun dump(dir: File?): String {
        val sb = StringBuilder()
        val trail = if (trailOnA) trailA else trailB
        val targets = arrayOf(mask, dist, haloB, levels[1], levels[3], trail)
        val names = arrayOf("mask", "dist", "halo", "level1", "level3", "trail")
        val bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
        for (i in targets.indices) {
            val t = targets[i]
            if (t == null) {
                sb.append(names[i]).append(": none  ")
                continue
            }
            val buf = BufferUtils.createByteBuffer(t.width * t.height * 4)
            GlStateManager.bindTexture(t.texture)
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf)
            val img = BufferedImage(t.width, t.height, BufferedImage.TYPE_INT_RGB)
            var nonZero = 0
            var maxR = 0
            for (y in 0 until t.height) {
                for (x in 0 until t.width) {
                    val o = (y * t.width + x) * 4
                    val r = buf.get(o).toInt() and 0xFF
                    val g = buf.get(o + 1).toInt() and 0xFF
                    val b = buf.get(o + 2).toInt() and 0xFF
                    if (r > 0) ++nonZero
                    maxR = Math.max(maxR, r)
                    img.setRGB(x, t.height - 1 - y, (r shl 16) or (g shl 8) or b)
                }
            }
            try {
                ImageIO.write(img, "png", File(dir, "glowdump_${names[i]}.png"))
            } catch (e: IOException) {
                Core.LOG.warn("dump failed", e)
            }
            sb.append(names[i]).append(' ').append(t.width).append('x').append(t.height).append(": ")
                .append(nonZero).append(" px with r>0, max r ").append(maxR).append("  ")
        }
        sb.append("projected center ").append(centerX.toInt()).append(',').append(centerY.toInt()).append(" filled ").append(maskFilled)
        val total = shapeTotal
        if (hasShape && total != null) {
            val f = BufferUtils.createFloatBuffer(8)
            GlStateManager.bindTexture(total.texture)
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_FLOAT, f)
            val m = f.get(0)
            sb.append(String.format(Locale.ROOT, ", measured center %.0f,%.0f (coverage %.1f)", f.get(1) / m * screenW, f.get(2) / m * screenH, m))
        }
        GlStateManager.bindTexture(bound)
        return sb.toString()
    }

    @JvmName("screenWidth")
    internal fun screenWidth(): Int = screenW

    @JvmName("screenHeight")
    internal fun screenHeight(): Int = screenH

    private class State {
        private var gl30 = false
        private var drawFb = 0
        private var readFb = 0
        private var program = 0
        private var activeUnit = 0
        private var scissor = false
        private val viewport = IntArray(4)
        private val bindings = IntArray(7)
        private var withTextures = false

        fun save(textures: Boolean): State {
            gl30 = GLContext.getCapabilities().OpenGL30
            drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
            readFb = if (gl30) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
            program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
            activeUnit = GL11.glGetInteger(34016)
            scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
            INTS.clear()
            GL11.glGetInteger(GL11.GL_VIEWPORT, INTS)
            for (i in viewport.indices) viewport[i] = INTS.get(i)
            withTextures = textures
            if (textures) {
                for (i in bindings.indices) {
                    GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + i)
                    bindings[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
                }
                GlStateManager.setActiveTexture(activeUnit)
            }
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST)
            return this
        }

        fun bindTarget() {
            bindFramebuffers()
            GlStateManager.viewport(viewport[0], viewport[1], viewport[2], viewport[3])
        }

        fun restore() {
            bindFramebuffers()
            GlStateManager.viewport(viewport[0], viewport[1], viewport[2], viewport[3])
            GL20.glUseProgram(program)
            if (withTextures) {
                for (i in bindings.lastIndex downTo 0) {
                    GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + i)
                    GlStateManager.bindTexture(bindings[i])
                }
                GlStateManager.enableDepth()
                GlStateManager.depthMask(true)
                GlStateManager.enableCull()
                GlStateManager.enableAlpha()
                GlStateManager.disableBlend()
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            }
            GlStateManager.setActiveTexture(activeUnit)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
        }

        private fun bindFramebuffers() {
            if (gl30 && readFb != drawFb) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFb)
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
            }
        }
    }

    private class Program private constructor(val id: Int) {
        private val uniforms = HashMap<String, Int>()

        private fun u(name: String): Int = uniforms.getOrPut(name) { GL20.glGetUniformLocation(id, name) }

        fun use() {
            GL20.glUseProgram(id)
        }

        fun set1i(name: String, v: Int) {
            GL20.glUniform1i(u(name), v)
        }

        fun set1f(name: String, v: Float) {
            GL20.glUniform1f(u(name), v)
        }

        fun set2f(name: String, a: Float, b: Float) {
            GL20.glUniform2f(u(name), a, b)
        }

        fun set3f(name: String, a: Float, b: Float, c: Float) {
            GL20.glUniform3f(u(name), a, b, c)
        }

        fun set4f(name: String, a: Float, b: Float, c: Float, d: Float) {
            GL20.glUniform4f(u(name), a, b, c, d)
        }

        companion object {
            fun link(name: String, vertex: String, fragment: String, vararg samplers: String?): Program {
                val vs = compile(name, GL20.GL_VERTEX_SHADER, vertex)
                val fs = compile(name, GL20.GL_FRAGMENT_SHADER, fragment)
                val p = GL20.glCreateProgram()
                GL20.glAttachShader(p, vs)
                GL20.glAttachShader(p, fs)
                GL20.glLinkProgram(p)
                GL20.glDeleteShader(vs)
                GL20.glDeleteShader(fs)
                if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
                    Core.LOG.warn("Glow shader '{}' failed to link: {}", name, GL20.glGetProgramInfoLog(p, 4096))
                    GL20.glDeleteProgram(p)
                    throw IllegalStateException("shader $name did not link")
                }
                val program = Program(p)
                GL20.glUseProgram(p)
                for (i in samplers.indices) {
                    val sampler = samplers[i] ?: continue
                    GL20.glUniform1i(program.u(sampler), i)
                }
                return program
            }

            private fun compile(name: String, type: Int, source: String): Int {
                val s = GL20.glCreateShader(type)
                GL20.glShaderSource(s, source)
                GL20.glCompileShader(s)
                if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
                    Core.LOG.warn("Glow shader '{}' failed to compile: {}", name, GL20.glGetShaderInfoLog(s, 4096))
                    GL20.glDeleteShader(s)
                    throw IllegalStateException("shader $name did not compile")
                }
                return s
            }
        }
    }

    private companion object {
        const val ROOT = "glow/"
        const val LEVELS = 7
        const val MAX_SIGMA = 8.0f
        const val MAX_MASK_PIXELS = 0x1000000L
        const val SHAPE_LEVEL = 5
        const val SHAPE_W = 16
        const val SHAPE_H = 8
        val INTS = BufferUtils.createIntBuffer(16)
        val FLOATS = BufferUtils.createFloatBuffer(16)
        val LUT_BYTES = BufferUtils.createByteBuffer(512)
        val PARTS = arrayOf("mask", "levels", "rim", "halo", "trail", "shape", "composite")

        fun openGl20(): Boolean = try {
            GLContext.getCapabilities().OpenGL20
        } catch (_: LinkageError) {
            false
        } catch (_: RuntimeException) {
            false
        }

        fun read(name: String): String = ShaderFiles.require(ROOT + name)

        fun put(colors: IntArray) {
            for (c in colors) {
                LUT_BYTES.put((c shr 16).toByte()).put((c shr 8).toByte()).put(c.toByte()).put((c ushr 24).toByte())
            }
        }

        fun bindTexture(unit: Int, texture: Int) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit)
            GlStateManager.bindTexture(texture)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        }

        fun quad() {
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
            wr.pos(0.0, 0.0, 0.0).tex(0.0, 0.0).endVertex()
            wr.pos(1.0, 0.0, 0.0).tex(1.0, 0.0).endVertex()
            wr.pos(1.0, 1.0, 0.0).tex(1.0, 1.0).endVertex()
            wr.pos(0.0, 1.0, 0.0).tex(0.0, 1.0).endVertex()
            tess.draw()
        }
    }
}
