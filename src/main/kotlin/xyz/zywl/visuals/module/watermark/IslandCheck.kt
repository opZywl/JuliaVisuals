/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiChat
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.GuiCheck
import xyz.zywl.visuals.gui.UiProbe
import xyz.zywl.visuals.module.watermark.WaterMarkModule.Anchor
import xyz.zywl.visuals.module.watermark.WaterMarkModule.PanelColumns
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.Locale

class IslandCheck private constructor(
    private val wm: WaterMarkModule,
    private val menuSummary: String?,
    private val menuCount: Int
) {
    private var anchor = 0
    private var kind = -1
    private var wait = 0
    private var measureNext = false
    private var states = 0
    private val found = LinkedHashMap<String, Array<String>>()
    private val started = System.currentTimeMillis()
    private lateinit var anchorBefore: Anchor
    private lateinit var columnsBefore: PanelColumns
    private var scaleBefore = 0.0

    private fun next() {
        val anchors = Anchor.values()
        kind++
        if (kind >= KINDS.size) {
            kind = 0
            anchor++
        }
        if (anchor >= anchors.size) {
            finish(true)
            return
        }
        wm.anchor.set(anchors[anchor])
        wm.island.roomForTest = if (kind == 1) 260.0f else Float.NaN
        wm.scale.set(if (kind >= 5) 2.0 else scaleBefore)
        wm.panelColumns.set(
            when (kind) {
                3 -> PanelColumns.TWO
                4 -> PanelColumns.THREE
                else -> PanelColumns.ONE
            }
        )
        if (!wm.isSettingsViewOpen()) wm.settingsViewForTest(true)
        val panel = kind >= 2
        if (panel != wm.isModulesRowOpen()) wm.openModulesRow(panel)
        wait = SETTLE
        measureNext = true
        if (kind == 6) {
            repeat(40) { wm.island.modulesPanel().wheel(-120) }
            wait = SETTLE + SCROLL
        }
    }

    private fun finish(done: Boolean) {
        running = null
        wm.anchor.set(anchorBefore)
        wm.panelColumns.set(columnsBefore)
        wm.scale.set(scaleBefore)
        wm.island.roomForTest = Float.NaN
        wm.openModulesRow(false)
        wm.settingsViewForTest(false)
        val mc = Minecraft.getMinecraft()
        if (mc.currentScreen is GuiChat) mc.displayGuiScreen(null)

        val island = String.format(
            Locale.ROOT, "the island %s: %d overlap%s in %d states (%.0f s)",
            if (done) "done" else "stopped", found.size, if (found.size == 1) "" else "s",
            states, (System.currentTimeMillis() - started).toDouble() / 1000.0
        )
        val report = StringBuilder("\n").append(island).append('\n')
        for (finding in found.values) {
            report.append('\n').append("Island (").append(finding[0]).append(")\n  ").append(finding[1]).append('\n')
            Core.LOG.info("GUI check: island ({}): {}", finding[0], finding[1])
        }
        val out = File(Core.instance!!.dataDir, "logs/gui-check.txt")
        try {
            out.parentFile.mkdirs()
            Files.write(
                out.toPath(), report.toString().toByteArray(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND
            )
        } catch (e: IOException) {
            Core.LOG.warn("GUI check: could not write {}", out, e)
        }
        lastSummary = island
        lastCount = found.size
        Core.LOG.info("GUI check: {}", island)
        Core.chat("GUI check: " + island + if (found.isEmpty()) "." else ": see .zywl/visuals/logs/gui-check.txt")
        GuiCheck.islandDone("$menuSummary; $island", menuCount + found.size)
    }

    companion object {
        private val KINDS = arrayOf(
            "quick settings", "quick settings (narrow)", "panel, 1 column", "panel, 2 columns", "panel, 3 columns",
            "panel, 1 column, big island", "panel, 1 column, big island, scrolled"
        )
        private const val SETTLE = 24
        private const val SCROLL = 12
        private var running: IslandCheck? = null
        @JvmField var lastSummary: String? = null
        @JvmField var lastCount = -1

        @JvmStatic
        fun isRunning(): Boolean = running != null

        @JvmStatic
        fun start(menuSummary: String?, menuCount: Int): Boolean {
            val mc = Minecraft.getMinecraft()
            val wm = Core.instance?.waterMark ?: return false
            if (mc.theWorld == null || !wm.isEnabled) return false
            val check = IslandCheck(wm, menuSummary, menuCount)
            check.anchorBefore = wm.anchor.get()
            check.columnsBefore = wm.panelColumns.get()
            check.scaleBefore = wm.scale.get()
            running = check
            Core.LOG.info("GUI check: the island, {} states", Anchor.values().size * KINDS.size)
            return true
        }

        @JvmStatic
        fun tick() {
            val check = running ?: return
            val mc = Minecraft.getMinecraft()
            if (mc.theWorld == null) {
                check.finish(false)
                return
            }
            if (mc.currentScreen !is GuiChat) {
                mc.displayGuiScreen(GuiChat())
                check.wait = 6
                return
            }
            if (check.wait > 0) {
                check.wait--
                return
            }
            if (!check.measureNext) check.next()
        }

        @JvmStatic
        fun measuring(): Boolean {
            val check = running ?: return false
            return check.measureNext && check.wait <= 0
        }

        @JvmStatic
        @JvmSuppressWildcards
        fun measured(items: List<UiProbe.Item>) {
            val check = running ?: return
            check.measureNext = false
            check.states++
            val state = "${Anchor.values()[check.anchor].displayName()}, ${KINDS[check.kind]}"
            for (overlap in UiProbe.overlaps(ArrayList(items))) {
                val key = "${check.kind}|${overlap.a.label}|${overlap.b.label}"
                if (!check.found.containsKey(key)) check.found[key] = arrayOf(state, overlap.toString())
            }
            if (items.isEmpty()) {
                check.found["${check.kind}|empty|${check.anchor}"] = arrayOf(state, "nothing recorded (the island was not drawn)")
            }
        }
    }
}
