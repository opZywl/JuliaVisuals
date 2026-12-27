/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui.layout

internal object Plans {
    @JvmStatic
    fun of(moduleId: String?): Plan? = when (moduleId) {
        "target_aura" -> targetAura()
        "hit_effect" -> hitEffect()
        "kill_effects" -> killEffects()
        "landing_impact" -> landingImpact()
        "trails" -> trails()
        "particles" -> particles()
        "weapons" -> weapons()
        "glow" -> glow()
        "ambience" -> ambience()
        "dynamic_skies" -> skies()
        "motion_blur" -> motionBlur()
        "watermark" -> waterMark()
        "ui" -> ui()
        "misc" -> misc()
        "cosmetics" -> cosmetics()
        "block_outline" -> blockOutline()
        else -> null
    }

    @JvmStatic
    private fun misc(): Plan {
        val p = Plan()
        val skins = p.tab("skins", "Skins", "Change your skin without leaving the game: add PNG skins (HD too) and keep a library. Only on your screen: other players keep seeing your account's skin.")
        skins.main().add("skin.enabled", "skin.current", "skin.back")
        skins.feature("Add skins").add("skin.add")
        skins.feature("Library").add("skin.library")
        skins.feature("Quick switch").add("skin.wheelKey", "skin.nextKey", "skin.prevKey", "skin.notify")
        skins.advanced().add("skin.autoModel", "*")
        p.data("skin.worn", "the skin picked in the library (its cards)").data("skin.sort", "the library's Sort").data("skin.favoritesFirst", "the library's \u2605 First")
        p.tab("saturation", "Saturation", "How colorful the world looks: saturation, contrast and vibrance. Only on your screen.").headerless().main().add("sat.preview", "sat.enabled", "sat.looks", "sat.dimension", "sat.saturation", "sat.contrast", "sat.vibrance", "sat.overworld.*", "sat.nether.*", "sat.end.*", "sat.applyTo", "sat.perDimension", "sat.toggleKey", "sat.transition", "*")
        p.notSwitch("sat.perDimension").notSwitch("sat.dimension")
        val dims = arrayOf(arrayOf("overworld", "Overworld"), arrayOf("nether", "Nether"), arrayOf("end", "End"))
        val values = arrayOf(arrayOf("saturation", "Saturation"), arrayOf("contrast", "Contrast"), arrayOf("vibrance", "Vibrance"))
        for (d in dims) {
            for (v in values) {
                p.label("sat." + d[0] + "." + v[0], d[1] + " " + v[1])
            }
        }
        p.tab("fullbright", "Fullbright", "Lights up everything, at night and in caves. Only on your screen: your Brightness setting never changes.").headerless().main().add("fullbright.enabled", "fullbright.strength", "fullbright.toggleKey", "*")
        p.tab("time", "Time Changer", "The time of day you see: the sky, the sun and moon, the stars and the light. Only on your screen, in the Overworld.").headerless().main().add("time.enabled", "time.clock", "time.presets", "time.smooth", "*")
        p.tab("weather", "Weather Changer", "The weather you see: clear, rain, a thunderstorm or snow. Only on your screen, in the Overworld.").headerless().main().add("weather.enabled", "weather.type", "weather.strength", "weather.smooth", "*")
        p.notSwitch("weather.type")
        p.tab("armor", "Hide armor", "Hide pieces of armor, yours and other players'. Only the look: the armor still counts.").headerless().main().add("armor.enabled", "armor", "armor.heads", "*")
        p.tab("hurt", "Hurtcam", "How much the camera shakes and tilts when you take damage.").headerless().main().add("hurt.enabled", "hurtShake", "*")
        p.data("armor.me.*", "the Hide Armor grid's cells (yours)").data("armor.others.*", "the Hide Armor grid's cells (other players')")
        return p
    }

