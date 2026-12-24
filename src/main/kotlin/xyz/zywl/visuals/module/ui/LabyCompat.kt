/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ui

import java.lang.reflect.Method
import net.minecraft.client.Minecraft

object LabyCompat {
    private var looked = false
    private var present = false
    private var labyApi: Method? = null
    private val ADVANCED_CHAT = Check()
    private val TAB_LIST = Check()
    private val SCOREBOARD = Check()
    private var testChat: Boolean? = null
    private var testTab: Boolean? = null
    private var testScoreboard: Boolean? = null
    private var cameraLooked = false
    private var cameraYaw: Method? = null
    private var cameraPitch: Method? = null
    private val CAMERA = FloatArray(2)

    @JvmStatic
    fun present(): Boolean {
        look()
        return present
    }

    @JvmStatic
    fun advancedChat(): Boolean =
        testChat ?: ask(ADVANCED_CHAT, "config", "ingame", "advancedChat", "enabled", "get")

    @JvmStatic
    fun customTabList(): Boolean =
        testTab ?: ask(TAB_LIST, "config", "multiplayer", "customPlayerList", "get")

    @JvmStatic
    fun scoreboardWidget(): Boolean {
        testScoreboard?.let { return it }
        look()
        if (!present) return false
        val c = SCOREBOARD
        val now = System.nanoTime()
        if (c.at != 0L && now - c.at < 1000000000L) return c.value
        c.at = now
        try {
            val registry = call(labyApi!!.invoke(null), "hudWidgetRegistry")!!
            val byId = registry.javaClass.getMethod("getById", String::class.java)
            byId.isAccessible = true
            val widget = byId.invoke(registry, "scoreboard")
            c.value = widget != null && true.equals(call(widget, "isEnabled"))
        } catch (_: Throwable) {
            c.value = false
        }
        return c.value
    }

    @JvmStatic
    fun cameraAngles(): FloatArray? {
        if (!cameraLooked) {
            cameraLooked = true
            look()
            if (present) {
                try {
                    val accessor = Class.forName(
                        "net.labymod.v1_8_9.client.renderer.EntityRendererAccessor", false, LabyCompat::class.java.classLoader,
                    )
                    cameraYaw = accessor.getMethod("getCameraYaw")
                    cameraPitch = accessor.getMethod("getCameraPitch")
                } catch (_: Throwable) {
                    cameraPitch = null
                    cameraYaw = null
                }
            }
        }
        val yaw = cameraYaw ?: return null
        val renderer = Minecraft.getMinecraft().entityRenderer
        if (!yaw.declaringClass.isInstance(renderer)) return null
        return try {
            CAMERA[0] = (yaw.invoke(renderer) as Number).toFloat()
            CAMERA[1] = (cameraPitch!!.invoke(renderer) as Number).toFloat()
            CAMERA
        } catch (_: Throwable) {
            cameraPitch = null
            cameraYaw = null
            null
        }
    }

    @JvmStatic
    fun overrideForTest(chat: Boolean?, tab: Boolean?, scoreboard: Boolean?) {
        testChat = chat
        testTab = tab
        testScoreboard = scoreboard
    }

    private fun ask(c: Check, vararg steps: String): Boolean {
        look()
        if (!present) return false
        val now = System.nanoTime()
        if (c.at != 0L && now - c.at < 1000000000L) return c.value
        c.at = now
        try {
            var o: Any? = labyApi!!.invoke(null)
            for (step in steps) o = call(o, step)
            c.value = true.equals(o)
        } catch (_: Throwable) {
            c.value = false
        }
        return c.value
    }

    private fun look() {
        if (looked) return
        looked = true
        try {
            val laby = Class.forName("net.labymod.api.Laby", false, LabyCompat::class.java.classLoader)
            labyApi = laby.getMethod("labyAPI")
            present = true
        } catch (_: Throwable) {
            present = false
        }
    }

    private fun call(target: Any?, name: String): Any? {
        val m = target!!.javaClass.getMethod(name)
        m.isAccessible = true
        return m.invoke(target)
    }

    private class Check {
        var at = 0L
        var value = false
    }
}
