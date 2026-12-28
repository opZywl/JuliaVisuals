/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.client.settings.KeyBinding
import xyz.zywl.visuals.compat.ClientRegistry
import xyz.zywl.visuals.hook.Host
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.misc.MiscModule
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.setting.StringMapSetting
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files

object Keybinds {
    const val CATEGORY = "key.categories.julia"

    @JvmField var openMenu: KeyBinding? = null
    @JvmField var muteSounds: KeyBinding? = null
    @JvmField var inspectWeapon: KeyBinding? = null
    @JvmField var nextCrosshairProfile: KeyBinding? = null
    @JvmField var weaponWheel: KeyBinding? = null
    @JvmField var toggleSaturation: KeyBinding? = null
    @JvmField var skinWheel: KeyBinding? = null
    @JvmField var nextSkin: KeyBinding? = null
    @JvmField var previousSkin: KeyBinding? = null
    @JvmField var toggleWeaponStyle: KeyBinding? = null
    @JvmField var toggleFullbright: KeyBinding? = null

    private val OWN = ArrayList<KeyBinding>()
    private val TOGGLES = LinkedHashMap<Module, KeyBinding>()
    private var savedCodes: StringMapSetting? = null

    private fun bind(description: String, code: Int): KeyBinding {
        val key = KeyBinding(description, code, CATEGORY)
        ClientRegistry.registerKeyBinding(key)
        return key
    }

    @JvmStatic
    internal fun register(modules: ModuleManager?, codes: StringMapSetting?) {
        savedCodes = codes
        openMenu = bind("key.julia.menu", defaultMenuKey())
        muteSounds = bind("key.julia.mute", 0)
        inspectWeapon = bind("key.julia.inspect", 33)
        nextCrosshairProfile = bind("key.julia.crosshairProfile", 0)
        weaponWheel = bind("key.julia.wheel", 48)
        toggleSaturation = bind("key.julia.saturation", 0)
        skinWheel = bind("key.julia.skinWheel", 0)
        nextSkin = bind("key.julia.nextSkin", 0)
        previousSkin = bind("key.julia.previousSkin", 0)
        toggleWeaponStyle = bind("key.julia.weaponStyle", 0)
        toggleFullbright = bind("key.julia.fullbright", 0)
        var saved: Map<String, Int>? = null
        for (m in modules!!.modules) {
            val toggle = bind("Toggle ${m.name}", 0)
            TOGGLES[m] = toggle
            if (m.legacyNames.isEmpty()) continue
            if (saved == null) {
                saved = savedKeys()
            }
            carryOver(m, toggle, saved)
        }
        restoreCodes()
        KeyBinding.resetKeyBindingArrayAndHash()
    }

    private fun restoreCodes() {
        OWN.clear()
        for (key in Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (CATEGORY != key.keyCategory) continue
            OWN.add(key)
            val code = savedCodes!!.get(key.keyDescription) ?: continue
            try {
                key.keyCode = Integer.parseInt(code)
            } catch (e: NumberFormatException) {
                savedCodes!!.remove(key.keyDescription)
            }
        }
    }

    private fun rememberCodes() {
        for (i in OWN.indices) {
            val key = OWN[i]
            val code = key.keyCode
            val name = key.keyDescription
            if (code == key.keyCodeDefault) {
                savedCodes!!.remove(name)
            } else {
                savedCodes!!.put(name, code.toString())
            }
        }
    }

    private fun defaultMenuKey(): Int = menuKeyFor(fdpPresent(), oneConfigPresent(), Host.forge())

    private fun fdpPresent(): Boolean {
        val loader = Keybinds::class.java.classLoader
        return arrayOf("net.ccbluex.liquidbounce.FDPClient", "net.zywl.fdp.FDPClient").any {
            loader.getResource(it.replace('.', '/') + ".class") != null
        }
    }

    // OneClient ships OneConfig, whose menu already opens on Right Shift.
    private fun oneConfigPresent(): Boolean =
        Keybinds::class.java.classLoader.getResource("org/polyfrost/oneconfig/internal/OneConfig.class") != null

    private fun carryOver(m: Module?, toggle: KeyBinding, saved: Map<String, Int>?) {
        if (saved!!.containsKey("key_${toggle.keyDescription}")) return
        for (old in m!!.legacyNames) {
            val code = saved["key_Toggle $old"]
            if (code == null || code == 0) continue
            toggle.keyCode = code
            Core.LOG.info("Key binding 'Toggle {}' carried over to 'Toggle {}'", old, m.name)
            return
        }
    }