    @JvmStatic
    private fun cosmetics(): Plan {
        val p = Plan()
        val tabs = arrayOf(
            arrayOf("wings", "Wings", "Wings on your back: they beat, open as you fall and fold as you sneak. Only you see them."),
            arrayOf("glasses", "Glasses", "Glasses on your face, with light that crosses the lenses. Only you see them."),
            arrayOf("halos", "Halos", "Halos, crowns, horns and more on your head. Only you see them."),
            arrayOf("capes", "Capes", "Capes with real cloth that moves with you. Only you see them."),
        )
        for ((id, name, about) in tabs) {
            val tab = p.tab(id, name, about)
            tab.main().add("$id.enabled", "$id.style")
            tab.colors().add("*:color", "$id.signatureColors", "*.material", "*.finish")
            tab.size().add("$id.size", "$id.width", "$id.spread", "$id.height", "$id.tilt")
            tab.motion().add("$id.speed", "$id.strength", "$id.wind", "$id.reflection", "$id.reflectionSpeed", "$id.slide")
            tab.options().add("$id.glow", "*")
        }
        val shared = p.tab("shared", "Shared", "Shared by everything you wear: how it moves, the light it takes and where it shows.")
        shared.main().add("reacts", "loose")
        shared.`when`().add("inventory", "hideCape")
        shared.advanced().add("matchLighting", "minBrightness", "*")
        p.notSwitch("*.style")
        return p
    }

    @JvmStatic
    private fun blockOutline(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style")
        s.colors().add("*:color", "signatureColors")
        s.size().add("*.thickness", "*.glow", "*.fill", "faces", "opacity")
        s.motion().add("*.speed", "between", "slide")
        s.`when`().add("breaking", "burst", "join")
        s.options().add("*")
        return p
    }

    @JvmStatic
    private fun targetAura(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("effect")
        s.colors().add("*:color", "signatureColors", "*.material", "*.finish")
        s.size().add("*.size", "*.intensity", "range")
        s.motion().add("*.speed", "linger", "fadeIn", "fadeOut")
        s.`when`().add("aimTolerance", "ignoreTeammates", "ignoreNpcs")
        s.options().add("*")
        s.advanced().add("keepVisible", "keepVisible.opacity", "keepVisible.dark", "matchLighting", "minBrightness", "nightVisibility")
        return p
    }

    @JvmStatic
    private fun hitEffect(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style")
        s.colors().add("*:color", "signatureColors", "*.material", "*.finish", "bodyTint")
        s.size().add("size", "opacity", "density", "closeRange")
        s.motion().add("duration", "speed", "follow")
        s.`when`().add("trigger", "critBoost", "ignoreTeammates", "alsoOnMobs", "again", "maxPerTarget")
        s.options().add("*")
        s.advanced().add("keepVisible", "keepVisible.opacity", "matchLighting", "minBrightness", "nightVisibility")
        return p
    }

    @JvmStatic
    private fun killEffects(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style", "randomStyle")
        s.colors().add("*:color", "signatureColors", "*.material", "*.finish", "particleStyle")
        s.size().add("size", "intensity", "opacity", "glow")
        s.motion().add("speed", "linger", "bodyEnd")
        s.`when`().add("showFor", "critBoost")
        s.options().add("*")
        s.feature("Add-ons").add("marker", "islandNotice", "slowmo", "pulse")
        s.advanced().add("detectDeath", "detectChat", "detectVanish", "credit", "replaceHit", "maxEffects", "showArmor", "showItem", "showCape", "matchLighting", "minBrightness", "nightVisibility", "testCrit")
        p.label("replaceHit", "Replace Hit Effect on the Killing Blow")
        return p
    }

    @JvmStatic
    private fun landingImpact(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style", "trigger", "*:color", "signatureColors", "*.material", "*.finish")
        s.size().add("size", "opacity", "density", "scaleWithFall")
        s.motion().add("duration", "speed")
        s.`when`().add("showFor", "firstPerson")
        s.options().add("*")
        s.advanced().add("conform", "maxEffects", "matchLighting", "minBrightness", "nightVisibility", "dummyJumps")
        return p
    }

