/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.awt.image.BufferedImage
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.SoundHandler
import net.minecraft.client.audio.SoundList
import net.minecraft.client.resources.IResourcePack
import net.minecraft.client.resources.SimpleReloadableResourceManager
import net.minecraft.client.resources.data.IMetadataSection
import net.minecraft.client.resources.data.IMetadataSerializer
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.asset.AssetSource
import xyz.zywl.visuals.asset.ExtensionResources
import xyz.zywl.visuals.core.Core

object ResourceHooks {
    internal const val DOMAIN = "julia"
    private val DEFAULT_PACKS: Field? = Hooks.field(Minecraft::class.java, "defaultResourcePacks", "field_110449_ao")
    private val DOMAIN_MANAGERS: Field? = Hooks.field(SimpleReloadableResourceManager::class.java, "domainResourceManagers", "field_110548_a")
    private val DOMAINS: Field? = Hooks.field(SimpleReloadableResourceManager::class.java, "setResourceDomains", "field_135057_d")
    private val SOUND_MAP: Method? = Hooks.method(SoundHandler::class.java, arrayOf("getSoundMap", "func_175085_a"), InputStream::class.java)
    private val LOAD_SOUND: Method? =
        Hooks.method(SoundHandler::class.java, arrayOf("loadSoundResource", "func_147693_a"), ResourceLocation::class.java, SoundList::class.java)

    private fun forgeServesDomain(): Boolean = Host.forge() && ForgeRuntime.servesDomain(DOMAIN)

    @Suppress("UNCHECKED_CAST")
    internal fun install() {
        if (forgeServesDomain()) {
            return
        }
        val mc = Minecraft.getMinecraft()
        uninstall()
        val pack = Pack()
        (defaultPacks(mc) as? MutableList<Any?>)?.add(pack)
        val rm = mc.resourceManager
        if (rm is SimpleReloadableResourceManager) {
            rm.reloadResourcePack(pack)
        }
        loadSounds(mc)
        try {
            mc.languageManager.onResourceManagerReload(rm)
        } catch (t: Throwable) {
            Core.LOG.warn("Resources: the language file could not be loaded", t)
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun uninstall() {
        if (forgeServesDomain()) {
            return
        }
        val mc = Minecraft.getMinecraft()
        val packs = defaultPacks(mc) as? MutableList<Any?>
        if (packs != null) {
            for (i in packs.indices.reversed()) {
                if (Pack::class.java.name == packs[i]?.javaClass?.name) {
                    packs.removeAt(i)
                }
            }
        }
        val rm = mc.resourceManager
        if (rm is SimpleReloadableResourceManager && DOMAIN_MANAGERS != null) {
            (Swap.get(DOMAIN_MANAGERS, rm) as? MutableMap<Any?, Any?>)?.remove(DOMAIN)
            (DOMAINS?.let { Swap.get(it, rm) } as? MutableSet<Any?>)?.remove(DOMAIN)
        }
    }

    private fun defaultPacks(mc: Minecraft): Any? = DEFAULT_PACKS?.let { Swap.get(it, mc) }

    private fun loadSounds(mc: Minecraft) {
        val handler = mc.soundHandler
        if (handler == null || SOUND_MAP == null || LOAD_SOUND == null) {
            Core.LOG.warn("Resources: the game's sound loader was not found; the menu sounds stay silent until the next resource reload")
            return
        }
        val input = ExtensionResources.open("/assets/julia/sounds.json") ?: return
        try {
            val map = SOUND_MAP.invoke(handler, input) as Map<*, *>
            for ((key, value) in map) {
                LOAD_SOUND.invoke(handler, ResourceLocation(DOMAIN, key as String), value)
            }
        } catch (t: Throwable) {
            Core.LOG.warn("Resources: sounds.json could not be loaded", t)
        } finally {
            try {
                input.close()
            } catch (ignored: IOException) {
            }
        }
    }

    internal class Pack : IResourcePack {
        override fun getInputStream(location: ResourceLocation): InputStream =
            open(location) ?: throw FileNotFoundException(location.toString())

        override fun resourceExists(location: ResourceLocation): Boolean {
            val input = open(location) ?: return false
            try {
                input.close()
            } catch (ignored: IOException) {
            }
            return true
        }

        private fun open(location: ResourceLocation): InputStream? {
            if (DOMAIN != location.resourceDomain || !AssetSource.safe(location.resourcePath)) {
                return null
            }
            return ExtensionResources.open("/assets/julia/" + location.resourcePath)
        }

        override fun getResourceDomains(): Set<String> = Collections.singleton(DOMAIN)

        override fun <T : IMetadataSection?> getPackMetadata(serializer: IMetadataSerializer?, section: String?): T? = null

        override fun getPackImage(): BufferedImage = throw FileNotFoundException("pack.png")

        override fun getPackName(): String = "Julia"
    }
}
