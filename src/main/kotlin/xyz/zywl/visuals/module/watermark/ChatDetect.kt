/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.lang.reflect.Method
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.GuiScreen

internal object ChatDetect {
    private val LABY_SCREEN = HashMap<Class<*>, Method?>()
    private var lastScreen: GuiScreen? = null
    private var lastResult = false
    private var lastCheckNanos = 0L

    @JvmStatic
    fun isChat(screen: GuiScreen?): Boolean {
        if (screen == null) return false
        if (screen is GuiChat) return true
        val now = System.nanoTime()
        if (screen === lastScreen && now - lastCheckNanos < 50_000_000L) {
            return lastResult
        }
        var result = false
        var type: Class<*>? = labyScreen(screen)?.javaClass
        while (type != null) {
            if (type.simpleName.contains("ChatInput")) {
                result = true
                break
            }
            type = type.superclass
        }
        lastScreen = screen
        lastResult = result
        lastCheckNanos = now
        return result
    }

    private fun labyScreen(screen: GuiScreen): Any? {
        val type = screen.javaClass
        val method = if (LABY_SCREEN.containsKey(type)) {
            LABY_SCREEN[type]
        } else {
            val candidate = if (type.simpleName == "LabyScreenRenderer") {
                try {
                    type.getMethod("screen").also { it.isAccessible = true }
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
            LABY_SCREEN[type] = candidate
            candidate
        } ?: return null
        return try {
            method.invoke(screen)
        } catch (e: Exception) {
            null
        }
    }
}