    @JvmStatic
    private fun trails(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("preview", "style", "combine")
        s.colors().add("*:color", "signatureColors", "*.material", "*.finish", "*.colorAlong", "otherColor")
        s.size().add("*.size", "*.length", "*.maxLength", "*.opacity", "*.glow", "*.density", "*.taper")
        s.motion().add("*.whenStop", "*.speedScaling", "*.smoothing", "*.fadeCurve", "*.animSpeed", "*.followWind")
        s.`when`().add("showFor", "maxDistance", "skipTeammates", "fairPlay", "movement", "minSpeed", "sneakDim", "firstPerson", "calm")
        s.options().add("*.anchor", "*")
        s.extras().add(">shots", "sprintBurst", "bubbles", "swingTrails")
        s.advanced().add("lighting", "matchLighting", "minBrightness", "nightVisibility", "nearFade", "maxPlayers", "detailOthers", "sampleSpacing", "curveDetail", "pieceCap")
        p.notSwitch("style")
        val shots = p.sub("shots", "Projectiles", "What you shoot and throw leaves a trail too: arrows, ender pearls, snowballs, potions and more.")
        shots.main().add("projectiles", "projectiles.style")
        shots.colors().add("projectiles.colors")
        shots.size().add("projectiles.size", "projectiles.length")
        shots.`when`().add("projectiles.kinds")
        p.label("projectiles.style", "Style").label("projectiles.colors", "Colors").label("projectiles.size", "Size").label("projectiles.length", "Length")
        p.data("move.*", "the Movement row's switches").data("*.on", "each style's on/off pill on its card (Combine Styles)")
        return p
    }

    @JvmStatic
    private fun particles(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("burstTest", "replaceWith")
        s.colors().add("swatches", "crit.color", "sharp.color", "colorScope", "glow")
        s.size().add("scale", "critMultiplier", "sharpMultiplier")
        s.motion().add("pulse.amount", "spin", "flicker.amount", "fadeOut")
        s.`when`().add("appearOn", "showCrit", "showSharp", "alwaysCrit", "alwaysSharp")
        s.feature("Custom images").add("library", "crit.images", "sharp.images", "images.square", "images.maxSize", "images.filtering")
        s.extras().add("fullbright", "smoothFiltering")
        s.advanced().add("closeFade", "ignoreParticleSetting", "maxGlowing")
        p.option("crit.imageScale", "crit.images").option("sharp.imageScale", "sharp.images")
        p.label("scale", "Size").label("scale.applies", "Size Applies To").label("glow", "Glow").label("glow.intensity", "Glow Strength")
        return p
    }

    @JvmStatic
    private fun weapons(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style", "categories", "rules", "cards", "preview")
        s.colors().add("*.style", "*.finish", "*.customBlade", "*.paint", "*.handleMaterial", "*.handleColor", "*.accent", "*.wear")
        s.size().add("*.sizeFirst", "*.sizeThird", "*.glow")
        s.motion().add("*.weaponMotion", "*.walkBob", "*.lookSway", "*.breathing", "*.sprintPose", "*.swingPattern", "*.trail", "*.strafeTilt", "*.jumpLand", "*.crouch", "*.hurt", "*.hitReaction", "*.fidgets", "*.vibration", ">inspects")
        s.`when`().add("otherPlayers", "icons", "dropped", "enchant")
        s.options().add("gripSetup", "*.editor", "*.placement", "*.fov", "*.leftHanded", "dualWield", "dualSwings", "*.leftWeapon", "wheel.key", ">wheel", "*.heatShimmer", "*.sound", "*")
        s.feature("Pixelated").add("pixel.effects", "pixel.glowStyle", "pixel.shading", "pixel.switchAnimation", "pixel.key", "pixel.autoPixelate")
        s.advanced().add("antiAliasing", "textureSize", "lodDistance", "draw", "blockHit", "emptyHand", "hideArms", "import")
        p.notSwitch("style").notSwitch("*.style")
        val inspects = p.sub("inspects", "Inspects", "The weapon's inspect animations, and when they play on their own.")
        inspects.main().add("*.inspects", "*.inspectOrder")
        inspects.motion().add("inspectSpeed", "motionBlur")
        inspects.`when`().add("autoInspect", "afterEquip", "keyAgain", "cancelOnDamage")
        val wheel = p.sub("wheel", "Weapon wheel", "A wheel in the middle of the screen for picking the weapon you hold: its slots, how it opens and how it looks.")
        wheel.main().add("wheel.try", "wheel.slots", "wheel.perPage")
        wheel.colors().add("wheel.theme")
        wheel.size().add("wheel.size", "wheel.hole", "wheel.gap")
        wheel.`when`().add("wheel.mode", "wheel.freezeCamera", "wheel.closeOnDamage")
        wheel.options().add("wheel.icons", "wheel.labels", "wheel.blur")
        return p
    }

