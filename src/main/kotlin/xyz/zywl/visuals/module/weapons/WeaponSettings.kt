/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import java.util.IdentityHashMap
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

class WeaponSettings internal constructor(
    module: WeaponsModule,
    @JvmField val def: WeaponDef,
    @JvmField val prefix: String,
    owner: SettingStyle,
) {
    @JvmField var style: ModeSetting<WeaponOptions.StyleChoice>? = null
    @JvmField var finish: FinishSetting? = null
    @JvmField var customBlade: ModeSetting<WeaponOptions.BladeMaterial>? = null
    @JvmField var paint: ColorSetting? = null
    @JvmField var handleMaterial: ModeSetting<WeaponOptions.HandleMaterial>? = null
    @JvmField var handleColor: ColorSetting? = null
    @JvmField var accent: ColorSetting? = null
    @JvmField var glow: SliderSetting? = null
    @JvmField var wear: SliderSetting? = null
    @JvmField var sizeFirst: SliderSetting? = null
    @JvmField var sizeThird: SliderSetting? = null
    @JvmField val placement: ModeSetting<WeaponOptions.Placement>
    @JvmField val offsetX: SliderSetting
    @JvmField val offsetY: SliderSetting
    @JvmField val offsetZ: SliderSetting
    @JvmField val pitch: SliderSetting
    @JvmField val yaw: SliderSetting
    @JvmField val roll: SliderSetting
    @JvmField val size: SliderSetting
    @JvmField val fov: SliderSetting
    @JvmField val leftHanded: BooleanSetting
    @JvmField var weaponMotion: BooleanSetting? = null
    @JvmField val breathing: SliderSetting
    @JvmField val walkBob: SliderSetting
    @JvmField val lookSway: SliderSetting
    @JvmField val strafeTilt: SliderSetting
    @JvmField val jumpLand: SliderSetting
    @JvmField val crouch: SliderSetting
    @JvmField val sprintPose: SliderSetting
    @JvmField val hurt: SliderSetting
    @JvmField val hitReaction: BooleanSetting
    @JvmField val fidgets: BooleanSetting
    @JvmField var vibration: BooleanSetting? = null
    @JvmField var swingPattern: ModeSetting<WeaponOptions.SwingPattern>? = null
    @JvmField var trail: ModeSetting<WeaponOptions.Trail>? = null
    @JvmField var trailColor: ColorSetting? = null
    @JvmField val inspects: InspectWeightsSetting
    @JvmField val inspectOrder: ModeSetting<WeaponOptions.InspectOrder>
    @JvmField val leftWeapon: WeaponChoiceSetting
    @JvmField var sound: BooleanSetting? = null
    @JvmField var soundIdle: BooleanSetting? = null
    @JvmField var soundBite: BooleanSetting? = null
    @JvmField var soundOthers: BooleanSetting? = null
    @JvmField var soundVolume: SliderSetting? = null
    @JvmField var heatShimmer: BooleanSetting? = null
    @JvmField internal val all: MutableList<Setting> = ArrayList()
    private val defaults = IdentityHashMap<Setting, JsonElement?>()
    private var modifiedKnown = false
    private var modified = false
    private var version = 0

    init {
        val editorRow = arrayOfNulls<PageRow>(1)
        val vanilla = def.isVanilla()
        val name = def.name
        if (!vanilla) {
            style = add(
                ModeSetting<WeaponOptions.StyleChoice>(id("style"), "Style", "This weapon's own style: the section's Weapon Style, or always HD or Pixelated.", WeaponOptions.StyleChoice::class.java, WeaponOptions.StyleChoice.SECTION)
                    .group<ModeSetting<WeaponOptions.StyleChoice>>("Look")
                    .keywords<ModeSetting<WeaponOptions.StyleChoice>>("pixel", "pixelated", "hd", "style", "voxel"),
                owner,
            )
            val f = add(
                FinishSetting(id("finish"), "Finish", "The blade's material and look.", def.finishes, def.finish)
                    .group<FinishSetting>("Look")
                    .keywords<FinishSetting>("skin", "material", "finish", "steel", "damascus", "gold", "nebula", "prism", "obsidian", "painted", "blackened"),
                owner,
            )
            finish = f
            val custom = BooleanSupplier { f.get() == WeaponOptions.Finish.CUSTOM }
            customBlade = add(
                ModeSetting<WeaponOptions.BladeMaterial>(id("customBlade"), "Blade Material", "Custom finish: what the blade is.", WeaponOptions.BladeMaterial::class.java, bladeFor(def.finish)).style(ModeSetting.Style.CHIPS)
                    .group<ModeSetting<WeaponOptions.BladeMaterial>>("Look")
                    .visibleWhen<ModeSetting<WeaponOptions.BladeMaterial>>(custom),
                owner,
            )
            paint = add(
                ColorSetting(id("paint"), "Paint Color", "The Painted finish's color (a gradient runs from the guard to the tip).", ColorSetting.Mode.STATIC, -45096, -9806593, 1.0)
                    .group<ColorSetting>("Look")
                    .visibleWhen<ColorSetting>(BooleanSupplier { f.get() == WeaponOptions.Finish.PAINTED || f.get() == WeaponOptions.Finish.CUSTOM && customBlade!!.get() == WeaponOptions.BladeMaterial.PAINTED }),
                owner,
            )
            handleMaterial = add(
                ModeSetting<WeaponOptions.HandleMaterial>(id("handleMaterial"), "Handle", "What the handle is made of.", WeaponOptions.HandleMaterial::class.java, WeaponOptions.HandleMaterial.of(def.handleMaterial)).style(ModeSetting.Style.CHIPS)
                    .group<ModeSetting<WeaponOptions.HandleMaterial>>("Look")
                    .keywords<ModeSetting<WeaponOptions.HandleMaterial>>("grip", "wrap", "leather", "wood", "rubber", "cord"),
                owner,
            )
            handleColor = add(
                ColorSetting(id("handleColor"), "Handle Color", "The handle's color.", ColorSetting.Mode.STATIC, def.handleColor, def.handleColor, 1.0).skipSetAll()
                    .group<ColorSetting>("Look")
                    .keywords<ColorSetting>("grip color"),
                owner,
            )
            accent = add(
                ColorSetting(id("accent"), "Accent / Energy Color", "Glowing parts (energy, runes, crystals) and accents.", if (def.accentStatic) ColorSetting.Mode.STATIC else ColorSetting.Mode.GLOBAL, def.accentColor, def.accentColor, 1.0)
                    .group<ColorSetting>("Look")
                    .keywords<ColorSetting>("glow color", "energy", "accent"),
                owner,
            )
            glow = add(
                SliderSetting(id("glow"), "Glow Strength", "How brightly glowing parts glow.", 0.0, 2.0, 1.0, 0.05).unit("x")
                    .group<SliderSetting>("Look")
                    .keywords<SliderSetting>("bloom", "emissive", "brightness"),
                owner,
            )
            wear = add(
                SliderSetting(id("wear"), "Wear", "Scratches, polished edges and dirt in the grooves.", 0.0, 100.0, 10.0, 5.0).unit("%")
                    .group<SliderSetting>("Look")
                    .keywords<SliderSetting>("scratches", "battle worn", "dirt"),
                owner,
            )
            if (def.shimmer != null) {
                heatShimmer = add(
                    BooleanSetting(id("heatShimmer"), "Heat Shimmer", "HD only: the air above the hot edge wavers (not with a shader pack; Pixelated flickers its edge instead).", true)
                        .group<BooleanSetting>("Look")
                        .keywords<BooleanSetting>("distortion", "haze", "heat", "refraction")
                        .visibleWhen<BooleanSetting>(BooleanSupplier { !module.pixelOf(def, WeaponOptions.StyleChoice.SECTION) }),
                    owner,
                )
            }
            sizeFirst = add(
                SliderSetting(id("sizeFirst"), "Size (First Person)", "The weapon's size in your hand.", 0.6, 1.4, 1.0, 0.05).unit("x")
                    .group<SliderSetting>("Size")
                    .keywords<SliderSetting>("scale"),
                owner,
            )
            sizeThird = add(
                SliderSetting(id("sizeThird"), "Size (Third Person)", "Its size in F5 and in other players' hands.", 0.6, 1.4, 1.0, 0.05).unit("x")
                    .group<SliderSetting>("Size")
                    .keywords<SliderSetting>("scale"),
                owner,
            )
        }
        editorRow[0] = add(
            PageRow(id("editor"), "View Model Editor", "Move, turn and size it on your real screen.", Supplier<Widget> { ViewModelEditorWidget(module, editorRow[0]!!, def) })
                .group<PageRow>("View Model")
                .keywords<PageRow>("view model editor", "viewmodel", "split view"),
            owner,
        )
        placement = add(
            ModeSetting<WeaponOptions.Placement>(id("placement"), "Placement", "Where " + name + " sits in first person.", WeaponOptions.Placement::class.java, WeaponOptions.Placement.DEFAULT)
                .group<ModeSetting<WeaponOptions.Placement>>("View Model")
                .keywords<ModeSetting<WeaponOptions.Placement>>("view model editor", "position", "viewmodel"),
            owner,
        )
        val customPlacement = BooleanSupplier { placement.get() == WeaponOptions.Placement.CUSTOM }
        offsetX = add(slider("offsetX", "X Offset", "Right (+) or left (-).", -0.3, 0.3, 0.0, 0.01, "", "View Model", customPlacement), owner)
        offsetY = add(slider("offsetY", "Y Offset", "Up (+) or down (-).", -0.3, 0.3, 0.0, 0.01, "", "View Model", customPlacement), owner)
        offsetZ = add(slider("offsetZ", "Z Offset", "Closer (+) or further (-).", -0.3, 0.3, 0.0, 0.01, "", "View Model", customPlacement), owner)
        pitch = add(slider("pitch", "Pitch", "Tilts the tip up (+) or down (-).", -45.0, 45.0, 0.0, 1.0, "\u00b0", "View Model", customPlacement), owner)
        yaw = add(slider("yaw", "Yaw", "Turns it left (+) or right (-).", -45.0, 45.0, 0.0, 1.0, "\u00b0", "View Model", customPlacement), owner)
        roll = add(slider("roll", "Roll", "Rolls it about its length.", -45.0, 45.0, 0.0, 1.0, "\u00b0", "View Model", customPlacement), owner)
        size = add(slider("size", "Size", "The whole view model's size.", 0.5, 1.5, 1.0, 0.05, "x", "View Model", customPlacement), owner)
        fov = add(
            SliderSetting(id("fov"), "View Model FOV", "Its own field of view, apart from the game's (sprinting and potions never stretch it).", 50.0, 90.0, 70.0, 1.0).unit("\u00b0")
                .group<SliderSetting>("View Model")
                .keywords<SliderSetting>("field of view", "fov"),
            owner,
        )
        leftHanded = add(
            BooleanSetting(id("leftHanded"), "Left-Handed", "Mirrors everything to the left.", false)
                .group<BooleanSetting>("View Model")
                .keywords<BooleanSetting>("left hand", "mirror"),
            owner,
        )
        val motionOn = if (vanilla) {
            weaponMotion = add(
                BooleanSetting(id("weaponMotion"), "Weapon Motion", "Breathing, bob, sway, the sprint pose and the rest on top of vanilla's hold.", false)
                    .group<BooleanSetting>("Motion")
                    .keywords<BooleanSetting>("sway", "bob", "breathing", "motion"),
                owner,
            )
            BooleanSupplier { weaponMotion!!.get() }
        } else {
            BooleanSupplier { true }
        }
        breathing = add(slider("breathing", "Idle Breathing", "A slow drift and tilt.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        walkBob = add(slider("walkBob", "Walk Bob", "A figure-eight in step with your walking.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        lookSway = add(slider("lookSway", "Look Sway", "Lags behind when you turn, then settles.", 0.0, 2.0, 0.6, 0.05, "x", "Motion", motionOn), owner)
        strafeTilt = add(slider("strafeTilt", "Strafe Tilt", "Rolls toward the way you strafe.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        jumpLand = add(slider("jumpLand", "Jump & Land", "Dips when you jump, bounces when you land.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        crouch = add(slider("crouch", "Crouch", "Lower and closer while sneaking.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        sprintPose = add(slider("sprintPose", "Sprint Pose", "Tilts down and to the side while sprinting.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        hurt = add(slider("hurt", "Hurt Jolt", "A small jolt when you take damage.", 0.0, 2.0, 1.0, 0.05, "x", "Motion", motionOn), owner)
        hitReaction = add(
            BooleanSetting(id("hitReaction"), "Hit Reaction", "A small jolt back when your hit connects.", true)
                .group<BooleanSetting>("Motion")
                .visibleWhen<BooleanSetting>(motionOn),
            owner,
        )
        fidgets = add(
            BooleanSetting(id("fidgets"), "Idle Fidgets", "After a while standing still, a small grip adjustment now and then.", true)
                .group<BooleanSetting>("Motion")
                .visibleWhen<BooleanSetting>(motionOn),
            owner,
        )
        if (def.engine) {
            vibration = add(
                BooleanSetting(id("vibration"), "Engine Vibration", "The saw shivers with its running engine: softly at idle, hard at full throttle.", true)
                    .group<BooleanSetting>("Motion")
                    .keywords<BooleanSetting>("shake", "rumble", "engine", "vibrate")
                    .foundAnywhere<BooleanSetting>(),
                owner,
            )
        }
        if (!vanilla) {
            swingPattern = add(
                ModeSetting<WeaponOptions.SwingPattern>(id("swingPattern"), "Swing Pattern", "Which swing plays when you attack.", WeaponOptions.SwingPattern::class.java, WeaponOptions.SwingPattern.ALTERNATE)
                    .group<ModeSetting<WeaponOptions.SwingPattern>>("Swings")
                    .keywords<ModeSetting<WeaponOptions.SwingPattern>>("attack", "swing", "directional"),
                owner,
            )
            trail = add(
                ModeSetting<WeaponOptions.Trail>(id("trail"), "Swing Trail", "A ribbon from the tip while swinging.", WeaponOptions.Trail::class.java, WeaponOptions.Trail.DEFAULT)
                    .group<ModeSetting<WeaponOptions.Trail>>("Swings")
                    .keywords<ModeSetting<WeaponOptions.Trail>>("streak", "ribbon"),
                owner,
            )
            trailColor = add(
                ColorSetting(id("trailColor"), "Trail Color", "The swing trail's color.", def.accentColor)
                    .group<ColorSetting>("Swings")
                    .visibleWhen<ColorSetting>(BooleanSupplier { trail!!.get() != WeaponOptions.Trail.OFF }),
                owner,
            )
        }
        inspects = add(
            InspectWeightsSetting(id("inspects"), "Inspects", "Which inspects play, and how often.", def.inspects)
                .group<InspectWeightsSetting>("Inspects")
                .keywords<InspectWeightsSetting>("inspect", "animation", "look over", "flip"),
            owner,
        )
        inspects.module = module
        inspects.def = def
        inspectOrder = add(
            ModeSetting<WeaponOptions.InspectOrder>(id("inspectOrder"), "Order", "Which inspect comes next.", WeaponOptions.InspectOrder::class.java, WeaponOptions.InspectOrder.RANDOM)
                .group<ModeSetting<WeaponOptions.InspectOrder>>("Inspects"),
            owner,
        )
        leftWeapon = add(
            WeaponChoiceSetting(id("leftWeapon"), "Left-Hand Weapon", "Dual Wield: a mirrored copy, or any other one-handed weapon.", "same")
                .group<WeaponChoiceSetting>("Dual Wield")
                .keywords<WeaponChoiceSetting>("dual wield", "off hand", "offhand"),
            owner,
        )
        leftWeapon.module = module
        leftWeapon.def = def
        if (def.engine) {
            sound = add(
                BooleanSetting(id("sound"), "Engine Sound", "The engine: the only weapon that makes a sound.", true)
                    .group<BooleanSetting>("Sound")
                    .keywords<BooleanSetting>("audio", "engine", "noise", "sounds", "chainsaw")
                    .foundAnywhere<BooleanSetting>()
                    .preview<BooleanSetting>(Runnable { module.chainsawSound.preview(this) }),
                owner,
            )
            val soundOn = BooleanSupplier { sound!!.get() }
            soundVolume = add(
                slider("soundVolume", "Volume", "How loud it is.", 0.0, 100.0, 60.0, 5.0, "%", "Sound", soundOn)
                    .keywords<SliderSetting>("chainsaw sound", "loudness")
                    .foundAnywhere<SliderSetting>(),
                owner,
            )
            soundIdle = add(
                BooleanSetting(id("soundIdle"), "Engine Idle", "A low putter while you hold it.", true)
                    .group<BooleanSetting>("Sound")
                    .visibleWhen<BooleanSetting>(soundOn)
                    .keywords<BooleanSetting>("chainsaw sound")
                    .foundAnywhere<BooleanSetting>(),
                owner,
            )
            soundBite = add(
                BooleanSetting(id("soundBite"), "Bite", "A short grinding bite when your hit connects.", true)
                    .group<BooleanSetting>("Sound")
                    .visibleWhen<BooleanSetting>(soundOn)
                    .keywords<BooleanSetting>("chainsaw sound", "hit sound")
                    .foundAnywhere<BooleanSetting>(),
                owner,
            )
            soundOthers = add(
                BooleanSetting(id("soundOthers"), "Other Players' Chainsaws", "Hear other players' chainsaws (needs Other Players on): up to 3, the closest first.", false)
                    .group<BooleanSetting>("Sound")
                    .visibleWhen<BooleanSetting>(soundOn)
                    .keywords<BooleanSetting>("chainsaw sound", "multiplayer")
                    .foundAnywhere<BooleanSetting>(),
                owner,
            )
        }
        for (s in all) {
            defaults[s] = s.toJson()
            s.addListener {
                modifiedKnown = false
                version++
            }
        }
    }

    fun version(): Int = version

    private fun id(name: String): String = prefix + "." + name

    private fun slider(
        name: String, label: String, description: String, min: Double, max: Double, def: Double, step: Double,
        unit: String, group: String, visible: BooleanSupplier,
    ): SliderSetting {
        val s = SliderSetting(id(name), label, description, min, max, def, step)
        if (unit.isNotEmpty()) s.unit(unit)
        return s.group<SliderSetting>(group).visibleWhen(visible)
    }

    private fun <S : Setting> add(setting: S, owner: SettingStyle): S {
        setting.ownedBy<S>(owner)
        all.add(setting)
        return setting
    }

    fun isModified(): Boolean {
        if (!modifiedKnown) {
            modified = false
            for (s in all) {
                val d = defaults[s]
                if (d == null || d == s.toJson()) continue
                modified = true
                break
            }
            modifiedKnown = true
        }
        return modified
    }

    fun placementSettings(): List<Setting> {
        val out = ArrayList<Setting>()
        out.add(placement)
        out.add(offsetX)
        out.add(offsetY)
        out.add(offsetZ)
        out.add(pitch)
        out.add(yaw)
        out.add(roll)
        out.add(size)
        out.add(fov)
        out.add(leftHanded)
        return out
    }

    fun copyPlacementFrom(other: WeaponSettings) {
        val mine = placementSettings()
        val theirs = other.placementSettings()
        for (i in mine.indices) mine[i].fromJson(theirs[i].toJson())
    }

    fun resetPlacement() {
        for (s in placementSettings()) s.reset()
    }

    fun effectiveFinish(): WeaponOptions.Finish {
        val setting = finish ?: return WeaponOptions.Finish.STEEL_POLISHED
        val f = setting.get()
        return if (f == WeaponOptions.Finish.CUSTOM) customBlade!!.get().finish else f
    }

    companion object {
        private fun bladeFor(finish: String?): WeaponOptions.BladeMaterial {
            val f = WeaponOptions.Finish.of(finish)
            for (b in WeaponOptions.BladeMaterial.entries) {
                if (b.finish == f) return b
            }
            return WeaponOptions.BladeMaterial.STEEL_POLISHED
        }

        @JvmStatic
        fun prefixOf(def: WeaponDef): String = if (def.isImported()) "imported" else def.id.lowercase(Locale.ROOT)
    }
}
