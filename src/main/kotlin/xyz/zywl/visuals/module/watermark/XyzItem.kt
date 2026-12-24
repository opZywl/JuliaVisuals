/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import net.minecraft.util.MathHelper
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting
import java.util.Locale

internal class XyzItem(wm: WaterMarkModule) : IslandItem(wm, "xyz", "XYZ", "Your coordinates.", Icon.COMPASS) {
    private val x = RollingText()
    private val y = RollingText()
    private val z = RollingText()
    private var lx = Double.NaN
    private var ly = Double.NaN
    private var lz = Double.NaN
    private var face = -1
    private var letterW = 0.0f
    private var spaceW = 0.0f
    private var faceW = 0.0f
    @JvmField var lastLetterColor = 0
    private var measuredPx = 0

    init {
        icons(null, Icon.COMPASS, Icon.PIN)
    }

    @JvmField val letters = option(BooleanSetting("xyz.letters", "Axis Letters", "Writes x, y and z before the numbers.", true))
    @JvmField val decimals = option(SliderSetting("xyz.decimals", "Decimals", "Digits after the point.", 0.0, 1.0, 0.0, 1.0))
    @JvmField val facing = option(BooleanSetting("xyz.facing", "Show Facing", "The direction you look at: N, E, S or W.", false))

    override fun tick() {
        val player = Minecraft.getMinecraft().thePlayer ?: return
        val dec = decimals.getInt()
        lx = set(x, player.posX, lx, dec)
        ly = set(y, player.posY, ly, dec)
        lz = set(z, player.posZ, lz, dec)
        face = MathHelper.floor_double(player.rotationYaw.toDouble() * 4.0 / 360.0 + 0.5) and 3
    }

    private fun set(text: RollingText, raw: Double, last: Double, dec: Int): Double {
        val shown = if (dec == 0) Math.floor(raw) else Math.floor(raw * 10.0) / 10.0
        if (shown != last || text.get().isEmpty()) {
            val display = if (dec == 0) shown.toInt().toString() else String.format(Locale.ROOT, "%.1f", shown)
            text.set(display, shown, wm.rolling())
        }
        return shown
    }

    override fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
        x.update(dt)
        y.update(dt)
        z.update(dt)
    }

    override fun panelValue(): String = if (x.get().isEmpty()) "In a world" else "${x.get()} ${y.get()} ${z.get()}"

    override fun panelDescription(): String = "Coordinates"

    private fun metrics(d: IslandDraw, s: IslandStyle) {
        val px = d.pixels(s.font)
        if (px != measuredPx) {
            measuredPx = px
            letterW = Math.max(d.charWidth(false, s.font, 'x'), Math.max(d.charWidth(false, s.font, 'y'), d.charWidth(false, s.font, 'z')))
            spaceW = d.charWidth(false, s.font, ' ') * 1.6f
            faceW = d.charWidth(true, s.font, 'W')
        }
    }

    private fun letterSpace(): Float = if (letters.get()) letterW + spaceW * 0.7f else 0.0f

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        metrics(d, s)
        var w = iconSpace(s) + 3.0f * letterSpace() + x.width(d, false, s.font) + y.width(d, false, s.font) +
            z.width(d, false, s.font) + 2.0f * spaceW
        if (facing.get()) w += spaceW + faceW
        return w
    }

    override fun draw(d: IslandDraw, s: IslandStyle, px: Float, cy: Float) {
        metrics(d, s)
        var cursor = drawIcon(d, s, px, cy)
        val top = d.middleTop(false, s.font, cy)
        cursor = axis(d, s, 'x', x, cursor, top, cy)
        cursor += spaceW
        cursor = axis(d, s, 'y', y, cursor, top, cy)
        cursor += spaceW
        cursor = axis(d, s, 'z', z, cursor, top, cy)
        if (facing.get() && face >= 0) {
            cursor += spaceW
            d.text(true, s.font, FACING[face], cursor, d.middleTop(true, s.font, cy), s.accentAt(cursor + faceW / 2.0f))
        }
    }

    private fun axis(d: IslandDraw, s: IslandStyle, letter: Char, value: RollingText, px: Float, top: Float, cy: Float): Float {
        var cursor = px
        if (letters.get()) {
            lastLetterColor = s.accentAt(cursor + letterW / 2.0f)
            d.glyph(false, s.font, letter, cursor, top, lastLetterColor)
            cursor += letterSpace()
        }
        value.draw(d, false, s.font, cursor, cy, s.text)
        return cursor + value.width(d, false, s.font)
    }

    override fun hit(mx: Float, my: Float, px: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(this, px - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0, "Your coordinates", false)
        return true
    }

    companion object {
        private val FACING = arrayOf("S", "W", "N", "E")
    }
}
