/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.WeakHashMap
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import java.util.regex.Pattern
import kotlin.math.max
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.EnumAction
import net.minecraft.item.ItemFishingRod
import net.minecraft.item.ItemStack
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.compat.RenderGameOverlayEvent
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.hit.HitContext
import xyz.zywl.visuals.module.hit.HitMeasurer
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.KeyBindSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting

class WeaponsModule : Module(
    "weapons",
    "Weapons",
    "High-quality 3D weapons in place of swords (or any item), with inspects and dual wield.",
    true,
) {
    private val weaponSettings = LinkedHashMap<String, WeaponSettings>()
    private val importedSettings: WeaponSettings
    internal var category: WeaponDef.Category? = null
    internal val stage = WeaponViews.Stage()
    private var views: WeaponViews? = null
    private var wheelIcons: WheelIcons? = null
    internal val clips = ClipLibrary(File(Core.instance!!.dataDir, "weapons/animations"))
    internal val inspects = Inspects(this)
    internal val chainsawSound = ChainsawSound(this)
    private val measurer = HitMeasurer()
    private var lastHit: HitContext? = null
    private var lastHitTick = -1
    private var renderer: WeaponRenderer? = null
    private var firstPerson: FirstPersonRenderer? = null
    private var viewModels: ViewModels? = null
    private var vanillaView: VanillaView? = null
    private var thirdPerson: ThirdPerson? = null
    private var weaponIcons: WeaponIcons? = null
    private var ticks = 0
    private var pixelatedOnce = false
    private val importFiles = WeakHashMap<WeaponDef, ImportFiles>()
    private var vanillaDepth = 0

    @Volatile
    private var importMessage: String? = null

    @Volatile
    private var importError = false
    private var compareFrom: String? = null
    internal val library = WeaponLibrary(File(Core.instance!!.dataDir, "weapons"))
    private val editor = LocalWeaponEditor(library)
    internal val style: ModeSetting<WeaponOptions.WeaponStyle>
    internal val rules: WeaponRulesSetting
    internal val pixelEffects: BooleanSetting
    internal val glowStyle: ModeSetting<WeaponOptions.GlowStyle>
    internal val pixelShading: ModeSetting<WeaponOptions.PixelShading>
    internal val switchAnimation: BooleanSetting
    internal val autoPixelate: BooleanSetting
    internal val otherPlayers: BooleanSetting
    internal val otherDistance: SliderSetting
    internal val icons: BooleanSetting
    internal val dropped: BooleanSetting
    internal val enchant: ModeSetting<WeaponOptions.Enchant>
    internal val autoInspect: ModeSetting<WeaponOptions.AutoInspect>
    internal val autoEvery: SliderSetting
    internal val autoMin: SliderSetting
    internal val autoMax: SliderSetting
    internal val autoNotSprinting: BooleanSetting
    internal val autoFirstPersonOnly: BooleanSetting
    internal val afterEquip: BooleanSetting
    internal val afterEquipChance: SliderSetting
    internal val keyAgain: ModeSetting<WeaponOptions.KeyAgain>
    internal val inspectSpeed: SliderSetting
    internal val cancelOnDamage: BooleanSetting
    internal val motionBlur: BooleanSetting
    internal val dualWield: BooleanSetting
    internal val dualSwings: ModeSetting<WeaponOptions.DualSwings>
    internal val draw: ModeSetting<WeaponOptions.Draw>
    internal val blockHit: BooleanSetting
    internal val emptyHand: ModeSetting<WeaponOptions.EmptyHand>
    internal val hideArms: BooleanSetting
    internal val antiAliasing: ModeSetting<WeaponOptions.AntiAliasing>
    internal val textureSize: ModeSetting<WeaponOptions.TextureSize>
    internal val lodDistance: SliderSetting
    internal val wheelSettings: WheelSettings
    internal val wheelContent: WeaponWheelContent
    internal val wheel: WeaponWheel

    init {
        AssetSource.addListener {
            clips.reload()
            WeaponAssets.releaseAll()
        }
        style = add(
            WeaponStyleSetting(
                this,
                "style",
                "Weapon Style",
                "Every weapon in its smooth HD model or as 3D pixel art that fits Minecraft (a weapon can also have its own Style).",
            ).keywords("pixel", "pixelated", "voxel", "8-bit", "retro", "minecraft style", "hd", "pixel art", "style"),
        )
        add(
            PageRow("categories", "Categories", "Shows the weapons of one kind.") { WeaponCategoryWidget(this) }
                .keywords<PageRow>("category", "knives", "swords", "polearms", "axes", "hammers", "bows", "modern", "magic", "imported"),
        )
        rules = add(WeaponRulesSetting(this).keywords("replace", "rules", "swords", "axes", "item", "name contains", "equip"))
        add(
            PageRow("cards", "Weapons", "Every weapon: click one to see it and its settings, Equip to use it.") { WeaponCardsWidget(this) }
                .keywords<PageRow>("weapon", "cards", "equip", "pick"),
        )
        add(
            PageRow("preview", "Preview", "The selected weapon in first person, third person, or alone.") { WeaponPreviewWidget(this) }
                .keywords<PageRow>("preview", "first person", "third person", "model", "orbit", "zoom"),
        )
        add(
            PageRow(
                "gripSetup",
                "Grip Setup",
                "Your imported weapon: where the fist holds it, how it is turned, its size, one or two hands, its animations.",
            ) { GripSetupWidget(this) }
                .keywords<PageRow>("grip", "import", "imported", "obj", "custom weapon", "hands", "animations")
                .visibleWhen<PageRow> { selectedDef().isImported() },
        )
        for (def in library.all()) {
            if (!def.isImported()) {
                weaponSettings[def.id] = addWeapon(def, def.name)
            }
        }
        importedSettings = addWeapon(importedStandIn(), "Imported weapons")
        pixelEffects = add(
            BooleanSetting(
                "pixel.effects",
                "Pixel Effects",
                "Pixelated weapons' own effects (swing trails, sparks, smoke, motes, glows) turn to pixel art too.",
                true,
            ).group<BooleanSetting>("Pixelated").keywords("pixel", "effects", "particles", "trail"),
        )
        glowStyle = add(
            ModeSetting(
                "pixel.glowStyle",
                "Glow Style",
                "How a Pixelated weapon's glowing pixels glow.",
                WeaponOptions.GlowStyle::class.java,
                WeaponOptions.GlowStyle.PIXEL_HALO,
            ).group<ModeSetting<WeaponOptions.GlowStyle>>("Pixelated").keywords("pixel", "glow", "halo", "bloom"),
        )
        pixelShading = add(
            ModeSetting(
                "pixel.shading",
                "Shading",
                "How light falls on a Pixelated weapon's faces.",
                WeaponOptions.PixelShading::class.java,
                WeaponOptions.PixelShading.VANILLA,
            ).group<ModeSetting<WeaponOptions.PixelShading>>("Pixelated").keywords("pixel", "lighting", "flat", "shading"),
        )
        switchAnimation = add(
            BooleanSetting(
                "pixel.switchAnimation",
                "Switch Animation",
                "In first person, a quick mosaic as the weapon changes style: its pixels grow, then the new style resolves.",
                true,
            ).group<BooleanSetting>("Pixelated").keywords("pixel", "mosaic", "transition", "switch"),
        )
        add(
            KeyBindSetting(
                "pixel.key",
                "Toggle Weapon Style",
                "A key that switches Weapon Style between HD and Pixelated, with the island's notice (also in Options \u203a Controls).",
            ) { Keybinds.toggleWeaponStyle }
                .group<KeyBindSetting>("Pixelated").keywords<KeyBindSetting>("pixel", "keybind", "hd", "style", "toggle"),
        )
        autoPixelate = add(
            BooleanSetting(
                "pixel.autoPixelate",
                "Auto-Pixelate Imported Models",
                "An imported OBJ model gets a Pixelated version of its own: voxels a thirty-second of a block, up to 32 colors in ramps, made once at import " +
                    "and kept in its folder (made again on Reload if the model or its size changed). Off: it stays HD in Pixelated (\"HD only\" on its card).",
                true,
            ).group<BooleanSetting>("Pixelated").keywords("pixel", "pixelate", "import", "obj", "voxel", "voxelize", "auto"),
        )
        autoPixelate.addListener { pixelatedOnce = false }
        otherPlayers = add(
            BooleanSetting("otherPlayers", "Other Players", "Shows weapons in other players' hands too, by your rules (only on your screen).", false)
                .group<BooleanSetting>("Show").keywords("others", "players", "multiplayer"),
        )
        otherDistance = add(
            SliderSetting("otherDistance", "Other Players' Distance", "Up to how far away.", 8.0, 64.0, 32.0, 1.0)
                .unit(" blocks").group<SliderSetting>("Show").visibleWhen { otherPlayers.get() },
        )
        icons = add(
            BooleanSetting(
                "icons",
                "Hotbar & Inventory Icons",
                "Items that turn into a 3D weapon show an icon of it (the count and durability bar stay).",
                true,
            ).group<BooleanSetting>("Show").keywords("hotbar", "inventory", "icon"),
        )
        dropped = add(
            BooleanSetting("dropped", "Dropped Items & Item Frames", "The 3D weapon on the ground and in item frames too.", false)
                .group<BooleanSetting>("Show").keywords("item frame", "ground"),
        )
        enchant = add(
            ModeSetting(
                "enchant",
                "Enchanted Weapons",
                "How an enchanted 3D weapon shimmers.",
                WeaponOptions.Enchant::class.java,
                WeaponOptions.Enchant.SHEEN,
            ).group<ModeSetting<WeaponOptions.Enchant>>("Show").keywords("glint", "enchantment"),
        )
        autoInspect = add(
            ModeSetting(
                "autoInspect",
                "Auto Inspect",
                "Inspects on their own now and then, when you're idle.",
                WeaponOptions.AutoInspect::class.java,
                WeaponOptions.AutoInspect.OFF,
            ).group<ModeSetting<WeaponOptions.AutoInspect>>("Inspect").keywords("automatic", "idle"),
        )
        autoEvery = add(
            SliderSetting("autoEvery", "Every", "How often.", 5.0, 300.0, 45.0, 5.0)
                .unit(" s").group<SliderSetting>("Inspect").visibleWhen { autoInspect.get() == WeaponOptions.AutoInspect.EVERY },
        )
        val random = BooleanSupplier { autoInspect.get() == WeaponOptions.AutoInspect.RANDOM }
        autoMin = add(
            SliderSetting("autoMin", "At Least", "The shortest wait.", 20.0, 90.0, 20.0, 1.0)
                .unit(" s").group<SliderSetting>("Inspect").visibleWhen(random),
        )
        autoMax = add(
            SliderSetting("autoMax", "At Most", "The longest wait.", 20.0, 90.0, 90.0, 1.0)
                .unit(" s").group<SliderSetting>("Inspect").visibleWhen(random),
        )
        val auto = BooleanSupplier { autoInspect.get() != WeaponOptions.AutoInspect.OFF }
        autoNotSprinting = add(
            BooleanSetting("autoNotSprinting", "Not While Sprinting", "Auto inspects wait until you stop sprinting.", true)
                .group<BooleanSetting>("Inspect").visibleWhen(auto),
        )
        autoFirstPersonOnly = add(
            BooleanSetting("autoFirstPersonOnly", "Only In First Person", "Auto inspects only in first person.", true)
                .group<BooleanSetting>("Inspect").visibleWhen(auto),
        )
        afterEquip = add(BooleanSetting("afterEquip", "After Equipping", "A chance to inspect right after drawing a weapon.", false).group("Inspect"))
        afterEquipChance = add(
            SliderSetting("afterEquipChance", "Chance", "How likely.", 0.0, 100.0, 30.0, 5.0)
                .unit("%").group<SliderSetting>("Inspect").visibleWhen { afterEquip.get() },
        )
        keyAgain = add(
            ModeSetting(
                "keyAgain",
                "Key During An Inspect",
                "Pressing the inspect key while one plays.",
                WeaponOptions.KeyAgain::class.java,
                WeaponOptions.KeyAgain.RESTART,
            ).group<ModeSetting<WeaponOptions.KeyAgain>>("Inspect").keywords("inspect key", "keybind", "f"),
        )
        inspectSpeed = add(SliderSetting("inspectSpeed", "Inspect Speed", "How fast inspects play.", 0.5, 1.5, 1.0, 0.05).unit("x").group("Inspect"))
        cancelOnDamage = add(BooleanSetting("cancelOnDamage", "Cancel When Hurt", "Taking damage stops an inspect.", true).group("Inspect"))
        motionBlur = add(
            BooleanSetting("motionBlur", "Motion Blur", "A soft afterimage on fast spins and flips.", true)
                .group<BooleanSetting>("Inspect").keywords("afterimage", "blur"),
        )
        dualWield = add(
            BooleanSetting(
                "dualWield",
                "Dual Wield",
                "One-handed weapons in both hands (the left one is only for show: 1.8.9 has no off-hand).",
                false,
            ).group<BooleanSetting>("Hands").keywords("dual", "two weapons", "off hand", "akimbo"),
        )
        dualSwings = add(
            ModeSetting(
                "dualSwings",
                "Dual Swings",
                "Which hand swings.",
                WeaponOptions.DualSwings::class.java,
                WeaponOptions.DualSwings.ALTERNATE,
            ).group<ModeSetting<WeaponOptions.DualSwings>>("Hands").visibleWhen { dualWield.get() },
        )
        draw = add(
            ModeSetting("draw", "Draw", "The draw when you switch to a weapon.", WeaponOptions.Draw::class.java, WeaponOptions.Draw.FULL)
                .group<ModeSetting<WeaponOptions.Draw>>("Hands").keywords("equip", "switch"),
        )
        blockHit = add(
            BooleanSetting("blockHit", "1.7-Style Block-Hit", "Swings still play over the guard while you block.", true)
                .group<BooleanSetting>("Hands").keywords("block hit", "blockhit", "1.7", "old animations"),
        )
        emptyHand = add(
            ModeSetting(
                "emptyHand",
                "Empty Left Hand",
                "The free left fist with one-handed weapons.",
                WeaponOptions.EmptyHand::class.java,
                WeaponOptions.EmptyHand.SPRINT_INSPECT,
            ).group<ModeSetting<WeaponOptions.EmptyHand>>("Hands").keywords("left hand", "fist"),
        )
        hideArms = add(
            BooleanSetting("hideArms", "Hide Arms", "Only the weapons, floating.", false)
                .group<BooleanSetting>("Hands").keywords("arms", "hands", "floating"),
        )
        antiAliasing = add(
            ModeSetting(
                "antiAliasing",
                "Anti-Aliasing",
                "First-person weapons are drawn at a higher resolution and smoothed down, so thin blades never shimmer.",
                WeaponOptions.AntiAliasing::class.java,
                WeaponOptions.AntiAliasing.X2,
            ).group<ModeSetting<WeaponOptions.AntiAliasing>>("Quality").keywords("aa", "smooth", "jagged"),
        )
        textureSize = add(
            ModeSetting(
                "textureSize",
                "Texture Size",
                "HD weapons' texture resolution (Pixelated ones have none).",
                WeaponOptions.TextureSize::class.java,
                WeaponOptions.TextureSize.K1,
            ).group<ModeSetting<WeaponOptions.TextureSize>>("Quality").keywords("resolution", "textures"),
        )
        lodDistance = add(
            SliderSetting("lodDistance", "Full Detail Within", "Past this distance, lighter models are used.", 4.0, 24.0, 8.0, 1.0)
                .unit(" blocks").group<SliderSetting>("Quality").keywords("lod", "level of detail"),
        )
        add(
            PageRow(
                "import",
                "Import Your Own",
                "A model of your own: an OBJ (up to 150,000 triangles, textures up to 4096 pixels), or pixel art from Blockbench, " +
                    "a Java item model or MagicaVoxel: Import, Open Folder, Reload.",
            ) { WeaponImportWidget(this) }
                .group<PageRow>("Import")
                .keywords<PageRow>(
                    "import", "obj", "model", "custom weapon", "folder", "reload", "own weapon", "blockbench", "bbmodel", "item model",
                    "magicavoxel", "vox", "voxel", "pixel art",
                ),
        )
        wheelSettings = WheelSettings(this)
        for (setting in wheelSettings.all) {
            add(setting)
        }
        wheelContent = WeaponWheelContent(this, wheelSettings)
        wheel = WeaponWheel(wheelSettings, wheelContent)
        wheelSettings.freezeCamera.unavailableWhen<BooleanSetting>(
            Supplier<String> {
                if (WeaponHooks.turnHooked()) {
                    null
                } else {
                    "Another mod changes how the camera turns, so the mouse can't move the wheel's selector here: the scroll wheel picks"
                }
            },
        )
        val notEditing = BooleanSupplier { !editing() }
        for (setting in settings) {
            if (setting !== enabledSetting && setting.group != "View Model") {
                setting.visibleWhen<Setting>(notEditing)
            }
        }
    }

    private fun addWeapon(def: WeaponDef, name: String): WeaponSettings {
        val own = WeaponSettings(this, def, WeaponSettings.prefixOf(def), editor.owner(def.id, name))
        for (setting in own.all) {
            add(setting)
        }
        return own
    }

    internal fun select(id: String?) {
        editor.select(id)
    }

    internal fun selected(): String = editor.selected()

    fun swingTrailSettingId(): String? {
        val shown = library.get(selected())?.let { settingsOf(it).trail }
        if (shown != null) {
            return shown.id
        }
        for ((id, s) in weaponSettings) {
            val trail = s.trail
            if (trail != null && library.get(id) != null) {
                select(id)
                return trail.id
            }
        }
        return null
    }

    internal fun selectedDef(): WeaponDef = editor.selectedDef()

    internal fun equip(id: String): Boolean {
        val rule = rules.selectedRule()
        val bow = isBowWeapon(id)
        if (rule == null) {
            rules.add(WeaponRule.group(if (bow) WeaponRule.Group.BOWS else WeaponRule.Group.SWORDS, id))
        } else {
            if (bow && !rule.takesBows()) {
                return false
            }
            if (id != rule.weapon) {
                wheelContent.remember(rule)
            }
            rules.setWeapon(rule, id)
        }
        select(id)
        return true
    }

    internal fun bowBlocked(id: String): Boolean {
        val rule = rules.selectedRule()
        return rule != null && isBowWeapon(id) && !rule.takesBows()
    }

    internal fun playDraw(def: WeaponDef?) {
        if (def == null) {
            return
        }
        editorDraw(def)
        if (def.isVanilla()) {
            vanillaView?.reset()
        }
    }

    internal fun preloadWheel() {
        for (slot in wheelSettings.slots.get()) {
            val def = library.get(slot.weapon)
            if (def != null && !def.isVanilla()) {
                WeaponAssets.of(def, WeaponAssets.Tier.CARD).request(CARD_TEXTURE)
            }
        }
    }

    internal fun wheelIcons(): WheelIcons = wheelIcons ?: WheelIcons(this, readyRenderer()).also { wheelIcons = it }

    private fun wheelInGame(): Boolean = wheel.showing() && !wheel.inMenu

    override fun onRenderOverlay(partialTicks: Float) {
        if (wheelInGame()) {
            wheel.renderer.drawBackdropHud()
        }
    }

    override fun onOverlayElement(type: RenderGameOverlayEvent.ElementType?, partialTicks: Float): Boolean =
        type == RenderGameOverlayEvent.ElementType.CROSSHAIRS && wheelInGame()

    override fun onRenderHud(partialTicks: Float) {
        if (wheelInGame()) {
            wheel.renderer.drawHud()
        }
    }

    internal fun equippedId(): String? = rules.selectedRule()?.weapon

    override fun summary(): String = (library.get(equippedId()) ?: selectedDef()).name

    internal fun selectedRuleLabel(def: WeaponDef): String? {
        val rule = rules.selectedRule()
        return if (rule != null) rule.targetLabel() else if (def.isBow()) "a new rule for all bows" else "a new rule for all swords"
    }

    fun cardWeapons(): List<WeaponDef> = editor.cardWeapons()

    internal fun countIn(c: WeaponDef.Category): Int = editor.countIn(c)

    internal fun views(): WeaponViews = views ?: WeaponViews(this, readyRenderer()).also { views = it }

    internal fun iconOf(def: WeaponDef, finish: WeaponOptions.Finish? = null): FloatArray? {
        ensureRenderers()
        return weaponIcons!!.iconOf(def, finish)
    }

    internal fun previewProblem(def: WeaponDef): String {
        if (!def.isVanilla()) {
            val assets = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
            if (assets.state() == WeaponAssets.State.FAILED) {
                return "${def.name} could not be loaded: ${assets.error()}"
            }
        }
        return "The preview can't be drawn here"
    }

    internal fun previewInspect(def: WeaponDef, inspect: String): Boolean {
        stage.tab = WeaponViews.Tab.FIRST_PERSON
        return views().previewInspect(stage, def, inspect)
    }

    internal fun editing(): Boolean = editor.editing(System.nanoTime())

    internal fun setEditing(on: Boolean) {
        editor.setEditing(on, System.nanoTime())
    }

    internal fun editorShown() {
        editor.editorShown(System.nanoTime())
    }

    private fun shownWeapon(held: ItemStack?): WeaponDef? {
        if (editing()) {
            val def = selectedDef()
            if (!def.isVanilla()) {
                return def
            }
        }
        return weaponFor(held)
    }

    internal fun editorShowsOnScreen(def: WeaponDef): Boolean {
        if (!def.isVanilla()) {
            return true
        }
        val held = Minecraft.getMinecraft().thePlayer?.heldItem
        return held != null && weaponFor(held) === def
    }

    internal fun editorSwing() {
        val player = Minecraft.getMinecraft().thePlayer ?: return
        player.swingProgressInt = -1
        player.isSwingInProgress = true
    }

    internal fun editorBlock() {
        val models = viewModels ?: return
        models.guardUntil = models.nanos() + EDITOR_GUARD_NANOS
    }

    internal fun editorDraw(def: WeaponDef) {
        if (def.isVanilla()) {
            Minecraft.getMinecraft().itemRenderer.resetEquippedProgress()
        } else {
            viewModels?.forceDraw()
        }
    }

    internal fun editorInspect(inspect: String): Boolean {
        val hand = activeHand()
        return hand != null && inspects.play(hand, inspect)
    }

    internal fun copyPlacementToAll(def: WeaponDef): Int {
        val from = settingsOf(def)
        var copied = 0
        for (s in weaponSettings.values) {
            if (s !== from) {
                s.copyPlacementFrom(from)
                copied++
            }
        }
        val imported = library.imported().size
        if (importedSettings !== from && imported > 0) {
            importedSettings.copyPlacementFrom(from)
            copied += imported
        }
        return copied
    }

    override fun previewsInWorld(): Boolean = true

    override val loadWarning: String?
        get() {
            val missing = rules.get().firstOrNull { library.get(it.weapon) == null } ?: return null
            val folder = missing.weapon!!.removePrefix(WeaponLibrary.IMPORT_PREFIX)
            return "Weapons: the preset uses an imported weapon you don't have (\"$folder\" in .zywl/visuals/weapons), so its rule shows Vanilla"
        }

    internal fun settingsOf(def: WeaponDef): WeaponSettings =
        if (def.isImported()) importedSettings else weaponSettings[def.id] ?: weaponSettings.getValue(WeaponRule.VANILLA)

    internal fun textureSize(): Int = textureSize.get().pixels()

    internal fun time(): Float = (GameClock.seconds() % 3600.0).toFloat()

    internal fun clientTime(): Float = (ClientClock.seconds() % 3600.0).toFloat()

    internal fun weaponFor(stack: ItemStack?): WeaponDef? {
        val rule = rules.match(stack) ?: return null
        return library.get(rule.weapon) ?: library.vanilla()
    }

    internal fun ruleFinish(stack: ItemStack?, def: WeaponDef?): WeaponOptions.Finish? {
        val rule = rules.match(stack)
        return if (rule == null || def == null || def.id != rule.weapon) null else WeaponOptions.Finish.of(rule.finish)
    }

    internal fun softGlow(look: WeaponRenderer.Look): Boolean {
        if (!look.pixel || glowStyle.get() == WeaponOptions.GlowStyle.SOFT) {
            return true
        }
        val s = look.settings
        return s == null || drawnAsHd(s.def)
    }

    internal fun drawnAsHd(def: WeaponDef): Boolean {
        val pixels = WeaponAssets.of(def, WeaponAssets.Tier.PIXEL)
        return !pixels.ready() || pixels.pixelModel == null
    }

    internal fun importStyles(def: WeaponDef): Int {
        val folder = def.folder ?: return BOTH_STYLES
        val files = importFiles.getOrPut(def) { ImportFiles.of(folder) }
        val pixel = files.pixel && (!files.generated || autoPixelate.get())
        return if (files.model && !pixel) HD_ONLY else if (!files.model && pixel) PIXEL_ONLY else BOTH_STYLES
    }

    internal fun styleTag(def: WeaponDef): String = when (importStyles(def)) {
        PIXEL_ONLY -> "Pixel only"
        HD_ONLY -> "HD only"
        else -> if (pixelOf(def, WeaponOptions.StyleChoice.SECTION)) "PX" else "HD"
    }

    fun toggleStyle() {
        val next = if (style.get() == WeaponOptions.WeaponStyle.HD) WeaponOptions.WeaponStyle.PIXELATED else WeaponOptions.WeaponStyle.HD
        style.set(next)
        Core.instance!!.waterMark?.settingNotice("weapons.style", "Weapons: ${next.displayName}")
    }

    internal fun pixelFor(stack: ItemStack?, def: WeaponDef?): Boolean {
        if (def == null || def.isVanilla()) {
            return false
        }
        val rule = rules.match(stack)
        val own = if (rule != null && def.id == rule.weapon) rule.style else null
        return pixelOf(def, WeaponOptions.StyleChoice.of(own))
    }

    internal fun pixelOf(def: WeaponDef?, forced: Boolean?): Boolean = pixelOf(
        def,
        when (forced) {
            null -> WeaponOptions.StyleChoice.SECTION
            true -> WeaponOptions.StyleChoice.PIXELATED
            false -> WeaponOptions.StyleChoice.HD
        },
    )

    internal fun pixelOf(def: WeaponDef?, own: WeaponOptions.StyleChoice): Boolean {
        if (def == null || def.isVanilla()) {
            return false
        }
        val only = importStyles(def)
        if (only != BOTH_STYLES) {
            return only == PIXEL_ONLY
        }
        val choice = if (own != WeaponOptions.StyleChoice.SECTION) own else settingsOf(def).style?.get() ?: own
        return if (choice == WeaponOptions.StyleChoice.SECTION) {
            style.get() == WeaponOptions.WeaponStyle.PIXELATED
        } else {
            choice == WeaponOptions.StyleChoice.PIXELATED
        }
    }

    internal fun leftWeaponOf(def: WeaponDef): WeaponDef {
        val id = settingsOf(def).leftWeapon.get()
        val left = if (id == WeaponChoiceSetting.SAME) null else library.get(id)
        return if (left == null || left.twoHanded) def else left
    }

    fun command(args: Array<String>): String {
        val action = if (args.isNotEmpty()) args[0].lowercase(Locale.ROOT) else ""
        return when {
            action == "reload" -> reloadCommand()
            action == "play" && args.size > 1 -> playCommand(args[1])
            action == "check" -> checkCommand()
            else -> "Usage: /zywl weapon reload | /zywl weapon play <clip> | /zywl weapon check"
        }
    }

    private fun reloadCommand(): String {
        val n = clips.reload()
        WeaponImport.reload(this)
        val problems = if (clips.problems().isEmpty()) "" else " Problems: " + clips.problems().joinToString("; ")
        return "Weapons: $n animation clips read; reading the weapons folder again.$problems"
    }

    private fun playCommand(clip: String): String {
        val hand = activeHand() ?: return "Hold an item that a Weapons rule covers first."
        return if (inspects.playClip(hand, clip)) "Playing $clip." else "There is no clip called $clip."
    }

    private fun checkCommand(): String {
        val defs = bundledWeapons()
        WeaponAssets.runOnLoader {
            val lines = checkReport(defs)
            Minecraft.getMinecraft().addScheduledTask(
                Runnable {
                    for (line in lines) {
                        Core.chat(line)
                    }
                },
            )
        }
        return "Weapons: checking ${defs.size} weapons in both styles..."
    }

    private fun bundledWeapons(): List<WeaponDef> = editor.bundledWeapons()

    fun clipNames(): List<String> = clips.names()

    internal fun dualLeftHand(): ViewModels.Hand? = viewModels?.dualLeft()

    internal fun inspecting3p(): Boolean {
        val hand = activeHand()
        return hand != null && hand.anim.inspectWeight() > 0.0f
    }

    internal fun inspectWeight3p(): Float {
        val hand = activeHand() ?: return 0.0f
        return Clip.Ease.apply(IN_OUT_SINE, hand.anim.inspectWeight())
    }

    internal fun inspectPose3p(): Pose? {
        val hand = activeHand() ?: return null
        return if (hand.def?.isVanilla() == true) vanillaView!!.pose() else hand.pose
    }

    internal fun thirdPerson(): ThirdPerson {
        ensureRenderers()
        return thirdPerson!!
    }

    internal fun icon(stack: ItemStack, x: Int, y: Int, zLevel: Float): Boolean {
        if (!icons.get() || itemsAsThemselves) {
            return false
        }
        ensureRenderers()
        return weaponIcons!!.draw(stack, x, y, zLevel)
    }

    internal fun isBowWeapon(id: String?): Boolean = library.get(id)?.isBow() == true

    private fun readyRenderer(): WeaponRenderer {
        ensureRenderers()
        return renderer!!
    }

    private fun ensureRenderers() {
        if (renderer != null) {
            return
        }
        val weapons = WeaponRenderer(WeaponShader())
        renderer = weapons
        weapons.module = this
        val hands = FirstPersonRenderer(weapons)
        firstPerson = hands
        val models = ViewModels(this, hands)
        viewModels = models
        models.game = true
        vanillaView = VanillaView(this, models)
        thirdPerson = ThirdPerson(this, weapons)
        weaponIcons = WeaponIcons(this, weapons)
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                confirmedHit()
            }
        })
    }

    internal fun firstPerson(itemToRender: ItemStack?, pt: Float): Boolean {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer ?: return false
        ensureRenderers()
        val models = viewModels!!
        val vanilla = vanillaView!!
        val held: ItemStack? = player.heldItem
        val def = shownWeapon(held)
        if (vanilla.drawingCopy()) {
            vanilla.head(mc, held, library.vanilla(), settingsOf(library.vanilla()), pt)
            vanillaDepth++
            return false
        }
        if (def != null && def.isVanilla() && itemToRender != null && weaponFor(itemToRender) === def) {
            vanilla.head(mc, held, def, settingsOf(def), pt)
            vanillaDepth++
            return false
        }
        if (def != null && !def.isVanilla()) {
            return !usingOwnAnimation(player, held, def) && models.render(mc, held, def, settingsOf(def), pt, maskPass, false)
        }
        val leaving = weaponFor(itemToRender)
        if (leaving != null && !leaving.isVanilla()) {
            return models.render(mc, held, leaving, settingsOf(leaving), pt, maskPass, true)
        }
        models.reset()
        vanilla.reset()
        return false
    }

    internal fun firstPersonEnd(pt: Float) {
        val vanilla = vanillaView
        if (vanillaDepth > 0 && vanilla != null) {
            vanillaDepth--
            vanilla.tail(Minecraft.getMinecraft(), settingsOf(library.vanilla()), pt)
        }
    }

    internal fun activeHand(): ViewModels.Hand? {
        val player = Minecraft.getMinecraft().thePlayer ?: return null
        val models = viewModels ?: return null
        val def = shownWeapon(player.heldItem) ?: return null
        val hand = if (def.isVanilla()) vanillaView!!.hand else models.right
        return if (hand.def === def) hand else null
    }

    override fun onAttack(attacker: EntityPlayer?, target: Entity?) {
        val mc = Minecraft.getMinecraft()
        val me = mc.thePlayer ?: return
        lastHit = measurer.measure(mc, me, target!!, GameClock.nanos())
        lastHitTick = me.ticksExisted
    }

    internal fun swipeFromHit(out: FloatArray): Boolean {
        val hit = lastHit
        val player = Minecraft.getMinecraft().thePlayer
        if (hit == null || player == null || player.ticksExisted != lastHitTick) {
            return false
        }
        out[0] = hit.screenSwipeX
        out[1] = hit.screenSwipeY
        return true
    }

    internal fun measurer(): HitMeasurer = measurer

    private fun confirmedHit() {
        if (!isEnabled || viewModels == null) {
            return
        }
        chainsawSound.bite()
        val hand = activeHand() ?: return
        hand.hit()
        if (hand.settings?.hitReaction?.get() == true) {
            hand.motion.hit()
        }
    }

    internal fun enchantMode(stack: ItemStack?): Int {
        if (stack == null || !stack.hasEffect()) {
            return 0
        }
        return when (enchant.get()) {
            WeaponOptions.Enchant.SHEEN -> 1
            WeaponOptions.Enchant.VANILLA -> 2
            WeaponOptions.Enchant.OFF -> 0
        }
    }

    override fun onWorldChange() {
        viewModels?.reset()
        chainsawSound.stopAll()
        lastHit = null
    }

    override fun onClientTick() {
        if (!pixelatedOnce && autoPixelate.get()) {
            pixelatedOnce = true
            WeaponImport.pixelateMissing(this)
        }
    }

    override fun onTick() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        if (player != null) {
            measurer.recordLook(player, GameClock.nanos())
            inspects.tick(mc)
        }
        chainsawSound.tick(mc)
        wheel.tick()
        if (++ticks % 20 == 0) {
            keepLoaded()
        }
        if (ticks % 100 == 0) {
            WeaponAssets.collect()
        }
    }

    private fun keepLoaded() {
        WeaponAssets.unpinAll()
        for (rule in rules.get()) {
            val def = library.get(rule.weapon)
            if (def != null && !def.isVanilla()) {
                val assets = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
                assets.pinned = true
                assets.request(textureSize())
            }
        }
        if (wheel.recentlyUsed()) {
            preloadWheel()
        }
    }

    override fun onRenderWorld(partialTicks: Float) {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        if (player != null) {
            measurer.recordLook(player, GameClock.nanos())
            if (mc.gameSettings.thirdPersonView != 0) {
                ensureRenderers()
                val held: ItemStack? = player.heldItem
                val def = shownWeapon(held)
                if (def != null && def.isVanilla()) {
                    vanillaView!!.updateOnly(mc, held, def, settingsOf(def), partialTicks)
                } else if (def != null) {
                    viewModels!!.updateOnly(mc, held, def, settingsOf(def), partialTicks)
                }
            }
        }
        WeaponAssets.pump()
    }

    override fun drawsWithHudHidden(): Boolean = true

    override val notice: Notice?
        get() {
            if (WeaponHooks.broken()) {
                return Notice(WeaponHooks.brokenReason(), true)
            }
            if (!WeaponHooks.hooksIn()) {
                return Notice(
                    "Weapons can't hook into how Minecraft draws held items here (another mod changed it: ${WeaponHooks.missingHooks()}), " +
                        "so it stays off and every item looks vanilla.",
                    true,
                )
            }
            return firstPerson?.failure()?.let { Notice(it, false) }
        }

    override fun onDisable() {
        wheel.cancel(false)
        chainsawSound.stopAll()
        firstPerson?.release()
    }

    internal fun myChainPhase(): Float = activeHand()?.engine?.phase ?: (time() * Engine.CRAWL)

    fun ruleWeaponForTest(weapon: String) {
        rules.setWeapon(rules.get()[0], weapon)
    }

    fun bowRuleForTest(weapon: String) {
        val rule = rules.get().firstOrNull { it.kind == WeaponRule.Kind.GROUP && it.group == WeaponRule.Group.BOWS }
        if (rule != null) {
            rules.setWeapon(rule, weapon)
        } else {
            rules.add(WeaponRule.group(WeaponRule.Group.BOWS, weapon))
        }
    }

    fun bowForTest(): String {
        val player = Minecraft.getMinecraft().thePlayer
        val models = viewModels
        if (models == null || player == null) {
            return "no view model"
        }
        val bow = models.right.bow
        val using = player.isUsingItem
        val count = player.itemInUseCount
        return String.format(
            Locale.ROOT,
            "%s, use count %d (vanilla's charge %.2f), pull %.2f, bend %.2f, %s, hand on %.2f%s",
            if (using) "using" else "not using",
            count,
            if (using) BowDraw.charge((BowDraw.MAX_USE - count).toFloat()) else 0.0f,
            bow.pull(),
            bow.bend(),
            if (bow.nocked()) "nocked" else "no arrow",
            bow.handOn(),
            if (bow.releaseT >= 0.0f) (if (bow.fired) ", shot" else ", let down") else "",
        )
    }

    fun otherBowForTest(other: EntityPlayer): String {
        val def = weaponFor(other.heldItem)
        val pull = ThirdPerson.bowPull(other, 0.0f)
        return String.format(
            Locale.ROOT,
            "%s, %s, use count %d, pull %.2f",
            def?.id ?: "no weapon",
            if (other.isUsingItem) "using" else "not using",
            other.itemInUseCount,
            pull,
        )
    }

    fun wheelKeyForTest(down: Boolean?) {
        wheel.testKey = down
    }

    fun wheelForTest(): String = wheel.describe()

    fun wheelOpenForTest(): Boolean = wheel.isOpen()

    fun wheelShowingForTest(): Boolean = wheel.showing()

    fun wheelLitForTest(): Int = wheel.selected

    fun wheelPageForTest(): Int = wheel.page

    fun wheelRuleForTest(): String {
        val rule = wheelContent.targetRule() ?: return "none"
        return "${rule.targetLabel()} -> ${rule.weapon}" + (if (rule.finish != null) " (${rule.finish})" else "")
    }

    fun wheelTargetForTest(): String = wheelContent.target()

    fun rulesForTest(): String = rules.get().joinToString("; ") { "${it.targetLabel()} -> ${it.weapon}" }

    fun wheelMouseForTest(button: Int, down: Boolean, wheelTurn: Int): Boolean = WeaponHooks.wheelMouse(button, down, wheelTurn)

    fun wheelKeyInputForTest() {
        WeaponHooks.wheelKeyInput()
    }

    fun wheelTurnHookedForTest(): Boolean = WeaponHooks.turnHooked()

    fun wheelSlotsForTest(spec: String) {
        wheelSettings.slots.setAll(
            COMMA.split(spec).map { part ->
                val slot = COLON.split(part.trim { it <= ' ' })
                WheelSlotsSetting.Slot(slot[0], slot.getOrNull(1))
            },
        )
    }

    fun wheelSlotsJsonForTest(): String = wheelSettings.slots.toJson().toString()

    fun wheelLayoutForTest(): String = wheel.renderer.layoutForTest()

    fun wheelCostForTest(): String = wheel.renderer.costForTest()

    fun wheelPicturesForTest(): String {
        val pictures = wheelIcons()
        return String.format(Locale.ROOT, "%d drawn, %.3f ms", pictures.lastDrawn, pictures.lastNanos / 1000000.0)
    }

    fun drawingForTest(): Boolean = activeHand()?.anim?.drawing() == true

    fun wheelForgetForTest() {
        wheelContent.forgetForTest()
    }

    fun tryWheelForTest() {
        wheel.openInMenu()
        Popovers.open(WheelTryWidget.TryPopover(this), 0.0f, 0.0f, 10.0f, 10.0f)
    }

    fun tryWheelPointForTest(x: Float, y: Float) {
        wheel.pointSelector(x, y)
    }

    fun tryWheelClickForTest(button: Int) {
        Popovers.current()?.mouseDown(0.0f, 0.0f, button)
    }

    fun wheelKeySettingForTest(): KeyBindSetting = wheelSettings.key

    fun readyForTest(weapon: String): Boolean {
        val def = library.get(weapon)
        if (def == null || def.isVanilla()) {
            return true
        }
        val assets = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
        assets.request(textureSize())
        if (assets.state() == WeaponAssets.State.FAILED) {
            throw IllegalStateException("weapon $weapon failed to load: ${assets.error()}")
        }
        return assets.ready()
    }

    fun pixelReadyForTest(weapon: String): Boolean {
        val def = library.get(weapon)
        if (def == null || def.isVanilla()) {
            return true
        }
        val assets = WeaponAssets.of(def, WeaponAssets.Tier.PIXEL)
        assets.request(0, true)
        if (assets.state() == WeaponAssets.State.FAILED) {
            if (assets.error() != WeaponAssets.NO_PIXEL) {
                throw IllegalStateException("weapon $weapon's Pixelated variant failed to load: ${assets.error()}")
            }
            return true
        }
        return assets.ready()
    }

    fun pixelStatsForTest(weapon: String): String {
        val assets = library.get(weapon)?.let { WeaponAssets.of(it, WeaponAssets.Tier.PIXEL) }
        val near = assets?.pixelLods?.get(0)
        if (near == null || !assets.ready()) {
            val problem = assets?.error()
            return "$weapon: no pixel model" + (if (problem == null) "" else " ($problem)")
        }
        val far = assets.pixelLods[1]
        val model = assets.pixelModel!!
        return String.format(
            Locale.ROOT,
            "%s: %d / %d triangles (%d without the shader), built in %.2f + %.2f ms, %.0f x %.0f x %.0f pixels, %d parts, icons %s/%s, %d KB on the graphics card",
            weapon,
            near.triangles,
            far?.triangles ?: 0,
            near.bakedTriangles,
            near.buildNanos / 1000000.0,
            if (far == null) 0.0 else far.buildNanos / 1000000.0,
            (near.max[0] - near.min[0]) / near.pixel,
            (near.max[1] - near.min[1]) / near.pixel,
            (near.max[2] - near.min[2]) / near.pixel,
            near.parts.size,
            if (model.icon != null) "32" else "-",
            if (model.icon16 != null) "16" else "-",
            assets.gpuBytes() / 1024L,
        )
    }

    fun weaponCheckForTest(): List<String> = checkReport(bundledWeapons())

    fun finishesForTest(id: String): List<String> =
        library.get(id)?.finishes.orEmpty().mapNotNull { WeaponOptions.Finish.of(it)?.name }

    private fun settingForTest(id: String): Setting =
        settings.firstOrNull { it.id == id } ?: throw IllegalArgumentException("no setting $id")

    fun resetSettingForTest(id: String) {
        settingForTest(id).reset()
    }

    fun heldWeaponForTest(): String = Minecraft.getMinecraft().thePlayer?.let { weaponFor(it.heldItem) }?.id ?: "none"

    fun setForTest(id: String, value: String) {
        val json = when {
            value == "true" || value == "false" -> JsonPrimitive(value.toBoolean())
            NUMBER.matches(value) -> JsonPrimitive(value.toDouble())
            else -> JsonPrimitive(value)
        }
        settingForTest(id).fromJson(json)
    }

    @JvmOverloads
    fun holdForTest(
        pos: FloatArray?,
        tip: FloatArray?,
        edge: FloatArray?,
        shoulder: FloatArray?,
        scale: FloatArray?,
        leftShoulder: FloatArray? = null,
    ) {
        ViewModels.testHold = if (pos == null) null else WeaponDef.Hold(pos, tip!!, edge!!, scale?.get(0) ?: 1.0f, null, leftShoulder, 18.0f, false)
        ViewModels.testShoulder = shoulder
        if (scale != null && scale.size > 2) {
            Rig.maxLean = -scale[1]
            ArmRenderer.FIST_Y = scale[2]
        }
    }

    fun resetForTest() {
        resetToDefaults()
    }

    fun inspectForTest(inspect: String): Boolean {
        val hand = activeHand() ?: return false
        val def = hand.def
        if (def == null || !inspect.startsWith("#")) {
            return inspects.play(hand, inspect)
        }
        val i = inspect.substring(1).toInt()
        return i < def.inspects.size && inspects.play(hand, def.inspects[i])
    }

    fun swingForTest() {
        val player = Minecraft.getMinecraft().thePlayer
        player.swingProgressInt = -1
        player.isSwingInProgress = true
    }

    fun blockForTest(on: Boolean) {
        ViewModels.testBlocking = on
    }

    fun inspectingForTest(): Boolean = activeHand()?.anim?.inspecting() == true

    fun saveIconsForTest(file: File) {
        try {
            weaponIcons?.saveForTest(file)
        } catch (e: IOException) {
            Core.LOG.warn("Could not save the icon atlas", e)
        }
    }

    fun inspectsForTest(id: String): List<String> = library.get(id)?.inspects.orEmpty()

    fun selectForTest(id: String) {
        select(id)
    }

    fun selectRuleForTest(index: Int) {
        rules.select(index)
    }

    fun previewBlockForTest(on: Boolean) {
        stage.blocking = on
    }

    fun equipForTest(id: String): Boolean = equip(id)

    fun previewForTest(tab: String?, stance: String?, zoom: Float) {
        if (tab != null) {
            stage.tab = WeaponViews.Tab.valueOf(tab)
        }
        if (stance != null) {
            stage.stance = WeaponViews.Stance.valueOf(stance)
        }
        if (zoom > 0.0f) {
            stage.zoom = zoom
        }
    }

    fun previewInspectForTest(inspect: String): Boolean = previewInspect(selectedDef(), inspect)

    fun editorForTest(on: Boolean) {
        setEditing(on)
    }

    fun categoryForTest(name: String) {
        category = if (name == "ALL") null else WeaponDef.Category.valueOf(name)
    }

    fun ruleEditorForTest(kind: String?) {
        WeaponRulesWidget.testEditor = kind
    }

    fun clipsForTest(): String =
        "${clips.names().size} clips" + (if (clips.problems().isEmpty()) "" else ", problems: ${clips.problems()}")

    fun fxCountForTest(): Int = firstPerson?.fx?.count() ?: -1

    fun chainsawPlayingForTest(): Int = chainsawSound.playingForTest()

    fun fxForTest(): String = firstPerson?.fx?.describe().orEmpty()

    fun smokeForTest() {
        val fx = firstPerson?.fx ?: return
        repeat(4) {
            fx.smoke(floatArrayOf(0.0f, 0.0f, -1.2f), floatArrayOf(0.0f, 0.2f, 0.0f), 1.0f, 2.5f)
        }
    }

    internal fun sayImport(message: String, error: Boolean) {
        importError = error
        importMessage = message
    }

    internal fun importMessage(): String? = importMessage

    internal fun importError(): Boolean = importError

    fun timingForTest(on: Boolean) {
        timingForTest = on
        tpMax = 0L
        tpNanos = 0L
        fpMax = 0L
        fpNanos = 0L
        tpDraws = 0
        fpFrames = 0
    }

    fun timingReportForTest(): String = String.format(
        Locale.ROOT,
        "first person %.3f ms a frame (max %.3f, %d frames); third person %.3f ms a weapon (max %.3f, %d)",
        if (fpFrames == 0) 0.0 else fpNanos / 1000000.0 / fpFrames,
        fpMax / 1000000.0,
        fpFrames,
        if (tpDraws == 0) 0.0 else tpNanos / 1000000.0 / tpDraws,
        tpMax / 1000000.0,
        tpDraws,
    )

    fun simpleForTest(on: Boolean) {
        forceSimpleForTest = on
    }

    fun arcsForTest(on: Boolean) {
        ViewModels.testArcs = on
    }

    fun tagHoverForTest(id: String?) {
        tagHoverForTest = if (id.isNullOrEmpty()) null else id
    }

    fun compareForTest(on: Boolean, split: Float) {
        val from = compareFrom
        if (on && selectedDef().isVanilla()) {
            val def = bundledWeapons().firstOrNull()
            if (def != null) {
                compareFrom = selected()
                select(def.id)
            }
        } else if (!on && from != null) {
            select(from)
            compareFrom = null
        }
        stage.compare = on
        if (split >= 0.0f) {
            stage.split(split)
        }
    }

    fun drawCompareHandleForColorCheck(x: Float, y: Float, h: Float, accent: Int): FloatArray =
        WeaponPreviewWidget.handleForColorCheck(x, y, h, accent)

    fun drawStyleRingForColorCheck(x: Float, y: Float, w: Float, h: Float, accent: Int): FloatArray =
        StylePickerWidget.ringForColorCheck(x, y, w, h, accent)

    fun drawStyleTagForColorCheck(x: Float, y: Float, accent: Int): FloatArray = WeaponCardsWidget.tagForColorCheck(x, y, accent)

    fun drawNewPillForColorCheck(x: Float, y: Float, accent: Int): FloatArray = WeaponCardsWidget.newForColorCheck(x, y, accent)

    fun importFileForTest(path: String) {
        importMessage = null
        val names = PIPE.split(path)
        WeaponImport.importFiles(this, Array(names.size) { File(names[it]) })
    }

    fun importReloadForTest() {
        importMessage = null
        WeaponImport.reload(this)
    }

    fun lastImportForTest(): String? = WeaponImport.lastId

    fun importStylesForTest(id: String): String {
        val def = library.get(id) ?: return "no weapon $id"
        return "${def.name}: ${styleTag(def)}"
    }

    fun touchImportForTest(id: String): String {
        val folder = library.get(id)?.folder ?: return "no weapon $id"
        for (name in arrayOf("pixel.bbmodel", "pixel.json", "pixel.vox", "model.obj")) {
            val file = File(folder, name)
            if (file.isFile) {
                file.setLastModified(System.currentTimeMillis())
                return "touched $name"
            }
        }
        return "nothing to touch in ${folder.name}"
    }

    fun nameForTest(id: String): String = library.get(id)?.name ?: id

    fun categoryNameForTest(id: String): String = library.get(id)?.categoryName().orEmpty()

    fun hitForTest() {
        activeHand()?.hit()
    }

    fun flareForTest(): Float = ViewModels.lastFlareForTest

    fun importPartsForTest(id: String): String {
        val folder = library.get(id)?.folder ?: return "no weapon $id"
        return try {
            val manifest = String(Files.readAllBytes(File(folder, MANIFEST).toPath()), StandardCharsets.UTF_8)
            describeParts(JsonParser().parse(manifest).asJsonObject)
        } catch (e: IOException) {
            "can't read its weapon.json: $e"
        } catch (e: RuntimeException) {
            "can't read its weapon.json: $e"
        }
    }

    fun replaceImportForTest(id: String, path: String): String {
        val folder = library.get(id)?.folder
        val from = File(path)
        val kind = WeaponImport.kind(from.name)
        if (folder == null || kind == null || !from.isFile) {
            return "can't replace $id with $path"
        }
        return try {
            val to = File(folder, "pixel.$kind")
            Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
            to.setLastModified(System.currentTimeMillis())
            "replaced ${to.name} of ${folder.name} with ${from.name}"
        } catch (e: IOException) {
            "could not replace: $e"
        }
    }

    fun importMessageForTest(): String = (if (importError) "[error] " else "[ok] ") + importMessage

    fun importGripForTest(id: String, spec: String) {
        val def = library.get(id)
        val folder = def?.folder
        if (folder == null) {
            sayImport("No imported weapon $id", true)
            return
        }
        try {
            saveGrip(File(folder, MANIFEST), spec)
            sayImport("Saved the grip of ${def.name} ($spec)", false)
        } catch (e: IOException) {
            sayImport("Could not set the grip: $e", true)
        } catch (e: RuntimeException) {
            sayImport("Could not set the grip: $e", true)
        }
    }

    private fun saveGrip(manifest: File, spec: String) {
        val json = InputStreamReader(FileInputStream(manifest), StandardCharsets.UTF_8).use { JsonParser().parse(it).asJsonObject }
        val grip = json.getAsJsonObject("import")
        val turn = WeaponImport.floats(grip, "turn", 3)
        for (entry in COMMA.split(spec)) {
            val pair = EQUALS.split(entry, 2)
            when (pair[0]) {
                "along", "size" -> grip.addProperty(pair[0], pair[1].toFloat())
                "pitch" -> turn[0] = pair[1].toFloat()
                "spin" -> turn[1] = pair[1].toFloat()
                "roll" -> turn[2] = pair[1].toFloat()
                "hands" -> grip.addProperty("hands", pair[1].toInt())
                "set" -> grip.addProperty("set", pair[1])
            }
        }
        grip.add("turn", WeaponImport.array(*turn))
        WeaponImport.applyGrip(json)
        WeaponImport.write(manifest, json)
        library.reloadImported()
    }

    fun shimmerForTest(k: Float) {
        WeaponFx.testShimmer = k
    }

    fun memoryForTest(): String = String.format(
        Locale.ROOT,
        "%d weapon asset set(s) loaded, %.1f MB on the graphics card",
        WeaponAssets.loadedCount(),
        WeaponAssets.totalGpuBytes() / 1048576.0,
    )

    private class ImportFiles(val model: Boolean, val pixel: Boolean, val generated: Boolean) {
        companion object {
            fun of(folder: File): ImportFiles {
                val manifest = File(folder, "pixel" + File.separator + "pixel.json")
                val pixel = manifest.isFile
                val generated = pixel && PixelImport.madeFrom(manifest)?.startsWith("model.obj ") == true
                return ImportFiles(File(folder, "model.obj").isFile, pixel, generated)
            }
        }
    }

    companion object {
        private const val BOTH_STYLES = 0
        private const val PIXEL_ONLY = 1
        private const val HD_ONLY = 2
        private const val CARD_TEXTURE = 256
        private const val EDITOR_GUARD_NANOS = 1_200_000_000L
        private const val IN_OUT_SINE = 3
        private const val MANIFEST = "weapon.json"
        private val COMMA = Pattern.compile(",")
        private val COLON = Pattern.compile(":")
        private val EQUALS = Pattern.compile("=")
        private val PIPE = Pattern.compile("\\|")
        private val NUMBER = Regex("-?[0-9.]+")
        internal var maskPass = false
        internal var itemsAsThemselves = false
        internal var timingForTest = false
        internal var tagHoverForTest: String? = null
        private var forceSimpleForTest = false
        private var fpNanos = 0L
        private var fpMax = 0L
        private var tpNanos = 0L
        private var tpMax = 0L
        private var fpFrames = 0
        private var tpDraws = 0

        private fun importedStandIn(): WeaponDef {
            val json = JsonObject()
            json.addProperty("id", "imported")
            json.addProperty("name", "Imported")
            return WeaponDef.bundled(json, "weapons/imported/")
        }

        @JvmStatic
        internal fun seenKey(def: WeaponDef): String = "card.weapon.${def.id}"

        @JvmStatic
        internal fun showsNew(def: WeaponDef): Boolean = def.isNew && !MenuMemory.seen(seenKey(def))

        @JvmStatic
        internal fun ownUseAnimation(stack: ItemStack, def: WeaponDef?): Boolean {
            val action = stack.itemUseAction
            return action == EnumAction.EAT || action == EnumAction.DRINK || action == EnumAction.BOW && (def == null || !def.isBow())
        }

        private fun usingOwnAnimation(player: EntityPlayerSP, stack: ItemStack?, def: WeaponDef): Boolean {
            if (stack == null) {
                return false
            }
            if (stack.item is ItemFishingRod && player.fishEntity != null) {
                return true
            }
            return player.itemInUseCount > 0 && ownUseAnimation(stack, def)
        }

        private fun checkReport(defs: List<WeaponDef>): List<String> {
            val lines = ArrayList<String>()
            var ok = 0
            var noPixel = 0
            for (def in defs) {
                val r = WeaponCheck.check(def)
                if (r.problems.isEmpty()) {
                    ok++
                    lines.add(
                        String.format(
                            Locale.ROOT,
                            "\u00a7a\u2714 \u00a7f%s\u00a77: HD and Pixelated OK (%d / %d triangles, built in %.1f ms)",
                            def.name,
                            r.triangles,
                            r.farTriangles,
                            r.buildMs,
                        ),
                    )
                    continue
                }
                if (!r.hasPixel) {
                    noPixel++
                }
                lines.add("\u00a7c\u2718 \u00a7f${def.name}\u00a77: ${r.problems.joinToString("; ")}")
            }
            lines.add(
                if (ok == defs.size) {
                    "\u00a7aWeapons: $ok weapons x 2 styles OK"
                } else {
                    "\u00a7eWeapons: $ok of ${defs.size} weapons OK in both styles" + (if (noPixel > 0) " ($noPixel without a Pixelated variant)" else "")
                },
            )
            return lines
        }

        private fun members(json: JsonObject, key: String): Set<Map.Entry<String, JsonElement>> {
            val e = json.get(key)
            return if (e == null || !e.isJsonObject) emptySet() else e.asJsonObject.entrySet()
        }

        private fun describeParts(json: JsonObject): String {
            val text = StringBuilder("parts")
            for ((name, _) in members(json, "parts")) {
                text.append(' ').append(name)
            }
            text.append("; pivots")
            for ((name, pivot) in members(json, "pivots")) {
                text.append(' ').append(name)
                if (pivot.isJsonObject && pivot.asJsonObject.has("origin")) {
                    text.append(pivot.asJsonObject.get("origin"))
                }
            }
            return text.toString()
        }

        @JvmStatic
        internal fun noteFirstPerson(nanos: Long) {
            fpNanos += nanos
            fpMax = max(fpMax, nanos)
            fpFrames++
        }

        @JvmStatic
        internal fun noteThirdPerson(nanos: Long) {
            tpNanos += nanos
            tpMax = max(tpMax, nanos)
            tpDraws++
        }

        @JvmStatic
        internal fun simpleShading(): Boolean = OptiFineCompat.shadersActive() || forceSimpleForTest
    }
}
