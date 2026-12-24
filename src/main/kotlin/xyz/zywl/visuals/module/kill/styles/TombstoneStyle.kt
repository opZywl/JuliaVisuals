/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.BlockPos
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.look.LightBoost
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class TombstoneStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.TOMBSTONE, ColorSetting("tomb.color", "Glow", "Color of the soft glow around the stone.", -4205569)
) {
    private val stone = setting(ModeSetting("tomb.stone", "Stone", "The gravestone's shape.", Stone::class.java, Stone.ROUNDED))
    private val showName = setting(BooleanSetting("tomb.name", "Show Name", "The victim's name engraved on the front.", true))
    private val stay = setting(SliderSetting("tomb.stay", "Stay Time", "How long the stone stays before it sinks back.", 1.0, 10.0, 4.0, 0.5).unit(" s"))
    private var ox = 0.0
    private var oy = 0.0
    private var oz = 0.0
    private var ground = 0.0
    private lateinit var st: State
    private var alpha = 0.0f
    private lateinit var frame: FxFrame

    override fun seconds(fx: KillFx): Float = RISE + stayTime(fx) + SINK

    private fun stayTime(fx: KillFx): Float = if (fx.preview) Math.min(1.5f, stay.getFloat()) else stay.getFloat()

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        var fx0 = -fx.ctx.dirX
        var fz0 = -fx.ctx.dirZ
        var l = Math.sqrt(fx0 * fx0 + fz0 * fz0)
        if (l < 1.0E-4) {
            fx0 = 0.0
            fz0 = 1.0
            l = 1.0
        }
        s.fx = fx0 / l
        s.fz = fz0 / l
        s.rx = s.fz
        s.rz = -s.fx
        if (!fx.preview) {
            val world = Minecraft.getMinecraft().theWorld
            if (world != null) {
                val pos = BlockPos(fx.ctx.feetX, fx.ctx.groundY + 0.5, fx.ctx.feetZ)
                s.brightness = Math.max(0.25f, LightBoost.lift(world.getLightBrightness(pos)))
            }
        }
    }

    private fun out(fx: KillFx): Float {
        val t = fx.t
        val up = Easing.outBack(Easing.clamp01((t - 0.2f) / 0.90000004f), 1.2f)
        val down = Easing.inCubic(Easing.clamp01((t - RISE - stayTime(fx)) / SINK))
        return Math.max(0.0f, Math.min(1.05f, up)) * (1.0f - down)
    }

    private fun stoneHeight(): Double = when (stone.get()) {
        Stone.CROSS -> 1.55
        Stone.OBELISK -> 1.9
        Stone.ROUNDED -> 1.05
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State?
        val t = fx.t
        val moving = t > 0.15f && t < RISE || t > RISE + stayTime(fx) && t < RISE + stayTime(fx) + 0.9f
        if (moving && !fx.lod) {
            val state = s!!
            state.puffed += dt * 26.0f
            while (state.puffed >= 1.0f) {
                state.puffed -= 1.0f
                val a = fx.rng.next().toDouble() * 6.2832
                val r = 0.35 + fx.rng.next().toDouble() * 0.3
                fx.particles.spawn(
                    8, fx.ctx.feetX + Math.cos(a) * r, fx.ctx.groundY + 0.05, fx.ctx.feetZ + Math.sin(a) * r,
                    Math.cos(a).toFloat() * 0.8f, 0.35f + fx.rng.next() * 0.3f, Math.sin(a).toFloat() * 0.8f,
                    0.9f + fx.rng.next() * 0.5f, (0.25f + fx.rng.next() * 0.2f) * fx.size
                ).end(0.6f * fx.size).drag(1.6f).color(-7569556).alpha(0.55f * fx.opacity)
            }
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State?
        val t = fx.t
        val a = fx.alpha()
        val sink = Easing.inCubic(Easing.clamp01(t / 0.95f))
        if (sink < 1.0f) {
            val down = sink.toDouble() * 2.1
            for (i in 0 until 6) {
                val p = fx.parts[i]
                p.copy(fx.rest[i])
                p.y -= down
                p.clip = true
                p.cnx = 0.0
                p.cny = 1.0
                p.cnz = 0.0
                p.cd = fx.ctx.groundY + 0.002
                p.capColor = 0
            }
            fx.drawBody(f)
        }
        val o = out(fx)
        if (o <= 0.002f) return
        val lift = (o.toDouble() - 1.0) * (stoneHeight() + 0.2)
        val state = s!!
        drawStone(fx, f, state, lift, a)
        RenderState.additive()
        val glow = a * Math.max(0.3f, fx.glow) * Easing.smoothstep(0.4f, 1.2f, t) * o
        Vfx.sprite(
            Textures.GLOW, f.rx(fx.ctx.feetX), f.ry(fx.ctx.groundY + lift + stoneHeight() * 0.55),
            f.rz(fx.ctx.feetZ), stoneHeight() * 1.6 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(color.getColor(0.5f), 0.14f * glow)
        )
        if (showName.get()) engrave(fx, f, state, lift, a)
    }

    private fun drawStone(fx: KillFx, f: FxFrame, s: State, lift: Double, a: Float) {
        st = s
        frame = f
        alpha = a
        ox = fx.ctx.feetX
        oy = fx.ctx.groundY + lift
        oz = fx.ctx.feetZ
        ground = fx.ctx.groundY
        val k = fx.size.toDouble()
        RenderState.translucent(true)
        when (stone.get()) {
            Stone.CROSS -> {
                box(-0.3 * k, 0.0, -0.2 * k, 0.3 * k, 0.18 * k, 0.2 * k)
                box(-0.11 * k, 0.18 * k, -0.09 * k, 0.11 * k, 1.55 * k, 0.09 * k)
                box(-0.42 * k, 0.95 * k, -0.09 * k, 0.42 * k, 1.17 * k, 0.09 * k)
            }
            Stone.OBELISK -> {
                box(-0.36 * k, 0.0, -0.36 * k, 0.36 * k, 0.16 * k, 0.36 * k)
                taper(0.16 * k, 1.55 * k, 0.23 * k, 0.14 * k)
                pyramid(1.55 * k, 1.9 * k, 0.14 * k)
            }
            Stone.ROUNDED -> {
                box(-0.5 * k, 0.0, -0.22 * k, 0.5 * k, 0.14 * k, 0.22 * k)
                rounded(0.14 * k, 0.62 * k, 0.4 * k, 0.1 * k)
            }
        }
        Vfx.flush()
    }

    private fun wx(x: Double, z: Double): Double = ox + st.rx * x + st.fx * z

    private fun wz(x: Double, z: Double): Double = oz + st.rz * x + st.fz * z

    private fun face(
        x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double,
        x2: Double, y2: Double, z2: Double, x3: Double, y3: Double, z3: Double,
        nx: Double, ny: Double, nz: Double
    ) {
        val l = 0.35 * nx + 0.8 * ny + 0.45 * nz
        val shade = (0.55 + 0.45 * Math.max(0.0, l)).toFloat() * st.brightness
        val g = Math.min(255, Math.round(255.0f * shade))
        val c = (Math.max(0, Math.min(255, Math.round(alpha * 255.0f))) shl 24) or (g shl 16) or (g shl 8) or g
        val ax = Math.abs(nx)
        val ay = Math.abs(ny)
        Vfx.quadUV(
            Textures.STONE,
            frame.rx(wx(x0, z0)), frame.ry(Math.max(ground, oy + y0)), frame.rz(wz(x0, z0)), uv(ax, ay, x0, y0, z0, true), uv(ax, ay, x0, y0, z0, false), c,
            frame.rx(wx(x1, z1)), frame.ry(Math.max(ground, oy + y1)), frame.rz(wz(x1, z1)), uv(ax, ay, x1, y1, z1, true), uv(ax, ay, x1, y1, z1, false), c,
            frame.rx(wx(x2, z2)), frame.ry(Math.max(ground, oy + y2)), frame.rz(wz(x2, z2)), uv(ax, ay, x2, y2, z2, true), uv(ax, ay, x2, y2, z2, false), c,
            frame.rx(wx(x3, z3)), frame.ry(Math.max(ground, oy + y3)), frame.rz(wz(x3, z3)), uv(ax, ay, x3, y3, z3, true), uv(ax, ay, x3, y3, z3, false), c
        )
    }

    private fun box(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) {
        face(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.0, 0.0, 1.0)
        face(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.0, 0.0, -1.0)
        face(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0.0, 1.0, 0.0)
        face(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1.0, 0.0, 0.0)
        face(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1.0, 0.0, 0.0)
    }

    private fun taper(y0: Double, y1: Double, b: Double, t: Double) {
        val slope = (b - t) / (y1 - y0)
        face(-b, y0, b, b, y0, b, t, y1, t, -t, y1, t, 0.0, slope, 1.0)
        face(b, y0, -b, -b, y0, -b, -t, y1, -t, t, y1, -t, 0.0, slope, -1.0)
        face(b, y0, b, b, y0, -b, t, y1, -t, t, y1, t, 1.0, slope, 0.0)
        face(-b, y0, -b, -b, y0, b, -t, y1, t, -t, y1, -t, -1.0, slope, 0.0)
    }

    private fun pyramid(y0: Double, y1: Double, h: Double) {
        face(-h, y0, h, h, y0, h, 0.0, y1, 0.0, 0.0, y1, 0.0, 0.0, 0.6, 1.0)
        face(h, y0, -h, -h, y0, -h, 0.0, y1, 0.0, 0.0, y1, 0.0, 0.0, 0.6, -1.0)
        face(h, y0, h, h, y0, -h, 0.0, y1, 0.0, 0.0, y1, 0.0, 1.0, 0.6, 0.0)
        face(-h, y0, -h, -h, y0, h, 0.0, y1, 0.0, 0.0, y1, 0.0, -1.0, 0.6, 0.0)
    }

    private fun rounded(y0: Double, y1: Double, r: Double, d: Double) {
        val n = 12
        face(-r, y0, d, r, y0, d, r, y1, d, -r, y1, d, 0.0, 0.0, 1.0)
        face(r, y0, -d, -r, y0, -d, -r, y1, -d, r, y1, -d, 0.0, 0.0, -1.0)
        face(r, y0, d, r, y0, -d, r, y1, -d, r, y1, d, 1.0, 0.0, 0.0)
        face(-r, y0, -d, -r, y0, d, -r, y1, d, -r, y1, -d, -1.0, 0.0, 0.0)
        for (i in 0 until n) {
            val a0 = Math.PI * i.toDouble() / n.toDouble()
            val a1 = Math.PI * (i + 1).toDouble() / n.toDouble()
            val x0 = Math.cos(a0) * r
            val h0 = Math.sin(a0) * r
            val x1 = Math.cos(a1) * r
            val h1 = Math.sin(a1) * r
            face(0.0, y1, d, x0, y1 + h0, d, x1, y1 + h1, d, x1, y1 + h1, d, 0.0, 0.0, 1.0)
            face(0.0, y1, -d, x1, y1 + h1, -d, x0, y1 + h0, -d, x0, y1 + h0, -d, 0.0, 0.0, -1.0)
            val nx = Math.cos((a0 + a1) / 2.0)
            val ny = Math.sin((a0 + a1) / 2.0)
            face(x0, y1 + h0, -d, x0, y1 + h0, d, x1, y1 + h1, d, x1, y1 + h1, -d, nx, ny, 0.0)
        }
    }

    private fun engrave(fx: KillFx, f: FxFrame, s: State, lift: Double, a: Float) {
        if (a <= 0.05f) return
        val font = Minecraft.getMinecraft().fontRendererObj ?: return
        val k = fx.size.toDouble()
        val faceZ: Double
        val textY: Double
        val room: Double
        when (stone.get()) {
            Stone.CROSS -> {
                faceZ = 0.09 * k
                textY = 1.06 * k
                room = 0.78 * k
            }
            Stone.OBELISK -> {
                faceZ = 0.2 * k
                textY = 0.7 * k
                room = 0.36 * k
            }
            Stone.ROUNDED -> {
                faceZ = 0.1 * k
                textY = 0.58 * k
                room = 0.7 * k
            }
        }
        val actual: String? = fx.ctx.victimName
        val name = if (actual.isNullOrEmpty()) "?" else actual
        val w = font.getStringWidth(name)
        val scale = Math.min(0.0125 * k, room / Math.max(1, w).toDouble())
        val yaw = Math.toDegrees(Math.atan2(s.fx, -s.fz))
        val bright = s.brightness
        val dark = shade(2894376, bright, a)
        val light = shade(12170412, bright, a)
        Vfx.flush()
        RenderState.suspend()
        GlStateManager.pushMatrix()
        try {
            GlStateManager.enableDepth()
            GlStateManager.depthMask(true)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            GlStateManager.disableLighting()
            val y = f.ry(fx.ctx.groundY + lift + textY)
            if (fx.ctx.groundY + lift + textY - 0.06 > fx.ctx.groundY) {
                line(font, f, s, faceZ + 0.004, y, yaw, scale, name, dark, light)
                if (stone.get() != Stone.CROSS) {
                    val ry = f.ry(fx.ctx.groundY + lift + textY + (if (stone.get() == Stone.OBELISK) 0.28 else 0.2) * k)
                    if (fx.ctx.groundY + lift + textY + 0.14 > fx.ctx.groundY) {
                        line(font, f, s, faceZ + 0.004, ry, yaw, Math.min(scale * 1.1, 0.012 * k), "R.I.P.", dark, light)
                    }
                }
            }
        } finally {
            GlStateManager.popMatrix()
            GlStateManager.disableBlend()
            RenderState.resume()
        }
    }

    private fun line(
        font: FontRenderer, f: FxFrame, s: State, faceZ: Double, y: Double, yaw: Double, scale: Double, text: String, dark: Int, light: Int
    ) {
        GlStateManager.pushMatrix()
        GlStateManager.translate(f.rx(ox + s.fx * faceZ), y, f.rz(oz + s.fz * faceZ))
        GlStateManager.rotate((-yaw).toFloat(), 0.0f, 1.0f, 0.0f)
        GlStateManager.scale((-scale).toFloat(), (-scale).toFloat(), scale.toFloat())
        val w = font.getStringWidth(text)
        font.drawString(text, (-w / 2).toFloat() + 0.6f, -3.4f, light, false)
        GlStateManager.translate(0.0f, 0.0f, -0.002f / scale.toFloat())
        font.drawString(text, (-w / 2).toFloat(), -4.0f, dark, false)
        GlStateManager.popMatrix()
    }

    internal enum class Stone(private val title: String, private val blurb: String) : Displayable {
        ROUNDED("Rounded", "A classic headstone"),
        CROSS("Cross", "A stone cross"),
        OBELISK("Obelisk", "A tall, tapering pillar");

        override fun displayName(): String = title
        override fun description(): String = blurb
    }

    private class State {
        var rx = 0.0
        var rz = 0.0
        var fx = 0.0
        var fz = 0.0
        var brightness = 1.0f
        var puffed = 0.0f
    }

    private companion object {
        const val RISE = 1.1f
        const val SINK = 1.0f

        fun uv(ax: Double, ay: Double, x: Double, y: Double, z: Double, u: Boolean): Double = when {
            ay > 0.7 -> (if (u) x else z) * 0.9
            ax > 0.7 -> (if (u) z else -y) * 0.9
            else -> (if (u) x else -y) * 0.9
        }

        fun shade(rgb: Int, bright: Float, a: Float): Int {
            val r = Math.round(((rgb shr 16) and 0xFF) * bright)
            val g = Math.round(((rgb shr 8) and 0xFF) * bright)
            val b = Math.round((rgb and 0xFF) * bright)
            val al = Math.max(8, Math.min(255, Math.round(a * 255.0f)))
            return (al shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
