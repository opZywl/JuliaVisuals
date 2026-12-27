/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.setting.Displayable

enum class ShotStyle(@JvmField val trail: TrailStyle?) : Displayable {
    SAME(null),
    RIBBON(TrailStyle.RIBBON),
    COMET(TrailStyle.COMET),
    EMBERS(TrailStyle.EMBERS),
    SMOKE(TrailStyle.SMOKE),
    LIGHT_WALL(TrailStyle.LIGHT_WALL),
    HELIX(TrailStyle.HELIX),
    LIGHTNING(TrailStyle.LIGHTNING),
    STARDUST(TrailStyle.STARDUST),
    SPEED_LINES(TrailStyle.SPEED_LINES),
    ICONS(TrailStyle.ICONS),
    BRUSHSTROKE(TrailStyle.BRUSHSTROKE),
    PAPER_TRAIL(TrailStyle.PAPER_TRAIL),
    DATAMOSH(TrailStyle.DATAMOSH),
    MERCURY(TrailStyle.MERCURY),
    WRAITH(TrailStyle.WRAITH),
    COGS(TrailStyle.COGS),
    CARD_TRAIL(TrailStyle.CARD_TRAIL),
    DOODLE_LINE(TrailStyle.DOODLE_LINE),
    GILDED_CHAIN(TrailStyle.GILDED_CHAIN),
    CARTOON_DUST(TrailStyle.CARTOON_DUST);

    override fun displayName(): String = trail?.displayName() ?: "Same as Mine"

    override fun description(): String = trail?.description() ?: "Your shots leave the same trail as you"

    override fun keywords(): Array<String>? = trail?.keywords()
}
