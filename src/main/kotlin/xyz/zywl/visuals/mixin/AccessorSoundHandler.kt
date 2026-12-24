/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.mixin

import net.minecraft.client.audio.SoundHandler
import net.minecraft.client.audio.SoundRegistry

object AccessorSoundHandler {
    private val SND_REGISTRY = Access.field(SoundHandler::class.java, "sndRegistry", "field_147697_e")

    @JvmStatic
    fun getFvSoundRegistry(handler: SoundHandler?): SoundRegistry? = SND_REGISTRY?.let { Access.get(it, handler) as SoundRegistry? }
}
