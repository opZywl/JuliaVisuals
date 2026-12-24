/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.nametag

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.Entity
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.hud.HudFont
import xyz.zywl.visuals.hud.HudGl
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPanel
import xyz.zywl.visuals.hud.ScreenProjection
import xyz.zywl.visuals.module.ui.LabyCompat
import xyz.zywl.visuals.module.ui.nametag.NametagElement.Who
import xyz.zywl.visuals.module.ui.scoreboard.ScoreboardElement
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.setting.ColorSetting

internal class NametagRenderer(private val element: NametagElement) {
    private val glow = NameGlow()
    private var fov = Float.NaN
    private var glows = 0
    private lateinit var look: HudLook

    fun newFrame() {
        fov = ScreenProjection.fieldOfView()
        glows = 0
        look = element.look(Ui.px)
    }

    private fun pixelsPerBlock(distance: Double): Float {
        val f = if (fov.isNaN()) 70.0f else fov
        val half = tan(Math.toRadians(f.toDouble()) / 2.0)
        return (Minecraft.getMinecraft().displayHeight / 2.0 / (max(0.05, distance) * half)).toFloat()
    }

    fun drawWorld(entity: Entity, str: String, x: Double, y: Double, z: Double, who: Who, sneaking: Boolean, rm: RenderManager) {
        val size = element.size.getFloat() / 100.0f
        val labelY = y + entity.height + 0.5
        val distance = sqrt(x * x + labelY * labelY + z * z)
        val px = quantize(pixelsPerBlock(distance) * UNIT * size)
        val savedPx = Ui.px
        val savedOffset = Ui.offsetY
        GlStateManager.pushMatrix()
        val shaders = OptiFineCompat.shadersActive()
        if (!reported && LabyCompat.present()) {
            reported = true
            Core.LOG.info("UI: GL state before the first restyled name (LabyMod): {}", HudGl.describeState())
        }
        val outerProgram = if (shaders) 0 else HudGl.program()
        if (outerProgram != 0) GL20.glUseProgram(0)
        if (!shaders) Ui.beginFrameQuick(0)
        try {
            GlStateManager.translate(x.toFloat(), labelY.toFloat(), z.toFloat())
            GL11.glNormal3f(0.0f, 1.0f, 0.0f)
            faceCamera(rm)
            GlStateManager.scale(-UNIT, -UNIT, UNIT)
            if (sneaking) GlStateManager.translate(0.0f, SNEAK_DROP, 0.0f)
            val dy = if (str == "deadmau5") -10.0f else 0.0f
            GlStateManager.translate(0.0f, 8.0f + dy, 0.0f)
            GlStateManager.scale(size, size, 1.0f)
            GlStateManager.translate(0.0f, -8.0f - dy, 0.0f)
            Ui.px = px
            Ui.offsetY = 0.0f
            if (!this::look.isInitialized) look = element.look(px)
            HudGl.set(GL11.GL_LIGHTING, false)
            HudGl.set(GL11.GL_ALPHA_TEST, false)
            HudGl.set(GL11.GL_BLEND, true)
            HudGl.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            HudGl.set(GL11.GL_TEXTURE_2D, true)
            HudGl.set(GL11.GL_DEPTH_TEST, sneaking)
            HudGl.depthMask(false)
            if (sneaking) {
                background(str, who, dy, shaders, Part.FULL)
                text(str, who, dy, FAINT)
            } else {
                background(str, who, dy, shaders, Part.BEHIND)
                text(str, who, dy, FAINT)
                HudGl.set(GL11.GL_DEPTH_TEST, true)
                background(str, who, dy, shaders, Part.FRONT)
                drawGlow(str, who, dy)
                text(str, who, dy, SOLID)
            }
            depthOnly(str, dy)
        } finally {
            if (!shaders) Ui.endFrame()
            if (outerProgram != 0) GL20.glUseProgram(outerProgram)
            Ui.px = savedPx
            Ui.offsetY = savedOffset
            HudFont.setOnLight(false)
            HudFont.setTint(null)
            GlStateManager.enableDepth()
            GlStateManager.depthMask(true)
            GlStateManager.enableTexture2D()
            GlStateManager.enableAlpha()
            GlStateManager.enableLighting()
            GlStateManager.disableBlend()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            GlStateManager.popMatrix()
        }
    }

