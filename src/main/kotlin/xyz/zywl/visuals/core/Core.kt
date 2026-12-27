/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import net.minecraft.client.settings.GameSettings
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ChatComponentText
import org.apache.logging.log4j.LogManager
import xyz.zywl.visuals.fx.kit.Comic
import xyz.zywl.visuals.fx.kit.KitTextures
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.MenuPrefs
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.ZywlScreen
import xyz.zywl.visuals.hook.Bridge
import xyz.zywl.visuals.hook.Install
import xyz.zywl.visuals.module.ambience.AmbienceModule
import xyz.zywl.visuals.module.cosmetics.CosmeticHooks
import xyz.zywl.visuals.module.cosmetics.CosmeticsModule
import xyz.zywl.visuals.module.glow.GlowModule
import xyz.zywl.visuals.module.hit.HitEffectModule
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.misc.MiscModule
import xyz.zywl.visuals.module.motionblur.MotionBlurModule
import xyz.zywl.visuals.module.outline.BlockOutlineModule
import xyz.zywl.visuals.module.outline.OutlineHooks
import xyz.zywl.visuals.module.particles.ParticlesModule
import xyz.zywl.visuals.module.sky.SkyModule
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.module.ui.UiModule
import xyz.zywl.visuals.module.watermark.WaterMarkModule
import xyz.zywl.visuals.module.weapons.WeaponsModule
import xyz.zywl.visuals.render.material.Matcaps
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SettingDefaults
import xyz.zywl.visuals.setting.StringMapSetting
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.SoundSettings
import java.io.File
import java.util.Arrays

class Core {
    val modules = ModuleManager()
    val hitConfirmer = HitConfirmer()
    var config: ConfigManager? = null
        private set
    val theme = ModeSetting("theme", "Theme", "Look of this menu.", Theme.Style::class.java, Theme.Style.DARK)
    val globalColor = ColorSetting.global("globalColor", "Global Color", "The color every effect set to Global uses.", ColorSetting.Mode.GRADIENT, -45096, -9806593, 1.0)
    val reduceFlashing = BooleanSetting("reduceFlashing", "Reduce Flashing", "No effect flashes the screen (Kill Effects' screen pulse stays off).", false).personal<BooleanSetting>()
    val sounds = SoundSettings()
    private val activePreset = TextSetting("activePreset", "Active preset", "", "", 32)
    private val menuMemory = StringMapSetting("menu")
    private val keyCodes = StringMapSetting("keys")
    var presets: PresetManager? = null
        private set
    var waterMark: WaterMarkModule? = null
        private set
    var ambience: AmbienceModule? = null
        private set
    var sky: SkyModule? = null
        private set
    var killEffects: KillEffectsModule? = null
        private set
    var ui: UiModule? = null
        private set
    var dataDir: File? = null
        private set
    private var openMenuPending = false
    private var openMoveHudPending = false
    var isRunning = false
        private set
    private var menuHintShown = false

    val isReduceFlashing: Boolean
        get() = reduceFlashing.get()

    private fun preInit(configDir: File?) {
        dataDir = configDir
        config = ConfigManager(File(dataDir, VisualsStorage.SETTINGS_FILE), modules)
    }

    private fun init() {
        ColorSetting.global = globalColor
        registerModules()
        val config = config!!
        config.addGeneral(theme)
        config.addGeneral(globalColor)
        config.addGeneral(reduceFlashing)
        for (s in sounds.all()) {
            if (s.isSaved) {
                config.addGeneral(s)
            }
        }
        ModSounds.init(sounds)
        config.addGeneralNotInPresets(activePreset)
        config.addGeneralNotInPresets(menuMemory)
        config.addGeneralNotInPresets(keyCodes)
        MenuMemory.attach(menuMemory)
        for (s in MenuPrefs.all()) {
            config.addGeneralNotInPresets(s)
        }
        val presetManager = PresetManager(File(dataDir, "presets"), config, modules, activePreset)
        presets = presetManager
        for (m in modules.modules) {
            SettingDefaults.capture(m.settings)
        }
        SettingDefaults.capture(Arrays.asList(theme, globalColor, reduceFlashing))
        SettingDefaults.capture(sounds.all().asList())
        SettingDefaults.capture(MenuPrefs.all())
        config.onFirstStart(Runnable {
            for (m in modules.modules) {
                if (m !== waterMark) {
                    m.isEnabled = false
                }
            }
            LOG.info("First start: every section is off but the WaterMark")
        })
        config.load()
        renameOldWatermarkText()
        config.attachListeners()
        waterMark!!.connect(config, presetManager)
        Keybinds.register(modules, keyCodes)
        Bridge.attach(EventHandler())
        Runtime.getRuntime().addShutdownHook(Thread(Runnable {
            config.saveIfDirty()
            waterMark!!.shutdown()
        }, "Julia config save"))
        Matcaps.prefetch()
        Comic.warmUp()
        KitTextures.warmUp()
    }

