/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark.music

import xyz.zywl.visuals.media.Song

internal class MusicView(@JvmField val covers: CoverTexture) {
    @JvmField val motion = MusicMotion()
    @JvmField val colors = MusicColors(covers)
    @JvmField var song: Song? = null
}
