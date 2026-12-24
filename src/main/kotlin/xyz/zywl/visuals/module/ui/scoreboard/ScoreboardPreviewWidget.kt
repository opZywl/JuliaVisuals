/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.scoreboard

import java.util.Random
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.hud.HudPosition
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class ScoreboardPreviewWidget(private val element: ScoreboardElement) : RowWidget() {
    private val renderer = ScoreboardRenderer()
    private val look = HudLook()
    private val place = HudPosition("preview", "Preview")
    private val pills = Array(TESTS.size) { Pill() }
    private val sample = ArrayList<Array<String>>()
    private val random = Random(7L)
    private var live: Boolean
    private var eventLine = false
    private var mapChanged = false
    private var testsH = 20.0f

    init {
        for (i in ScoreboardElement.SAMPLE.indices) {
            val line = ScoreboardElement.SAMPLE[i]
            sample.add(arrayOf(line[0], line[1], "sample$i"))
        }
        live = ScoreboardElement.currentObjective() != null
        element.lastPreview = this
    }

    override fun height(): Float = 156.0f + testsH + 2.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val bx = x
        val by = y
        val bw = w
        val bh = BOX_H
        Ui.gradientV(bx, by, bw, bh, 8.0f, -8804632, -10580930)
        val objective = if (live) ScoreboardElement.currentObjective() else null
        val title: String?
        val lines: List<Array<String>>
        if (objective != null) {
            title = objective.displayName
            val current = ArrayList<Array<String>>()
            for (line in ScoreboardElement.linesOf(objective)) {
                current.add(arrayOf(line[0], line[1], line[2]))
            }
            lines = current
        } else {
            title = ScoreboardElement.SAMPLE_TITLE
            lines = sample
        }
        val scope = ScoreboardRules.scope(title)
        val entries = ArrayList<ScoreboardRenderer.Entry>()
        for (line in lines) {
            if (!element.hidden(scope, line[0])) {
                entries.add(ScoreboardRenderer.Entry(line[2], line[0], Integer.parseInt(line[1])))
            }
        }
        val menuPx = Ui.px
        val sf = ScaledResolution(Minecraft.getMinecraft()).scaleFactor.toFloat()
        var unitPx = sf * element.scale.getFloat()
        var fit = 1.0f
        if (renderer.lastH > 0.0f && renderer.lastW > 0.0f) {
            fit = Math.min(1.0f, Math.min(bh * 0.9f * menuPx / (renderer.lastH * unitPx), bw * 0.75f * menuPx / (renderer.lastW * unitPx)))
        }
        unitPx *= fit
        val u = unitPx / menuPx
        Ui.pushScissor(bx, by, bw, bh)
        GlStateManager.pushMatrix()
        GlStateManager.translate(bx, by, 0.0f)
        GlStateManager.scale(u, u, 1.0f)
        Ui.px = unitPx
        try {
            val hudLook = element.updateLook(look, unitPx, dt)
            hudLook.glass = false
            val style = element.style(hudLook)
            val speed = element.speed()
            renderer.update(title, entries, dt, speed)
            val sw = bw / u
            val sh = bh / u
            if (renderer.lastW > 0.0f) {
                place.place(sw - renderer.lastW - 6.0f, (sh - renderer.lastH) / 2.0f, renderer.lastW, renderer.lastH, sw, sh)
            }
            renderer.draw(style, hudLook, sw, sh, if (renderer.lastW > 0.0f) place else null, 1.0f, Ui.alpha(), dt, speed)
        } finally {
            Ui.px = menuPx
            GlStateManager.popMatrix()
            Ui.popScissor()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.disableAlpha()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
        val label = (if (objective != null) "Live: the scoreboard shown now" else "Sample") +
            (if (fit < 0.99f) " \u00b7 ${Math.round(fit * 100.0f)}% of its size" else "")
        val lw = Ui.width(label, 7.6f) + 12.0f
        Ui.roundRect(bx + 5.0f, by + 5.0f, lw, 13.0f, 6.5f, -1946157056)
        Ui.textMiddle(label, bx + 11.0f, by + 11.5f, 7.6f, -251658241, false)
        var tx = x
        var ty = y + BOX_H + 6.0f
        val hasLive = ScoreboardElement.currentObjective() != null
        for (i in TESTS.indices) {
            if (i == 4 && !hasLive) {
                pills[i].w = 0.0f
                continue
            }
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, TESTS[i])
            pills[i].draw(TESTS[i], mx, my, dt, accent, i == 4 && live, i == 4 || !live || !hasLive)
            tx += tw + 5.0f
        }
        testsH = ty - (y + BOX_H + 6.0f) + 20.0f
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        for (i in TESTS.indices) {
            if (!(pills[i].w > 0.0f) || !pills[i].contains(mx, my)) continue
            test(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return true
    }

    @JvmName("test")
    internal fun test(i: Int) {
        if (i == 4) {
            live = !live
            return
        }
        live = false
        when (i) {
            0 -> {
                for (line in sample) {
                    val label = line[0]
                    if (!label.startsWith("Kills") && !label.startsWith("Coins") && (!label.startsWith("Deaths") || !random.nextBoolean())) continue
                    val digits = NOT_DIGIT.replace(label, "")
                    val v = if (digits.isEmpty()) 0 else Integer.parseInt(digits)
                    val nv = v + 1 + random.nextInt(if (label.startsWith("Coins")) 40 else 3)
                    line[0] = label.replace(v.toString(), nv.toString())
                }
            }
            1 -> {
                for (line in sample) {
                    if (line[0].startsWith("Map: ")) {
                        line[0] = if (mapChanged) "Map: \u00a7bGlacier" else "Map: \u00a7aJungle Temple"
                    }
                }
                mapChanged = !mapChanged
            }
            2 -> {
                if (!eventLine) {
                    sample.add(3, arrayOf("\u00a7dEvent: \u00a7fDouble Coins", "7", "sampleEvent"))
                    eventLine = true
                }
            }
            3 -> {
                for (k in sample.indices) {
                    if (sample[k][2] != "sampleEvent") continue
                    sample.removeAt(k)
                    eventLine = false
                    break
                }
            }
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in TESTS.indices) {
            if (!(pills[i].w > 0.0f) || !pills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "Some scores change: their digits roll"
                1 -> "A line changes: it crossfades"
                2 -> "A line appears: it slides in, the panel grows"
                3 -> "That line goes: it slides out, the panel shrinks"
                else -> "The scoreboard shown now, or the sample"
            }
        }
        return null
    }

    companion object {
        private const val BOX_H = 150.0f
        private val TESTS = arrayOf("Numbers", "Text", "Add Line", "Remove Line", "Live")
        private val NOT_DIGIT = Regex("[^0-9]")

        @JvmStatic
        @JvmName("muted")
        internal fun muted(): Int = Theme.TEXT_MUTED
    }
}
