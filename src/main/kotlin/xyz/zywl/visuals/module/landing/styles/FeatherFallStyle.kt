/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.landing.styles

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.module.landing.LandingFx
import xyz.zywl.visuals.module.landing.LandingImpactModule
import xyz.zywl.visuals.module.landing.LandingStyle
import xyz.zywl.visuals.module.landing.LandingStyleBase
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class FeatherFallStyle(module: LandingImpactModule) : LandingStyleBase(
    module,
    LandingStyle.FEATHER_FALL,
    1.8f,
    2.0f,
    ColorSetting("feathers.color", "Color", "Color of the pieces (gradient: a random mix per piece).", 0xFFF3E9FF.toInt()),
) {
    @JvmField
    val piece: ModeSetting<Piece> = setting(ModeSetting("feathers.piece", "Pieces", "What flutters down.", Piece::class.java, Piece.FEATHERS))

    @JvmField
    val count: SliderSetting = setting(SliderSetting("feathers.count", "Count", "How many pieces.", 6.0, 20.0, 11.0, 1.0))

    private val rng = Rng()

    private fun texture(): Int = when (piece.get()) {
        Piece.PETALS -> Textures.PETAL
        Piece.LEAVES -> Textures.LEAF
        Piece.SNOWFLAKES -> Textures.SNOWFLAKE
        else -> Textures.FEATHER
    }

    override fun start(fx: LandingFx) {
        rng.seed(fx.seed)
        val n = fx.count(count.getFloat() * (if (fx.lod) 0.5f else 1.0f))
        val tex = texture()
        for (i in 0 until n) {
            val ang = TWO_PI * (i.toDouble() + rng.next().toDouble() * 0.8) / n.toDouble()
            val out = rng.range(1.4f, 2.8f) * sqrt(fx.size)
            val s = rng.range(0.34f, 0.46f) * sqrt(fx.size)
            val ax = -sin(ang)
            val az = cos(ang)
            fx.particles.spawn(
                9, fx.x() + cos(ang) * 0.2, fx.y() + rng.range(0.15f, 0.45f).toDouble(), fx.z() + sin(ang) * 0.2,
                cos(ang).toFloat() * out, rng.range(2.2f, 3.6f), sin(ang).toFloat() * out,
                fx.seconds(rng.range(1.6f, 1.9f)), s,
            ).gravity(2.6f).drag(2.9f).axis(ax.toFloat(), 0.0f, az.toFloat()).spin(rng.next() * 6.28f, rng.signed() * 2.0f)
                .sway(rng.range(0.35f, 0.6f), rng.next() * 6.28f).texture(tex).color(color, rng.next()).alpha(0.95f * fx.opacity)
                .fade(0.02f, 0.72f).flags(4).ground(fx.y() + 0.02, 0, 0.0f)
        }
    }

    enum class Piece(private val label: String, private val details: String) : Displayable {
        FEATHERS("Feathers", "Soft feathers"),
        PETALS("Petals", "Blossom petals"),
        LEAVES("Leaves", "Leaves"),
        SNOWFLAKES("Snowflakes", "Snowflakes"),
        ;

        override fun displayName(): String = label

        override fun description(): String = details
    }
}
