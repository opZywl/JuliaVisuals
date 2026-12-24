/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui.tab

import java.nio.charset.StandardCharsets
import java.util.Random
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.resources.DefaultPlayerSkin
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.hud.HudLook
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.module.ui.RowWidget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

class TabPreviewWidget(private val element: TabElement) : RowWidget() {
    private val renderer = TabRenderer()
    private val look = HudLook()
    private val pills = Array(TESTS.size) { Pill() }
    private val players = ArrayList<TabRenderer.Entry>()
    private val random = Random(11L)
    private var open = true
    private var crowd = false
    private var scores = false
    private var joined = 0
    private var testsH = 20.0f

    init {
        build()
        element.lastPreview = this
    }

    private fun build() {
        players.clear()
        for (s in SAMPLE) {
            val e = player(s[0], s[1].toInt())
            e.spectator = s.size > 2
            players.add(e)
        }
        val mc = Minecraft.getMinecraft()
        val me = if (mc.thePlayer != null) mc.thePlayer.name else mc.session.username
        val you = player("\u00a7a[GREEN] \u00a7f$me", 31)
        you.me = true
        you.skin = SkinHooks.ownSkin()
        players.add(you)
        if (crowd) {
            for (i in players.size until 80) {
                players.add(player("\u00a77Player" + (if (i < 10) "0" else "") + i, 20 + random.nextInt(400)))
            }
        }
        sort()
    }

    private fun sort() {
        players.sortWith { a, b ->
            if (a.spectator != b.spectator) {
                return@sortWith if (a.spectator) 1 else -1
            }
            a.name.replace(SECTION_CODE, "").compareTo(b.name.replace(SECTION_CODE, ""))
        }
    }

    private fun frame(): TabRenderer.Frame {
        val f = TabRenderer.Frame()
        for (e in players) {
            val c = TabRenderer.Entry(e.key)
            c.name = e.name
            c.ping = e.ping
            c.skin = e.skin
            c.score = e.score
            c.spectator = e.spectator
            c.me = e.me
            f.entries.add(c)
        }
        f.heads = element.heads.get() != TabElement.Heads.OFF
        f.scores = if (scores) 1 else 0
        f.header = listOf("\u00a7b\u00a7lZYWL NETWORK", "\u00a77play.example.net \u00a78\u00b7 \u00a7aLobby 3")
        f.footer = listOf("\u00a77Ranks and more at \u00a7bstore.example.net")
        return f
    }

