/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

object Host {
    private val FORGE = findForge()

    @JvmStatic
    fun forge(): Boolean = FORGE

    private fun findForge(): Boolean = try {
        Class.forName("net.minecraftforge.fml.common.FMLCommonHandler", false, Host::class.java.classLoader)
        Class.forName("net.minecraftforge.client.GuiIngameForge", false, Host::class.java.classLoader)
        true
    } catch (absent: Throwable) {
        false
    }
}
