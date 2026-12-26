/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.floor
import net.minecraft.client.renderer.GlStateManager
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Textures

internal object JuliaIcon {
    const val PINK = 0xFFF24A9C.toInt()
    const val VIOLET = 0xFF7440F2.toInt()
    private const val LOOP = 6.0
    private const val KEEP = 6

    private val sheets = ArrayList<Sheet>()
    private val WORKER: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { r -> Thread(r, "Julia icon").apply { isDaemon = true } }
    }

    class Sheet internal constructor(@JvmField val px: Int) {
        @JvmField internal var used = 0L
        @Volatile internal var pixels: IntArray? = null
        @JvmField val margin = JuliaIconArt.EDGE.toFloat() / (px * JuliaIconArt.FINE)
        var texture = 0
            internal set

        fun u(cell: Int, at: Float): Float = (cell % JuliaIconArt.COLUMNS + at) / JuliaIconArt.COLUMNS

        fun v(cell: Int, at: Float): Float = (cell / JuliaIconArt.COLUMNS + at) / JuliaIconArt.ROWS
    }

    fun sheet(px: Int): Sheet? {
        val size = px.coerceIn(8, 160)
        var exact: Sheet? = null
        var near: Sheet? = null
        for (i in sheets.indices) {
            val s = sheets[i]
            if (s.px == size) exact = s
            if (s.texture != 0 && (near == null || abs(s.px - size) < abs(near.px - size))) near = s
        }
        if (exact == null) {
            exact = Sheet(size)
            sheets.add(exact)
            val wanted = exact
            WORKER.execute { fill(wanted) }
        }
        exact.used = GameClock.frame()
        val ready = exact.pixels
        if (exact.texture == 0 && ready != null) {
            val cell = JuliaIconArt.cell(size)
            exact.texture = Textures.uploadImage(ready, cell * JuliaIconArt.COLUMNS, cell * JuliaIconArt.ROWS, false, false)
            exact.pixels = null
            trim(exact)
        }
        return if (exact.texture != 0) exact else near
    }

    private fun trim(newest: Sheet) {
        while (sheets.size > KEEP) {
            val oldest = sheets.filter { it !== newest && it.texture != 0 }.minByOrNull { it.used } ?: return
            GlStateManager.deleteTexture(oldest.texture)
            sheets.remove(oldest)
        }
    }

    fun phase(seconds: Double): Double {
        val turns = seconds / LOOP
        return (turns - floor(turns)) * JuliaIconArt.FRAMES
    }

    fun frame(phase: Double, tinted: Boolean, next: Boolean): Int =
        (phase.toInt() + (if (next) 1 else 0)) % JuliaIconArt.FRAMES + if (tinted) JuliaIconArt.FRAMES else 0

    fun draw(x: Float, y: Float, size: Float) {
        val px = Math.round(size * Ui.px)
        val sheet = sheet(px) ?: return
        val left = Math.round(x * Ui.px) / Ui.px
        val top = Math.round(y * Ui.px) / Ui.px
        val w = px / Ui.px
        val phase = phase(ClientClock.millis() / 1000.0)
        cell(sheet, frame(phase, false, false), left, top, w, -1)
        cell(sheet, frame(phase, false, true), left, top, w, ColorUtil.withAlpha(-1, (phase - floor(phase)).toFloat()))
        cell(sheet, JuliaIconArt.LETTER, left, top, w, -1)
    }

    private fun cell(sheet: Sheet, i: Int, x: Float, y: Float, w: Float, color: Int) {
        val m = w * sheet.margin
        Ui.image(sheet.texture, x - m, y - m, w + m * 2.0f, w + m * 2.0f, sheet.u(i, 0.0f), sheet.v(i, 0.0f), sheet.u(i, 1.0f), sheet.v(i, 1.0f), color)
    }

    private fun fill(sheet: Sheet) {
        try {
            sheet.pixels = JuliaIconArt.paint(sheet.px)
        } catch (e: Exception) {
            Core.LOG.warn("Could not draw the Julia icon", e)
        } catch (e: LinkageError) {
            Core.LOG.warn("Could not draw the Julia icon", e)
        }
    }
}
