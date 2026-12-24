/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.FilenameFilter
import java.util.Locale
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.compat.OpenFolder
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.image.ImageLoader

internal object ImageImport {
    @Volatile
    private var picking = false

    @JvmStatic
    fun isPicking(): Boolean = picking

    @JvmStatic
    fun pick(library: ImageLibrary) {
        if (picking) return
        if (Minecraft.isRunningOnMac || GraphicsEnvironment.isHeadless()) {
            openFolder(library)
            library.say(
                "The file picker cannot open next to the game here: drop your images into the folder that just opened, then press Reload.",
                false
            )
            return
        }
        picking = true
        val picker = Thread({
            var owner: Frame? = null
            try {
                owner = Frame()
                owner.isUndecorated = true
                owner.isAlwaysOnTop = true
                owner.setSize(1, 1)
                owner.setLocationRelativeTo(null)
                owner.isVisible = true
                val dialog = FileDialog(owner, "Import particle images (PNG, JPG, GIF or BMP)", FileDialog.LOAD)
                dialog.isMultipleMode = true
                dialog.filenameFilter = FilenameFilter { _, name -> ImageLoader.isImageName(name) }
                if (System.getProperty("os.name", "").lowercase(Locale.ROOT).contains("win")) {
                    dialog.file = "*.png;*.jpg;*.jpeg;*.jfif;*.gif;*.bmp;*.webp;*.avif;*.heic"
                }
                dialog.isVisible = true
                val files = dialog.files
                dialog.dispose()
                if (files != null) {
                    for (file in files) library.importFile(file)
                }
            } catch (error: Throwable) {
                Core.LOG.warn("Particles: the file picker failed, opening the folder instead", error)
                openFolder(library)
                library.post {
                    library.say("The file picker could not open: drop your images into the folder that just opened, then press Reload.", true)
                }
            } finally {
                owner?.dispose()
                picking = false
            }
        }, "Julia file picker")
        picker.isDaemon = true
        picker.start()
    }

    @JvmStatic
    fun openFolder(library: ImageLibrary) {
        val directory = library.getDir()
        val opener = Thread({
            try {
                OpenFolder.open(directory)
            } catch (error: Throwable) {
                Core.LOG.warn("Particles: could not open {}", directory, error)
            }
        }, "Julia open folder")
        opener.isDaemon = true
        opener.start()
    }
}