    @JvmStatic
    private fun glow(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("preset")
        s.colors().add("color", "rim.colorMode", "inner.tint")
        s.size().add("rim.width", "rim.intensity", "halo.radius", "halo.intensity", "inner.glow", "render.opacity")
        s.motion().add("pulse.depth", "flicker.amount", "flow.amount", "shimmer")
        s.`when`().add("heldItems", "bareHand", "onlyFor", "overrides")
        s.extras().add("trail.length", "hitFlash", "targetBoost")
        s.advanced().add("render.blend", "render.quality", "rim.softness", "rim.hotCore", "halo.falloff", "halo.curve", "render.alphaCutoff")
        p.label("rim.width", "Rim Width").label("rim.intensity", "Rim Intensity").label("rim.softness", "Rim Softness").label("rim.hotCore", "Rim Hot Core").label("halo.radius", "Halo Radius").label("halo.intensity", "Halo Intensity").label("halo.falloff", "Halo Falloff").label("halo.curve", "Halo Curve").label("trail.length", "Trail").label("render.alphaCutoff", "Alpha Cutoff")
        return p
    }

    @JvmStatic
    private fun ambience(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("styles")
        s.size().add("distance", "totalCap")
        s.motion().add("windMode", "windStrength", "gustFrequency", "gustStrength", "turbulence")
        s.`when`().add("overworld", "nether", "end", "location", "calm")
        s.feature("Atmosphere").add("atmosphere")
        s.feature("Player wake").add("wake")
        s.advanced().add("hideUnderwater", "adaptive")
        val style = p.stylePages()
        style.main().add("*.preview")
        style.colors().add("*.color", "*.glow")
        style.size().add("*.size", "*.density", "*.opacity", "*.cap")
        style.motion().add("*.speed", "*.followWind")
        style.`when`().add("*.time", "*.distanceMode", "*.heightMin", "*.heightMax")
        style.options().add("*")
        p.label("totalCap", "Particle Cap").label("windMode", "Wind Direction").label("windStrength", "Wind Strength").label("*.glowIntensity", "Glow Strength")
        p.data("editing", "which style's page is open").data("*.on", "each style's on/off, on its card and its page's header")
        return p
    }

    @JvmStatic
    private fun skies(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style", "skyTools")
        s.colors().add("@Color")
        s.size().add("*.scale@Motion", "*.blend@Where", "*.opacity@Where")
        s.motion().add("*.speed@Motion", "*.rotation@Motion", "*.parallax@Motion", "*.fadeIn@Motion", "@Music")
        s.`when`().add("@When", "*.overworld@Where", "*.nether@Where", "*.end@Where", "*.weather@Sky Elements")
        s.options().add("*")
        s.feature("Sky elements").add("@Sky Elements")
        s.advanced().add("@Performance", "perServer", "hoverPreview")
        p.label("*.scale@Motion", "Size").label("*.speed@Motion", "Speed")
        p.data("serverStyles", "the sky picked on each server (Remember Per Server)")
        return p
    }

    @JvmStatic
    private fun motionBlur(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("style", "*.strength", "hybrid.trails")
        s.motion().add("fpsIndependent", "*.movement", "*.maxLength", "onlyTurning", "turnSpeed")
        s.`when`().add("firstPerson", "thirdPerson", "inMenus", "blurHand", "toggleKey")
        s.advanced().add("*.quality", "trailLook", "naturalLight", "matchRefresh", "precision", "debug")
        p.notSwitch("style")
        return p
    }

