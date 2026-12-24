/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Comic
import xyz.zywl.visuals.fx.kit.Halftone
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PlayerModel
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
import net.minecraft.client.Minecraft
import net.minecraft.util.BlockPos
import net.minecraft.world.World

class KnockoutStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.KNOCKOUT,
    ColorSetting("knockout.color", "Burst", "The starburst's fill (its dots a darker shade).", ColorSetting.Mode.STATIC, -11713, -30147, 1.0)
) {
    @JvmField val lettering: ColorSetting
    @JvmField val outline: ColorSetting
    @JvmField val word: ModeSetting<Word>
    @JvmField val custom: TextSetting
    @JvmField val launch: BooleanSetting
    @JvmField val halftone: BooleanSetting
    @JvmField val outlineWidth: SliderSetting
    @JvmField val twinkle: BooleanSetting
    private val at = DoubleArray(3)

    init {
        signature(color, -11713)
        lettering = setting(ColorSetting("knockout.lettering", "Lettering", "The word's letters.", ColorSetting.Mode.STATIC, -1689274, -1, 1.0).secondary())
        signature(lettering, -1689274)
        outline = setting(ColorSetting("knockout.outline", "Outline", "The body's and the burst's outlines, and the word's shadow.", ColorSetting.Mode.STATIC, -15658735, -14017974, 1.0).secondary())
        signature(outline, -15658735)
        word = setting(ModeSetting("knockout.word", "Word", "What the burst says: K.O.! or your own word.", Word::class.java, Word.KO).style(ModeSetting.Style.CHIPS))
        custom = setting(TextSetting("knockout.custom", "Custom Word", "Your own word, up to 8 characters.", "BOOM!", 8)
            .visibleWhen<TextSetting>(BooleanSupplier { word.get() == Word.CUSTOM }))
        launch = setting(BooleanSetting("knockout.launch", "Launch", "The body is launched into the sky (off: it flops flat, seeing stars, and stays like any body).", true))
        halftone = setting(BooleanSetting("knockout.halftone", "Halftone", "Printed halftone dots in the burst's shade.", true))
        outlineWidth = look(setting(SliderSetting("knockout.outlineWidth", "Outline Width", "How bold the body's outlines are.", 50.0, 200.0, 100.0, 5.0).unit("%")))
        twinkle = setting(BooleanSetting("knockout.twinkle", "Twinkle", "The tiny star twinkles once before it's gone.", true))
    }

    override fun seconds(fx: KillFx): Float {
        return 1.8f
    }

    override fun leavesBody(): Boolean {
        return !launch.get()
    }

    override fun passes(fx: KillFx): Int {
        return FxPass.SOLID.bit() or FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()
    }

    override fun start(fx: KillFx) {
        val s = State()
        s.launch = launch.get()
        var text = if (word.get() == Word.CUSTOM) custom.get().trim { it <= ' ' } else "K.O.!"
        if (text.isEmpty()) {
            text = "K.O.!"
        }
        if (text.length > 8) {
            text = text.substring(0, 8)
        }
        s.text = if (fx.crit) text + "!" else text
        Comic.word(s.text)
        var ax = fx.ctx.dirX
        var az = fx.ctx.dirZ
        var l = Math.sqrt(ax * ax + az * az)
        if (l < 1.0E-4) {
            ax = 0.0
            az = 1.0
            l = 1.0
        }
        s.awayX = ax / l
        s.awayZ = az / l
        val sx = -s.awayZ
        val sz = s.awayX
        val tilt = (hash(fx.seed, 1) - 0.5) * 0.6
        s.spinX = sx + s.awayX * tilt
        s.spinY = 0.25 * (hash(fx.seed, 2) - 0.5)
        s.spinZ = sz + s.awayZ * tilt
        val sl = Math.sqrt(s.spinX * s.spinX + s.spinY * s.spinY + s.spinZ * s.spinZ)
        s.spinX /= sl
        s.spinY /= sl
        s.spinZ /= sl
        s.side = if (hash(fx.seed, 3) < 0.5) -1 else 1
        val b = fx.rest[1]
        s.pivotX = b.x
        s.pivotY = b.y
        s.pivotZ = b.z
        s.ceiling = !fx.preview && ceilingAbove(Minecraft.getMinecraft().theWorld, fx.ctx.feetX, fx.ctx.feetY, fx.ctx.feetZ)
        fx.data = s
    }

    private fun ceilingAbove(w: World?, x: Double, y: Double, z: Double): Boolean {
        if (w == null) {
            return false
        }
        for (dy in 2..5) {
            for (dx in -1..1) {
                for (dz in -1..1) {
                    val p = BlockPos(Math.floor(x + dx.toDouble() * 0.3), Math.floor(y) + dy.toDouble(), Math.floor(z + dz.toDouble() * 0.3))
                    if (!w.getBlockState(p).getBlock().getMaterial().blocksMovement()) continue
                    return true
                }
            }
        }
        return false
    }

    private fun rotateAbout(q: BodyProxy.Part, px: Double, py: Double, pz: Double, kx: Double, ky: Double, kz: Double, a: Double) {
        val c = Math.cos(a)
        val s = Math.sin(a)
        val t = 1.0 - c
        ROT[0] = c + kx * kx * t
        ROT[1] = kx * ky * t - kz * s
        ROT[2] = kx * kz * t + ky * s
        ROT[3] = ky * kx * t + kz * s
        ROT[4] = c + ky * ky * t
        ROT[5] = ky * kz * t - kx * s
        ROT[6] = kz * kx * t - ky * s
        ROT[7] = kz * ky * t + kx * s
        ROT[8] = c + kz * kz * t
        val ox = q.x - px
        val oy = q.y - py
        val oz = q.z - pz
        q.x = px + ROT[0] * ox + ROT[1] * oy + ROT[2] * oz
        q.y = py + ROT[3] * ox + ROT[4] * oy + ROT[5] * oz
        q.z = pz + ROT[6] * ox + ROT[7] * oy + ROT[8] * oz
        PlayerModel.mul9(ROT, q.r, q.r)
    }

    private fun flight(fx: KillFx): Double {
        return Math.max(0.0, (Math.min(fx.t, 1.45f) - 0.65f).toDouble())
    }

    private fun flightAt(fx: KillFx, s: State, tau: Double, out: DoubleArray): Double {
        val k = (tau / 0.8000000715255737).toFloat()
        val scale = 1.0 - 0.92 * Easing.inCubic(k).toDouble() - 0.0
        if (s.ceiling) {
            out[0] = s.pivotX
            out[1] = s.pivotY + 0.35 * Math.sin(Math.PI * Math.min(1.0, k.toDouble() * 1.6))
            out[2] = s.pivotZ
            return Math.max(0.02, 1.0 - 0.98 * Easing.inCubic(k).toDouble())
        }
        val size = fx.size.toDouble()
        out[0] = s.pivotX + s.awayX * 6.5 * tau * size
        out[1] = s.pivotY + (8.5 * tau - 2.5 * tau * tau) * size
        out[2] = s.pivotZ + s.awayZ * 6.5 * tau * size
        return scale
    }

    private fun body(fx: KillFx, f: FxFrame, s: State) {
        val t = fx.t
        if (s.launch && t >= 1.45f) {
            return
        }
        val look = fx.look
        look.outlineColor = outline.getColor(0.5f) or OPAQUE
        look.outlineWidth = 3.0f * outlineWidth.getFloat() / 100.0f
        look.worldLight = fx.light
        if (t < 0.2f) {
            look.kind = BodyLook.SKIN
            look.sweepTo = BodyLook.TOON
            look.sweep = Easing.inOutCubic(t / 0.2f)
            look.sweepMode = 2
            look.sweepOX = fx.ctx.impactX
            look.sweepOY = fx.ctx.impactY
            look.sweepOZ = fx.ctx.impactZ
            look.sweepSpan = 1.4f
            look.sweepEdgeColor = -1
        } else {
            look.kind = BodyLook.TOON
            look.sweepTo = null
        }
        look.dissolve = -1.0f
        val parts = fx.parts
        for (i in 0 until 6) {
            parts[i].copy(fx.rest[i])
        }
        if (s.launch) {
            val tau = flight(fx)
            if (tau > 0.0) {
                val scale = flightAt(fx, s, tau, at)
                val turn = Math.PI * 6 * Easing.inQuad((tau / 0.8000000715255737).toFloat()).toDouble() * (if (fx.crit) 1.3 else 1.0)
                for (i in 0 until 6) {
                    val p = parts[i]
                    if (s.ceiling) {
                        rotateAbout(p, s.pivotX, s.pivotY, s.pivotZ, 0.0, 1.0, 0.0, turn)
                    } else {
                        rotateAbout(p, s.pivotX, s.pivotY, s.pivotZ, s.spinX, s.spinY, s.spinZ, turn)
                    }
                    p.x = at[0] + (p.x - s.pivotX) * scale
                    p.y = at[1] + (p.y - s.pivotY) * scale
                    p.z = at[2] + (p.z - s.pivotZ) * scale
                    p.scale = scale.toFloat()
                }
            }
        } else {
            val k = fx.phase(0.65f, 1.0f)
            if (k > 0.0f) {
                val fall = 1.5707963267948966 * bounce(k)
                val ax = -s.awayZ
                val az = s.awayX
                for (i in 0 until 6) {
                    rotateAbout(parts[i], fx.ctx.feetX, fx.ctx.feetY + 0.12, fx.ctx.feetZ, ax, 0.0, az, -fall)
                }
            }
        }
        fx.drawBody(f)
        RenderState.translucent(true)
    }

    private fun bounce(k: Float): Double {
        if (k < 0.7f) {
            val q = k / 0.7f
            return (q * q).toDouble()
        }
        val q = (k - 0.7f) / 0.3f
        return 1.0 - 0.08 * Math.sin(Math.PI * q.toDouble())
    }

    override fun renderPass(fx: KillFx, f: FxFrame, pass: FxPass) {
        val s = fx.data as State? ?: return
        if (pass == FxPass.SOLID) {
            body(fx, f, s)
        } else if (pass == FxPass.TRANSLUCENT) {
            val cam = Vfx.camera()
            burst(fx, f, s, cam)
            stars(fx, f, s, cam)
        } else if (pass == FxPass.GLOW) {
            glow(fx, f, s)
        }
    }

    private fun burst(fx: KillFx, f: FxFrame, s: State, cam: Camera) {
        val t = fx.t
        val alpha = fx.alpha()
        val entering = fx.phase(0.2f, 0.35f)
        val bx: Double
        val by: Double
        val away = fx.phase(0.9f, 1.0999999f)
        if (entering <= 0.0f || away >= 1.0f) {
            return
        }
        val rx = cam.rightX
        val ry = cam.rightY
        val rz = cam.rightZ
        val ux = cam.upX
        val uy = cam.upY
        val uz = cam.upZ
        val sc = fx.size.toDouble() * (if (fx.crit) 1.15 else 1.0)
        val b = fx.rest[1]
        val side = 0.95 * sc * s.side.toDouble()
        var x = f.rx(b.x) + rx * side
        var y = f.ry(b.y + 0.45) + ry * side
        var z = f.rz(b.z) + rz * side
        if (t < 0.35f) {
            val e = Easing.outBack(entering, 2.4f).toDouble()
            bx = e * (1.0 - 0.25 * Math.sin(Math.PI * entering.toDouble()))
            by = e * (1.0 + 0.3 * Math.sin(Math.PI * entering.toDouble()))
        } else if (away <= 0.0f) {
            val wob = 0.05 * Math.exp((-(t - 0.35f)).toDouble() * 9.0) * Math.sin((t - 0.35f).toDouble() * 70.0)
            bx = 1.0 + wob
            by = 1.0 - wob
        } else if (away < 0.45f) {
            val q = Easing.outCubic(away / 0.45f).toDouble()
            bx = 1.0 + 0.35 * q
            by = 1.0 - 0.55 * q
        } else {
            val q = Easing.inCubic((away - 0.45f) / 0.55f).toDouble()
            bx = 1.35 * (1.0 + 0.3 * q) * (1.0 - q)
            by = 0.45 * (1.0 - q)
        }
        val w = 1.25 * sc * bx
        val h = 1.05 * sc * by
        if (w <= 0.001 || h <= 0.001) {
            return
        }
        val fill = color.getColor(0.5f)
        val line = outline.getColor(0.5f)
        val lineCol = ColorUtil.mulAlpha(line, alpha)
        val variant = (hash(fx.seed, 7) * 4.0).toInt() % 4
        val turn = s.side.toDouble() * Math.toRadians(-7.0)
        val shake = if (t >= 0.35f && t < 0.65f) 0.05 * sc * Math.exp((-(t - 0.35f)).toDouble() * 7.0) else 0.0
        val sx = shake * Math.sin(t.toDouble() * 210.0 + fx.seed.toDouble())
        val sy = shake * Math.cos(t.toDouble() * 170.0 + fx.seed.toDouble() * 0.7)
        val lines = alpha * Easing.clamp01(entering * 2.0f) * (1.0f - away)
        x += rx * sx + ux * sy
        y += ry * sx + uy * sy
        z += rz * sx + uz * sy
        Comic.actionLines(x, y, z, rx, ry, rz, ux, uy, uz, 0.62 * sc, 1.0 * sc, 14, fx.seed, 0.02 * sc, ColorUtil.mulAlpha(line, lines))
        if (fx.crit) {
            Comic.balloon(0, variant, x, y, z, rx, ry, rz, ux, uy, uz, w * 1.14, h * 1.14, turn, ColorUtil.mulAlpha(-1, alpha), 0, false, lineCol, 1.6f)
        }
        Comic.balloon(0, variant, x, y, z, rx, ry, rz, ux, uy, uz, w, h, turn, ColorUtil.mulAlpha(fill, alpha * 0.92f), ColorUtil.mulAlpha(ColorUtil.shade(fill, 0.7f), alpha), halftone.get(), lineCol, 1.4f)
        val wd = Comic.word(s.text)
        val slam = fx.phase(0.25f, 0.39f)
        if (slam > 0.0f) {
            val grow = 1.0 + 1.1 * (1.0 - Easing.outCubic(slam).toDouble())
            val wordH = 0.32 * sc * grow * Math.min(bx, 1.2) * Math.min(by * 1.2, 1.0)
            val tilt = s.side.toDouble() * Math.toRadians(-10.0) + (if (t < 0.65f) Math.toRadians(4.0) * Math.sin(t.toDouble() * 80.0) * Math.exp((-(t - 0.35f)).toDouble() * 6.0) else 0.0)
            val wa = alpha * Easing.clamp01(slam * 3.0f) * (1.0f - away)
            Comic.lettering(wd, x, y, z, rx, ry, rz, ux, uy, uz, wordH, tilt, ColorUtil.mulAlpha(lettering.getColor(0.5f), wa), ColorUtil.mulAlpha(line, wa), if (fx.crit) 1.6f else 1.0f)
        }
    }

    private fun stars(fx: KillFx, f: FxFrame, s: State, @Suppress("UNUSED_PARAMETER") cam: Camera) {

        val t = fx.t
        val alpha = fx.alpha()
        val fill = color.getColor(0.5f)
        val line = outline.getColor(0.5f)
        if (fx.crit && s.launch) {
            val k = fx.phase(0.2f, 0.35f) * (1.0f - fx.phase(0.65f, 0.77f))
            if (k > 0.01f) {
                val b = fx.rest[1]
                for (i in 0 until 6) {
                    val a = Math.PI * 2 * i.toDouble() / 6.0 + t.toDouble() * 5.0
                    val r = 0.75 * fx.size.toDouble()
                    star(f.rx(b.x + Math.cos(a) * r), f.ry(b.y + 0.15 + 0.1 * Math.sin(a * 2.0)), f.rz(b.z + Math.sin(a) * r), 0.16 * fx.size.toDouble(), (a * 2.0).toFloat(), fill, line, alpha * k)
                }
            }
        }
        if (!s.launch) {
            val k = fx.phase(0.9f, 1.1f) * (1.0f - fx.endPhase())
            if (k > 0.01f) {
                val h = fx.parts[0]
                for (i in 0 until 4) {
                    val a = Math.PI * 2 * i.toDouble() / 4.0 + t.toDouble() * 4.0
                    val r = 0.3 * fx.size.toDouble()
                    star(f.rx(h.x + Math.cos(a) * r), f.ry(h.y + 0.32 + 0.05 * Math.sin(a * 3.0)), f.rz(h.z + Math.sin(a) * r), 0.11 * fx.size.toDouble(), (a * 1.5).toFloat(), fill, line, alpha * k)
                }
            }
        }
    }

    private fun star(x: Double, y: Double, z: Double, size: Double, spin: Float, fill: Int, line: Int, a: Float) {
        Vfx.sprite(Textures.STAR, x, y, z, size * 1.3, spin, ColorUtil.mulAlpha(line, a))
        Vfx.sprite(Textures.STAR, x, y, z, size, spin, ColorUtil.mulAlpha(fill, a))
    }

    private fun glow(fx: KillFx, f: FxFrame, s: State) {
        val alpha = fx.alpha()
        val calm = Core.instance!!.isReduceFlashing
        val fill = color.getColor(0.5f)
        if (!calm) {
            val flash = 1.0f - Easing.clamp01(Math.abs(fx.t - 0.35f) / 0.08f)
            if (flash > 0.0f) {
                val b = fx.rest[1]
                Vfx.sprite(Textures.GLOW, f.rx(b.x), f.ry(b.y + 0.4), f.rz(b.z), 2.4 * fx.size.toDouble(), 0.0f, ColorUtil.mulAlpha(fill, 0.35f * flash * alpha))
            }
        }
        if (!s.launch || !twinkle.get()) {
            return
        }
        val k = fx.phase(1.4000001f, 1.65f)
        if (k <= 0.0f || k >= 1.0f) {
            return
        }
        flightAt(fx, s, 0.8000000715255737, at)
        val x = f.rx(at[0])
        val y = f.ry(at[1])
        val z = f.rz(at[2])
        val bloom = Math.sin(Math.PI * k.toDouble()).toFloat()
        val size = (if (s.ceiling) 0.45 else 0.9) * fx.size.toDouble() * bloom.toDouble()
        val a = alpha * bloom * (if (calm) 0.55f else 1.0f)
        Vfx.sprite(Textures.STAR, x, y, z, size * 0.55, (k.toDouble() * 2.0).toFloat(), ColorUtil.mulAlpha(ColorUtil.core(fill), a))
        Vfx.sprite(Textures.FLARE, x, y, z, size * 1.4, 0.3f, ColorUtil.mulAlpha(fill, 0.7f * a))
        Vfx.sprite(Textures.GLOW, x, y, z, size * 1.8, 0.0f, ColorUtil.mulAlpha(fill, 0.35f * a))
    }

    override fun stateForTest(fx: KillFx): String? {
        val s = fx.data as State? ?: return null
        val t = fx.t
        val phase = when {
            t < 0.2f -> "turning toon"
            t < 0.35f -> "the burst slams in"
            t < 0.65f -> "shaking"
            !s.launch -> if (t < 1.0f) "flopping" else "flat, seeing stars"
            t < 1.45f -> if (s.ceiling) "spinning under a ceiling" else "launched"
            t < 1.65f -> "twinkling"
            else -> "gone"
        }
        val word = Comic.word(s.text)
        return String.format(
            Locale.ROOT, "%s; \"%s\" (%s), outline %.1f px, halftone %s, launch %s%s",
            phase, s.text, if (word.ready()) "ready" else "painting", 3.0f * outlineWidth.getFloat() / 100.0f,
            if (halftone.get()) if (Halftone.usable()) "shader" else "printed" else "off",
            if (s.launch) "on" else "off", if (s.ceiling) ", ceiling above" else ""
        )
    }

    enum class Word(private val displayName: String, private val description: String) : Displayable {
        KO("K.O.!", "The classic"),
        CUSTOM("Custom", "Your own word, up to 8 characters");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }

    private class State {
        var text = ""
        var ceiling = false
        var launch = false
        var awayX = 0.0
        var awayZ = 0.0
        var spinX = 0.0
        var spinY = 0.0
        var spinZ = 0.0
        var side = 0
        var pivotX = 0.0
        var pivotY = 0.0
        var pivotZ = 0.0
    }

    private companion object {
        const val OPAQUE = -0x1000000
        val ROT = DoubleArray(9)

        fun hash(a: Int, b: Int): Double {
            var h = a * 668265261 xor ((b + 374761393) * -1640531535)
            h = h xor (h ushr 15)
            h *= -2048144789
            h = h xor (h ushr 13)
            return ((h ushr 8) and 0xFFFFFF).toDouble() / 1.6777216E7
        }
    }
}
