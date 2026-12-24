/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import java.util.function.Function
import xyz.zywl.visuals.module.trails.styles.AfterimageStyle
import xyz.zywl.visuals.module.trails.styles.BrushstrokeStyle
import xyz.zywl.visuals.module.trails.styles.CardTrailStyle
import xyz.zywl.visuals.module.trails.styles.CartoonDustStyle
import xyz.zywl.visuals.module.trails.styles.CogsStyle
import xyz.zywl.visuals.module.trails.styles.CometStyle
import xyz.zywl.visuals.module.trails.styles.DatamoshStyle
import xyz.zywl.visuals.module.trails.styles.DoodleLineStyle
import xyz.zywl.visuals.module.trails.styles.EmbersStyle
import xyz.zywl.visuals.module.trails.styles.FootprintsStyle
import xyz.zywl.visuals.module.trails.styles.GildedChainStyle
import xyz.zywl.visuals.module.trails.styles.HelixStyle
import xyz.zywl.visuals.module.trails.styles.IconsStyle
import xyz.zywl.visuals.module.trails.styles.LightWallStyle
import xyz.zywl.visuals.module.trails.styles.LightningStyle
import xyz.zywl.visuals.module.trails.styles.MercuryStyle
import xyz.zywl.visuals.module.trails.styles.PaperTrailStyle
import xyz.zywl.visuals.module.trails.styles.RibbonStyle
import xyz.zywl.visuals.module.trails.styles.RosePathStyle
import xyz.zywl.visuals.module.trails.styles.SmokeStyle
import xyz.zywl.visuals.module.trails.styles.SpeedLinesStyle
import xyz.zywl.visuals.module.trails.styles.StainedGlassStyle
import xyz.zywl.visuals.module.trails.styles.StardustStyle
import xyz.zywl.visuals.module.trails.styles.WraithStyle
import xyz.zywl.visuals.setting.Displayable

enum class TrailStyle(
    private val displayName: String,
    private val description: String,
    private val path: Boolean,
    private val isNew: Boolean,
    private val factory: Function<TrailsModule, TrailStyleBase>,
    private vararg val keywords: String
) : Displayable {
    RIBBON("Ribbon", "A smooth band of light flowing behind you", true, Function(::RibbonStyle)),
    COMET("Comet", "A bright orb with a long tail of light", true, Function(::CometStyle)),
    FOOTPRINTS("Footprints", "Glowing prints where each foot lands", false, Function(::FootprintsStyle)),
    AFTERIMAGE("Afterimage", "Speed ghosts of your body left behind as you run", false, Function(::AfterimageStyle)),
    EMBERS("Embers", "Sparks, embers or flames left behind your feet", false, Function(::EmbersStyle)),
    SMOKE("Smoke", "Soft puffs that rise, drift with the wind and fade", false, Function(::SmokeStyle)),
    LIGHT_WALL("Light Wall", "A light-cycle wall standing on the ground along your path", true, Function(::LightWallStyle)),
    HELIX("Helix", "Orbs circle your waist and twist into glowing strands", true, Function(::HelixStyle)),
    LIGHTNING("Lightning", "Jagged electric arcs crackling along your path", true, Function(::LightningStyle)),
    STARDUST("Stardust", "A cosmic ribbon of drifting nebula and twinkling stars", true, Function(::StardustStyle)),
    SPEED_LINES("Speed Lines", "Anime motion lines streaming back as you sprint", false, Function(::SpeedLinesStyle)),
    ICONS("Icons", "Hearts, stars or notes pop out and float away", false, Function(::IconsStyle)),
    ROSE_PATH("Rose Path", "A thorny vine with roses growing along the ground", true, true, Function(::RosePathStyle), "roses", "vines", "thorns", "bramble", "gothic", "path"),
    BRUSHSTROKE("Brushstroke", "One long calligraphic stroke of ink", true, true, Function(::BrushstrokeStyle), "ink", "brush", "stroke", "calligraphy", "sumi-e", "japanese"),
    PAPER_TRAIL("Paper Trail", "Paper planes, cranes, stars and confetti flutter off behind you", false, true, Function(::PaperTrailStyle), "paper", "origami", "planes", "cranes", "confetti", "pastel", "cute"),
    STAINED_GLASS("Stained Glass", "A low wall of stained glass rising along your path", true, true, Function(::StainedGlassStyle), "stained glass", "mosaic", "cathedral", "glass", "wall", "gothic"),
    DATAMOSH("Datamosh", "A smear of corrupted video: pixel-sorted bars of color", true, true, Function(::DatamoshStyle), "glitch", "datamosh", "pixel sort", "rgb", "digital", "cyber", "vaporwave"),
    MERCURY("Mercury", "Drops of liquid chrome that merge, splash and ripple", false, true, Function(::MercuryStyle), "chrome", "mercury", "liquid", "metal", "drops", "y2k"),
    WRAITH("Wraith", "Smoke tendrils streaming like a tattered cloak", true, true, Function(::WraithStyle), "shadow", "smoke", "wraith", "dark", "cloak", "tendrils", "embers"),
    COGS("Cogs", "Little brass gears spinning out in meshing clusters", false, true, Function(::CogsStyle), "clockwork", "gears", "cogs", "brass", "steampunk"),
    CARD_TRAIL("Card Trail", "Tarot cards dealt behind you, floating and turning", false, true, Function(::CardTrailStyle), "tarot", "cards", "deck", "occult", "mystic", "arcana"),
    DOODLE_LINE("Doodle Line", "A hand-drawn line that wobbles and boils, with doodles along it", true, true, Function(::DoodleLineStyle), "doodle", "sketch", "pencil", "marker", "chalk", "drawing", "line"),
    GILDED_CHAIN("Gilded Chain", "A golden chain strung along your path", true, true, Function(::GildedChainStyle), "chain", "chains", "gold", "gilded", "links"),
    CARTOON_DUST("Cartoon Dust", "Comic dust clouds puffing out behind your feet", false, true, Function(::CartoonDustStyle), "comic", "cartoon", "dust", "clouds", "puff", "run");

    constructor(
        displayName: String,
        description: String,
        path: Boolean,
        factory: Function<TrailsModule, TrailStyleBase>
    ) : this(displayName, description, path, false, factory)

    override fun keywords(): Array<String>? = if (keywords.isEmpty()) null else arrayOf(*keywords)

    override fun isNew(): Boolean = isNew

    override fun displayName(): String = displayName

    override fun description(): String = description

    override fun tag(): String = if (path) "PATH" else "EMITTER"

    fun isPath(): Boolean = path

    @JvmName("create")
    internal fun create(module: TrailsModule): TrailStyleBase = factory.apply(module)
}
