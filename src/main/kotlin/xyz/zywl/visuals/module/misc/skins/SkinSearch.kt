/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.util.UUID
import java.util.regex.Pattern
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.util.ResourceLocation

internal class SkinSearch private constructor() {
    enum class Status {
        SEARCHING,
        FOUND,
        DEFAULT_SKIN,
        NO_PLAYER,
        BUSY,
        OFFLINE,
        ERROR
    }

    class Result(@JvmField val query: String?) {
        @JvmField @Volatile var status: Status = Status.SEARCHING
        @JvmField var name: String? = null
        @JvmField var id: UUID? = null
        @JvmField var slim = false
        @JvmField var png: ByteArray? = null
        @JvmField var image: SkinImage? = null
        @JvmField var message: String? = null
        @JvmField var at = 0L
        @JvmField var texture: SkinTexture? = null
        private var location: ResourceLocation? = null

        fun done(): Boolean = status != Status.SEARCHING

        fun location(): ResourceLocation? {
            val currentImage = image
            if (location == null && currentImage != null) {
                location = ResourceLocation("julia", "skins/search_" + currentImage.hash)
            }
            return location
        }

        fun shown(): ResourceLocation? {
            if (status == Status.FOUND) {
                return if (texture != null) location() else null
            }
            val profileId = id
            return if (status == Status.DEFAULT_SKIN && profileId != null) DefaultPlayerSkin.getDefaultSkin(profileId) else null
        }
    }

    companion object {
        private val NAME = Pattern.compile("[A-Za-z0-9_]{3,16}")
        private val UUID_PLAIN = Pattern.compile("[0-9a-fA-F]{32}")
        private val UUID_DASHED = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

        @JvmStatic
        fun invalid(q: String?): String? {
            val t = q?.trim { it <= ' ' }.orEmpty()
            if (t.isEmpty()) {
                return "Type a player's name."
            }
            if (NAME.matcher(t).matches() || UUID_PLAIN.matcher(t).matches() || UUID_DASHED.matcher(t).matches()) {
                return null
            }
            if (t.length < 3) {
                return "Names are at least 3 letters long."
            }
            if (t.length > 16 && '-' !in t) {
                return "Names are at most 16 letters long."
            }
            return "Names use only letters, digits and underscores."
        }
    }
}
