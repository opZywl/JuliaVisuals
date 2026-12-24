/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import com.mojang.authlib.GameProfile
import java.lang.reflect.Field
import java.util.UUID
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.network.NetHandlerPlayClient
import net.minecraft.client.network.NetworkPlayerInfo
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.module.misc.skins.SkinHooks

object SkinSwap {
    internal val HOOKS = arrayOf("skinInfo", "modelInfo", "skinPlayer", "modelPlayer")
    private val LOCATION_SKIN: Field? = Hooks.field(NetworkPlayerInfo::class.java, "locationSkin", "field_178865_e")
    private val PLAYER_TEXTURES_LOADED: Field? = Hooks.field(NetworkPlayerInfo::class.java, "playerTexturesLoaded", "field_178864_d")
    private val INFO_MAP: Field? = Hooks.field(NetHandlerPlayClient::class.java, "playerInfoMap", "field_147310_i")
    private val PLAYER_INFO: Field? = Hooks.field(AbstractClientPlayer::class.java, "playerInfo", "field_175157_a")
    private var on = false

    internal fun install() {
        if (INFO_MAP == null || PLAYER_INFO == null) {
            return
        }
        on = true
        Hooks.on(*HOOKS)
        sync()
    }

    internal fun uninstall() {
        on = false
        Hooks.off(*HOOKS)
        val map = map() ?: return
        for (e in map.entries) {
            val i = e.value
            if (!Swap.ours(i, FvNetworkPlayerInfo::class.java)) {
                continue
            }
            val plain = Swap.downgrade(i, NetworkPlayerInfo::class.java)
            e.setValue(plain)
            repointPlayer(i, plain)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun map(): MutableMap<UUID, NetworkPlayerInfo?>? {
        val nh = Minecraft.getMinecraft().netHandler
        val o = if (nh == null || INFO_MAP == null) null else Swap.get(INFO_MAP, nh)
        return o as? MutableMap<UUID, NetworkPlayerInfo?>
    }

    internal fun sync() {
        if (!on) {
            return
        }
        val player = Minecraft.getMinecraft().thePlayer ?: return
        val map = map() ?: return
        val me = player.uniqueID
        val i = map[me]
        if (i == null || i.javaClass != NetworkPlayerInfo::class.java) {
            return
        }
        val f = Swap.upgrade(i, NetworkPlayerInfo::class.java, FvNetworkPlayerInfo::class.java)
        if (f == null || f === i) {
            return
        }
        if (LOCATION_SKIN != null && Swap.get(LOCATION_SKIN, f) == null) {
            Swap.setBoolean(PLAYER_TEXTURES_LOADED, f, false)
        }
        map[me] = f
        repointPlayer(i, f)
    }

    private fun repointPlayer(from: NetworkPlayerInfo?, to: NetworkPlayerInfo?) {
        val world = Minecraft.getMinecraft().theWorld ?: return
        for (o in world.playerEntities) {
            if (o !is AbstractClientPlayer || Swap.get(PLAYER_INFO, o) !== from) {
                continue
            }
            Swap.set(PLAYER_INFO, o, to)
        }
    }

    class FvNetworkPlayerInfo(profile: GameProfile) : NetworkPlayerInfo(profile) {
        override fun getLocationSkin(): ResourceLocation? =
            (if (Bridge.active()) SkinHooks.skinFor(gameProfile) else null) ?: super.getLocationSkin()

        override fun getSkinType(): String? =
            (if (Bridge.active()) SkinHooks.typeFor(gameProfile) else null) ?: super.getSkinType()
    }
}
