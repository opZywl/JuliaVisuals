/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import java.util.Arrays
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.setting.ColorSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20

@JvmSuppressWildcards
internal class WeaponRenderer(private val shaders: WeaponShader) {
    private var program: WeaponShader.Program? = null
    private var white = -1
    private val rgb = FloatArray(3)
    private var light: WeaponLight? = null
    private var fog = false
    private var time = 0.0f
    private var baseBlend = true
    @JvmField var module: WeaponsModule? = null
    private var clearStrings = false
    private val bowPoses = HashMap<String, FloatArray>()
    private val bowPoseArrays = HashMap<String, FloatArray>()
    private val tipPoint = FloatArray(3)
    private val eyelessPoses = HashMap<String, FloatArray>()

    private fun flatShading(): Boolean {
        return module?.pixelShading?.get() == WeaponOptions.PixelShading.FLAT
    }

    private fun pixelHalos(): Boolean {
        return module?.let { it.glowStyle.get() == WeaponOptions.GlowStyle.PIXEL_HALO } ?: true
    }

    fun shaders(): WeaponShader {
        return shaders
    }

    fun beginShaded(light: WeaponLight, fog: Boolean, time: Float): Boolean {
        val p = shaders.weapon()
        if (p == null) {
            return false
        }
        p.use()
        light.apply(p)
        p.set1f("uFog", (if (fog) 1.0f else 0.0f))
        p.set1f("uTime", time)
        p.set1f("uAlpha", 1.0f)
        program = p
        this.light = light
        this.fog = fog
        this.time = time
        return true
    }

    fun program(): WeaponShader.Program? {
        return program
    }

    fun setTime(time: Float) {
        this.time = time
    }

    fun endShaded() {
        program = null
        baseBlend = true
    }

    fun setBaseBlend(on: Boolean) {
        this.baseBlend = on
    }

    fun setClearStrings(on: Boolean) {
        this.clearStrings = on
    }

    fun draw(a: WeaponAssets, lod: Int, look: Look, mode: Mode, mirrored: Boolean) {
        val bow = a.def.bow
        if (bow != null) {
            drawBow(a, bow, lod, look, mode, mirrored)
            return
        }
        drawModel(a, lod, look, mode, mirrored)
    }

    private fun drawModel(a: WeaponAssets, lod: Int, look: Look, mode: Mode, mirrored: Boolean) {
        if (look.pixel && drawPixel(a, lod, look, mode, mirrored)) {
            return
        }
        val mesh = a.mesh(lod)
        if (mesh == null) {
            return
        }
        if (mirrored) {
            GL11.glFrontFace(2304)
        }
        try {
            when (mode) {
                Mode.SHADED -> drawShaded(a, mesh, look)
                Mode.MASK -> drawMask(a, mesh, look)
                Mode.SIMPLE -> drawSimple(a, mesh, look)
            }
            return
        } finally {
            if (mirrored) {
                GL11.glFrontFace(2305)
            }
        }
    }

    private fun drawBow(a: WeaponAssets, bow: WeaponDef.Bow, lod: Int, look: Look, mode: Mode, mirrored: Boolean) {
        val def = a.def
        val own = look.poses
        val pixelMesh = if (look.pixel) a.pixelTwin().pixelMesh(0) else null
        val pixel = pixelMesh != null
        val rigid = pixel || mode != Mode.SHADED || program == null
        look.poses = bowPoses(def, bow, look, own, rigid)
        try {
            drawModel(a, lod, look, mode, mirrored)
            drawString(def, bow, look, pixel, rigid, pixelMesh?.pixel ?: 0f, mode == Mode.MASK)
        } finally {
            look.poses = own
        }
    }

    private fun poseArray(part: String, angle: Float, slide: Float, shown: Float): FloatArray {
        val p = bowPoseArrays.getOrPut(part) { FloatArray(4) }
        p[0] = angle
        p[1] = slide
        p[2] = 1.0f
        p[3] = shown
        return p
    }

    private fun bowPoses(def: WeaponDef, b: WeaponDef.Bow, look: Look, own: Map<String, FloatArray>?, rigid: Boolean): Map<String, FloatArray> {
        bowPoses.clear()
        if (own != null) {
            bowPoses.putAll(own)
        }
        if (b.arrow != null) {
            for (string in def.pivots.keys) {
                if (!ridesOn(def, string, b.arrow)) continue
                val slide = (if (string.equals(b.arrow)) b.draw * Math.max(0.0f, look.bowPull) else 0.0f)
                bowPoses.put(string, poseArray(string, 0.0f, slide, (if (look.bowNocked) 1.0f else 0.0f)))
            }
            if (!def.pivots.containsKey(b.arrow)) {
                bowPoses.put(b.arrow, poseArray(b.arrow, 0.0f, 0.0f, (if (look.bowNocked) 1.0f else 0.0f)))
            }
        }
        for (entry in b.fan.entries) {
            val mine = (if (own != null) own.get(entry.key) else null)
            val angle = entry.value * look.bowBend + ((if (mine != null) mine[0] else 0.0f))
            if (angle == 0.0f && mine == null) continue
            bowPoses.put(entry.key, poseArray(entry.key, angle, (if (mine != null) mine[1] else 0.0f), (if (mine != null) mine[3] else 1.0f)))
        }
        val k = b.bend * look.bowBend
        if (rigid && k != 0.0f) {
            for (limb in b.limbs) {
                var before = 0.0
                for (i in 0 until limb.size) {
                    val pv = def.pivots.get(limb[i])
                    if (pv == null) continue
                    val next = (if (i + 1 < limb.size) def.pivots.get(limb[i + 1]) else null)
                    val d0 = Math.max(0.0f, Math.abs(pv.origin[1]) - b.from)
                    val d1 = Math.max(0.0f, ((if (next != null) Math.abs(next.origin[1]) else Math.abs(b.tips[1]))) - b.from)
                    val turn = Math.atan((k * (d0 + d1)).toDouble())
                    val mine = (if (own != null) own.get(limb[i]) else null)
                    val p = poseArray(limb[i], Math.toDegrees((turn - before).toDouble()).toFloat() + ((if (mine != null) mine[0] else 0.0f)), (if (mine != null) mine[1] else 0.0f), (if (mine != null) mine[3] else 1.0f))
                    bowPoses.put(limb[i], p)
                    before = turn
                }
            }
        }
        return bowPoses
    }

    private fun stringTip(def: WeaponDef, b: WeaponDef.Bow, look: Look, i: Int, rigid: Boolean, out: FloatArray): FloatArray {
        out[0] = b.tips[i * 3]
        out[1] = b.tips[i * 3 + 1]
        out[2] = b.tips[i * 3 + 2]
        val k = b.bend * look.bowBend
        if (k == 0.0f) {
            return out
        }
        val limb = b.limbs[i]
        if (rigid && limb.size > 0) {
            posedPoint(def, look.poses, limb[limb.size - 1], out)
            return out
        }
        val s = (if (out[1] < 0.0f) -1.0f else 1.0f)
        val d = Math.max(0.0f, Math.abs(out[1]) - b.from)
        out[0] = out[0] - k * d * d
        out[1] = out[1] - s * 0.6667f * k * k * d * d * d
        return out
    }

