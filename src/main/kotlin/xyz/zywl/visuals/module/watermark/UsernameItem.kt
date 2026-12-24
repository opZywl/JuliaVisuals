/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.module.watermark.IslandIcons.Icon
import xyz.zywl.visuals.setting.BooleanSetting

internal class UsernameItem(wm: WaterMarkModule) :
    IslandItem(wm, "user", "Username", "Your player head and name.", Icon.APP) {
    @JvmField val head = option(BooleanSetting("user.head", "Show Head", "Your player head before the name.", true))
    private var displayName = ""
    private var nameW = 0.0f
    private var measuredPx = 0
    private var measuredName: String? = null
    private var skin = 0

    override fun tick() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        displayName = if (player != null) player.name else mc.session.username
        skin = if (head.get()) skinTexture() else 0
    }

    override fun panelValue(): String = displayName

    override fun panelDescription(): String = "Your name and head"

    private fun headSize(s: IslandStyle): Float = Math.round(s.icon * 1.25f).toFloat()

    override fun measure(d: IslandDraw, s: IslandStyle): Float {
        val px = d.pixels(s.font)
        if (px != measuredPx || displayName != measuredName) {
            measuredPx = px
            measuredName = displayName
            nameW = d.width(false, s.font, displayName)
        }
        return (if (head.get()) headSize(s) + s.gap else 0.0f) + nameW
    }

    override fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float) {
        var cursor = x
        if (head.get()) {
            val size = headSize(s)
            val texture = skin
            if (texture > 0) {
                val y = cy - size / 2.0f
                val r = size * 0.24f
                d.roundedImage(texture, cursor, y, size, size, r, 0.125f, 0.125f, 0.25f, 0.25f, -1)
                d.roundedImage(texture, cursor, y, size, size, r, 0.625f, 0.125f, 0.75f, 0.25f, -1)
            }
            cursor += size + s.gap
        }
        d.textMiddle(false, s.font, displayName, cursor, cy, s.text)
    }

    override fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean {
        hit.set(
            this, x - s.pad, cy - s.height / 2.0f, measure(wm.draw(), s) + s.pad * 2.0f, s.height, 0,
            "Signed in as $displayName", false
        )
        return true
    }

    companion object {
        private fun skinTexture(): Int {
            val mc = Minecraft.getMinecraft()
            val loc = SkinHooks.ownSkin()
            val textures = mc.textureManager
            var texture = textures.getTexture(loc)
            if (texture == null) {
                textures.bindTexture(loc)
                texture = textures.getTexture(loc)
            }
            return texture?.glTextureId ?: 0
        }
    }
}
