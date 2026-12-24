/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.hook.ForgeRuntime
import xyz.zywl.visuals.hook.Host
import xyz.zywl.visuals.hook.Install
import java.io.File
import java.io.IOException

object ClientRuntime {
    private var hostRegistered = false

    @JvmStatic
    @Synchronized
    fun prepare(configDirectory: File?) {
        if (Core.instance == null) {
            Core.start(dataDirectory(configDirectory))
        }
    }

    private fun dataDirectory(configDirectory: File?): File = try {
        VisualsStorage.prepare(configDirectory)
    } catch (failure: IOException) {
        Core.LOG.error("Could not import older data into {}", VisualsStorage.directory(), failure)
        VisualsStorage.directory()
    } catch (failure: RuntimeException) {
        Core.LOG.error("Could not import older data into {}", VisualsStorage.directory(), failure)
        VisualsStorage.directory()
    }

    @JvmStatic
    @Synchronized
    fun start() {
        if (Core.instance == null) {
            return
        }
        if (!hostRegistered) {
            if (Host.forge()) {
                ForgeRuntime.register()
            }
            hostRegistered = true
        }
        if (!Core.instance!!.isRunning) {
            Core.instance!!.resume()
        }
        if (!Host.forge() && !Install.installed()) {
            retryInstall()
        }
    }

    private fun retryInstall() {
        val retry = Thread(Runnable {
            try {
                while (!Install.installed()) {
                    Thread.sleep(1000L)
                    Minecraft.getMinecraft().addScheduledTask(Runnable { Install.onTick() })
                }
            } catch (stopped: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }, "Julia install")
        retry.isDaemon = true
        retry.start()
    }
}
