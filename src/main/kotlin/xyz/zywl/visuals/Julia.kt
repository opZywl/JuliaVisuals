/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals

import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.common.event.FMLInitializationEvent
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent
import xyz.zywl.visuals.core.ClientRuntime
import xyz.zywl.visuals.core.Core

@Mod(
    modid = Core.MODID,
    name = Core.NAME,
    version = Core.VERSION,
    acceptedMinecraftVersions = "[1.8.9]",
    clientSideOnly = true,
    acceptableRemoteVersions = "*"
)
class Julia {
    @Mod.EventHandler
    fun preInit(event: FMLPreInitializationEvent) {
        if (!event.side.isClient) return
        try {
            ClientRuntime.prepare(event.modConfigurationDirectory)
        } catch (failure: Throwable) {
            Core.instance = null
            Core.LOG.error("Julia could not start and stays off for this session", failure)
        }
    }

    @Mod.EventHandler
    fun init(event: FMLInitializationEvent) {
        if (!event.side.isClient) return
        try {
            ClientRuntime.start()
        } catch (failure: Throwable) {
            Core.LOG.error("Julia could not start and stays off for this session", failure)
        }
    }
}