    private fun drawString(def: WeaponDef, b: WeaponDef.Bow, look: Look, pixel: Boolean, rigid: Boolean, pixelSize: Float, mask: Boolean) {
        val up = stringTip(def, b, look, 0, rigid, FloatArray(3))
        val down = stringTip(def, b, look, 1, rigid, tipPoint)
        val nock = floatArrayOf(b.nock[0] - b.draw * look.bowPull, b.nock[1], (if (look.bowNocked) b.nock[2] else 0.0f))
        val t = Tessellator.getInstance()
        val wr = t.getWorldRenderer()
        if (mask) {
            bind(0, whiteTexture())
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            wr.begin(7, DefaultVertexFormats.POSITION_TEX)
            stringShape(wr, true, up, down, nock, pixel, pixelSize, 1.0f, 1.0f, 1.0f, 1.0f)
            t.draw()
            return
        }
        val lit = if (!b.stringGlow) light?.light else null
        val lr = (if (lit != null) lit[0] else 1.0f)
        val lg = (if (lit != null) lit[1] else 1.0f)
        val lb = (if (lit != null) lit[2] else 1.0f)
        val glow = (if (b.stringGlow) b.glow(look.bowPull, look.flare) else 1.0f)
        val clear = clearStrings && b.stringAlpha < 0.999f
        val alpha = look.alpha * b.stringAlpha
        val pre = (if (clear) alpha else 1.0f)
        val c = b.stringColor
        val r = ((c shr 16) and 0xFF).toFloat() / 255.0f * lr * glow * pre
        val g = ((c shr 8) and 0xFF).toFloat() / 255.0f * lg * glow * pre
        val bl = (c and 0xFF).toFloat() / 255.0f * lb * glow * pre
        GL20.glUseProgram(0)
        val lightmapOn = GlSave.texture2dOn(1)
        val blendWas = GlSave.blendOn()
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit.toInt())
        GlStateManager.disableTexture2D()
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
        GlStateManager.disableTexture2D()
        GlStateManager.disableLighting()
        if (clear) {
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
        } else {
            GlStateManager.disableBlend()
        }
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR)
        stringShape(wr, false, up, down, nock, pixel, pixelSize, r, g, bl, (if (clear) alpha else look.alpha))
        t.draw()
        GlStateManager.enableTexture2D()
        if (lightmapOn) {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit.toInt())
            GlStateManager.enableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
        }
        if (blendWas) {
            GlStateManager.enableBlend()
        } else if (clear) {
            GlStateManager.disableBlend()
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        program?.use()
    }

    private fun drawShaded(a: WeaponAssets, mesh: WeaponMesh, look: Look) {
        val p = program
        if (p == null) {
            return
        }
        val s = look.settings
        val def = a.def
        bind(1, (if (a.material >= 0) a.material else whiteTexture()))
        bind(2, (if (a.normal >= 0) a.normal else whiteTexture()))
        bind(0, (if (a.albedo >= 0) a.albedo else whiteTexture()))
        p.set1f("uHasMaps", (if (a.albedo >= 0 && a.material >= 0) 1.0f else 0.0f))
        p.set1f("uHasNormalMap", (if (a.normal >= 0) 1.0f else 0.0f))
        p.set1f("uAlpha", look.alpha)
        p.set1f("uWear", ((s?.wear?.getFloat() ?: 0.0f) / 100.0f))
        p.set1f("uGlow", (s?.glow?.getFloat() ?: 1.0f))
        p.set1f("uSeed", look.seed)
        p.set1f("uHeat", (if (look.heat < 0.0f) def.heatIdle else look.heat))
        p.set1f("uHeatIdle", def.heatIdle)
        setCore(p, def)
        p.set1f("uSheen", look.enchant.toFloat())
        p.set3f("uSheenColor", 0.55f, 0.32f, 1.0f)
        p.set1f("uGlint", look.glint)
        p.set1f("uReveal", look.reveal)
        p.set1f("uFlare", look.flare)
        val finish = look.finish(def)
        p.set1f("uBendFrom", def.bendFrom)
        val bow = def.bow
        val bowK = (if (bow != null) bow.bend * look.bowBend else 0.0f)
                if (bow != null && bowK != 0.0f) {
            p.set1f("uBowFrom", bow.from)
        }
        mesh.begin()
        var chainOn = false
        var bendOn = false
        var bowOn = false
        try {
            for (part in mesh.parts) {
                val pose = look.poses?.get(part.name)
                                if (pose != null && pose[3] < 0.5f || part.name.endsWith("#static")) continue
                val fans = bow != null && bowK != 0.0f && bow.fan.containsKey(part.name)
                val bowBent = bow != null && bowK != 0.0f && !fans && (bow.arrow == null || !ridesOn(def, part.name, bow.arrow))
                                if (bowBent != bowOn) {
                    p.set1f("uBowBend", (if (bowBent) bowK else 0.0f))
                    bowOn = bowBent
                }
                material(p, def, s, part, finish)
                val bend = look.bend != 0.0f && def.roleOf(part.name) == WeaponDef.Role.BLADE
                                if (bend || bendOn) {
                    p.set1f("uBend", (if (bend) look.bend else 0.0f))
                    bendOn = bend
                }
                val chain = def.roleOf(part.name) == WeaponDef.Role.CHAIN && def.chainPath != null
                                if (chain) {
                    val c = def.chainPath
                    p.set4f("uChainPath", c[0], c[1], c[2], c[3])
                    p.set1f("uChainPhase", look.chainPhase)
                }
                if (chain != chainOn) {
                    p.set1f("uChain", (if (chain) 1.0f else 0.0f))
                    chainOn = chain
                }
                if (fans) {
                    GlStateManager.pushMatrix()
                    followBend(def, part.name, bowK)
                    drawPosed(def, mesh, part, look.poses)
                    GlStateManager.popMatrix()
                    continue
                }
                drawPosed(def, mesh, part, look.poses)
            }
        } finally {
            if (chainOn) {
                p.set1f("uChain", 0.0f)
            }
            if (bendOn) {
                p.set1f("uBend", 0.0f)
            }
            if (bowOn) {
                p.set1f("uBowBend", 0.0f)
            }
            WeaponMesh.end()
        }
    }

    private fun material(p: WeaponShader.Program, def: WeaponDef, s: WeaponSettings?, part: WeaponMesh.Part, finish: WeaponOptions.Finish) {
        p.set4f("uRect", part.uvRect[0], part.uvRect[1], part.uvRect[2], part.uvRect[3])
        when (def.roleOf(part.name)) {
            WeaponDef.Role.BLADE -> {
                p.set1f("uMat", finish.code.toFloat())
                val paint = s?.paint
                if (finish == WeaponOptions.Finish.PAINTED && paint != null) {
                    color(paint, 0.0f)
                    p.set3f("uColA", rgb[0], rgb[1], rgb[2])
                    color(paint, 1.0f)
                    p.set3f("uColB", rgb[0], rgb[1], rgb[2])
                } else {
                    accentColor(s, def)
                    p.set3f("uColA", rgb[0], rgb[1], rgb[2])
                    p.set3f("uColB", rgb[0], rgb[1], rgb[2])
                }
            }
            WeaponDef.Role.METAL -> {
                p.set1f("uMat", 20.0f)
                p.setColor("uColA", def.metalColor)
                p.set1f("uRough", def.metalRoughness)
            }
            WeaponDef.Role.HANDLE -> {
                p.set1f("uMat", 21.0f)
                val handleColor = s?.handleColor
                if (handleColor != null) {
                    color(handleColor, 0.5f)
                    p.set3f("uColA", rgb[0], rgb[1], rgb[2])
                } else {
                    p.setColor("uColA", def.handleColor)
                }
                val own = WeaponOptions.HandleMaterial.of(def.handleMaterial)
                val chosen = (s?.handleMaterial?.get() ?: own)
                p.set1f("uHandle", (if (chosen == own) 0.0f else chosen.code.toFloat()))
                p.set1f("uRough", (if (chosen == WeaponOptions.HandleMaterial.RUBBER) 0.8f else 0.6f))
            }
            WeaponDef.Role.ACCENT -> {
                p.set1f("uMat", 22.0f)
                accentColor(s, def)
                p.set3f("uColA", rgb[0], rgb[1], rgb[2])
            }
            WeaponDef.Role.ENERGY -> {
                p.set1f("uMat", 23.0f)
                accentColor(s, def)
                p.set3f("uColA", rgb[0], rgb[1], rgb[2])
            }
            WeaponDef.Role.PAINT -> {
                p.set1f("uMat", 24.0f)
                accentColor(s, def)
                p.set3f("uColA", rgb[0], rgb[1], rgb[2])
            }
            WeaponDef.Role.CHAIN -> {
                p.set1f("uMat", 25.0f)
                p.set1f("uRough", 0.38f)
            }
            else -> {
                p.set1f("uMat", 0.0f)
            }
        }
    }

    private fun accentColor(s: WeaponSettings?, def: WeaponDef) {
        val accent = s?.accent
        if (accent != null) {
            color(accent, 0.5f)
        } else {
            val c = def.accentColor
            rgb[0] = ((c shr 16) and 0xFF).toFloat() / 255.0f
            rgb[1] = ((c shr 8) and 0xFF).toFloat() / 255.0f
            rgb[2] = (c and 0xFF).toFloat() / 255.0f
        }
    }

    private fun color(c: ColorSetting, position: Float) {
        val v = c.getColor(position)
        rgb[0] = ((v shr 16) and 0xFF).toFloat() / 255.0f
        rgb[1] = ((v shr 8) and 0xFF).toFloat() / 255.0f
        rgb[2] = (v and 0xFF).toFloat() / 255.0f
    }

    private fun drawPosed(def: WeaponDef, mesh: WeaponMesh, part: WeaponMesh.Part, poses: Map<String, FloatArray>?) {
        if (!moves(def, part.name, poses, 0)) {
            mesh.draw(part)
            return
        }
        GlStateManager.pushMatrix()
        applyPose(def, part.name, poses, 0, null, null)
        mesh.draw(part)
        GlStateManager.popMatrix()
    }

    private fun idleMotion(def: WeaponDef, name: String, idle: FloatArray) {
        val pv = def.pivots.get(name)
        if (pv == null) {
            return
        }
        val t = time
        val l = Math.sqrt((pv.axis[0] * pv.axis[0] + pv.axis[1] * pv.axis[1] + pv.axis[2] * pv.axis[2]).toDouble()).toFloat()
        if (l < 1.0E-6f) {
            return
        }
        val ax = pv.axis[0] / l
        val ay = pv.axis[1] / l
        val az = pv.axis[2] / l
        val bob = (if (idle[2] > 0.0f) idle[1] * Math.sin(Math.PI * 2 * t / idle[2].toDouble()).toFloat() else 0.0f)
        GlStateManager.translate((pv.origin[0] + ax * bob).toFloat(), (pv.origin[1] + ay * bob).toFloat(), (pv.origin[2] + az * bob).toFloat())
        GlStateManager.rotate(((t * idle[0].toDouble() % 360.0).toFloat()).toFloat(), ax.toFloat(), ay.toFloat(), az.toFloat())
        GlStateManager.translate((-pv.origin[0]).toFloat(), (-pv.origin[1]).toFloat(), (-pv.origin[2]).toFloat())
    }

    private fun applyPose(def: WeaponDef, name: String, poses: Map<String, FloatArray>?, depth: Int, stretch: Map<String, Float>?, rigid: String?) {
        val pv = def.pivots.get(name)
        if (pv != null && pv.parent != null && depth < 8) {
            applyPose(def, pv.parent, poses, depth + 1, stretch, rigid)
        }
        val idle = def.idle[name]
        if (idle != null) {
            idleMotion(def, name, idle)
        }
        val pose = (if (poses != null) poses.get(name) else null)
                if (pose != null) {
            val f = (if (stretch != null) stretch.get(name) else null)
                        posePart(def, name, pose, (if (name.equals(rigid)) 0.0f else ((if (f != null) f else 1.0f))))
        }
    }

    private fun drawPixel(a: WeaponAssets, lod: Int, look: Look, mode: Mode, mirrored: Boolean): Boolean {
        val px = a.pixelTwin()
        px.request(0, a.tier == WeaponAssets.Tier.FULL)
        val pm = px.pixelMesh((if (a.tier == WeaponAssets.Tier.CARD) 0 else lod))
        if (pm == null || px.pixelModel == null) {
            return false
        }
        if (mirrored) {
            GL11.glFrontFace(2304)
        }
        try {
            when (mode) {
                Mode.SHADED -> drawPixelShaded(px, pm, look)
                Mode.MASK -> drawPixelMask(px, pm, look)
                Mode.SIMPLE -> drawPixelBaked(px, look)
            }
            return true
        } finally {
            if (mirrored) {
                GL11.glFrontFace(2305)
            }
        }
    }

    private fun drawPixelShaded(px: WeaponAssets, pm: PixelMesh, look: Look) {
        val pp = shaders.pixel()
        val lighting = light
        if (pp == null || lighting == null) {
            drawPixelBaked(px, look)
            return
        }
        val def = px.def
        val s = look.settings
        val finish = look.finish(def)
        val pal = px.palette(finish)
        pal.update(def, px.pixelModel!!, s, finish, FxFrame.currentFrame())
        pp.use()
        lighting.applyPixel(pp)
        pp.set1f("uFog", (if (fog) 1.0f else 0.0f))
        pp.set1f("uTime", time)
        pp.set1f("uFlat", (if (flatShading()) 1.0f else 0.0f))
        pp.set1f("uCalm", (if (calm()) 1.0f else 0.0f))
        pp.set1f("uFinish", pal.pattern.toFloat())
        pp.set1f("uHandle", pal.handle.toFloat())
        pp.set2f("uAlong", pm.alongMin, pm.alongMax)
        pp.set1f("uPixel", pm.pixel)
        pp.set1f("uWear", ((s?.wear?.getFloat() ?: 0.0f) / 100.0f))
        pp.set1f("uSeed", (def.id.hashCode() and 0x3FF).toFloat())
        pp.set1f("uSheen", look.enchant.toFloat())
        pp.set1f("uGlint", look.glint)
        pp.set1f("uReveal", look.reveal)
        pp.set1f("uFlare", look.flare)
        pp.set1f("uGlow", (s?.glow?.getFloat() ?: 1.0f))
        pp.set1f("uAlpha", look.alpha)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
        if (look.enchant == 2) {
            GlStateManager.setActiveTexture((OpenGlHelper.defaultTexUnit + 2).toInt())
            Minecraft.getMinecraft().getTextureManager().bindTexture(GLINT)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
        }
        bind(0, pal.texture())
        val clearBlade = finish == WeaponOptions.Finish.ICE
        var halos = pixelHalos()
        val ghost = look.alpha < 0.999f
        val heat = (if (look.heat < 0.0f) def.heatIdle else look.heat)
        pp.set1f("uHeat", heat)
        pp.set1f("uHeatIdle", def.heatIdle)
        setCore(pp, def)
        val edgeHalos = pal.edgeGlows || heat > 0.0f
        pp.set1f("uBendFrom", def.bendFrom)
        var bendSet = 0.0f
        var chainSet = false
        if (def.chainPath != null) {
            val c = def.chainPath
            pp.set4f("uChainPath", c[0], c[1], c[2], c[3])
            pp.set1f("uChainPhase", look.chainPhase)
        }
        val cut = extendCut(def, look, pm)
        var cutSet: FloatArray? = null
        pp.set4f("uClip", 0.0f, 0.0f, 0.0f, 1.0E9f)
        val poses = pixelPoses(def, look.poses)
        pm.begin()
        try {
            pp.set1f("uPass", 0.0f)
            for (part in pm.parts) {
                if (hidden(look, part.name!!) || eyeHidden(def, look, part.name!!, true)) continue
                bendSet = pixelBend(pp, def, look, part.name!!, bendSet)
                chainSet = pixelChain(pp, def, part.name!!, chainSet)
                cutSet = pixelCut(pp, (if (part.name!!.equals(def.extend)) cut else eyeCut(def, look, pm, part.name!!)), cutSet)
                val pushed = pushEye(def, look, pm, part, pushPose(def, part.name!!, poses, pm, cut != null))
                PixelMesh.draw(part.first, part.count)
                if (!clearBlade) {
                    PixelMesh.draw(part.bladeFirst, part.bladeCount)
                }
                popPose(pushed)
            }
            var anyClear = clearBlade
            var anyHalo = false
            for (part in pm.parts) {
                anyClear = anyClear or (part.clearCount > 0)
                anyHalo = anyHalo or (part.haloCount > 0 || edgeHalos && part.edgeHaloCount > 0)
            }
            if (!anyClear) halos = halos and anyHalo
            if (anyClear || halos) {
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
                GlStateManager.depthMask(false)
                if (anyClear) {
                    pp.set1f("uPass", 1.0f)
                    for (part in pm.parts) {
                        if (hidden(look, part.name!!) || eyeHidden(def, look, part.name!!, true)) continue
                        bendSet = pixelBend(pp, def, look, part.name!!, bendSet)
                        chainSet = pixelChain(pp, def, part.name!!, chainSet)
                        cutSet = pixelCut(pp, (if (part.name!!.equals(def.extend)) cut else eyeCut(def, look, pm, part.name!!)), cutSet)
                        val pushed = pushEye(def, look, pm, part, pushPose(def, part.name!!, poses, pm, cut != null))
                        PixelMesh.draw(part.clearFirst, part.clearCount)
                        if (clearBlade) {
                            PixelMesh.draw(part.bladeFirst, part.bladeCount)
                        }
                        popPose(pushed)
                    }
                }
                if (halos) {
                    pp.set1f("uPass", 2.0f)
                    for (part in pm.parts) {
                        if (hidden(look, part.name!!) || eyeHidden(def, look, part.name!!, true)) continue
                        bendSet = pixelBend(pp, def, look, part.name!!, bendSet)
                        chainSet = pixelChain(pp, def, part.name!!, chainSet)
                        cutSet = pixelCut(pp, (if (part.name!!.equals(def.extend)) cut else eyeCut(def, look, pm, part.name!!)), cutSet)
                        val pushed = pushEye(def, look, pm, part, pushPose(def, part.name!!, poses, pm, cut != null))
                        PixelMesh.draw(part.haloFirst, part.haloCount)
                        if (edgeHalos) {
                            PixelMesh.draw(part.edgeHaloFirst, part.edgeHaloCount)
                        }
                        popPose(pushed)
                    }
                }
                if (!ghost) {
                    GlStateManager.depthMask(true)
                }
                if (!baseBlend) {
                    GlStateManager.disableBlend()
                }
            }
        } finally {
            PixelMesh.end()
            if (bendSet != 0.0f) {
                pp.set1f("uBend", 0.0f)
            }
            if (chainSet) {
                pp.set1f("uChain", 0.0f)
            }
            if (cutSet != null) {
                pp.set4f("uClip", 0.0f, 0.0f, 0.0f, 1.0E9f)
            }
            val baseProgram = program
            if (baseProgram != null) baseProgram.use() else GL20.glUseProgram(0)
        }
    }

    private fun pixelPoses(def: WeaponDef, poses: Map<String, FloatArray>?): Map<String, FloatArray>? {
        if (def.eye == null || poses == null) {
            return poses
        }
        eyelessPoses.clear()
        for (e in poses.entries) {
            if (def.eye.owns(e.key)) continue
            eyelessPoses.put(e.key, e.value)
        }
        return  (if (eyelessPoses.isEmpty()) null else eyelessPoses)
    }

    private fun drawPixelMask(px: WeaponAssets, pm: PixelMesh, look: Look) {
        bind(0, whiteTexture())
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        val poses = pixelPoses(px.def, look.poses)
        pm.beginShape()
        try {
            for (part in pm.parts) {
                if (hidden(look, part.name!!) || eyeHidden(px.def, look, part.name!!, false)) continue
                val pushed = pushEye(px.def, look, pm, part, pushPose(px.def, part.name!!, poses, pm, false))
                PixelMesh.draw(part.first, part.count)
                PixelMesh.draw(part.bladeFirst, part.bladeCount)
                PixelMesh.draw(part.clearFirst, part.clearCount)
                popPose(pushed)
            }
        } finally {
            PixelMesh.end()
        }
    }

    private fun drawPixelBaked(px: WeaponAssets, look: Look) {
        val pm = px.pixelMesh(0)
        if (pm == null || !pm.hasBaked() || px.pixelModel == null) {
            return
        }
        val def = px.def
        val s = look.settings
        val finish = look.finish(def)
        val pal = px.palette(finish)
        pal.update(def, px.pixelModel!!, s, finish, FxFrame.currentFrame())
        val key = ((if (s != null) s.version() else 0)).toLong() * 1000003L + finish.ordinal.toLong() * 7919L + ((if (pal.animated) ClientClock.millis() / 100L else 0L))
        if (pm.bakedKey != key) {
            px.bakeColors(pm, pal, s, key)
        }
        bind(0, whiteTexture())
        RenderHelper.enableStandardItemLighting()
        GlStateManager.enableRescaleNormal()
        GlStateManager.color(1.0f, 1.0f, 1.0f, look.alpha.toFloat())
        val poses = pixelPoses(def, look.poses)
        pm.beginBaked()
        try {
            for (part in pm.parts) {
                if (hidden(look, part.name!!) || eyeHidden(def, look, part.name!!, false)) continue
                val pushed = pushEye(def, look, pm, part, pushPose(def, part.name!!, poses, pm, false))
                PixelMesh.draw(part.bFirst, part.bCount)
                popPose(pushed)
            }
            RenderHelper.disableStandardItemLighting()
            val lm = currentLightmap()
            val bx = lm[0]
            val by = lm[1]
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit.toInt(), 240.0f, 240.0f)
            for (part in pm.parts) {
                if (hidden(look, part.name!!) || eyeHidden(def, look, part.name!!, false)) continue
                val pushed = pushEye(def, look, pm, part, pushPose(def, part.name!!, poses, pm, false))
                PixelMesh.draw(part.bGlowFirst, part.bGlowCount)
                PixelMesh.draw(part.bClearFirst, part.bClearCount)
                popPose(pushed)
            }
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit.toInt(), bx.toFloat(), by.toFloat())
        } finally {
            PixelMesh.end()
            GlStateManager.resetColor()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            RenderHelper.disableStandardItemLighting()
        }
    }

    private fun pushPose(def: WeaponDef, name: String, poses: Map<String, FloatArray>?, pm: PixelMesh, cutExtend: Boolean): Boolean {
        if (!moves(def, name, poses, 0)) {
            return false
        }
        GlStateManager.pushMatrix()
        applyPose(def, name, poses, 0, pm.stretch, (if (cutExtend) def.extend else null))
        return true
    }

    private fun drawMask(a: WeaponAssets, mesh: WeaponMesh, look: Look) {
        bind(0, (if (a.albedo >= 0) a.albedo else whiteTexture()))
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        mesh.begin()
        try {
            for (part in mesh.parts) {
                val pose = look.poses?.get(part.name)
                                if (pose != null && pose[3] < 0.5f || a.def.roleOf(part.name) == WeaponDef.Role.CHAIN) continue
                drawPosed(a.def, mesh, part, look.poses)
            }
        } finally {
            WeaponMesh.end()
        }
    }

    private fun drawSimple(a: WeaponAssets, mesh: WeaponMesh, look: Look) {
        val s = look.settings
        val def = a.def
        val finish = look.finish(def)
        RenderHelper.enableStandardItemLighting()
        GlStateManager.enableRescaleNormal()
        mesh.begin()
        try {
            for (part in mesh.parts) {
                var c: Int
                val pose = look.poses?.get(part.name)
                                if (pose != null && pose[3] < 0.5f || def.roleOf(part.name) == WeaponDef.Role.CHAIN) continue
                var painted = false
                if (part.name.endsWith("#static")) {
                    bind(0, whiteTexture())
                    GlStateManager.color(0.34f, 0.35f, 0.37f, look.alpha.toFloat())
                    drawPosed(def, mesh, part, look.poses)
                    continue
                }
                when (def.roleOf(part.name)) {
                    WeaponDef.Role.BLADE -> {
                        c = (if (finish == WeaponOptions.Finish.PAINTED) s?.paint?.getColor(0.5f) ?: finish.swatch else finish.swatch)
                    }
                    WeaponDef.Role.METAL -> {
                        c = def.metalColor
                    }
                    WeaponDef.Role.HANDLE -> {
                        c = (s?.handleColor?.getColor(0.5f) ?: def.handleColor)
                    }
                    WeaponDef.Role.ACCENT, WeaponDef.Role.ENERGY, WeaponDef.Role.PAINT -> {
                        c = (s?.accent?.getColor(0.5f) ?: def.accentColor)
                    }
                    else -> {
                        c = -1
                        painted = true
                    }
                }
                bind(0, (if (painted && a.albedo >= 0) a.albedo else whiteTexture()))
                GlStateManager.color((((c shr 16) and 0xFF).toFloat() / 255.0f).toFloat(), (((c shr 8) and 0xFF).toFloat() / 255.0f).toFloat(), ((c and 0xFF).toFloat() / 255.0f).toFloat(), look.alpha.toFloat())
                drawPosed(def, mesh, part, look.poses)
            }
        } finally {
            WeaponMesh.end()
            RenderHelper.disableStandardItemLighting()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
    }

    fun whiteTexture(): Int {
        if (white < 0) {
            white = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(white.toInt())
            val px = BufferUtils.createByteBuffer(4)
            px.put((-1).toByte()).put((-1).toByte()).put((-1).toByte()).put((-1).toByte())
            (px as Buffer).flip()
            GL11.glTexParameteri(3553, 10241, 9728)
            GL11.glTexParameteri(3553, 10240, 9728)
            GL11.glTexImage2D(3553, 0, 32856, 1, 1, 0, 6408, 5121, px)
        }
        return white
    }

    enum class Mode { SHADED, MASK, SIMPLE }

    class Look {
        @JvmField var settings: WeaponSettings? = null
        @JvmField var alpha = 1.0f
        @JvmField var enchant = 0
        @JvmField var heat = -1.0f
        @JvmField var seed = 0.0f
        @JvmField var glint = -1.0f
        @JvmField var poses: Map<String, FloatArray>? = null
        @JvmField var finish: WeaponOptions.Finish? = null
        @JvmField var chainPhase = 0.0f
        @JvmField var reveal = 10000.0f
        @JvmField var flare = 0.0f
        @JvmField var bend = 0.0f
        @JvmField var pixel = false
        @JvmField var bowBend = 0.0f
        @JvmField var bowPull = 0.0f
        @JvmField var bowNocked = false
        @JvmField var eye: FloatArray? = null

        fun set(s: WeaponSettings?): Look {
            settings = s
            alpha = 1.0f
            enchant = 0
            heat = -1.0f
            seed = 0.0f
            glint = -1.0f
            poses = null
            finish = null
            chainPhase = 0.0f
            reveal = 10000.0f
            flare = 0.0f
            bend = 0.0f
            pixel = false
            bowBend = 0.0f
            bowPull = 0.0f
            bowNocked = false
            eye = null
            return this
        }

        fun copy(o: Look): Look {
            settings = o.settings
            alpha = o.alpha
            enchant = o.enchant
            heat = o.heat
            seed = o.seed
            glint = o.glint
            poses = o.poses
            finish = o.finish
            chainPhase = o.chainPhase
            reveal = o.reveal
            flare = o.flare
            bend = o.bend
            pixel = o.pixel
            bowBend = o.bowBend
            bowPull = o.bowPull
            bowNocked = o.bowNocked
            eye = o.eye
            return this
        }

        fun finish(def: WeaponDef): WeaponOptions.Finish {
            val explicit = finish
            if (explicit != null) return explicit
            val options = settings
            val f = if (options != null) options.effectiveFinish() else WeaponOptions.Finish.of(def.finish)
            return f ?: WeaponOptions.Finish.STEEL_POLISHED
        }
    }

    companion object {
        private val STRETCH: FloatBuffer = BufferUtils.createFloatBuffer(16)
        private val GLINT = ResourceLocation("textures/misc/enchanted_item_glint.png")
        private val EYE_REST = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)

        private fun calm(): Boolean {
            return Core.instance?.isReduceFlashing == true
        }

        private fun followBend(def: WeaponDef, part: String, k: Float) {
            val pv = def.pivots.get(part)
            if (pv == null) {
                return
            }
            val b = def.bow ?: return
            val y = pv.origin[1]
            val s = (if (y < 0.0f) -1.0f else 1.0f)
            val d = Math.max(0.0f, Math.abs(y) - b.from)
            val dx = -k * d * d
            val dy = -s * 0.6667f * k * k * d * d * d
            val turn = s * Math.toDegrees((Math.atan((2.0f * k * d).toDouble())).toDouble()).toFloat()
            GlStateManager.translate((pv.origin[0] + dx).toFloat(), (pv.origin[1] + dy).toFloat(), pv.origin[2].toFloat())
            GlStateManager.rotate(turn.toFloat(), 0.0f, 0.0f, 1.0f)
            GlStateManager.translate((-pv.origin[0]).toFloat(), (-pv.origin[1]).toFloat(), (-pv.origin[2]).toFloat())
        }

        private fun ridesOn(def: WeaponDef, part: String?, root: String): Boolean {
            var name: String? = part
            var depth = 0
            while (name != null && depth < 8) {
                depth++
                if (name.equals(root)) {
                    return true
                }
                val pv = def.pivots.get(name)
                name = (if (pv != null) pv.parent else null)
            }
            return false
        }

        private fun stringShape(wr: WorldRenderer, mask: Boolean, up: FloatArray, down: FloatArray, nock: FloatArray, pixel: Boolean, pixelSize: Float, r: Float, g: Float, bl: Float, alpha: Float) {
            if (pixel && pixelSize > 0.0f) {
                pixelString(wr, mask, up, nock, pixelSize, r, g, bl, alpha)
                pixelString(wr, mask, down, nock, pixelSize, r, g, bl, alpha)
            } else {
                cord(wr, mask, up, nock, 0.0021f, r, g, bl, alpha)
                cord(wr, mask, nock, down, 0.0021f, r, g, bl, alpha)
            }
        }

        private fun vertex(wr: WorldRenderer, mask: Boolean, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
            if (mask) {
                wr.pos(x.toDouble(), y.toDouble(), z.toDouble()).tex(0.5, 0.5).endVertex()
            } else {
                wr.pos(x.toDouble(), y.toDouble(), z.toDouble()).color(r, g, b, a).endVertex()
            }
        }

        private fun cord(wr: WorldRenderer, mask: Boolean, a: FloatArray, b: FloatArray, radius: Float, r: Float, g: Float, bl: Float, alpha: Float) {
            var dx = b[0] - a[0]
            var dy = b[1] - a[1]
            var dz = b[2] - a[2]
            val len = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
            if (len < 1.0E-5f) {
                return
            }
            var ux = 0.0f
            var uy = 0.0f
            var uz = 1.0f
            dy /= len
            dz /= len
            var vx = dy * uz - dz * uy
            dx /= len
            var vy = dz * ux - dx * uz
            var vz = dx * uy - dy * ux
            val vl = Math.sqrt((vx * vx + vy * vy + vz * vz).toDouble()).toFloat()
            vy /= vl
            vz /= vl
            ux = vy * dz - vz * dy
            vx /= vl
            uy = vz * dx - vx * dz
            uz = vx * dy - vy * dx
            val shade = floatArrayOf(1.0f, 0.78f, 0.6f, 0.78f)
            val side = arrayOf(floatArrayOf(ux, uy, uz), floatArrayOf(vx, vy, vz), floatArrayOf(-ux, -uy, -uz), floatArrayOf(-vx, -vy, -vz))
            for (k in 0 until 4) {
                val s0 = side[k]
                val s1 = side[(k + 1) % 4]
                val k0x = (s0[0] + s1[0]) * radius
                val k0y = (s0[1] + s1[1]) * radius
                val k0z = (s0[2] + s1[2]) * radius
                val s2 = side[(k + 3) % 4]
                val k1x = (s2[0] + s0[0]) * radius
                val k1y = (s2[1] + s0[1]) * radius
                val k1z = (s2[2] + s0[2]) * radius
                val f = shade[k]
                vertex(wr, mask, a[0] + k1x, a[1] + k1y, a[2] + k1z, r * f, g * f, bl * f, alpha)
                vertex(wr, mask, a[0] + k0x, a[1] + k0y, a[2] + k0z, r * f, g * f, bl * f, alpha)
                vertex(wr, mask, b[0] + k0x, b[1] + k0y, b[2] + k0z, r * f, g * f, bl * f, alpha)
                vertex(wr, mask, b[0] + k1x, b[1] + k1y, b[2] + k1z, r * f, g * f, bl * f, alpha)
            }
        }

        private fun pixelString(wr: WorldRenderer, mask: Boolean, a: FloatArray, b: FloatArray, px: Float, r: Float, g: Float, bl: Float, alpha: Float) {
            val steps = Math.max(1, Math.round(Math.abs(b[1] - a[1]) / px))
            val h = px / 2.0f
            for (i in 0 .. steps) {
                val t = i.toFloat() / steps.toFloat()
                val x = Math.round((a[0] + (b[0] - a[0]) * t) / px).toFloat() * px
                val y = Math.round((a[1] + (b[1] - a[1]) * t) / px).toFloat() * px
                val z = Math.round((a[2] + (b[2] - a[2]) * t) / px).toFloat() * px
                box(wr, mask, x - h, y - h, z - h, x + h, y + h, z + h, r, g, bl, alpha)
            }
        }

        private fun box(wr: WorldRenderer, mask: Boolean, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, g: Float, b: Float, a: Float) {
            val s = 0.8f
            val t = 0.9f
            vertex(wr, mask, x0, y0, z1, r, g, b, a)
            vertex(wr, mask, x1, y0, z1, r, g, b, a)
            vertex(wr, mask, x1, y1, z1, r, g, b, a)
            vertex(wr, mask, x0, y1, z1, r, g, b, a)
            vertex(wr, mask, x0, y0, z0, r, g, b, a)
            vertex(wr, mask, x0, y1, z0, r, g, b, a)
            vertex(wr, mask, x1, y1, z0, r, g, b, a)
            vertex(wr, mask, x1, y0, z0, r, g, b, a)
            vertex(wr, mask, x1, y0, z0, r * s, g * s, b * s, a)
            vertex(wr, mask, x1, y1, z0, r * s, g * s, b * s, a)
            vertex(wr, mask, x1, y1, z1, r * s, g * s, b * s, a)
            vertex(wr, mask, x1, y0, z1, r * s, g * s, b * s, a)
            vertex(wr, mask, x0, y0, z0, r * s, g * s, b * s, a)
            vertex(wr, mask, x0, y0, z1, r * s, g * s, b * s, a)
            vertex(wr, mask, x0, y1, z1, r * s, g * s, b * s, a)
            vertex(wr, mask, x0, y1, z0, r * s, g * s, b * s, a)
            vertex(wr, mask, x0, y1, z0, r * t, g * t, b * t, a)
            vertex(wr, mask, x0, y1, z1, r * t, g * t, b * t, a)
            vertex(wr, mask, x1, y1, z1, r * t, g * t, b * t, a)
            vertex(wr, mask, x1, y1, z0, r * t, g * t, b * t, a)
            vertex(wr, mask, x0, y0, z0, r * t, g * t, b * t, a)
            vertex(wr, mask, x1, y0, z0, r * t, g * t, b * t, a)
            vertex(wr, mask, x1, y0, z1, r * t, g * t, b * t, a)
            vertex(wr, mask, x0, y0, z1, r * t, g * t, b * t, a)
        }

        private fun setCore(p: WeaponShader.Program, def: WeaponDef) {
            val c = def.core
            if (c == null) {
                p.set4f("uCore", 0.0f, 0.0f, 0.0f, 0.0f)
            } else {
                p.set4f("uCore", c[0], c[1], c[2], c[3])
            }
        }

        private fun moves(def: WeaponDef, name: String, poses: Map<String, FloatArray>?, depth: Int): Boolean {
            if (poses != null && poses.containsKey(name) || def.idle.containsKey(name)) {
                return true
            }
            val pv = def.pivots.get(name)
            return pv != null && pv.parent != null && depth < 8 && moves(def, pv.parent, poses, depth + 1)
        }

        @JvmStatic
        fun growForPoses(def: WeaponDef, mesh: WeaponMesh?, poses: Map<String, FloatArray>?, bounds: FloatArray) {
            if (mesh == null || (poses == null && def.idle.isEmpty())) {
                return
            }
            for (part in mesh.parts) {
                var dz: Float
                var dy: Float
                var dx: Float
                val pv = def.pivots.get(part.name)
                if (pv == null || !moves(def, part.name, poses, 0)) continue
                val pose = (if (poses != null) poses.get(part.name) else null)
                var reach = 0.0f
                for (k in 0 until 8) {
                    val x = (if ((k and 1) == 0) part.min[0] else part.max[0])
                    val y = (if ((k and 2) == 0) part.min[1] else part.max[1])
                    val z = (if ((k and 4) == 0) part.min[2] else part.max[2])
                    dx = x - pv.origin[0]
                    dy = y - pv.origin[1]
                    dz = z - pv.origin[2]
                    reach = Math.max(reach, Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat())
                }
                if (pose != null) {
                    reach = reach * Math.max(1.0f, pose[2]) + Math.abs(pose[1])
                }
                var center = pv.origin
                var parent = pv.parent
                var depth = 0
                while (parent != null && depth < 8) {
                    val pp = def.pivots[parent] ?: break
                    depth++
                    dx = center[0] - pp.origin[0]
                    dy = center[1] - pp.origin[1]
                    dz = center[2] - pp.origin[2]
                    reach += Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
                    center = pp.origin
                    parent = pp.parent
                }
                for (i in 0 until 3) {
                    bounds[i] = Math.min(bounds[i], center[i] - reach)
                    bounds[3 + i] = Math.max(bounds[3 + i], center[i] + reach)
                }
            }
        }

        @JvmStatic
        fun growForFan(def: WeaponDef, mesh: WeaponMesh?, bounds: FloatArray) {
            if (mesh == null || def.bow == null || def.bow.fan.isEmpty()) {
                return
            }
            for (part in mesh.parts) {
                growForFan(def, part.name, part.min, part.max, bounds)
            }
        }

        @JvmStatic
        fun growForFan(def: WeaponDef, mesh: PixelMesh?, bounds: FloatArray) {
            if (mesh == null || def.bow == null || def.bow.fan.isEmpty()) {
                return
            }
            for (part in mesh.parts) {
                growForFan(def, part.name, part.min, part.max, bounds)
            }
        }

        private fun growForFan(def: WeaponDef, name: String?, min: FloatArray, max: FloatArray, bounds: FloatArray) {
            val pv = if (def.bow?.fan?.containsKey(name) == true) def.pivots[name] else null
            val pivot = pv
            if (pv == null) {
                return
            }
            var reach = 0.0f
            for (k in 0 until 8) {
                val x = (if ((k and 1) == 0) min[0] else max[0])
                val y = (if ((k and 2) == 0) min[1] else max[1])
                val z = (if ((k and 4) == 0) min[2] else max[2])
                val dx = x - pv.origin[0]
                val dy = y - pv.origin[1]
                val dz = z - pv.origin[2]
                reach = Math.max(reach, Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat())
            }
            for (i in 0 until 3) {
                bounds[i] = Math.min(bounds[i], pv.origin[i] - reach)
                bounds[3 + i] = Math.max(bounds[3 + i], pv.origin[i] + reach)
            }
        }

        @JvmStatic
        fun posedPoint(def: WeaponDef, poses: Map<String, FloatArray>?, part: String?, p: FloatArray) {
            var name: String? = part
            var depth = 0
            while (name != null && depth < 8) {
                depth++
                val pv = def.pivots.get(name)
                val pose = (if (poses != null) poses.get(name) else null)
                            if (pv != null && pose != null) {
                    val l = Math.sqrt((pv.axis[0] * pv.axis[0] + pv.axis[1] * pv.axis[1] + pv.axis[2] * pv.axis[2]).toDouble()).toFloat()
                    val ax = (if (l > 1.0E-6f) pv.axis[0] / l else 0.0f)
                    val ay = (if (l > 1.0E-6f) pv.axis[1] / l else 1.0f)
                    val az = (if (l > 1.0E-6f) pv.axis[2] / l else 0.0f)
                    var x = p[0] - pv.origin[0]
                    var y = p[1] - pv.origin[1]
                    var z = p[2] - pv.origin[2]
                    val along = (x * ax + y * ay + z * az) * (Math.max(0.001f, pose[2]) - 1.0f)
                    x += ax * along
                    y += ay * along
                    z += az * along
                    if (pose[0] != 0.0f) {
                        val a = Math.toRadians((pose[0]).toDouble())
                        val c = Math.cos(a).toFloat()
                        val s = Math.sin(a).toFloat()
                        val d = (x * ax + y * ay + z * az) * (1.0f - c)
                        val rx = x * c + (ay * z - az * y) * s + ax * d
                        val ry = y * c + (az * x - ax * z) * s + ay * d
                        val rz = z * c + (ax * y - ay * x) * s + az * d
                        x = rx
                        y = ry
                        z = rz
                    }
                    p[0] = x + pv.origin[0] + ax * pose[1]
                    p[1] = y + pv.origin[1] + ay * pose[1]
                    p[2] = z + pv.origin[2] + az * pose[1]
                }
                name = (if (pv != null) pv.parent else null)
            }
        }

        private fun posePart(def: WeaponDef, name: String, pose: FloatArray, stretchFactor: Float) {
            val pv = def.pivots.get(name)
            var ox = 0.0f
            var oy = 0.0f
            var oz = 0.0f
            var ax = 0.0f
            var ay = 1.0f
            var az = 0.0f
            if (pv != null) {
                ox = pv.origin[0]
                oy = pv.origin[1]
                oz = pv.origin[2]
                val l = Math.sqrt((pv.axis[0] * pv.axis[0] + pv.axis[1] * pv.axis[1] + pv.axis[2] * pv.axis[2]).toDouble()).toFloat()
                if (l > 1.0E-6f) {
                    ax = pv.axis[0] / l
                    ay = pv.axis[1] / l
                    az = pv.axis[2] / l
                }
            }
            GlStateManager.translate((ox + ax * pose[1]).toFloat(), (oy + ay * pose[1]).toFloat(), (oz + az * pose[1]).toFloat())
            if (pose[0] != 0.0f) {
                GlStateManager.rotate(pose[0].toFloat(), ax.toFloat(), ay.toFloat(), az.toFloat())
            }
            if (pose[2] != 1.0f) {
                val k = (Math.max(0.001f, pose[2]) - 1.0f) * stretchFactor
                (STRETCH as Buffer).clear()
                STRETCH.put(floatArrayOf(1.0f + k * ax * ax, k * ax * ay, k * ax * az, 0.0f, k * ay * ax, 1.0f + k * ay * ay, k * ay * az, 0.0f, k * az * ax, k * az * ay, 1.0f + k * az * az, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f))
                (STRETCH as Buffer).flip()
                GlStateManager.multMatrix(STRETCH)
            }
            GlStateManager.translate((-ox).toFloat(), (-oy).toFloat(), (-oz).toFloat())
        }

        private fun extendCut(def: WeaponDef, look: Look, pm: PixelMesh): FloatArray? {
            val extend = def.extend
            val pose = if (extend != null) look.poses?.get(extend) else null
            val pv = if (pose != null && pose[2] < 0.999f) def.pivots[extend] else null
            val part = (if (pv != null) pm.part(def.extend) else null)
            val l = (if (pv != null) Math.sqrt((pv.axis[0] * pv.axis[0] + pv.axis[1] * pv.axis[1] + pv.axis[2] * pv.axis[2]).toDouble()).toFloat() else 0.0f)
                    if (part == null || pv == null || pose == null || l < 1.0E-6f) {
                return null
            }
            val ax = pv.axis[0] / l
            val ay = pv.axis[1] / l
            val az = pv.axis[2] / l
            var lo = Float.MAX_VALUE
            var hi = -3.4028235E38f
            for (k in 0 until 8) {
                val d = ((if ((k and 1) == 0) part.min[0] else part.max[0])) * ax + ((if ((k and 2) == 0) part.min[1] else part.max[1])) * ay + ((if ((k and 4) == 0) part.min[2] else part.max[2])) * az
                lo = Math.min(lo, d)
                hi = Math.max(hi, d)
            }
            val origin = pv.origin[0] * ax + pv.origin[1] * ay + pv.origin[2] * az
            val end = origin + Math.max(0.0f, pose[2]) * (hi - origin)
            return floatArrayOf(ax, ay, az, lo + Math.round((end - lo) / pm.pixel).toFloat() * pm.pixel)
        }

        private fun pixelCut(pp: WeaponShader.Program, want: FloatArray?, set: FloatArray?): FloatArray? {
            if ((if (want == null) set != null else !Arrays.equals(want, set))) {
                if (want != null) {
                    pp.set4f("uClip", want[0], want[1], want[2], want[3])
                } else {
                    pp.set4f("uClip", 0.0f, 0.0f, 0.0f, 1.0E9f)
                }
            }
            return want
        }

        private fun currentLightmap(): FloatArray {
            val fb = BufferUtils.createFloatBuffer(16)
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit.toInt())
            GL11.glGetFloat(2819, fb)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
            return floatArrayOf(fb.get(0), fb.get(1))
        }

        private fun pushEye(def: WeaponDef, look: Look, pm: PixelMesh, part: PixelMesh.Part, pushed: Boolean): Boolean {
            val e = def.eye
            if (e == null) {
                return pushed
            }
            val s = (look.eye ?: EYE_REST)
            var dx = 0.0f
            var dy = 0.0f
            var dz = 0.0f
            if (part.name!!.equals(e.pupil)) {
                val reach = Math.max(0.0f, e.pixels[1].toFloat() - s[2])
                dx = s[0] * pm.pixel
                dy = Math.max(-reach, Math.min(reach, s[1])) * pm.pixel
                dz = (if (s[3] < 0.0f) -(part.min[2] + part.max[2]) else 0.0f)
            } else if (part.name!!.equals(e.upper)) {
                dy = -s[2] * pm.pixel
            } else if (part.name!!.equals(e.lower)) {
                dy = s[2] * pm.pixel
            }
            if (dx == 0.0f && dy == 0.0f && dz == 0.0f) {
                return pushed
            }
            if (!pushed) {
                GlStateManager.pushMatrix()
            }
            GlStateManager.translate(dx.toFloat(), dy.toFloat(), dz.toFloat())
            return true
        }

        private fun eyeCut(def: WeaponDef, look: Look, pm: PixelMesh, part: String): FloatArray? {
            var fArray: FloatArray
            val e = def.eye
            val upper = e != null && part.equals(e.upper)
                    if (e == null || !upper && !part.equals(e.lower)) {
                return null
            }
            val gem = pm.part(e.gem)
            if (gem == null) {
                return null
            }
            val frame = (look.eye ?: EYE_REST)[2] * pm.pixel
            if (upper) {
                val fArray2 = FloatArray(4)
                fArray2[0] = 0.0f
                fArray2[1] = 1.0f
                fArray2[2] = 0.0f
                fArray = fArray2
                fArray2[3] = gem.max[1] + frame
            } else {
                val fArray3 = FloatArray(4)
                fArray3[0] = 0.0f
                fArray3[1] = -1.0f
                fArray3[2] = 0.0f
                fArray = fArray3
                fArray3[3] = -(gem.min[1] - frame)
            }
            return fArray
        }

        private fun eyeHidden(def: WeaponDef, look: Look, part: String, cut: Boolean): Boolean {
            val e = def.eye
            if (e == null) {
                return false
            }
            val frame = (look.eye ?: EYE_REST)[2]
            if (part.equals(e.pupil)) {
                return frame >= e.pixels[2].toFloat()
            }
            return !cut && (part.equals(e.upper) || part.equals(e.lower)) && frame < e.pixels[2].toFloat()
        }

        private fun pixelChain(pp: WeaponShader.Program, def: WeaponDef, part: String, set: Boolean): Boolean {
            val on = def.chainPath != null && def.roleOf(part) == WeaponDef.Role.CHAIN
            val bl = on
            if (on != set) {
                pp.set1f("uChain", (if (on) 1.0f else 0.0f))
            }
            return on
        }

        private fun pixelBend(pp: WeaponShader.Program, def: WeaponDef, look: Look, part: String, set: Float): Float {
            val b = (if (look.bend != 0.0f && def.roleOf(part) == WeaponDef.Role.BLADE) look.bend else 0.0f)
            val f = b
            if (b != set) {
                pp.set1f("uBend", b)
            }
            return b
        }

        private fun hidden(look: Look, part: String): Boolean {
            val pose = look.poses?.get(part)
            return pose != null && pose[3] < 0.5f
        }

        private fun popPose(pushed: Boolean) {
            if (pushed) {
                GlStateManager.popMatrix()
            }
        }

        @JvmStatic
        fun growForPoses(def: WeaponDef, mesh: PixelMesh?, poses: Map<String, FloatArray>?, bounds: FloatArray) {
            if (mesh == null) {
                return
            }
            for (i in 0 until 3) {
                bounds[i] = Math.min(bounds[i], mesh.min[i])
                bounds[3 + i] = Math.max(bounds[3 + i], mesh.max[i])
            }
            if (poses == null && def.idle.isEmpty()) {
                return
            }
            for (part in mesh.parts) {
                var dz: Float
                var dy: Float
                var dx: Float
                val pv = def.pivots.get(part.name)
                if (pv == null || !moves(def, part.name!!, poses, 0)) continue
                val pose = (if (poses != null) poses.get(part.name) else null)
                var reach = 0.0f
                for (k in 0 until 8) {
                    val x = (if ((k and 1) == 0) part.min[0] else part.max[0])
                    val y = (if ((k and 2) == 0) part.min[1] else part.max[1])
                    val z = (if ((k and 4) == 0) part.min[2] else part.max[2])
                    dx = x - pv.origin[0]
                    dy = y - pv.origin[1]
                    dz = z - pv.origin[2]
                    reach = Math.max(reach, Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat())
                }
                if (pose != null) {
                    reach = reach * Math.max(1.0f, pose[2]) + Math.abs(pose[1])
                }
                var center = pv.origin
                var parent = pv.parent
                var depth = 0
                while (parent != null && depth < 8) {
                    val pp = def.pivots[parent] ?: break
                    depth++
                    dx = center[0] - pp.origin[0]
                    dy = center[1] - pp.origin[1]
                    dz = center[2] - pp.origin[2]
                    reach += Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
                    center = pp.origin
                    parent = pp.parent
                }
                for (i in 0 until 3) {
                    bounds[i] = Math.min(bounds[i], center[i] - reach)
                    bounds[3 + i] = Math.max(bounds[3 + i], center[i] + reach)
                }
            }
        }

        private fun bind(unit: Int, texture: Int) {
            GlStateManager.setActiveTexture((OpenGlHelper.defaultTexUnit + unit).toInt())
            GlStateManager.bindTexture(texture.toInt())
            if (unit != 0) {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit.toInt())
            }
        }
    }
}