    internal fun renameOldWatermarkText() {
        for (s in waterMark!!.settings) {
            if (s is TextSetting && "text.value" == s.id
                && ("zywl visuals".equals(s.get(), ignoreCase = true) || "visuals".equals(s.get(), ignoreCase = true))
            ) {
                s.set(NAME)
            }
        }
    }

    fun resume() {
        isRunning = true
        Install.install()
    }

    fun pause() {
        isRunning = false
        Install.uninstall()
        try {
            config!!.saveIfDirty()
        } catch (e: RuntimeException) {
            LOG.error("Could not save the settings", e)
        }
    }

    private fun registerModules() {
        modules.register(TargetAuraModule())
        modules.register(HitEffectModule())
        modules.register(KillEffectsModule().also { killEffects = it })
        modules.register(LandingImpactModule())
        modules.register(TrailsModule())
        modules.register(WeaponsModule())
        modules.register(GlowModule())
        modules.register(ParticlesModule())
        modules.register(AmbienceModule().also { ambience = it })
        modules.register(SkyModule().also { sky = it })
        modules.register(MotionBlurModule())
        modules.register(BlockOutlineModule().also { OutlineHooks.attach(it) })
        modules.register(WaterMarkModule().also { waterMark = it })
        modules.register(UiModule().also { ui = it })
        modules.register(CosmeticsModule().also { CosmeticHooks.attach(it) })
        modules.register(MiscModule())
    }

    fun toggleSoundMute() {
        sounds.mute.set(!sounds.mute.get())
        waterMark?.soundMuteChanged(sounds.mute.get())
    }

    internal fun onLocalAttack(attacker: EntityPlayer?, target: Entity?) {
        hitConfirmer.attack(target)
        Combat.attacked()
        modules.attack(attacker, target)
    }

    fun setAllEffectsToGlobal(): Int {
        var changed = 0
        for (m in modules.modules) {
            for (s in m.settings) {
                if (s is ColorSetting && s.followsSetAll() && s.mode != ColorSetting.Mode.GLOBAL) {
                    s.mode = ColorSetting.Mode.GLOBAL
                    changed++
                }
            }
        }
        return changed
    }

    fun openMenu() {
        Minecraft.getMinecraft().displayGuiScreen(ZywlScreen(null))
    }

    fun openMenuNextTick() {
        openMenuPending = true
    }

    internal fun openMoveHudNextTick() {
        openMoveHudPending = true
    }

    private fun showMenuHint() {
        if (menuHintShown || Minecraft.getMinecraft().thePlayer == null || MenuMemory.guideDone()) {
            return
        }
        menuHintShown = true
        chat("Press ${GameSettings.getKeyDisplayString(Keybinds.openMenu!!.keyCode)} or type /zywl to open the menu.")
    }

    internal fun tick() {
        showMenuHint()
        if (openMenuPending) {
            openMenuPending = false
            openMenu()
        }
        if (openMoveHudPending) {
            openMoveHudPending = false
            ui!!.openMoveHud()
        }
    }

    companion object {
        const val MODID = "julia"
        const val NAME = "Julia"
        const val VERSION = BuildInfo.VERSION

        @JvmField
        val LOG = LogManager.getLogger("Julia")

        @JvmField
        var instance: Core? = null

        @JvmStatic
        fun start(configDir: File?): Core {
            val mod = Core()
            instance = mod
            try {
                mod.preInit(configDir)
                mod.init()
            } catch (failure: Throwable) {
                instance = null
                throw failure
            }
            return mod
        }

        @JvmStatic
        fun chat(message: String?) {
            val mc = Minecraft.getMinecraft()
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(ChatComponentText("§d[Julia] §7$message"))
            }
        }
    }
}
