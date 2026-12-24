/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import java.io.FilenameFilter
import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.compat.OpenFolder
import xyz.zywl.visuals.core.Core

internal class SkinFiles private constructor() {
    companion object {
        @Volatile
        private var picking = false

        @JvmStatic
        fun isPicking(): Boolean = picking

        @JvmStatic
        fun pick(library: SkinLibrary) {
            if (picking) return
            if (Minecraft.isRunningOnMac || GraphicsEnvironment.isHeadless()) {
                openFolder(library.getDir())
                library.say("The file picker can't open next to the game here: drop your skins into the folder that just opened, then press Reload.", false)
                return
            }
            picking = true
            run(Runnable {
                var owner: Frame? = null
                try {
                    val frame = Frame()
                    owner = frame
                    frame.setUndecorated(true)
                    frame.setAlwaysOnTop(true)
                    frame.setSize(1, 1)
                    frame.setLocationRelativeTo(null)
                    frame.setVisible(true)
                    val dialog = FileDialog(frame, "Upload skins (PNG: 64×64, 64×32 or HD)", FileDialog.LOAD)
                    dialog.setMultipleMode(true)
                    dialog.setFilenameFilter(FilenameFilter { _, name ->
                        name.lowercase(Locale.ROOT).endsWith(".png")
                    })
                    if (System.getProperty("os.name", "").lowercase(Locale.ROOT).contains("win")) {
                        dialog.setFile("*.png")
                    }
                    dialog.setVisible(true)
                    val files = dialog.getFiles()
                    dialog.dispose()
                    if (files != null) {
                        for (file in files) {
                            library.importFile(file)
                        }
                    }
                } catch (e: Throwable) {
                    Core.LOG.warn("Skins: the file picker failed, opening the folder instead", e)
                    openFolder(library.getDir())
                    library.post {
                        library.say("The file picker could not open: drop your skins into the folder that just opened, then press Reload.", true)
                    }
                } finally {
                    owner?.dispose()
                    picking = false
                }
            }, "Julia skin picker")
        }

        @JvmStatic
        fun openFolder(dir: File?) {
            run(Runnable {
                try {
                    OpenFolder.open(dir!!)
                } catch (e: Throwable) {
                    Core.LOG.warn("Skins: could not open {}", *arrayOf<Any?>(dir, e))
                }
            }, "Julia open folder")
        }

        @JvmStatic
        fun showInFolder(file: File?) {
            run(Runnable {
                try {
                    OpenFolder.open(file!!.absoluteFile.parentFile)
                } catch (e: Throwable) {
                    Core.LOG.warn("Skins: could not show {}", *arrayOf<Any?>(file, e))
                }
            }, "Julia show in folder")
        }

        private fun run(r: Runnable, name: String) {
            val t = Thread(r, name)
            t.isDaemon = true
            t.start()
        }
    }
}