    @JvmStatic
    internal fun carryOverForTest(m: Module?, saved: Map<String, Int>?): Int {
        val toggle = TOGGLES[m]
        val before = toggle!!.keyCode
        try {
            toggle.keyCode = 0
            carryOver(m, toggle, saved)
            return toggle.keyCode
        } finally {
            toggle.keyCode = before
        }
    }

    @JvmStatic
    fun toggleOf(m: Module?): KeyBinding? = TOGGLES[m]

    @JvmStatic
    internal fun toggleNameForTest(m: Module?): String? = TOGGLES[m]!!.keyDescription

    private fun savedKeys(): Map<String, Int> {
        val out = HashMap<String, Int>()
        val file = File(Minecraft.getMinecraft().mcDataDir, "options.txt")
        if (!file.isFile) return out
        try {
            for (line in Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1)) {
                val colon = line.lastIndexOf(':')
                if (!line.startsWith("key_") || colon <= 4) continue
                try {
                    out[line.substring(0, colon)] = Integer.parseInt(line.substring(colon + 1).trim { it <= ' ' })
                } catch (e: NumberFormatException) {
                }
            }
        } catch (e: IOException) {
            Core.LOG.debug("Could not read options.txt for the renamed key bindings", e)
        } catch (e: RuntimeException) {
            Core.LOG.debug("Could not read options.txt for the renamed key bindings", e)
        }
        return out
    }

    private fun cycleSkin(dir: Int) {
        val misc = Core.instance!!.modules.get("misc")
        if (misc is MiscModule && misc.isEnabled) {
            misc.skins.cycle(dir)
        }
    }

    @JvmStatic
    internal fun handle(mc: Minecraft?) {
        if (openMenu == null) return
        rememberCodes()
        while (openMenu!!.isPressed) {
            if (mc!!.currentScreen != null) continue
            Core.instance!!.openMenu()
        }
        while (muteSounds!!.isPressed) {
            Core.instance!!.toggleSoundMute()
        }
        while (nextCrosshairProfile!!.isPressed) {
            val ui = Core.instance!!.modules.get("ui")
            if (ui !is UiModule || !ui.isEnabled) continue
            ui.nextCrosshairProfile()
        }
        while (toggleSaturation!!.isPressed) {
            val misc = Core.instance!!.modules.get("misc")
            if (misc !is MiscModule) continue
            val on = misc.toggleSaturation()
            if (mc!!.ingameGUI != null) {
                mc.ingameGUI.setRecordPlaying("\u00a7dVisuals \u00a78\u00bb \u00a7fSaturation ${if (on) "\u00a7aON" else "\u00a7cOFF"}", false)
            }
            val wm = Core.instance!!.waterMark ?: continue
            wm.partSwitched("saturation", "Saturation", on)
        }
        while (nextSkin!!.isPressed) {
            cycleSkin(1)
        }
        while (previousSkin!!.isPressed) {
            cycleSkin(-1)
        }
        while (toggleWeaponStyle!!.isPressed) {
            val weapons = Core.instance!!.modules.get("weapons")
            if (weapons !is WeaponsModule) continue
            weapons.toggleStyle()
        }
        while (toggleFullbright!!.isPressed) {
            val misc = Core.instance!!.modules.get("misc")
            if (misc !is MiscModule) continue
            misc.fullbrightKey()
        }
        for (e in TOGGLES.entries) {
            while (e.value.isPressed) {
                val m = e.key
                m.isEnabled = !m.isEnabled
                if (mc!!.ingameGUI == null) continue
                mc.ingameGUI.setRecordPlaying("\u00a7dVisuals \u00a78\u00bb \u00a7f${m.name} ${if (m.isEnabled) "\u00a7aON" else "\u00a7cOFF"}", false)
            }
        }
    }
}

// Right Shift on Forge; Right Control where the host already uses Right Shift (Lunar/FDPClient, OneClient's OneConfig).
internal fun menuKeyFor(fdp: Boolean, oneConfig: Boolean, forge: Boolean): Int =
    if (fdp || oneConfig || !forge) 157 else 54
