/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit.styles

import java.util.Locale
import java.util.function.BooleanSupplier
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.kit.Glitch
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.hit.HitFx
import xyz.zywl.visuals.module.hit.HitStyle
import xyz.zywl.visuals.module.hit.HitStyleBase
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.TextSetting

class CorruptStyle(module: HitEffectModule) : HitStyleBase(
    module,
    HitStyle.CORRUPT,
    0.35f,
    ColorSetting("corrupt.color", "Channel A", "The first channel's color.", ColorSetting.Mode.STATIC, CHANNEL_A, 0xFFFF8A2B.toInt(), 1.0),
) {
    init {
        signature(color, CHANNEL_A)
    }

    @JvmField
    val channelB: ColorSetting = setting(
        ColorSetting("corrupt.channelB", "Channel B", "The second channel's color.", ColorSetting.Mode.STATIC, CHANNEL_B, 0xFF2BFF88.toInt(), 1.0).secondary(),
    ).also { signature(it, CHANNEL_B) }

    @JvmField
    val glyphColor: ColorSetting = setting(
        ColorSetting("corrupt.glyphs", "Glyphs", "The error glyph, the scanline and the blocks' cores.", ColorSetting.Mode.STATIC, GLYPH, WHITE, 1.0).secondary(),
    ).also { signature(it, GLYPH) }

    @JvmField
    val intensity: SliderSetting = look(setting(SliderSetting("corrupt.intensity", "Intensity", "How strong the glitch is.", 0.0, 100.0, 60.0, 5.0).unit("%")))

    @JvmField
    val split: SliderSetting = look(setting(SliderSetting("corrupt.split", "Split Distance", "How far apart the two channels split.", 0.0, 100.0, 50.0, 5.0).unit("%")))

    @JvmField
    val slices: SliderSetting = setting(SliderSetting("corrupt.slices", "Slices", "Bands of the body that jump sideways.", 0.0, 8.0, 4.0, 1.0))

    @JvmField
    val pixelSort: BooleanSetting = setting(BooleanSetting("corrupt.pixelSort", "Pixel Sort", "Blocky streaks dripping down from the hit.", true))

    @JvmField
    val glyphs: BooleanSetting = setting(BooleanSetting("corrupt.glyphsOn", "Glyphs", "An error glyph pops up beside the target.", true))

    @JvmField
    val glyphSet: ModeSetting<GlyphSet> = setting(
        ModeSetting("corrupt.glyphSet", "Glyph Set", "What the glyph says.", GlyphSet::class.java, GlyphSet.ERRORS)
            .style(ModeSetting.Style.CHIPS).visibleWhen(BooleanSupplier { glyphs.get() }),
    )

    @JvmField
    val text: TextSetting = setting(
        TextSetting("corrupt.text", "Custom Text", "The glyph's text with Custom text.", "SYSTEM ERROR", 12)
            .visibleWhen(BooleanSupplier { glyphs.get() && glyphSet.get() == GlyphSet.CUSTOM }),
    )

    private val look = Silhouette.Look()
    private val plane = Glitch.Plane()
    private val hexText = StringBuilder(6)
    private val lastTarget = IntArray(TARGETS)
    private val lastBurst = LongArray(TARGETS)
    private var lastNext = 0
    private val dir = DoubleArray(2)

    override fun start(fx: HitFx) {
        var burst = true
        if (Glitch.reduceFlashing() && !fx.preview && fx.entityId != -1) {
            val now = GameClock.nanos()
            burst = (0 until TARGETS).none { lastTarget[it] == fx.entityId && lastBurst[it] != 0L && now - lastBurst[it] < MIN_GAP }
            if (burst) {
                var slot = (0 until TARGETS).firstOrNull { lastTarget[it] == fx.entityId && lastBurst[it] != 0L } ?: -1
                if (slot < 0) {
                    slot = lastNext
                    lastNext = (lastNext + 1) % TARGETS
                }
                lastTarget[slot] = fx.entityId
                lastBurst[slot] = now
            }
        }
        fx.data = burst
    }

    private fun envelope(fx: HitFx, t: Double): Float {
        if (fx.data != true) {
            return 0.0f
        }
        var e = burstShape(t)
        if (fx.crit && !Glitch.reduceFlashing()) {
            e = max(e, 1.35f * burstShape(t - SECOND))
        }
        return e * intensity.getFloat() / 100.0f
    }

    private fun screenDir(fx: HitFx, cam: Camera, out: DoubleArray) {
        var sx = fx.basis.fx * cam.rightX + fx.basis.fy * cam.rightY + fx.basis.fz * cam.rightZ
        var sy = fx.basis.fx * cam.upX + fx.basis.fy * cam.upY + fx.basis.fz * cam.upZ
        var l = sqrt(sx * sx + sy * sy)
        if (l < 0.25) {
            sx = if (fx.hit.side >= 0) 1.0 else -1.0
            sy = 0.0
            l = 1.0
        }
        out[0] = sx / l
        out[1] = sy / l
    }

    override fun passes(fx: HitFx): Int = FxPass.TRANSLUCENT.bit() or FxPass.GLOW.bit()

    override fun renderPass(fx: HitFx, f: FxFrame, pass: FxPass) {
        val opacity = fx.alpha()
        if (opacity <= 0.003f) {
            return
        }
        val t = fx.styleTime().toDouble()
        val cam = Vfx.camera()
        screenDir(fx, cam, dir)
        val env = envelope(fx, t)
        val seed = fx.seed + floor(t / RENOISE).toInt() * 7919
        if (pass == FxPass.GLOW) {
            channels(fx, f, cam, env, seed, opacity)
        } else {
            crisp(fx, f, cam, t, env, seed, opacity)
        }
    }

    private fun channels(fx: HitFx, f: FxFrame, cam: Camera, env: Float, seed: Int, opacity: Float) {
        val pose = fx.hit.pose
        if (!pose.valid || env <= 0.01f) {
            return
        }
        val s = scale(fx)
        val d = (0.02 + 0.12 * split.getFloat() / 100.0) * s * (0.4 + 0.6 * env)
        val sx = (cam.rightX * dir[0] + cam.upX * dir[1]) * d
        val sy = (cam.rightY * dir[0] + cam.upY * dir[1]) * d
        val sz = (cam.rightZ * dir[0] + cam.upZ * dir[1]) * d
        look.reset()
        look.fill = 0.32f
        look.rim = 0.0f
        look.inflate = 0.1f
        val ex = f.rx(fx.ix()) - cam.posX
        val ey = f.ry(fx.iy()) - cam.posY
        val ez = f.rz(fx.iz()) - cam.posZ
        look.pullDistance = max(0.3, sqrt(ex * ex + ey * ey + ez * ez) - 0.12)
        val soft = if (Glitch.reduceFlashing()) 0.6f else 1.0f
        Silhouette.drawGlitch(
            pose, f.viewX, f.viewY, f.viewZ, look, color.getColor(0.5f), channelB.getColor(0.5f), sx, sy, sz, slices.getInt(), seed,
            (0.12 * s * env).toFloat(), opacity * soft * min(1.0f, env * 1.3f), !f.preview,
        )
    }

    private fun crisp(fx: HitFx, f: FxFrame, cam: Camera, t: Double, env: Float, seed: Int, opacity: Float) {
        val s = scale(fx)
        val py = f.ry(fx.iy() - fx.basis.fy * 0.15)
        plane.set(f.rx(fx.ix() - fx.basis.fx * 0.15), py, f.rz(fx.iz() - fx.basis.fz * 0.15), cam.rightX, cam.rightY, cam.rightZ, cam.upX, cam.upY, cam.upZ)
        val ca = color.getColor(0.5f)
        val cb = channelB.getColor(0.5f)
        val cg = glyphColor.getColor(0.5f)
        val d = (0.004 + 0.04 * split.getFloat() / 100.0) * s * (0.35 + 0.65 * env)
        val peak = if (Glitch.reduceFlashing()) 0.6f else 0.92f
        val w = 0.32 * s
        val h = 0.4 * s
        if (env > 0.01f) {
            Glitch.blocks(plane, seed, env, w, h, d, opacity, ca, cb, cg, peak)
        }
        val fade = 1.0f - Easing.smoothstep(0.25f, fx.life / fx.timeScale, t.toFloat())
        if (pixelSort.get()) {
            val k = max(env, 0.6f * fade * min(1.0, t / 0.05).toFloat() * intensity.getFloat() / 100.0f)
            Glitch.streaks(plane, fx.seed, k, 6, w * 0.8, 0.0, 0.6 * s * Easing.clamp01((t / 0.2).toFloat()), opacity * fade, ca, cb, cg)
        }
        if (glyphs.get()) {
            glyph(fx, t, s, d, opacity * fade, ca, cb, cg)
        }
        if (t >= SWEEP_FROM && t <= SWEEP_TO) {
            val k = ((t - SWEEP_FROM) / 0.1).toFloat()
            val top = f.ry(fx.anchor.feetY() + fx.hit.height + 0.1) - py
            val bottom = f.ry(fx.anchor.feetY()) - py
            val v = top + (bottom - top) * k
            val half = fx.hit.width * 0.7 + 0.1
            val a = opacity * sin(PI * k).toFloat() * (if (Glitch.reduceFlashing()) 0.5f else 0.9f)
            plane.splitRect(-half, v - 0.006 * s, half, v + 0.006 * s, d, Glitch.alphaOf(ca, a * 0.6f), Glitch.alphaOf(cb, a * 0.6f), Glitch.alphaOf(cg, a))
        }
    }

    private fun glyphText(fx: HitFx): CharSequence {
        if (fx.crit) {
            return "CRIT"
        }
        return when (glyphSet.get()) {
            GlyphSet.HEX -> {
                hexText.setLength(0)
                hexText.append('0').append('x')
                    .append(HEX_DIGITS[(Glitch.hash(fx.seed, 1) * 16.0f).toInt()])
                    .append(HEX_DIGITS[(Glitch.hash(fx.seed, 2) * 16.0f).toInt()])
            }
            GlyphSet.BLOCKS -> BLOCKS[(Glitch.hash(fx.seed, 3) * BLOCKS.size).toInt() % BLOCKS.size]
            GlyphSet.CUSTOM -> text.get()
            else -> ERRORS[(Glitch.hash(fx.seed, 4) * ERRORS.size).toInt() % ERRORS.size]
        }
    }

    private fun glyph(fx: HitFx, t: Double, s: Double, d: Double, a: Float, ca: Int, cb: Int, cg: Int) {
        if (a <= 0.003f || t < 0.01) {
            return
        }
        val str = glyphText(fx)
        if (str.isEmpty()) {
            return
        }
        val gh = 0.13 * s * (if (fx.crit) 1.25 else 1.0)
        val pop = Easing.outBack(Easing.clamp01((t / 0.05).toFloat()), 2.5f)
        val width = Glitch.textWidth(str) * gh
        val u = if (fx.hit.side >= 0) fx.hit.width * 0.6 + 0.12 else -(fx.hit.width * 0.6 + 0.12) - width
        val v = 0.18 * s
        val jitter = if (envelope(fx, t) > 0.2f) (Glitch.hash(fx.seed + (t / RENOISE).toInt(), 17) - 0.5) * 0.06 else 0.0
        val ga = a * Easing.clamp01(pop)
        plane.splitText(Glitch.atlas(), str, u + jitter, v, gh * pop, d, Glitch.alphaOf(ca, ga * 0.7f), Glitch.alphaOf(cb, ga * 0.7f), Glitch.alphaOf(cg, ga * 0.95f))
    }

    override fun stateForTest(fx: HitFx): String? {
        val t = fx.styleTime().toDouble()
        return String.format(
            Locale.ROOT,
            "t %.3f s: glitch %.2f%s, %s, pose %s, slices %d, reduce flashing %s",
            t,
            envelope(fx, t),
            if (fx.data == true) "" else " (held back: Reduce Flashing)",
            if (t < BURST) "bursting" else if (t < SWEEP_TO) "sweeping" else "fading",
            if (fx.hit.pose.valid) "frozen" else "none",
            slices.getInt(),
            if (Glitch.reduceFlashing()) "on" else "off",
        )
    }

    enum class GlyphSet(private val label: String, private val details: String) : Displayable {
        ERRORS("Errors", "ERR, NULL, 404..."),
        HEX("Hex", "0x and a byte"),
        BLOCKS("Blocks", "Shade blocks"),
        CUSTOM("Custom text", "Your own text, up to 12 characters"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }

    private companion object {
        private const val HEX_DIGITS = "0123456789ABCDEF"
        private const val BURST = 0.15
        private const val SECOND = 0.08
        private const val SWEEP_FROM = 0.15
        private const val SWEEP_TO = 0.25
        private const val RENOISE = 0.04
        private const val MIN_GAP = 500_000_000L
        private const val TARGETS = 16
        private const val CHANNEL_A = 0xFFFF2BD6.toInt()
        private const val CHANNEL_B = 0xFF00E5FF.toInt()
        private const val GLYPH = 0xFFF5F5F5.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val ERRORS = arrayOf("ERR", "NULL", "404", "FAULT", "NaN", "0xDEAD")
        private val BLOCKS = arrayOf("█▓▒", "▒░▓", "▓█░")

        private fun burstShape(t: Double): Float {
            if (t < 0.0 || t > BURST) {
                return 0.0f
            }
            val rise = Easing.smoothstep(0.0f, 0.01f, t.toFloat())
            val fall = 1.0f - Easing.smoothstep(0.11f, 0.15f, t.toFloat())
            val flick = 0.75f + 0.25f * Glitch.hash(floor(t / RENOISE).toInt(), 7)
            return rise * fall * flick
        }
    }
}
