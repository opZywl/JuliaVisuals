/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import java.util.function.Function
import xyz.zywl.visuals.setting.Displayable

enum class AmbientStyle(
    private val displayName: String,
    private val description: String,
    @JvmField val key: String,
    private val factory: Function<AmbienceModule, AmbientStyleBase>
) : Displayable {
    WIND("Wind", "Glowing streaks ride the wind; some curl into loops", "wind", Function(::WindStyle)),
    COMET_SPARKS("Comet Sparks", "Sparks dart on curved paths with comet tails", "comets", Function(::CometSparksStyle)),
    SNOWFALL("Snowfall", "Flakes drift down, land and melt away", "snow", Function(::SnowfallStyle)),
    WIRE_CRYSTALS("Wire Crystals", "Glowing wireframe crystals tumble in the air", "crystals", Function(::WireCrystalsStyle)),
    CIRCUIT_LINES("Circuit Lines", "Circuit traces rise with running data pulses", "circuits", Function(::CircuitLinesStyle)),
    FIREFLIES("Fireflies", "Glowing orbs wander and blink softly", "fireflies", Function(::FirefliesStyle)),
    EMBERS("Embers", "Hot specks rise, flicker and cool", "embers", Function(::EmbersStyle)),
    BOKEH("Bokeh Orbs", "Soft out-of-focus discs of light", "bokeh", Function(::BokehStyle)),
    PETALS("Petals & Leaves", "Petals or leaves flutter down and settle", "petals", Function(::PetalsStyle)),
    PLEXUS("Plexus", "A shifting web of glowing points and lines", "plexus", Function(::PlexusStyle)),
    GROUND_MIST("Ground Mist", "Soft mist rolls over the ground", "mist", Function(::GroundMistStyle)),
    AURORA("Aurora", "Curtains of light wave in the night sky", "aurora", Function(::AuroraStyle));

    override fun displayName(): String = displayName

    override fun description(): String = description

    fun key(): String = key

    @JvmName("create")
    internal fun create(module: AmbienceModule): AmbientStyleBase = factory.apply(module)
}
