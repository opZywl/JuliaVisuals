package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.fx.kit.Sketch
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.trails.styles.DoodleLineStyle
import xyz.zywl.visuals.module.trails.styles.SmokeStyle
import xyz.zywl.visuals.setting.WidgetSetting

/** Controls for the menu's synthetic preview, not the live trail renderer. */
internal object TrailPreviewControls {
    @JvmStatic
    fun row(module: TrailsModule): WidgetSetting =
        object : WidgetSetting(
            "preview", "Preview",
            "A figure running a figure-eight with the styles that run: Walk, Sprint, Jump, Sneak, Stop or Throw; the camera from the side, from behind or circling (drag it); on a dark backdrop or by day.",
        ) {
            override fun createWidget(): Widget = TrailPreviewWidget(module)
        }.keywords<WidgetSetting>("preview", "walk", "sprint", "jump", "sneak", "stop", "throw", "shoot", "camera", "orbit", "dark", "day", "backdrop")
            .group<WidgetSetting>("Style")

    @JvmStatic
    fun drawsDark(style: TrailStyleBase?): Boolean {
        val type = style?.getType()
        val pencil = type == TrailStyle.DOODLE_LINE && style is DoodleLineStyle && style.tool.get() == Sketch.Tool.PENCIL
        val ink = type == TrailStyle.SMOKE && style is SmokeStyle && style.variant.get() == SmokeStyle.Variant.INK
        return darkBackdrop(type, pencil, ink)
    }

    fun darkBackdrop(type: TrailStyle?, pencil: Boolean, ink: Boolean): Boolean = when (type) {
        TrailStyle.ROSE_PATH, TrailStyle.BRUSHSTROKE, TrailStyle.WRAITH -> true
        TrailStyle.DOODLE_LINE -> pencil
        TrailStyle.SMOKE -> ink
        else -> false
    }

    @JvmStatic
    fun pressForTest(previews: TrailPreviews, moduleId: String, movement: Boolean, index: Int) {
        if (movement) {
            previews.big().move = TrailPreview.Move.entries[index]
        } else if (index < 3) {
            previews.view = TrailPreviews.View.entries[index]
        } else if (index < 5) {
            previews.day = index == 4
            MenuMemory.previewDay(moduleId, previews.day)
        } else {
            previews.showOther = !previews.showOther
        }
    }
}
