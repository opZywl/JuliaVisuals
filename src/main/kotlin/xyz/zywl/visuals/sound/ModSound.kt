/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.sound

import net.minecraft.client.Minecraft
import net.minecraft.client.audio.ISound
import net.minecraft.client.audio.PositionedSound
import net.minecraft.util.ResourceLocation

internal class ModSound(location: ResourceLocation, volume: Float, pitch: Float, @JvmField val menu: Boolean) : PositionedSound(location) {
    init {
        this.volume = volume
        this.pitch = pitch
        this.repeat = false
        this.repeatDelay = 0
        this.attenuationType = ISound.AttenuationType.NONE
        val view = Minecraft.getMinecraft().renderViewEntity
        if (view != null) {
            this.xPosF = view.posX.toFloat()
            this.yPosF = (view.posY + view.eyeHeight.toDouble()).toFloat()
            this.zPosF = view.posZ.toFloat()
        }
    }
}
