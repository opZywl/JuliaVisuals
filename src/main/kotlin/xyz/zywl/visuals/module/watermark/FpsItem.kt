/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting

internal class FpsItem(wm: WaterMarkModule) : IslandItem(wm, "fps", "FPS", "Frames per second.", Icon.MONITOR) {
    private val value = RollingText()
    private var avgFrame = -1.0f
    private var sinceUpdate = 0.0f
    private var displayedFps = 0
    private var sampledFrame = -1L
    private var sampledNanos = 0L

    init {
        icons(Icon.MONITOR, Icon.MONITOR, Icon.CHART, Icon.BOLT, Icon.SPEED)
    }

    @JvmField val label = ItemLabel(this, "fps.suffix", "fps", "fps", true, ItemLabel.Place.AFTER)
    @JvmField val smooth = option(
        BooleanSetting(
            "fps.smooth", "Smooth Mode",
            "Its own average of the frame times, updated four times a second (instead of once a second).",
            false
        )
    )

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        val frame = GameClock.frame()
        if (frame != sampledFrame) {
            val now = System.nanoTime()
            if (frame == sampledFrame + 1L) {
                val real = Math.min(0.1f, Math.max(0.0f, (now - sampledNanos).toFloat() / 1.0E9f))
                if (real > 0.0f && real < 1.0f) {
                    avgFrame = if (avgFrame < 0.0f) real else {
                        avgFrame + (real - avgFrame) * (1.0f - Math.exp((-real / 0.5f).toDouble()).toFloat())
                    }
                }
            }
            sampledFrame = frame
            sampledNanos = now
        }
        sinceUpdate += dt
        val fps = if (smooth.get()) {
            if (sinceUpdate < 0.25f && value.get().isNotEmpty()) displayedFps else {
                sinceUpdate = 0.0f
                if (avgFrame > 0.0f) Math.round(1.0f / avgFrame) else Minecraft.getDebugFPS()
            }
        } else Minecraft.getDebugFPS()
        if (fps != displayedFps || value.get().isEmpty()) {
            displayedFps = fps
            value.set(fps.toString(), fps.toDouble(), wm.rolling())
        }
        value.update(dt)
    }

    override fun measure(d: IslandDraw, s: IslandStyle): Float =
        iconSpace(s) + label.width(d, s) + value.width(d, false, s.font)

    override fun panelValue(): String = "${Minecraft.getDebugFPS()} fps"

    override fun panelDescription(): String = "Frames per second"

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = drawIcon(d, s, x, cy)
        if (label.before()) cursor = label.draw(d, s, cursor, cy)
        value.draw(d, false, s.font, cursor, cy, s.text)
        if (label.after()) label.draw(d, s, cursor + value.width(d, false, s.font), cy)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0,
            if (smooth.get()) "Frames per second (smoothed)" else "Frames per second", false
        )
        return true
    }
}
