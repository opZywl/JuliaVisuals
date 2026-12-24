/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.function.BooleanSupplier
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.TextSetting

internal class SystemItem(wm: WaterMarkModule) : IslandItem(
    wm, "system", "CPU & GPU", "Processor and graphics card load.", Icon.CHIP,
) {
    private val cpu = RollingText()
    private val gpu = RollingText()
    private var lastCpu = Int.MIN_VALUE
    private var lastGpu = Int.MIN_VALUE
    private var cpuLabelW = 0.0f
    private var gpuLabelW = 0.0f
    private var pctW = 0.0f
    private var dotW = 0.0f
    private var cpuShown = ""
    private var gpuShown = ""
    private var measuredCpu: String? = null
    private var measuredGpu: String? = null
    private var measuredPx = 0

    init {
        icons(Icon.CHIP, Icon.CHIP, Icon.BOLT, Icon.CHART, Icon.MONITOR)
    }

    @JvmField val showCpu: BooleanSetting = option(BooleanSetting("system.cpu", "Show CPU", "The processor's load.", true))
    @JvmField val showGpu: BooleanSetting = option(BooleanSetting("system.gpu", "Show GPU", "The graphics card's load.", true))
    @JvmField val cpuScope: ModeSetting<CpuScope> = option(
        ModeSetting("system.cpuScope", "CPU", "What the CPU value measures.", CpuScope::class.java, CpuScope.SYSTEM),
    )
    @JvmField val labels: BooleanSetting = option(
        BooleanSetting("system.labels", "Show Labels", "Writes \"CPU\" and \"GPU\" (or your own words) before the values.", true),
    )
    @JvmField val cpuLabel: TextSetting
    @JvmField val gpuLabel: TextSetting
    @JvmField val percent: BooleanSetting

    init {
        val labelsOn = BooleanSupplier { labels.get() }
        cpuLabel = option(
            TextSetting("system.cpuLabel", "CPU Label", "What the CPU label says (at most 16 characters).", "CPU", 16)
                .visibleWhen<TextSetting>(labelsOn),
        )
        gpuLabel = option(
            TextSetting("system.gpuLabel", "GPU Label", "What the GPU label says (at most 16 characters).", "GPU", 16)
                .visibleWhen<TextSetting>(labelsOn),
        )
        percent = option(BooleanSetting("system.percent", "Percent Sign", "Writes % after the values.", true))
    }

    override fun available(): Boolean = showCpu.get() || showGpu.get()

    override fun tick() {
        val stats = wm.stats()
        val c = Math.round(if (cpuScope.get() == CpuScope.MINECRAFT) stats.cpuProcess() else stats.cpuSystem())
        val g = Math.round(stats.gpu())
        if (c != lastCpu || cpu.get().isEmpty()) {
            lastCpu = c
            cpu.set(if (c < 0) "\u2014" else c.toString(), c.toDouble(), wm.rolling())
        }
        if (g != lastGpu || gpu.get().isEmpty()) {
            lastGpu = g
            gpu.set(if (g < 0) "N/A" else g.toString(), g.toDouble(), wm.rolling())
        }
    }

    override fun panelValue(): String {
        if (!available()) return "Nothing to show (CPU and GPU off)"
        val sb = StringBuilder()
        if (showCpu.get()) {
            sb.append("CPU ").append(if (cpu.get().isEmpty()) "\u2014" else cpu.get()).append(if (lastCpu >= 0) "%" else "")
        }
        if (showGpu.get()) {
            sb.append(if (sb.isNotEmpty()) " \u00b7 " else "").append("GPU ")
                .append(if (gpu.get().isEmpty()) "\u2014" else gpu.get()).append(if (lastGpu >= 0) "%" else "")
        }
        return sb.toString()
    }

    override fun panelDescription(): String = "System usage"

    fun wantsCpu(): Boolean = showCpu.get()

    fun wantsGpu(): Boolean = showGpu.get()

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        cpu.update(dt)
        gpu.update(dt)
    }

    private fun metrics(d: IslandDraw, s: IslandStyle) {
        val px = d.pixels(s.font)
        val c = if (labels.get()) cpuLabel.get().trim { it <= ' ' } else ""
        val g = if (labels.get()) gpuLabel.get().trim { it <= ' ' } else ""
        if (px != measuredPx || c != measuredCpu || g != measuredGpu) {
            measuredPx = px
            measuredCpu = c
            measuredGpu = g
            cpuShown = if (c.isEmpty()) "" else c + " "
            gpuShown = if (g.isEmpty()) "" else g + " "
            cpuLabelW = if (cpuShown.isEmpty()) 0.0f else d.width(false, s.small, cpuShown)
            gpuLabelW = if (gpuShown.isEmpty()) 0.0f else d.width(false, s.small, gpuShown)
            pctW = d.width(false, s.small, "%")
            dotW = d.width(false, s.font, "  \u00b7  ")
        }
    }

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        metrics(d, s)
        var w = iconSpace(s)
        val pct = percent.get()
        if (showCpu.get()) {
            w += cpuLabelW + cpu.width(d, false, s.font) + (if (pct && lastCpu >= 0) pctW else 0.0f)
        }
        if (showCpu.get() && showGpu.get()) {
            w += dotW
        }
        if (showGpu.get()) {
            w += gpuLabelW + gpu.width(d, false, s.font) + (if (pct && lastGpu >= 0) pctW else 0.0f)
        }
        return w
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        metrics(d, s)
        var cursor = drawIcon(d, s, x, cy)
        val smallTop = d.sameBaseline(false, s.font, d.middleTop(false, s.font, cy), s.small)
        val smallMid = d.middleTop(false, s.small, cy)
        val pct = percent.get()
        if (showCpu.get()) {
            if (cpuLabelW > 0.0f) {
                d.text(false, s.small, cpuShown, cursor, smallMid, s.dim)
                cursor += cpuLabelW
            }
            cpu.draw(d, false, s.font, cursor, cy, s.text)
            cursor += cpu.width(d, false, s.font)
            if (pct && lastCpu >= 0) {
                d.text(false, s.small, "%", cursor, smallTop, s.dim)
                cursor += pctW
            }
        }
        if (showCpu.get() && showGpu.get()) {
            d.textMiddle(false, s.font, "  \u00b7  ", cursor, cy, s.muted)
            cursor += dotW
        }
        if (showGpu.get()) {
            if (gpuLabelW > 0.0f) {
                d.text(false, s.small, gpuShown, cursor, smallMid, s.dim)
                cursor += gpuLabelW
            }
            gpu.draw(d, false, s.font, cursor, cy, if (lastGpu < 0) s.muted else s.text)
            cursor += gpu.width(d, false, s.font)
            if (pct && lastGpu >= 0) {
                d.text(false, s.small, "%", cursor, smallTop, s.dim)
            }
        }
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        val stats = wm.stats()
        val tip = "CPU: " + (if (cpuScope.get() == CpuScope.MINECRAFT) "Minecraft's share" else "whole system") + "  \u00b7  GPU: " + stats.gpuNote()
        hit.set(this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0, tip, false)
        return true
    }

    enum class CpuScope(private val label: String, private val details: String) : Displayable {
        SYSTEM("Whole system", "The load of the whole computer, like Task Manager"),
        MINECRAFT("Minecraft only", "Only this game's share of the computer");

        override fun displayName(): String = label

        override fun description(): String = details
    }
}
