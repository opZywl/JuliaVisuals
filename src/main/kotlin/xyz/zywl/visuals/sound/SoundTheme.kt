/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.sound

import xyz.zywl.visuals.setting.Displayable
import java.util.Locale

enum class SoundTheme(private val displayName: String, private val description: String) : Displayable {
    SOFT("Soft", "Warm, rounded plops and chimes"),
    GLASS("Glass", "Bright crystal pings and bells"),
    MINIMAL("Minimal", "Tiny dry clicks"),
    CREAMY("Creamy", "Deep, soft keystrokes, like creamy mechanical switches");

    override fun displayName(): String = displayName

    override fun description(): String = description

    fun dir(): String = name.lowercase(Locale.ROOT)
}
