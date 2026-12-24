/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import net.minecraft.client.renderer.texture.AbstractTexture
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.client.resources.IResourceManager

internal class SkinTexture(
    private var pixels: IntArray?,
    private val size: Int,
) : AbstractTexture() {
    override fun loadTexture(manager: IResourceManager?) {
        val p = pixels ?: return
        val id = getGlTextureId()
        TextureUtil.allocateTexture(id, size, size)
        TextureUtil.uploadTexture(id, p, size, size)
        pixels = null
    }
}
