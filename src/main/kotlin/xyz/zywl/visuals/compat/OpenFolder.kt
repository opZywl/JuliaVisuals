/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.compat

import java.awt.Desktop
import java.io.File
import java.io.IOException

object OpenFolder {
    @JvmStatic
    @Throws(IOException::class)
    fun open(dir: File) {
        if (!dir.isDirectory) {
            dir.mkdirs()
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            throw IOException("opening folders is not supported here")
        }
        Desktop.getDesktop().open(dir.absoluteFile)
    }
}