    @JvmStatic
    private fun waterMark(): Plan {
        val p = Plan()
        val s = p.main
        s.main().add("preview", "positionPicker", "offsetX", "offsetY", "scale")
        s.colors().add("opacity", "outline", "glass", "glint", "logoColor", "accent")
        s.feature("Modules").add("modules", "panelColumns", "panelLiveValues")
        s.motion().add("speed", "rolling")
        s.`when`().add("hideF3", "hideTab", "showInMenus")
        s.feature("Notifications").add("notifications")
        s.feature("Sounds").add("islandSounds")
        s.advanced().add("fontSize", "shadow", "icons", "separators", "gradients")
        p.sub("module:fv", "Julia", "How the Julia icon moves.").main().add("fv.*")
        p.sub("module:user", "Username", "Your name, with or without your head.").main().add("user.*")
        p.sub("module:server", "Server IP", "The server's address, or a label of your own.").main().add("server.*")
        p.sub("module:fps", "FPS", "Frames per second.").main().add("fps.*")
        p.sub("module:ping", "Ping", "Your ping to the server.").main().add("ping.*")
        p.sub("module:bps", "BPS", "How fast you move, in blocks per second.").main().add("bps.*")
        p.sub("module:xyz", "XYZ", "Your coordinates.").main().add("xyz.*")
        p.sub("module:system", "CPU & GPU", "How busy your computer is.").main().add("system.*")
        p.sub("module:time", "Local Time", "Your clock.").main().add("time.*")
        p.sub("module:weather", "Local Weather", "The weather where you are, or the game's.").main().add("weather.*", "@Weather")
        p.sub("module:text", "Custom Text", "A text of your own.").main().add("text.*")
        val music = p.sub("module:music", "Music", "The song Spotify is playing, with bars that follow its sound.")
        music.main().add("music.now", "music.look", "music.color", "music.tail")
        music.feature("Text").add("music.text", "music.room", "music.scroll", "music.time", "music.progress")
        music.feature("New song").add("music.news", "music.newsTime")
        music.feature("Player").add("music.source", "music.paused", "music.follow", "music.*")
        val discord = p.sub("module:discord", "Discord", "Your voice call and DM notifications, through Discord's app.")
        discord.main().add("@Discord")
        discord.feature("Notifications").add("@Discord Notifications")
        p.label("scale", "Size").label("speed", "Speed").label("opacity", "Background Opacity")
        p.data("item.*", "a module's switch, in the modules list").data("order", "the modules' order, kept by the modules list").data("position", "kept by the position picker")
        return p
    }

