/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.bootstrap

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.ClientRuntime
import xyz.zywl.visuals.core.Core
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

object ZavzBootstrap {
    @JvmStatic
    @Throws(Exception::class)
    fun start() {
        val minecraft = Minecraft.getMinecraft() ?: throw IllegalStateException("Minecraft 1.8.9 has not initialized yet")
        val initialize = Runnable {
            ClientRuntime.prepare(File(minecraft.mcDataDir, "config"))
            ClientRuntime.start()
            Core.LOG.info("ZAVZ: Julia {} initialized on the Minecraft thread", Core.VERSION)
        }
        if (minecraft.isCallingFromMinecraftThread) {
            initialize.run()
            return
        }
        val scheduled = minecraft.addScheduledTask(initialize)
        try {
            scheduled.get(80, TimeUnit.SECONDS)
        } catch (failure: ExecutionException) {
            val cause = failure.cause
            if (cause is Exception) {
                throw cause
            }
            throw IllegalStateException("ZAVZ client initialization failed", cause)
        } catch (failure: TimeoutException) {
            throw IllegalStateException("Minecraft did not finish starting Julia within 80 seconds; it may still finish", failure)
        }
    }
}
