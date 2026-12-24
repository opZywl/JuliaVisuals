/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Glitch
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.look.BodyLook
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting
import java.util.Locale

class SignalLostStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SIGNAL_LOST,
    ColorSetting("signallost.color", "Channel A", "One of the split's two channels.", ColorSetting.Mode.STATIC, -54314, -37990, 1.0)
) {
    @JvmField val channelB: ColorSetting
    @JvmField val glyphColor: ColorSetting
    @JvmField val glitchTime: SliderSetting
    @JvmField val intensity: SliderSetting
    @JvmField val slices: SliderSetting
    @JvmField val pixelSort: BooleanSetting
    @JvmField val glyphs: BooleanSetting
    @JvmField val finalText: ModeSetting<FinalText>
    @JvmField val custom: TextSetting
    private val plane = Glitch.Plane()
    private val bursts = Glitch.Bursts()

    init {
        signature(color, -54314)
        channelB = setting(
            ColorSetting("signallost.channelB", "Channel B", "The split's other channel.", ColorSetting.Mode.STATIC, -16718337, -8585269, 1.0).secondary()
        )
        signature(channelB, -16718337)
        glyphColor = setting(
            ColorSetting(
                "signallost.glyphs", "Glyphs and Line", "The error glyphs, the switch-off's line and dot, and the words.",
                ColorSetting.Mode.STATIC, -657931, -1, 1.0
            ).secondary()
        )
        signature(glyphColor, -657931)
        glitchTime = look(setting(SliderSetting("signallost.glitchTime", "Glitch Time", "How long it glitches before it switches off.", 0.2, 1.5, 0.6, 0.1).unit("s")))
        intensity = look(setting(SliderSetting("signallost.intensity", "Intensity", "How hard it glitches: the split, the jumps, the blocks.", 0.0, 100.0, 60.0, 5.0).unit("%")))
        slices = setting(SliderSetting("signallost.slices", "Slices", "How many bands the body jumps sideways in.", 0.0, 10.0, 6.0, 1.0))
        pixelSort = setting(BooleanSetting("signallost.pixelSort", "Pixel Sort", "Blocks of the body drip downward in streaks.", true))
        glyphs = setting(BooleanSetting("signallost.glyphsOn", "Glyphs", "Error glyphs flicker round the body.", true))
        finalText = setting(
            ModeSetting("signallost.finalText", "Final Text", "The words left flickering in the air.", FinalText::class.java, FinalText.NO_SIGNAL)
                .style(ModeSetting.Style.CHIPS)
        )
        custom = setting(
            TextSetting("signallost.custom", "Custom Text", "Your own words, up to 12 characters.", "GAME OVER", MAX_TEXT)
                .visibleWhen<TextSetting> { finalText.get() == FinalText.CUSTOM }
        )
    }

    private fun glitch(): Float = glitchTime.getFloat()

    override fun seconds(fx: KillFx): Float = glitch() + OFF + if (finalText.get() == FinalText.NONE) 0.05f else TEXT

    override fun passes(fx: KillFx): Int = FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun start(fx: KillFx) {
        val state = State()
        state.text = when (finalText.get()) {
            FinalText.NO_SIGNAL -> "NO SIGNAL"
            FinalText.ERROR -> "ERROR"
            FinalText.CUSTOM -> custom.get().trim { it <= ' ' }.take(MAX_TEXT)
            FinalText.NONE -> ""
        }
        fx.data = state
    }

    private fun off(fx: KillFx): Float = fx.phase(glitch(), glitch() + OFF)

    private fun envelope(fx: KillFx): Float {
        val k = intensity.getFloat() / 100.0f
        val burst = bursts.at(fx.t.toDouble(), BURSTS, fx.seed, Glitch.reduceFlashing())
        val intro = Easing.clamp01(fx.t / 0.08f)
        return k * intro * (0.35f + 0.65f * burst)
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val state = fx.data as State? ?: return
        val cam = Vfx.camera()
        if (!state.aimed) aim(fx, state, cam)
        when (pass) {
            FxPass.SOLID -> body(fx, f, state)
            FxPass.TRANSLUCENT -> around(fx, f, state, cam)
            else -> light(fx, f, cam)
        }
    }

    private fun body(fx: KillFx, f: FxFrame, s: State) {
        val out = off(fx)
        val calm = Glitch.reduceFlashing()
        val limit = if (calm) 1.0f else 0.55f
        if (out >= limit) return
        val look = fx.look
        val parts = fx.parts
        for (i in 0 until 6) parts[i].copy(fx.rest[i])
        val before = look.alpha
        if (out > 0.0f) {
            if (calm) {
                look.kind = BodyLook.SKIN
                look.glowAmount = 0.0f
                look.alpha = 1.0f - out
            } else {
                val mid = fx.ctx.feetY + 0.95 * fx.size
                for (p in parts) {
                    p.stretch = Math.max(0.02f, Glitch.crtHeight(out))
                    p.sx = 0.0
                    p.sy = 1.0
                    p.sz = 0.0
                    p.ox = fx.ctx.feetX
                    p.oy = mid
                    p.oz = fx.ctx.feetZ
                }
                look.kind = BodyLook.SKIN
                look.glow = glyphColor.getColor(0.5f) or OPAQUE
                look.glowAmount = Math.min(1.0f, 0.3f + out * 2.0f)
            }
            look.sweepTo = null
            look.dissolve = -1.0f
            fx.drawBody(f)
            look.glowAmount = 0.0f
            look.alpha = before
            RenderState.translucent(true)
            return
        }
        val e = envelope(fx)
        val d = (0.03 + 0.12 * e) * fx.size
        look.kind = BodyLook.GLITCH
        look.sweepTo = null
        look.dissolve = -1.0f
        look.glitchA = color.getColor(0.5f) or OPAQUE
        look.glitchB = channelB.getColor(0.5f) or OPAQUE
        look.glitchX = s.sx * d
        look.glitchY = s.sy * d
        look.glitchZ = s.sz * d
        look.slices = slices.getInt()
        look.sliceSeed = fx.seed + Math.floor(fx.t / RENOISE).toInt() * 7919
        look.sliceShift = ((0.04 + 0.16 * e) * fx.size).toFloat()
        if (fx.crit && fx.t > glitch() - 0.15f) {
            val gap = 0.32 * fx.size * Easing.outCubic(fx.phase(glitch() - 0.15f, glitch() - 0.05f))
            for (c in -1..1) {
                for (i in 0 until 6) {
                    parts[i].copy(fx.rest[i])
                    parts[i].x += s.sx * gap * c
                    parts[i].y += s.sy * gap * c
                    parts[i].z += s.sz * gap * c
                }
                look.alpha = if (c == 0) 1.0f else 0.75f
                fx.drawBody(f)
            }
            look.alpha = before
        } else {
            fx.drawBody(f)
        }
        RenderState.translucent(true)
    }

    private fun around(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
        val alpha = fx.alpha()
        val ca = color.getColor(0.5f)
        val cb = channelB.getColor(0.5f)
        val cg = glyphColor.getColor(0.5f)
        val b = fx.rest[1]
        val sc = fx.size.toDouble()
        val px = f.rx(b.x) - cam.forwardX * 0.35
        val py = f.ry(b.y + 0.05) - cam.forwardY * 0.35
        val pz = f.rz(b.z) - cam.forwardZ * 0.35
        plane.set(px, py, pz, cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ)
        val out = off(fx)
        if (out <= 0.0f) {
            val e = envelope(fx)
            val d = (0.02 + 0.05 * e) * sc
            val peak = if (Glitch.reduceFlashing()) 0.6f else 0.92f
            Glitch.blocks(plane, bursts.seed, Easing.clamp01(e * 1.4f), 0.45 * sc, 1.0 * sc, d, alpha, ca, cb, cg, peak)
            Glitch.scanlines(plane, fx.t.toDouble(), 1.5, 0.5 * sc, 1.05 * sc, alpha, e, cg, ca, cb)
            if (pixelSort.get()) {
                val k = Easing.clamp01(fx.t / 0.25f) * (0.4f + 0.6f * e)
                Glitch.streaks(plane, fx.seed + Math.floor(fx.t / 0.12).toInt(), k, 7, 0.38 * sc, 0.3 * sc, 1.1 * sc, alpha, ca, cb, cg)
            }
            if (glyphs.get()) drawGlyphs(fx, sc, d, alpha, ca, cb, cg)
        }
        if (s.text.isNotEmpty()) {
            val k = fx.phase(glitch() + OFF, glitch() + OFF + TEXT)
            if (k > 0.0f && k < 1.0f) {
                val on = Glitch.hash(Math.floor(fx.t / 0.045).toInt(), fx.seed) > 0.22f || (k > 0.25f && k < 0.75f)
                if (on) {
                    val gh = 0.26 * sc
                    val w = Glitch.textWidth(s.text) * gh
                    val a = alpha * (1.0f - Easing.smoothstep(0.75f, 1.0f, k))
                    val d = 0.012 * sc * (1.0 + 2.0 * Glitch.hash(Math.floor(fx.t / 0.06).toInt(), fx.seed + 3))
                    plane.splitText(
                        Glitch.atlas(), s.text, -w * 0.5, -gh * 0.3, gh, d,
                        Glitch.alphaOf(ca, a * 0.7f), Glitch.alphaOf(cb, a * 0.7f), Glitch.alphaOf(cg, a)
                    )
                }
            }
        }
    }

    private fun drawGlyphs(fx: KillFx, sc: Double, d: Double, alpha: Float, ca: Int, cb: Int, cg: Int) {
        val n = if (fx.lod) 1 else 3
        val slot = Math.floor(fx.t / 0.15).toInt()
        for (i in 0 until n) {
            val h = Glitch.hash(slot * 31 + i, fx.seed)
            if (h < 0.3f) continue
            val g = GLYPHS[(Glitch.hash(slot + i * 7, fx.seed + 1) * GLYPHS.size).toInt() % GLYPHS.size]
            val gh = (0.1 + 0.06 * Glitch.hash(i, slot)) * sc
            val side = if (Glitch.hash(slot, i * 3 + fx.seed) < 0.5) -1 else 1
            val u = side * (0.42 + 0.3 * Glitch.hash(i, slot + 9)) * sc
            val v = (Glitch.hash(slot + 5, i) * 1.8 - 0.8) * sc
            plane.splitText(
                Glitch.atlas(), g, u - Glitch.textWidth(g) * gh * 0.5, v, gh, d,
                Glitch.alphaOf(ca, alpha * 0.6f), Glitch.alphaOf(cb, alpha * 0.6f), Glitch.alphaOf(cg, alpha * 0.9f)
            )
        }
    }

    private fun light(fx: KillFx, f: FxFrame, cam: Camera) {
        val out = off(fx)
        if (out <= 0.45f || out >= 1.0f || Glitch.reduceFlashing()) return
        val cg = glyphColor.getColor(0.5f)
        val alpha = fx.alpha()
        val x = f.rx(fx.ctx.feetX) - cam.forwardX * 0.3
        val y = f.ry(fx.ctx.feetY + 0.95 * fx.size) - cam.forwardY * 0.3
        val z = f.rz(fx.ctx.feetZ) - cam.forwardZ * 0.3
        plane.set(x, y, z, cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ)
        val w = 0.55 * fx.size * Glitch.crtWidth(out)
        val h = 0.012 * fx.size
        if (w > 0.004) {
            plane.rect(-w, -h, w, h, Glitch.alphaOf(cg, alpha))
            Vfx.sprite(Textures.GLOW, x, y, z, w * 2.2, 0.0f, ColorUtil.mulAlpha(cg, 0.35f * alpha))
        }
        val dot = Glitch.crtDot(out)
        if (dot > 0.01f) {
            Vfx.sprite(Textures.GLOW, x, y, z, 0.35 * fx.size, 0.0f, ColorUtil.mulAlpha(ColorUtil.core(cg), dot * alpha))
            Vfx.sprite(Textures.FLARE, x, y, z, 0.5 * fx.size, 0.0f, ColorUtil.mulAlpha(cg, 0.6f * dot * alpha))
        }
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val out = off(fx)
        val phase = when {
            out <= 0.0f -> "glitching"
            out < 0.55f -> "down to a line"
            out < 1.0f -> "a dot"
            else -> "the words"
        }
        return String.format(
            Locale.ROOT, "%s; glitch %.1f s, envelope %.2f, %d slices, pixel sort %s, glyphs %s, words \"%s\"%s%s",
            phase, glitch(), envelope(fx), slices.getInt(), if (pixelSort.get()) "on" else "off",
            if (glyphs.get()) "on" else "off", s.text, if (fx.crit) ", crit copies" else "",
            if (Glitch.reduceFlashing()) ", Reduce Flashing" else ""
        )
    }

    enum class FinalText(private val label: String, private val details: String) : Displayable {
        NO_SIGNAL("No signal", "NO SIGNAL"),
        ERROR("Error", "ERROR"),
        CUSTOM("Custom text", "Your own, up to 12 characters"),
        NONE("None", "Nothing");

        override fun displayName(): String = label
        override fun description(): String = details
    }

    private class State {
        var text = ""
        var sx = 0.0
        var sy = 0.0
        var sz = 0.0
        var aimed = false
    }

    private companion object {
        const val OFF = 0.25f
        const val TEXT = 0.45f
        const val BURSTS = 3.0
        const val RENOISE = 0.07
        const val MAX_TEXT = 12
        const val OPAQUE = -0x1000000
        val GLYPHS = arrayOf("ERR", "0x00", "NULL", "404", "SYNC", "\u2593\u2592\u2591", "LOST", "0xFF")

        fun aim(fx: KillFx, s: State, cam: Camera) {
            s.aimed = true
            var dx = fx.ctx.dirX
            var dy = fx.ctx.dirY
            var dz = fx.ctx.dirZ
            val along = dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ
            dx -= cam.forwardX * along
            dy -= cam.forwardY * along
            dz -= cam.forwardZ * along
            var l = Math.sqrt(dx * dx + dy * dy + dz * dz)
            if (l < 0.2) {
                dx = cam.rightX
                dy = cam.rightY
                dz = cam.rightZ
                l = 1.0
            }
            s.sx = dx / l
            s.sy = dy / l
            s.sz = dz / l
        }
    }
}
