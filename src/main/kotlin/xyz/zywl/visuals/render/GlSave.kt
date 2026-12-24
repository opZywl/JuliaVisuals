/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.render

import java.lang.reflect.Field
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GLContext
import xyz.zywl.visuals.compat.ReflectionHelper
import xyz.zywl.visuals.core.Core

class GlSave {
    private var program = 0
    private var activeUnit = 0
    private var drawFb = 0
    private var readFb = 0
    private var matrixMode = 0
    private val viewport = IntArray(4)
    private val textures = IntArray(UNITS)
    private val texture2d = BooleanArray(2)
    private var blend = false
    private var depth = false
    private var cull = false
    private var alpha = false
    private var lighting = false
    private var scissor = false
    private var rescale = false
    private var fog = false
    private var depthMask = false
    private var colorMaterial = false
    private var depthFunc = 0
    private var srcRgb = 0
    private var dstRgb = 0
    private var srcAlpha = 0
    private var dstAlpha = 0
    private var frontFace = 0
    private var shadeModel = 0
    private var saved = false
    private var quick = false
    private var probe: GlSave? = null
    private val clearColor = FloatArray(4)

    fun save(): GlSave {
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        drawFb = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        readFb = if (gl30()) GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) else drawFb
        matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE)
        INTS.clear()
        GL11.glGetInteger(GL11.GL_VIEWPORT, INTS)
        for (i in 0 until 4) {
            viewport[i] = INTS.get(i)
        }
        for (i in 0 until UNITS) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + i)
            textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
            if (i < 2) {
                texture2d[i] = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
            }
        }
        GlStateManager.setActiveTexture(activeUnit)
        blend = GL11.glIsEnabled(GL11.GL_BLEND)
        depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
        lighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
        scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        rescale = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL)
        fog = GL11.glIsEnabled(GL11.GL_FOG)
        colorMaterial = GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL)
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
        depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC)
        srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB)
        dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB)
        srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA)
        dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA)
        frontFace = GL11.glGetInteger(GL11.GL_FRONT_FACE)
        shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL)
        FLOATS.clear()
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, FLOATS)
        for (i in 0 until 4) {
            clearColor[i] = FLOATS.get(i)
        }
        quick = false
        saved = true
        return this
    }

    fun saveQuick(): GlSave {
        if (quickOff || !Record.ready() || OptiFineCompat.shadersActive()) {
            return save()
        }
        val now = System.currentTimeMillis()
        if (checks < FIRST_CHECKS || now >= nextCheck) {
            checks++
            nextCheck = now + CHECK_MS
            val p = probe ?: GlSave().also { probe = it }
            val read = p.readRecord()
            save()
            val differs = if (read) p.differsFrom(this) else null
            if (differs != null) {
                if (differs.startsWith("program") || !Record.trackerPresent()) {
                    quickOff = true
                    Core.LOG.info("Weapons: GL state saves read the driver from now on (GlStateManager's record differs: {})", differs)
                } else if (!Record.toldDiffers) {
                    Record.toldDiffers = true
                    Core.LOG.info("Weapons: GlStateManager's record differs from the driver here ({}); LabyMod tracks the state, kept", differs)
                }
            }
            return this
        }
        if (!readRecord()) {
            return save()
        }
        return this
    }

    private fun readRecord(): Boolean {
        try {
            val p = Record.program()
            program = if (p < 0) 0 else p
            activeUnit = OpenGlHelper.defaultTexUnit + Record.activeUnit()
            for (i in 0 until UNITS) {
                textures[i] = Record.texture(i)
                if (i < 2) {
                    texture2d[i] = Record.texture2d(i)
                }
            }
            blend = Record.on(Record.blendOn, Record.blendState)
            depth = Record.on(Record.depthOn, Record.depthState)
            cull = Record.on(Record.cullOn, Record.cullState)
            alpha = Record.on(Record.alphaOn, Record.alphaState)
            lighting = Record.on(null, Record.lightingState)
            rescale = Record.on(null, Record.rescaleState)
            fog = Record.on(Record.fogOn, Record.fogState)
            colorMaterial = Record.on(Record.colorMaterialOn, Record.colorMaterialState)
            val d = Record.depthState.get(null)
            depthMask = Record.depthMask.getBoolean(d)
            depthFunc = Record.depthFunc.getInt(d)
            val b = Record.blendState.get(null)
            srcRgb = Record.blendSrc.getInt(b)
            dstRgb = Record.blendDst.getInt(b)
            srcAlpha = Record.blendSrcAlpha.getInt(b)
            dstAlpha = Record.blendDstAlpha.getInt(b)
            shadeModel = Record.shadeModel.getInt(null)
        } catch (e: ReflectiveOperationException) {
            Record.broken(e)
            return false
        } catch (e: RuntimeException) {
            Record.broken(e)
            return false
        }
        quick = true
        saved = true
        return true
    }

    private fun differsFrom(full: GlSave): String? {
        if (program != full.program) {
            return "program $program / ${full.program}"
        }
        if (activeUnit != full.activeUnit) {
            return "active texture unit"
        }
        for (i in 0 until UNITS) {
            if (textures[i] != full.textures[i]) {
                return "texture of unit $i"
            }
        }
        if (texture2d[0] != full.texture2d[0] || texture2d[1] != full.texture2d[1]) {
            return "texture switch"
        }
        if (blend != full.blend || srcRgb != full.srcRgb || dstRgb != full.dstRgb || srcAlpha != full.srcAlpha || dstAlpha != full.dstAlpha) {
            return "blending"
        }
        if (depth != full.depth || depthMask != full.depthMask || depthFunc != full.depthFunc) {
            return "depth"
        }
        if (cull != full.cull || alpha != full.alpha || lighting != full.lighting || rescale != full.rescale || fog != full.fog || colorMaterial != full.colorMaterial) {
            return "switches"
        }
        if (shadeModel != full.shadeModel) {
            return "shade model"
        }
        return null
    }

    fun fog(): Boolean = fog

    fun bindTarget() {
        bindFramebuffers()
        GlStateManager.viewport(viewport[0], viewport[1], viewport[2], viewport[3])
    }

    fun viewport(): IntArray = viewport

    fun drawFramebuffer(): Int = drawFb

    fun restore() {
        if (!saved) {
            return
        }
        saved = false
        if (!quick) {
            bindFramebuffers()
            GlStateManager.viewport(viewport[0], viewport[1], viewport[2], viewport[3])
        }
        GL20.glUseProgram(program)
        for (i in UNITS - 1 downTo 0) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + i)
            GlStateManager.bindTexture(textures[i])
            if (i < 2) {
                if (texture2d[i]) {
                    GlStateManager.enableTexture2D()
                } else {
                    GlStateManager.disableTexture2D()
                }
            }
        }
        GlStateManager.setActiveTexture(activeUnit)
        toggle(blend, GL11.GL_BLEND)
        toggle(depth, GL11.GL_DEPTH_TEST)
        toggle(cull, GL11.GL_CULL_FACE)
        toggle(alpha, GL11.GL_ALPHA_TEST)
        toggle(lighting, GL11.GL_LIGHTING)
        toggle(rescale, GL12.GL_RESCALE_NORMAL)
        toggle(fog, GL11.GL_FOG)
        toggle(colorMaterial, GL11.GL_COLOR_MATERIAL)
        if (!quick) {
            if (scissor) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST)
            } else {
                GL11.glDisable(GL11.GL_SCISSOR_TEST)
            }
        }
        GlStateManager.depthMask(depthMask)
        GlStateManager.depthFunc(depthFunc)
        GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha)
        if (!quick) {
            GL11.glFrontFace(frontFace)
        }
        GlStateManager.shadeModel(shadeModel)
        GlStateManager.colorMask(true, true, true, true)
        if (!quick) {
            GlStateManager.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3])
            GlStateManager.matrixMode(matrixMode)
        }
        GlStateManager.resetColor()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    private fun bindFramebuffers() {
        if (gl30() && readFb != drawFb) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFb)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFb)
        } else {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawFb)
        }
    }

    companion object {
        private const val UNITS = 4
        private const val CHECK_MS = 2000L
        private const val FIRST_CHECKS = 30
        private val INTS = BufferUtils.createIntBuffer(16)
        private val FLOATS = BufferUtils.createFloatBuffer(16)
        private var gl30Supported: Boolean? = null
        private var programChecked = false
        private var programAsk = false
        private var checks = 0
        private var nextCheck = 0L
        private var quickOff = false

        private fun gl30(): Boolean {
            gl30Supported?.let { return it }
            val supported = try {
                GLContext.getCapabilities().OpenGL30
            } catch (e: LinkageError) {
                false
            } catch (e: RuntimeException) {
                false
            }
            gl30Supported = supported
            return supported
        }

        @JvmStatic
        fun trackedProgram(): Int = try {
            if (Record.ready()) Record.program() else -1
        } catch (e: IllegalAccessException) {
            -1
        } catch (e: RuntimeException) {
            -1
        }

        @JvmStatic
        fun texture2dOn(unit: Int): Boolean = try {
            !Record.ready() || Record.texture2d(unit)
        } catch (e: IllegalAccessException) {
            true
        } catch (e: RuntimeException) {
            true
        }

        @JvmStatic
        fun blendOn(): Boolean {
            try {
                if (Record.ready()) {
                    return Record.on(Record.blendOn, Record.blendState)
                }
            } catch (ignored: IllegalAccessException) {
            } catch (ignored: RuntimeException) {
            }
            return GL11.glIsEnabled(GL11.GL_BLEND)
        }

        @JvmStatic
        fun boundProgram(): Int {
            val tracked = trackedProgram()
            if (tracked >= 0) {
                return tracked
            }
            if (!programChecked || programAsk) {
                val p = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
                if (!programChecked) {
                    programChecked = true
                    programAsk = p != 0
                }
                return p
            }
            return 0
        }

        private fun toggle(on: Boolean, cap: Int) {
            when (cap) {
                GL11.GL_BLEND -> if (on) GlStateManager.enableBlend() else GlStateManager.disableBlend()
                GL11.GL_DEPTH_TEST -> if (on) GlStateManager.enableDepth() else GlStateManager.disableDepth()
                GL11.GL_CULL_FACE -> if (on) GlStateManager.enableCull() else GlStateManager.disableCull()
                GL11.GL_ALPHA_TEST -> if (on) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
                GL11.GL_LIGHTING -> if (on) GlStateManager.enableLighting() else GlStateManager.disableLighting()
                GL11.GL_FOG -> if (on) GlStateManager.enableFog() else GlStateManager.disableFog()
                GL11.GL_COLOR_MATERIAL -> if (on) GlStateManager.enableColorMaterial() else GlStateManager.disableColorMaterial()
                else -> if (on) GlStateManager.enableRescaleNormal() else GlStateManager.disableRescaleNormal()
            }
        }
    }

    private object Record {
        private var looked = false
        private var available = false
        var toldDiffers = false
        private var toldBroken = false
        lateinit var alphaState: Field
        lateinit var lightingState: Field
        lateinit var colorMaterialState: Field
        lateinit var blendState: Field
        lateinit var depthState: Field
        lateinit var fogState: Field
        lateinit var cullState: Field
        lateinit var rescaleState: Field
        lateinit var activeUnitState: Field
        lateinit var textureState: Field
        lateinit var shadeModel: Field
        lateinit var alphaOn: Field
        lateinit var colorMaterialOn: Field
        lateinit var blendOn: Field
        lateinit var depthOn: Field
        lateinit var fogOn: Field
        lateinit var cullOn: Field
        lateinit var blendSrc: Field
        lateinit var blendDst: Field
        lateinit var blendSrcAlpha: Field
        lateinit var blendDstAlpha: Field
        lateinit var depthMask: Field
        lateinit var depthFunc: Field
        lateinit var booleanState: Field
        lateinit var textureOn: Field
        lateinit var textureName: Field
        private var trackerProgram: Field? = null

        fun ready(): Boolean {
            if (!looked) {
                looked = true
                try {
                    lookUp()
                    available = true
                } catch (e: ReflectiveOperationException) {
                    unreadable(e)
                } catch (e: RuntimeException) {
                    unreadable(e)
                }
            }
            return available
        }

        private fun unreadable(e: Exception) {
            Core.LOG.info("Weapons: GlStateManager's record can't be read ({}); GL state saves read the driver", e.toString())
        }

        private fun lookUp() {
            val gsm = GlStateManager::class.java
            alphaState = field(gsm, "alphaState", "field_179160_a")
            lightingState = field(gsm, "lightingState", "field_179158_b")
            colorMaterialState = field(gsm, "colorMaterialState", "field_179156_d")
            blendState = field(gsm, "blendState", "field_179157_e")
            depthState = field(gsm, "depthState", "field_179154_f")
            fogState = field(gsm, "fogState", "field_179155_g")
            cullState = field(gsm, "cullState", "field_179167_h")
            rescaleState = field(gsm, "rescaleNormalState", "field_179172_r")
            activeUnitState = field(gsm, "activeTextureUnit", "field_179162_o")
            textureState = field(gsm, "textureState", "field_179174_p")
            shadeModel = field(gsm, "activeShadeModel", "field_179173_q")
            booleanState = field(lightingState.get(null).javaClass, "currentState", "field_179201_b")
            alphaOn = field(alphaState.get(null).javaClass, "alphaTest", "field_179208_a")
            colorMaterialOn = field(colorMaterialState.get(null).javaClass, "colorMaterial", "field_179191_a")
            val blend = blendState.get(null).javaClass
            blendOn = field(blend, "blend", "field_179213_a")
            blendSrc = field(blend, "srcFactor", "field_179211_b")
            blendDst = field(blend, "dstFactor", "field_179212_c")
            blendSrcAlpha = field(blend, "srcFactorAlpha", "field_179209_d")
            blendDstAlpha = field(blend, "dstFactorAlpha", "field_179210_e")
            val depth = depthState.get(null).javaClass
            depthOn = field(depth, "depthTest", "field_179052_a")
            depthMask = field(depth, "maskEnabled", "field_179050_b")
            depthFunc = field(depth, "depthFunc", "field_179051_c")
            fogOn = field(fogState.get(null).javaClass, "fog", "field_179049_a")
            cullOn = field(cullState.get(null).javaClass, "cullFace", "field_179054_a")
            val units = textureState.get(null) as Array<*>
            if (units.size < UNITS) {
                throw IllegalStateException("only ${units.size} texture units")
            }
            val texture = units[0]!!.javaClass
            textureOn = field(texture, "texture2DState", "field_179060_a")
            textureName = field(texture, "textureName", "field_179059_b")
            on(blendOn, blendState)
            on(null, lightingState)
            texture(0)
            texture2d(0)
            activeUnitState.getInt(null)
            shadeModel.getInt(null)
            trackerProgram = try {
                val tracker = Class.forName("net.labymod.core.laby3d.opengl.GlStateTracker", false, GlSave::class.java.classLoader)
                val f = tracker.getDeclaredField("currentProgram")
                f.isAccessible = true
                f.getInt(null)
                f
            } catch (e: LinkageError) {
                null
            } catch (e: ReflectiveOperationException) {
                null
            } catch (e: RuntimeException) {
                null
            }
        }

        private fun field(owner: Class<*>, vararg names: String): Field = ReflectionHelper.findField(owner, *names)

        fun trackerPresent(): Boolean = trackerProgram != null

        fun program(): Int = trackerProgram?.getInt(null) ?: -1

        fun on(outer: Field?, state: Field): Boolean {
            var s = state.get(null)
            if (outer != null) {
                s = outer.get(s)
            }
            return booleanState.getBoolean(s)
        }

        fun activeUnit(): Int = activeUnitState.getInt(null)

        fun texture(unit: Int): Int = textureName.getInt((textureState.get(null) as Array<*>)[unit])

        fun texture2d(unit: Int): Boolean = booleanState.getBoolean(textureOn.get((textureState.get(null) as Array<*>)[unit]))

        fun broken(e: Exception) {
            available = false
            if (!toldBroken) {
                toldBroken = true
                Core.LOG.info("Weapons: GlStateManager's record can't be read ({}); GL state saves read the driver", e.toString())
            }
        }
    }
}