    private fun depthOnly(str: String, dy: Float) {
        HudGl.colorMask(false)
        HudGl.set(GL11.GL_ALPHA_TEST, true)
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.5f)
        HudGl.depthMask(true)
        try {
            if (modFont()) {
                HudFont.draw(str, -HudFont.width(str) / 2.0f, dy, -1, element.shadow.get())
            } else {
                drawVanilla(str, dy, -1, null)
            }
        } finally {
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            HudGl.set(GL11.GL_ALPHA_TEST, false)
            HudGl.colorMask(true)
        }
    }

    fun drawFlat(str: String, who: Who, sneaking: Boolean, behind: Boolean) {
        look = element.look(Ui.px)
        try {
            background(str, who, 0.0f, false, if (behind) Part.BEHIND else Part.FULL)
            if (sneaking || behind) {
                text(str, who, 0.0f, FAINT)
            } else {
                drawGlow(str, who, 0.0f)
                text(str, who, 0.0f, SOLID)
            }
        } finally {
            HudFont.setOnLight(false)
            HudFont.setTint(null)
        }
    }

    private fun modFont(): Boolean = element.font.get() == ScoreboardElement.Font.MOD

    private fun width(str: String): Float = if (modFont()) HudFont.width(str) else font().getStringWidth(str).toFloat()

    private fun hasBackground(who: Who): Boolean = if (who == Who.ME) element.myBackground.get() else element.othersBackground.get()

    private fun rounded(): Boolean = element.shape.get() == NametagElement.Shape.ROUNDED

    private fun background(str: String, who: Who, dy: Float, shaders: Boolean, part: Part) {
        if (!hasBackground(who)) return
        val w = width(str)
        if (!rounded()) {
            if (part != Part.FRONT) {
                val half = ceil(w.toDouble()).toInt() / 2
                fillRect((-half - 1).toFloat(), -1.0f + dy, (half + 1).toFloat(), 8.0f + dy, VANILLA_BACKGROUND)
            }
            return
        }
        val x = -w / 2.0f - 2.5f
        val y = -1.5f + dy
        val bw = w + 5.0f
        val bh = NametagElement.LABEL_H
        val r = min(look.radius, bh / 2.0f)
        val full = look.bg(1.0f)
        val a = (full ushr 24) / 255.0f
        val seen = min(a, SEE_THROUGH)
        val alpha = when (part) {
            Part.BEHIND -> seen
            Part.FRONT -> (a - seen) / (1.0f - seen)
            Part.FULL -> a
        }
        if (alpha > 0.002f) {
            val fill = ColorUtil.withAlpha(full, alpha)
            if (shaders) roundMesh(x, y, bw, bh, r, fill) else Ui.roundRect(x, y, bw, bh, r, fill)
        }
        if (part == Part.BEHIND) return
        val edge = when {
            element.outline.get() -> ColorUtil.mulAlpha(look.colors.accent or OPAQUE, 0.95f)
            look.outline -> look.colors.outline
            else -> 0
        }
        if (edge != 0) {
            if (shaders) {
                roundMeshOutline(x, y, bw, bh, r, max(0.6f, 1.0f / Ui.px), edge)
            } else {
                Ui.outline(x, y, bw, bh, r, max(1.0f, Math.round(Ui.px * 0.6f).toFloat()) / Ui.px, edge)
            }
        }
        if (look.glint && !shaders) {
            HudPanel.glint(x, y, bw, bh, r, look.colors.accent, look.global, look.colors.light, 1.0f)
        }
    }

    private fun text(str: String, who: Who, dy: Float, alpha: Int) {
        val light = rounded() && hasBackground(who) && look.colors.light
        val base = if (light) look.colors.text and WHITE else WHITE
        val color = (alpha shl 24) or base
        val tint = if (who == Who.ME && element.customName()) {
            MyName.tintFormatted(element, str, NametagElement.myName(), ColorSetting.clock(), base)
        } else {
            null
        }
        if (modFont()) {
            HudFont.setOnLight(light)
            HudFont.setTint(tint)
            HudFont.draw(str, -HudFont.width(str) / 2.0f, dy, color, element.shadow.get())
            HudFont.setTint(null)
            HudFont.setOnLight(false)
        } else {
            drawVanilla(str, dy, color, tint)
        }
    }

    private fun drawVanilla(str: String, dy: Float, color: Int, tint: IntArray?) {
        val fr = font()
        MyName.drawVanilla(fr, str, (-fr.getStringWidth(str) / 2).toFloat(), dy, color, element.shadow.get(), tint)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
    }

    private fun drawGlow(str: String, who: Who, dy: Float) {
        val mode = element.glow.get()
        if (mode == NametagElement.Glow.OFF || who == Who.THING || mode == NametagElement.Glow.MINE && who != Who.ME) return
        val plain = MyName.plain(str)
        val g = glow.get(plain, false) ?: return
        glows++
        val w = width(str)
        val time = ColorSetting.clock()
        val nameAt = plain.indexOf(if (who == Who.ME) NametagElement.myName()!! else stripRank(plain))
        val own = MyName.ownColors(str, WHITE)
        val single = own.getOrElse(nameAt) { if (own.isEmpty()) WHITE else own.last() }
        val custom = who == Who.ME && element.nameColor.get() != NametagElement.NameColor.VANILLA
        val colors = NameGlow.Colors { t -> if (custom) element.nameColorAt(t, time) else single }
        NameGlow.draw(g, -w / 2.0f, dy, w, colors, min(1.0f, element.glowStrength.getFloat() * 0.95f))
    }

    fun forget() {
        glow.clear()
    }

    fun describeForTest(): String = "${glow.size()} glows kept, $glows drawn last frame"

    private enum class Part {
        BEHIND,
        FRONT,
        FULL,
    }

    private companion object {
        const val UNIT = 0.02666667f
        const val SNEAK_DROP = 9.374999f
        const val FAINT = 32
        const val SOLID = 255
        const val SEE_THROUGH = 0.25f
        const val ARC = 6
        const val WHITE = 0xFFFFFF
        const val OPAQUE = 0xFF000000.toInt()
        const val VANILLA_BACKGROUND = 0x40000000
        var reported = false

        fun font(): FontRenderer = Minecraft.getMinecraft().fontRendererObj

        fun faceCamera(rm: RenderManager) {
            val front = Minecraft.getMinecraft().gameSettings.thirdPersonView == 2
            var yaw = rm.playerViewY
            var pitch = rm.playerViewX
            val laby = LabyCompat.cameraAngles()
            if (laby != null) {
                yaw = laby[0] + (if (front) 180.0f else 0.0f)
                pitch = laby[1]
            }
            GlStateManager.rotate(-yaw, 0.0f, 1.0f, 0.0f)
            GlStateManager.rotate(if (front) -pitch else pitch, 1.0f, 0.0f, 0.0f)
        }

        fun quantize(px: Float): Float {
            val step = sqrt(2.0)
            val p = max(0.7f, min(8.0f, px))
            val k = Math.round(ln(p.toDouble()) / ln(step))
            return step.pow(k.toDouble()).toFloat()
        }

        fun stripRank(plain: String): String = plain.substringAfterLast(' ').ifEmpty { plain }

        inline fun mesh(mode: Int, vertices: (WorldRenderer) -> Unit) {
            GlStateManager.disableTexture2D()
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            wr.begin(mode, DefaultVertexFormats.POSITION_COLOR)
            vertices(wr)
            tess.draw()
            GlStateManager.enableTexture2D()
        }

        fun vertex(wr: WorldRenderer, x: Float, y: Float, c: Int) {
            wr.pos(x.toDouble(), y.toDouble(), 0.0).color((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, c ushr 24).endVertex()
        }

        fun fillRect(x0: Float, y0: Float, x1: Float, y1: Float, c: Int) {
            mesh(GL11.GL_QUADS) { wr ->
                vertex(wr, x0, y0, c)
                vertex(wr, x0, y1, c)
                vertex(wr, x1, y1, c)
                vertex(wr, x1, y0, c)
            }
        }

        fun edge(x: Float, y: Float, w: Float, h: Float, r: Float): FloatArray {
            val corners = arrayOf(
                floatArrayOf(x + r, y + r, 270.0f),
                floatArrayOf(x + r, y + h - r, 180.0f),
                floatArrayOf(x + w - r, y + h - r, 90.0f),
                floatArrayOf(x + w - r, y + r, 0.0f),
            )
            val out = FloatArray(corners.size * (ARC + 1) * 2)
            var n = 0
            for ((cx, cy, start) in corners) {
                for (i in 0..ARC) {
                    val a = Math.toRadians((start - 90.0f * i / ARC).toDouble())
                    out[n++] = cx + cos(a).toFloat() * r
                    out[n++] = cy + sin(a).toFloat() * r
                }
            }
            return out
        }

        fun roundMesh(x: Float, y: Float, w: Float, h: Float, r: Float, c: Int) {
            val p = edge(x, y, w, h, r)
            mesh(GL11.GL_TRIANGLE_FAN) { wr ->
                vertex(wr, x + w / 2.0f, y + h / 2.0f, c)
                for (i in p.indices step 2) {
                    vertex(wr, p[i], p[i + 1], c)
                }
                vertex(wr, p[0], p[1], c)
            }
        }

        fun roundMeshOutline(x: Float, y: Float, w: Float, h: Float, r: Float, t: Float, c: Int) {
            val outer = edge(x, y, w, h, r)
            val inner = edge(x + t, y + t, w - 2.0f * t, h - 2.0f * t, max(0.0f, r - t))
            mesh(GL11.GL_QUADS) { wr ->
                for (a in outer.indices step 2) {
                    val b = (a + 2) % outer.size
                    vertex(wr, outer[a], outer[a + 1], c)
                    vertex(wr, outer[b], outer[b + 1], c)
                    vertex(wr, inner[b], inner[b + 1], c)
                    vertex(wr, inner[a], inner[a + 1], c)
                }
            }
        }
    }
}
