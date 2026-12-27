/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import xyz.zywl.visuals.setting.Displayable

enum class PlayerSource(private val label: String, private val details: String) : Displayable {
    SPOTIFY_FIRST("Spotify first", "Spotify when it is playing; otherwise whatever else plays music or video"),
    SPOTIFY("Only Spotify", "Only Spotify; other players and browsers never show up"),
    CURRENT("Any player", "The player Windows shows in its own media controls");

    override fun displayName(): String = label

    override fun description(): String = details

    companion object {
        @JvmStatic
        internal fun pick(apps: List<String>, playing: List<Boolean>, source: PlayerSource, current: String?): Int {
            val spotify = apps.indices.filter { PlayerNames.isSpotify(apps[it]) }
            val mine = spotify.firstOrNull { playing[it] } ?: spotify.firstOrNull() ?: -1
            return when (source) {
                SPOTIFY -> mine
                CURRENT -> apps.indexOf(current).takeIf { it >= 0 } ?: apps.indices.firstOrNull { playing[it] } ?: if (apps.isEmpty()) -1 else 0
                SPOTIFY_FIRST -> if (mine >= 0 && playing[mine]) mine else apps.indices.firstOrNull { playing[it] } ?: if (mine >= 0) mine else if (apps.isEmpty()) -1 else 0
            }
        }
    }
}

internal enum class PlayerCommand(@JvmField val slot: Int) {
    TOGGLE(20),
    NEXT(16),
    PREVIOUS(17),
    SEEK(24)
}
