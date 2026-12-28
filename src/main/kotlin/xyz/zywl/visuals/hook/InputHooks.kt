/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.nio.ByteBuffer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Mouse
import xyz.zywl.visuals.core.Core

object InputHooks {
    private val READ_BUFFER: Field? = Hooks.field(Mouse::class.java, "readBuffer")
    private const val EVENT_SIZE = 22
    private const val WHEEL_AT = 10
    private var lastScreen: GuiScreen? = null
    private var screenKnown = false
    private var inKey = false
    private var failed = false

    // False when the host hides Mouse.readBuffer (OneClient's Pylon); the Forge MouseEvent path takes over there.
    internal fun rawMouseAvailable(): Boolean = READ_BUFFER != null

    // A movement-only event (no button, no wheel) is never ours.
    internal fun mouseEvent(button: Int, state: Boolean, wheel: Int): Boolean {
        if (!Bridge.active() || button < 0 && wheel == 0) {
            return false
        }
        return Bridge.events()?.onMouse(button, state, wheel) == true
    }

    internal fun mouse() {
        val field = READ_BUFFER
        if (!Bridge.active() || field == null) {
            return
        }
        try {
            val b = field.get(null) as ByteBuffer? ?: return
            val from = b.position()
            val to = b.limit()
            if ((to - from) % EVENT_SIZE != 0) {
                return
            }
            for (at in from until to step EVENT_SIZE) {
                val button = b.get(at)
                val state = b.get(at + 1).toInt() != 0
                val wheel = b.getInt(at + WHEEL_AT)
                if (!mouseEvent(button.toInt(), state, wheel)) {
                    continue
                }
                b.put(at, (-1).toByte())
                b.put(at + 1, 0.toByte())
                b.putInt(at + WHEEL_AT, 0)
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    internal fun keyInput() {
        if (inKey || !Bridge.active()) {
            return
        }
        inKey = true
        try {
            Bridge.events()?.onKeyInput()
        } catch (t: Throwable) {
            fail(t)
        } finally {
            inKey = false
        }
    }

    internal fun screenReplaced(from: GuiScreen?, to: GuiScreen?) {
        if (lastScreen === from) {
            lastScreen = to
        }
    }

    internal fun checkScreen() {
        val mc = Minecraft.getMinecraft()
        val s = mc.currentScreen
        if (!screenKnown) {
            screenKnown = true
            lastScreen = s
            return
        }
        if (s === lastScreen) {
            return
        }
        lastScreen = s
        if (!Bridge.active()) {
            return
        }
        try {
            if (Bridge.events()?.onGuiOpen(s) == true && s != null) {
                mc.displayGuiScreen(null)
                lastScreen = mc.currentScreen
            }
        } catch (t: Throwable) {
            fail(t)
        }
    }

    internal fun reset() {
        screenKnown = false
        lastScreen = null
    }

    private fun fail(t: Throwable) {
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: an input hook threw; it is logged once", t)
        }
    }
}