    @JvmStatic
    private fun ui(): Plan {
        val p = Plan()
        val crosshair = p.tab("crosshair", "Crosshair", "Your crosshair: its shape, color and how it reacts.")
        crosshair.main().add("crosshair.enabled", "crosshair.preview", "crosshair.show", "crosshair.style", "crosshair.profileName", "crosshair.profilesView")
        crosshair.colors().add("crosshair.color", "crosshair.shooterColors", "crosshair.outline", "crosshair.glow")
        crosshair.size().add("crosshair.size", "crosshair.thickness", "crosshair.gap", "crosshair.opacity", "crosshair.dot", "crosshair.sizeMode", "crosshair.pixelPerfect", "crosshair.blend")
        crosshair.motion().add("crosshair.rotation", "crosshair.spinSpeed", "crosshair.spinDirection", "crosshair.pulseAmount", "crosshair.pulseSpeed")
        crosshair.`when`().add("@Situational Crosshairs", "crosshair.thirdPerson", "crosshair.f3")
        crosshair.options().add("crosshair.segments", "crosshair.orbiters", ">fps")
        crosshair.feature("Hit markers").add("@Hit Markers")
        crosshair.feature("Reactions").add("@Reactions", "*")
        val fps = p.sub("fps", "FPS Builder", "Build the crosshair from lines: inner and outer lines, their sides, and a split.", crosshair)
        fps.feature("Inner lines").add("@FPS Builder \u00b7 Inner Lines")
        fps.feature("Outer lines").add("@FPS Builder \u00b7 Outer Lines")
        fps.feature("Lines").add("@FPS Builder \u00b7 Lines")
        fps.feature("Split").add("@FPS Builder \u00b7 Split")
        val scoreboard = p.tab("scoreboard", "Scoreboard", "The sidebar scoreboard: its panel, title and lines.")
        scoreboard.main().add("scoreboard.enabled", "scoreboard.preview", "scoreboard.style")
        scoreboard.colors().add("scoreboard.background", "scoreboard.look", "scoreboard.numbers")
        scoreboard.size().add("scoreboard.scale", "scoreboard.padding", "scoreboard.spacing")
        scoreboard.feature("Title").add("@Title")
        scoreboard.feature("Hide lines").add("@Hide Lines")
        scoreboard.extras().add("scoreboard.font", "scoreboard.shadow", "scoreboard.align", "scoreboard.animate", "*")
        val tab = p.tab("tab", "Tab", "The player list: its panel, heads, ping and scores.")
        tab.main().add("tab.enabled", "tab.preview", "tab.style")
        tab.colors().add("tab.background", "tab.look", "tab.alternate", "tab.highlightMe")
        tab.feature("Player heads").add("@Player Heads")
        tab.extras().add("tab.font", "tab.shadow", "tab.scores", "tab.headerFooter", "tab.ping", "tab.animate", "*")
        val chat = p.tab("chat", "Chat", "The chat: its box, typing bar, size and messages.")
        chat.main().add("chat.enabled", "chat.preview", "chat.style")
        chat.colors().add("chat.background", "chat.look", "chat.typingBar", "chat.scrollbar")
        chat.size().add("chat.width", "chat.heightClosed", "chat.heightOpen", "chat.scale", "chat.spacing")
        chat.extras().add("chat.timestamps", "chat.stack", "chat.mentions", "chat.newPill", "chat.font", "chat.shadow", "chat.animate", "*")
        val nametag = p.tab("nametag", "Nametag", "Names over players: your name's color, their backgrounds and font.")
        nametag.main().add("nametag.enabled", "nametag.preview")
        nametag.colors().add("nametag.nameColor", "nametag.shimmer", "nametag.alsoTabChat", "nametag.glow")
        nametag.`when`().add("nametag.showOwn", "nametag.holograms")
        nametag.feature("Background").add("@Background")
        nametag.extras().add("nametag.size", "nametag.font", "nametag.shadow", "*")
        val itemHud = p.tab("itemhud", "Item HUD", "The hotbar, hearts, hunger, armor and XP.")
        itemHud.main().add("itemhud.enabled", "itemhud.preview", "itemhud.style", "itemhud.layout")
        itemHud.colors().add("itemhud.opacity", "itemhud.look", "itemhud.glint", "itemhud.heartColor", "itemhud.foodColor", "itemhud.armorColor", "itemhud.airColor", "itemhud.selectionGlow", "itemhud.dividers")
        itemHud.size().add("itemhud.scale", "itemhud.barsScale")
        itemHud.motion().add("itemhud.animate", "itemhud.instant", "itemhud.lift", "itemhud.shake")
        itemHud.`when`().add("@Hide")
        itemHud.feature("Icons").add("@Icons")
        itemHud.extras().add("itemhud.xp", "itemhud.counts", "itemhud.durability", "itemhud.itemName", "*")
        val look = p.tab("look", "Shared look", "Shared by every mini section: the themed look, the glint and the animations.")
        look.main().add("lookPreview", "glintSync", "animations", "*")
        p.notSwitch("*.style")
        p.label("scoreboard.scale", "Size").label("animationSpeed", "Speed")
        p.data("tabs", "the row of tabs under the page's header").data("quick", "the page header's Apply mod theme to all and Back to vanilla").data("crosshair.defs", "the crosshairs themselves, edited by the controls above").data("crosshair.profiles", "the saved crosshair profiles (Profiles)").data("scoreboard.rules", "the hidden lines (Hide lines)").data("*.position", "where Move HUD put it").data("itemhud.barsPosition", "where Move HUD put the hearts and hunger").data("chat.input", "Themed Input Line from before 1.32.0 (off becomes Typing Bar: Full width)").data("chat.sizeTaken", "whether Width and the heights started from Minecraft's chat settings")
        return p
    }
}
