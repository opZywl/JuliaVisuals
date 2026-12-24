/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Procedural
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class AuroraStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.AURORA, spec()) {
    @JvmField val brightness = setting(SliderSetting("aurora.brightness", "Brightness",
        "How bright the curtains are.", 10.0, 200.0, 100.0, 5.0).unit("%"))
    @JvmField val altitude = setting(SliderSetting("aurora.height", "Height",
        "How high in the sky, and how tall, the curtains are.", 0.5, 2.0, 1.0, 0.05).unit("×"))
    @JvmField val curtains = setting(SliderSetting("aurora.curtains", "Curtains", "How many curtains there are.",
        1.0, 6.0, 3.0, 1.0))
    @JvmField val overworldOnly = setting(BooleanSetting("aurora.overworldOnly", "Overworld Only",
        "Only in the overworld's sky.", true))
    private val rng2 = Rng()

    override fun fixedCount(): Int = 0

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean = false

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean = false

    override fun draw(env: AmbientEnv) {
    }

    override fun drawSky(env: AmbientEnv) {
        val world = env.world
        if (presence <= 0.0f || (!env.preview && world == null)) return
        if (!env.preview && overworldOnly.get() && world!!.provider.getDimensionId() != 0) return

        val night = when {
            time.get() == AmbientStyleBase.TimeRule.NIGHT -> 1.0f - Easing.smoothstep(0.1f, 0.6f, env.daylight)
            time.get() == AmbientStyleBase.TimeRule.DAY -> Easing.smoothstep(0.4f, 0.9f, env.daylight)
            else -> 1.0f
        }
        val rain = if (env.preview) 1.0f else 1.0f - world!!.getRainStrength(env.partialTicks) * 0.85f
        val a = presence * env.globalAlpha * opacity.getFloat() / 100.0f * brightness.getFloat() / 100.0f * night * rain
        if (a <= 0.003f) return

        val far = if (env.preview) env.previewFar
        else Math.max(64.0f, Minecraft.getMinecraft().gameSettings.renderDistanceChunks.toFloat() * 16.0f)
        val clip = if (env.skyPass) far * 2.0f else far * 1.41f
        val topMax = 1.4 * altitude.getFloat().toDouble()
        val dist = Math.min(far.toDouble() * 1.1, clip.toDouble() * 0.9 / Math.sqrt(1.0 + topMax * topMax))
        val t = env.time * speed.getFloat().toDouble()
        val glowK = glowK()

        RenderState.additive()
        val n = curtains.getInt()
        for (k in 0 until n) curtain(k, dist, t, a, glowK, false)
        Vfx.flush()
        if (glowK > 0.0f) {
            for (k in 0 until n) curtain(k, dist, t, a, glowK, true)
            Vfx.flush()
        }
    }

    private fun curtain(k: Int, dist: Double, t: Double, a: Float, glowK: Float, edge: Boolean) {
        rng2.seed(k * 7919 + 13, 5)
        val n = curtains.getInt()
        val center = -1.5707963267948966 + (k.toDouble() - (n - 1).toDouble() / 2.0) * 0.85 +
            (rng2.next().toDouble() - 0.5) * 0.4 + t * 0.004 * (if (rng2.next().toDouble() < 0.5) -1.0 else 1.0)
        val span = Math.toRadians(rng2.range(95.0f, 150.0f).toDouble())
        val alt = altitude.getFloat().toDouble()
        val bottom = dist * (0.36 + 0.06 * k + 0.06 * rng2.next().toDouble()) * alt
        val height = dist * (0.6 + 0.25 * rng2.next().toDouble()) * alt
        val seed = k * 131 + 7
        val scroll = (t * 0.012 + rng2.next().toDouble()).toFloat()
        var prevX = 0.0
        var prevZ = 0.0
        var prevTop = 0.0
        var prevBottom = 0.0
        var prevC = 0
        var prevCTop = 0
        var prevU = 0.0f

        for (j in 0..COLUMNS) {
            val s = j.toFloat() / COLUMNS.toFloat()
            val phi = center - span / 2.0 + span * s.toDouble()
            val wave = dist * (0.07 * Procedural.fbm((phi * 1.7 + t * 0.03).toFloat(), seed).toDouble() +
                0.03 * Math.sin(phi * 5.0 + t * 0.2))
            val rad = dist + wave
            val x = Math.cos(phi) * rad
            val z = Math.sin(phi) * rad
            val ripple = 0.55f + 0.45f * Math.sin(phi * 9.0 - t * 0.6 + k).toFloat()
            val ends = Easing.smoothstep(0.0f, 0.18f, s) * Easing.smoothstep(0.0f, 0.18f, 1.0f - s)
            val lift = (Procedural.fbm((phi * 2.3 - t * 0.02).toFloat(), seed + 5).toDouble() * height * 0.18).toFloat()
            val b = bottom + lift.toDouble()
            val top = b + height * (0.8 + 0.2 * Procedural.noise((phi * 3.0 + t * 0.05).toFloat(), seed + 9).toDouble())
            val c = color.getColor(s)
            val edgeA = a * ends * ripple
            val cBottom = ColorUtil.mulAlpha(c, Math.min(1.0f, edgeA * 0.9f))
            val cTop = ColorUtil.mulAlpha(ColorUtil.lerp(c, -1, 0.1f), 0.0f)
            val u = s * 7.0f + scroll

            if (j > 0 && !edge) {
                Vfx.quadUV(Textures.STREAKS,
                    prevX, prevBottom, prevZ, prevU.toDouble(), 0.0, prevC,
                    x, b, z, u.toDouble(), 0.0, cBottom,
                    x, top, z, u.toDouble(), 1.0, cTop,
                    prevX, prevTop, prevZ, prevU.toDouble(), 1.0, prevCTop)
            } else if (j > 0) {
                val eh = height * 0.07
                val pa = (prevC ushr 24).toFloat() / 255.0f
                val e0 = ColorUtil.mulAlpha(ColorUtil.lerp(prevC or 0xFF000000.toInt(), -1, 0.25f), pa * 0.85f * glowK)
                val e1 = ColorUtil.mulAlpha(ColorUtil.lerp(c, -1, 0.25f), edgeA * 0.8f * glowK)
                Vfx.quadUV(Textures.WHITE,
                    prevX, prevBottom - eh * 0.25, prevZ, 0.5, 0.5, e0 and 0xFFFFFF,
                    x, b - eh * 0.25, z, 0.5, 0.5, e1 and 0xFFFFFF,
                    x, b, z, 0.5, 0.5, e1,
                    prevX, prevBottom, prevZ, 0.5, 0.5, e0)
                Vfx.quadUV(Textures.WHITE,
                    prevX, prevBottom, prevZ, 0.5, 0.5, e0,
                    x, b, z, 0.5, 0.5, e1,
                    x, b + eh, z, 0.5, 0.5, e1 and 0xFFFFFF,
                    prevX, prevBottom + eh, prevZ, 0.5, 0.5, e0 and 0xFFFFFF)
            }
            prevX = x
            prevZ = z
            prevBottom = b
            prevTop = top
            prevC = cBottom
            prevCTop = cTop
            prevU = u
        }
    }

    private companion object {
        const val COLUMNS = 56

        fun spec(): AmbientStyleBase.Spec = AmbientStyleBase.Spec().apply {
            volume = false
            opacity = 85.0f
            time = AmbientStyleBase.TimeRule.NIGHT
            color = ColorSetting("aurora.color", "Color", "The curtains' colors; a gradient runs along each curtain.",
                ColorSetting.Mode.GRADIENT, -13176165, -6267649, 1.0)
        }
    }
}
