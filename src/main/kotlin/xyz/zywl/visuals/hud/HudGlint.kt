/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hud

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.render.Easing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object HudGlint {
    private const val WAVE_SLOWER = 2.2f

    @JvmField
    var sync = Sync.TOGETHER

    @JvmField
    var progressOverride = Float.NaN

    @JvmStatic
    fun shine(cx: Float, cy: Float, w: Float, h: Float, accent: Int, global: Int, light: Boolean, out: Shine): Boolean =
        shine(cx, cy, w, h, accent, global, light, 1f, out)

    @JvmStatic
    fun shine(cx: Float, cy: Float, w: Float, h: Float, accent: Int, global: Int, light: Boolean, widthScale: Float, out: Shine): Boolean {
        val core = Core.instance ?: return false
        val wm = core.waterMark
        if (wm == null || !wm.glintOn()) {
            return false
        }
        val mc = Minecraft.getMinecraft()
        val k = mc.displayHeight / 1080f
        val wave = sync == Sync.WAVE
        val sweep = wm.glintSweep() * if (wave) WAVE_SLOWER else 1f
        val period = max(wm.glintEvery(), sweep + 0.25f)
        val now = ClientClock.seconds()
        var cycle = floor(now / period.toDouble()).toLong()
        var t = (now - cycle.toDouble() * period.toDouble()).toFloat() / sweep
        if (!progressOverride.isNaN()) {
            t = progressOverride
            cycle = 0L
        }
        if (t <= 0f || t >= 1f) {
            return false
        }
        val direction = wm.glintDirection()
        val reverse = direction == WaterMarkModule.GlintDirection.RIGHT_TO_LEFT ||
            (direction == WaterMarkModule.GlintDirection.BACK_AND_FORTH && (cycle and 1L) == 1L)
        var progress = Easing.inOutSine(t)
        if (reverse) {
            progress = 1f - progress
        }
        val angle = Math.toRadians(wm.glintTilt().toDouble()).toFloat()
        val cos = cos(angle)
        val sin = sin(angle)
        val half = wm.glintWidth() / 2f * k * widthScale
        val reach = w / 2f * abs(cos) + h / 2f * abs(sin) + half * 3.2f
        val band: Float
        if (wave) {
            val sw = mc.displayWidth.toFloat()
            val sh = mc.displayHeight.toFloat()
            val a0 = min(min(0f, sw * cos), min(sh * sin, sw * cos + sh * sin))
            val a1 = max(max(0f, sw * cos), max(sh * sin, sw * cos + sh * sin))
            val pos = a0 - half * 3.2f + (a1 - a0 + half * 6.4f) * progress
            band = pos - (cx * cos + cy * sin)
            if (band < -reach || band > reach) {
                return false
            }
        } else {
            band = -reach + 2f * reach * progress
        }
        val color = when (wm.glintColor()) {
            WaterMarkModule.GlintColor.WHITE -> -1
            WaterMarkModule.GlintColor.ACCENT -> accent
            WaterMarkModule.GlintColor.GLOBAL -> global
            else -> if (light) accent else -1
        }
        var strength = wm.glintStrength()
        if (core.isReduceFlashing) {
            strength *= 0.5f
        }
        out.band = band
        out.halfWidth = half
        out.angle = angle
        out.trail = if (reverse) -1f else 1f
        out.color = (Math.round(max(0f, min(1f, strength)) * 255f) shl 24) or (color and 0xFFFFFF)
        return true
    }

    enum class Sync {
        TOGETHER,
        WAVE
    }

    class Shine {
        @JvmField
        var band = 0f

        @JvmField
        var halfWidth = 0f

        @JvmField
        var angle = 0f

        @JvmField
        var trail = 0f

        @JvmField
        var color = 0
    }
}
