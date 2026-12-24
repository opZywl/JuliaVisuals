/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import com.mojang.authlib.GameProfile
import java.util.UUID
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.util.ResourceLocation

/** Local cosmetic override and the account skin used by the preview. */
object SkinHooks {
    private const val DEFAULT = "default"
    private const val SLIM = "slim"
    private var worn: ResourceLocation? = null
    private var wornType = DEFAULT
    private var originalSkinLookupDepth = 0
    private var alsoWornBy: UUID? = null
    private var fetched: ResourceLocation? = null
    private var fetchedSlim = false

    @JvmStatic
    fun alsoForTest(id: UUID?) {
        alsoWornBy = id
    }

    private fun wears(id: UUID?): Boolean = isMe(id) || (id != null && id == alsoWornBy)

    @JvmStatic
    @JvmName("wear")
    internal fun wear(skin: ResourceLocation?, slim: Boolean) {
        worn = skin
        wornType = if (slim) SLIM else DEFAULT
    }

    @JvmStatic
    fun worn(): ResourceLocation? = worn

    @JvmStatic
    fun wornSlim(): Boolean = worn != null && wornType == SLIM

    @JvmStatic
    fun skinFor(profile: GameProfile?): ResourceLocation? {
        val texture = worn
        return if (texture != null && originalSkinLookupDepth == 0 && profile != null && wears(profile.id)) {
            texture
        } else {
            null
        }
    }

    @JvmStatic
    fun typeFor(profile: GameProfile?): String? =
        if (worn != null && originalSkinLookupDepth == 0 && profile != null && wears(profile.id)) wornType else null

    @JvmStatic
    fun skinFor(id: UUID?): ResourceLocation? {
        val texture = worn
        return if (texture != null && originalSkinLookupDepth == 0 && wears(id)) texture else null
    }

    @JvmStatic
    fun typeFor(id: UUID?): String? =
        if (worn != null && originalSkinLookupDepth == 0 && wears(id)) wornType else null

    @JvmStatic
    @JvmName("isMe")
    internal fun isMe(id: UUID?): Boolean {
        if (id == null) return false
        val player = Minecraft.getMinecraft().thePlayer
        return id == if (player != null) player.uniqueID else sessionId()
    }

    @JvmStatic
    @JvmName("sessionId")
    internal fun sessionId(): UUID? = try {
        Minecraft.getMinecraft().session.profile?.id
    } catch (_: RuntimeException) {
        null
    }

    @JvmStatic
    fun ownSkin(): ResourceLocation {
        worn?.let { return it }
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val own = player?.locationSkin
        if (own != null && mc.textureManager.getTexture(own) != null) return own
        fetched?.let { return it }
        return defaultSkin(if (player != null) player.uniqueID else sessionId())
    }

    @JvmStatic
    fun ownSlim(): Boolean {
        if (worn != null) return wornType == SLIM
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val own = player?.locationSkin
        if (own != null && mc.textureManager.getTexture(own) != null) return player.skinType == SLIM
        if (fetched != null) return fetchedSlim
        return defaultSlim(if (player != null) player.uniqueID else sessionId())
    }

    @JvmStatic
    @JvmName("fetchedAccount")
    internal fun fetchedAccount(skin: ResourceLocation?, slim: Boolean) {
        fetched = skin
        fetchedSlim = slim
    }

    @JvmStatic
    @JvmName("accountSkin")
    internal fun accountSkin(slimOut: BooleanArray): ResourceLocation {
        fetched?.let {
            slimOut[0] = fetchedSlim
            return it
        }
        // Ask the existing hooks for the unmodified texture, even if a local one is worn.
        originalSkinLookupDepth++
        try {
            val mc = Minecraft.getMinecraft()
            val player = mc.thePlayer
            val own = player?.locationSkin
            if (own != null && mc.textureManager.getTexture(own) != null) {
                slimOut[0] = player.skinType == SLIM
                return own
            }
            val id = if (player != null) player.uniqueID else sessionId()
            slimOut[0] = defaultSlim(id)
            return defaultSkin(id)
        } finally {
            originalSkinLookupDepth--
        }
    }

    private fun defaultSkin(id: UUID?): ResourceLocation =
        if (id != null) DefaultPlayerSkin.getDefaultSkin(id) else DefaultPlayerSkin.getDefaultSkinLegacy()

    private fun defaultSlim(id: UUID?): Boolean = id != null && DefaultPlayerSkin.getSkinType(id) == SLIM
}
