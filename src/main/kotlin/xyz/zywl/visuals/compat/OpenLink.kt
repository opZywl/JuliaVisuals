/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import org.lwjgl.Sys
import xyz.zywl.visuals.core.Core
import java.awt.Desktop
import java.net.URI

object OpenLink {
    @JvmStatic
    fun open(url: String) {
        val opener = Thread({ browse(url) }, "Julia link")
        opener.isDaemon = true
        opener.start()
    }

    private fun browse(url: String) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                return
            }
        } catch (failure: Exception) {
            Core.LOG.debug("The desktop could not open {}", url, failure)
        } catch (failure: LinkageError) {
            Core.LOG.debug("The desktop could not open {}", url, failure)
        }
        try {
            Sys.openURL(url)
        } catch (failure: RuntimeException) {
            Core.LOG.warn("Could not open {}", url, failure)
        } catch (failure: LinkageError) {
            Core.LOG.warn("Could not open {}", url, failure)
        }
    }
}
