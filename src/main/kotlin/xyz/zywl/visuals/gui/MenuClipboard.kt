/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import com.google.gson.JsonParser
import net.minecraft.client.gui.GuiScreen
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

object MenuClipboard {
    private var source: Setting? = null
    private var value: String? = null

    @JvmStatic
    fun copy(s: Setting) {
        source = s
        value = s.toJson().toString()
        when (s) {
            is ColorSetting -> GuiScreen.setClipboardString(ColorUtil.toHex(s.colorA))
            is SliderSetting -> GuiScreen.setClipboardString(s.format())
        }
    }

    @JvmStatic
    fun canPaste(s: Setting?): Boolean {
        val copied = source ?: return false
        if (value == null || s == null || copied.javaClass != s.javaClass) return false
        return s !is ModeSetting<*> || (copied as ModeSetting<*>).type == s.type
    }

    @JvmStatic
    fun paste(s: Setting?): Boolean {
        if (!canPaste(s)) return false
        s!!.fromJson(JsonParser().parse(value))
        return true
    }

    @JvmStatic
    fun describe(): String? = source?.label
}
