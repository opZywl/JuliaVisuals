/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.util.function.BooleanSupplier
import java.util.function.Consumer
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

/** Settings and widget metadata for the local particle image editor. */
internal class ParticleLibrarySettings(owner: ParticlesModule, group: String, register: Consumer<Setting>) {

    init {
        val libraryRow = object : WidgetSetting("library", "Image Library", "Your particle images.") {
            override fun createWidget(): Widget = LibraryWidget(owner)
        }
        register.accept(libraryRow.group<Setting>(group))
    }

    @JvmField
    val critImages = ImageAssignmentSetting(owner, 1, "crit.images", "Crit Image",
        "What crit particles are drawn with.").group<ImageAssignmentSetting>(group).also(register::accept)

    @JvmField
    val critImageScale = imageScale("crit.imageScale", "Crit Image Scale", group) {
        critImages.getMode() != ImageAssignmentSetting.Mode.VANILLA
    }.also(register::accept)

    @JvmField
    val sharpImages = ImageAssignmentSetting(owner, 2, "sharp.images", "Sharpness Image",
        "What sharpness particles are drawn with.").group<ImageAssignmentSetting>(group).also(register::accept)

    @JvmField
    val sharpImageScale = imageScale("sharp.imageScale", "Sharpness Image Scale", group) {
        sharpImages.getMode() != ImageAssignmentSetting.Mode.VANILLA
    }.also(register::accept)

    @JvmField
    val squareMode = ModeSetting("images.square", "Square Mode",
        "How a non-square image becomes square (an image that already is square stays as it is).",
        ParticlesModule.SquareMode::class.java, ParticlesModule.SquareMode.STRETCH)
        .group<ModeSetting<ParticlesModule.SquareMode>>(group).also(register::accept)

    @JvmField
    val maxSize = SliderSetting("images.maxSize", "Max Size", "Bigger images are scaled down to this.",
        64.0, 1024.0, 512.0, 32.0).unit(" px").group<SliderSetting>(group).also(register::accept)

    @JvmField
    val filtering = ModeSetting("images.filtering", "Filtering", "How images are filtered.",
        ParticlesModule.Filtering::class.java, ParticlesModule.Filtering.AUTO)
        .group<ModeSetting<ParticlesModule.Filtering>>(group).also(register::accept)

    fun attach(library: ImageLibrary) {
        val processing = Runnable { library.setProcessing(square(squareMode.get()), maxSize.getInt()) }
        squareMode.addListener(processing)
        maxSize.addListener(processing)
        filtering.addListener { library.setFiltering(filtering.get()) }
    }

    companion object {
        internal fun imageScale(id: String, name: String, group: String, visible: BooleanSupplier): SliderSetting =
            SliderSetting(id, name, "Size of the image, times Scale.", 0.25, 4.0, 1.0, 0.05)
                .unit("\u00d7").group<SliderSetting>(group).visibleWhen(visible)

        internal fun square(mode: ParticlesModule.SquareMode): ImageProcessor.Square = when (mode) {
            ParticlesModule.SquareMode.STRETCH -> ImageProcessor.Square.STRETCH
            ParticlesModule.SquareMode.FIT -> ImageProcessor.Square.FIT
            ParticlesModule.SquareMode.CROP -> ImageProcessor.Square.CROP
        }
    }
}