    override fun height(): Float = BOX_H + 6.0f + testsH + 2.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        val bx = x
        val by = y
        val bw = w
        val bh = BOX_H
        Ui.gradientV(bx, by, bw, bh, 8.0f, -9463592, -11568586)
        val menuPx = Ui.px
        var unitPx = ScaledResolution(Minecraft.getMinecraft()).scaleFactor.toFloat()
        var fit = 1.0f
        if (renderer.lastH > 0.0f && renderer.lastW > 0.0f) {
            fit = min(1.0f, min((bh - 14.0f) * menuPx / ((renderer.lastH + 12.0f) * unitPx), (bw - 10.0f) * menuPx / (renderer.lastW * unitPx)))
        }
        unitPx *= fit
        val u = unitPx / menuPx
        Ui.pushScissor(bx, by, bw, bh)
        GlStateManager.pushMatrix()
        GlStateManager.translate(bx, by + 4.0f, 0.0f)
        GlStateManager.scale(u, u, 1.0f)
        Ui.px = unitPx
        try {
            val l = element.updateLook(look, unitPx, dt)
            l.glass = false
            val speed = element.speed()
            renderer.update(if (open) frame() else null, dt, speed)
            renderer.draw(element.style(l), l, bw / u, Ui.alpha(), dt, speed)
        } finally {
            Ui.px = menuPx
            GlStateManager.popMatrix()
            Ui.popScissor()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771)
            GlStateManager.disableAlpha()
            GlStateManager.enableTexture2D()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        }
        if (fit < 0.99f) {
            val label = (fit * 100.0f).roundToInt().toString() + "% of its size"
            val lw = Ui.width(label, 7.6f) + 12.0f
            Ui.roundRect(bx + 5.0f, by + bh - 18.0f, lw, 13.0f, 6.5f, -1946157056)
            Ui.textMiddle(label, bx + 11.0f, by + bh - 11.5f, 7.6f, -251658241, false)
        }
        var tx = x
        var ty = y + BOX_H + 6.0f
        for (i in TESTS.indices) {
            val tw = Ui.width(TESTS[i], 8.8f) + 20.0f
            if (tx > x && tx + tw > x + w) {
                tx = x
                ty += 25.0f
            }
            pills[i].layout(tx, ty, TESTS[i])
            val on = i == 0 && open || i == 4 && scores || i == 5 && crowd
            pills[i].draw(TESTS[i], mx, my, dt, accent, on, true)
            tx += tw + 5.0f
        }
        testsH = ty - (y + BOX_H + 6.0f) + 20.0f
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) {
            return false
        }
        for (i in TESTS.indices) {
            if (!pills[i].contains(mx, my)) continue
            test(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        return true
    }

    fun test(i: Int) {
        when (i) {
            0 -> open = !open
            1 -> {
                val names = arrayOf("FreshFern", "QuartzQuill", "EmberElk", "TidalTern")
                val suffix = if (joined >= names.size) joined.toString() else ""
                val e = player("\u00a7d[PINK] \u00a7f" + names[joined % names.size] + suffix, 40 + random.nextInt(100))
                players.add(e)
                joined++
                sort()
            }
            2 -> {
                for (k in players.indices.reversed()) {
                    if (players[k].me || players[k].spectator) continue
                    players.removeAt(k)
                    break
                }
            }
            3 -> {
                for (e in players) {
                    e.ping = max(1, e.ping + random.nextInt(161) - 80)
                }
            }
            4 -> {
                if (scores) {
                    for (e in players) {
                        e.score += random.nextInt(4)
                    }
                }
                scores = true
            }
            5 -> {
                crowd = !crowd
                build()
            }
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in TESTS.indices) {
            if (!pills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "Opens or closes the list (as holding and letting go of Tab)"
                1 -> "A player joins: the row slides in, the others make room"
                2 -> "A player leaves: the row slides out"
                3 -> "Everyone's ping changes"
                4 -> "Shows the scores column, then changes the scores"
                else -> "80 players (the most vanilla shows), in four columns"
            }
        }
        return null
    }

    companion object {
        private const val BOX_H = 190.0f
        private val TESTS = arrayOf("Open / Close", "Join", "Leave", "Pings", "Scores", "Crowd")
        private val SAMPLE = arrayOf(
            arrayOf("\u00a7c[RED] \u00a7fPixelFox", "23"),
            arrayOf("\u00a7c[RED] \u00a7fNetherNova", "61"),
            arrayOf("\u00a7c[RED] \u00a7fMossyMoth", "140"),
            arrayOf("\u00a79[BLUE] \u00a7fAuroraSky", "95"),
            arrayOf("\u00a79[BLUE] \u00a7fCopperCreeper", "210"),
            arrayOf("\u00a79[BLUE] \u00a7fStoneSkipper", "480"),
            arrayOf("\u00a7a[GREEN] \u00a7fBlockBuilder", "75"),
            arrayOf("\u00a7e[YELLOW] \u00a7fLanternLynx", "160"),
            arrayOf("\u00a77DustyDrifter", "300", "spectator"),
        )
        private val SECTION_CODE = Regex("\u00a7.")

        private fun player(name: String, ping: Int): TabRenderer.Entry {
            val plain = name.replace(SECTION_CODE, "")
                .replace("[RED] ", "")
                .replace("[BLUE] ", "")
                .replace("[GREEN] ", "")
                .replace("[YELLOW] ", "")
            val id = UUID.nameUUIDFromBytes(plain.toByteArray(StandardCharsets.UTF_8))
            val e = TabRenderer.Entry(id.toString())
            e.name = name
            e.ping = ping
            e.skin = DefaultPlayerSkin.getDefaultSkin(id)
            e.score = 3 + abs(plain.hashCode()) % 20
            return e
        }
    }
}
