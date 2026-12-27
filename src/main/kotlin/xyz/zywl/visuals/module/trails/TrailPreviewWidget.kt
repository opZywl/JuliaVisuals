/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.MenuMemory
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class TrailPreviewWidget(private val module: TrailsModule) : Widget() {
    private val movePills = Array(MOVES.size) { Pill() }
    private val viewPills = Array(VIEWS.size) { Pill() }
    private var buttonsH = 45.0f
    private var dragging = false
    private var lastX = 0.0f
    private var lastY = 0.0f
    private val run = arrayOfNulls<TrailStyleBase>(3)

    init {
        module.previews().day = MenuMemory.previewDay(module.id)
    }

    private fun stageH(): Float = Math.max(96.0f, Math.min(230.0f, Math.round(w * 0.42f).toFloat()))

    override fun height(): Float {
        if (w > 0.0f) buttonsH = lines(MOVES, true) * 25.0f + lines(VIEWS, false) * 25.0f - 5.0f
        return stageH() + 6.0f + buttonsH + 2.0f
    }

    private fun lines(labels: Array<String>, moves: Boolean): Float {
        var tx = 0.0f
        var n = 1
        for (i in labels.indices) {
            val tw = Ui.width(labels[i], 8.8f) + 20.0f
            var gap = pillGap(moves, i)
            if (tx > 0.0f && tx + gap + tw > w) {
                tx = 0.0f
                ++n
                gap = 0.0f
            }
            tx += gap + tw + 5.0f
        }
        return n.toFloat()
    }

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        lastShown = this
        val preview = module.previews()
        val sx = x
        val sy = y
        val sw = w
        val sh = stageH()
        if (!Ui.clippedOut(sx, sy, sw, sh)) {
            val tex = preview.drawBig(Math.max(16, Math.round(sw * Ui.px)), Math.max(16, Math.round(sh * Ui.px)))
            if (tex > 0) {
                Ui.roundedImage(tex, sx, sy, sw, sh, RADIUS, 0.0f, 1.0f, 1.0f, 0.0f, -1)
            } else {
                Ui.gradientV(
                    sx, sy, sw, sh, RADIUS, if (preview.day) -13740654 else -15723493, if (preview.day) -9801604 else -15065305
                )
            }
            Ui.outline(sx, sy, sw, sh, RADIUS, 0.8f, 0x24FFFFFF)
        }
        val note = note()
        val ns = 7.4f
        val nw = Ui.width(note, ns) + 12.0f
        Ui.roundRect(sx + 6.0f, sy + 6.0f, Math.min(nw, sw - 12.0f), 13.0f, 6.5f, -1610612736)
        Ui.textMiddle(Ui.ellipsize(note, ns, sw - 24.0f, false), sx + 12.0f, sy + 12.5f, ns, -251658241, false)
        val bottomOfMoves = row(MOVES, movePills, y + sh + 6.0f, mx, my, dt, accent, true)
        val bottomOfViews = row(VIEWS, viewPills, bottomOfMoves + 20.0f + 5.0f, mx, my, dt, accent, false)
        buttonsH = bottomOfViews + 20.0f - (y + sh + 6.0f)
    }

    private fun row(labels: Array<String>, pills: Array<Pill>, top: Float, mx: Float, my: Float, dt: Float, accent: Int, moves: Boolean): Float {
        val preview = module.previews()
        var tx = x
        var ty = top
        for (i in labels.indices) {
            val tw = Ui.width(labels[i], 8.8f) + 20.0f
            var gap = pillGap(moves, i)
            if (tx > x && tx + gap + tw > x + w) {
                tx = x
                ty += 25.0f
                gap = 0.0f
            }
            tx += gap
            pills[i].layout(tx, ty, labels[i])
            val lit = when {
                moves -> preview.big().move.ordinal == i
                i < 3 -> preview.view.ordinal == i
                i < 5 -> (i == 4) == preview.day
                else -> preview.showOther
            }
            pills[i].draw(labels[i], mx, my, dt, accent, lit, true)
            tx += tw + 5.0f
        }
        return ty
    }

    private fun note(): String {
        val throwing = module.previews().big().move == TrailPreview.Move.THROW
        val n = if (throwing) module.shotStyles(run) else module.runningStyles(run)
        val text = StringBuilder()
        var sprintOnly = false
        for (i in 0 until n) {
            if (i > 0) text.append(" + ")
            val style = run[i]!!
            text.append(style.getType().displayName())
            sprintOnly = sprintOnly or style.sprintOnly()
        }
        val preview = module.previews()
        if (throwing) {
            text.append(" on what you throw")
            if (!module.projectiles.get()) text.append(" (off: turn it on under Projectiles)")
            else if (!module.isEnabled) text.append(" (Trails is off: this is how it would look)")
            return text.toString()
        }
        if (sprintOnly && preview.big().move != TrailPreview.Move.SPRINT) {
            text.append(if (n > 1) " (some only while sprinting)" else " (only while sprinting)")
        }
        if (preview.showOther) {
            text.append(if (module.otherColor.get() == TrailsModule.OtherColor.TEAM) " \u00b7 another player in the red team" else " \u00b7 another player")
        }
        if (!module.isEnabled) text.append(" (Trails is off: this is how it would look)")
        return text.toString()
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) return false
        for (i in movePills.indices) {
            if (!movePills[i].contains(mx, my)) continue
            pressMove(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        for (i in viewPills.indices) {
            if (!viewPills[i].contains(mx, my)) continue
            pressView(i)
            ModSounds.gui(Sfx.CLICK)
            return true
        }
        if (my < y + stageH()) {
            dragging = true
            lastX = mx
            lastY = my
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (!dragging) return
        val preview = module.previews()
        val dx = mx - lastX
        val dy = my - lastY
        if (dx != 0.0f || dy != 0.0f) {
            preview.view = TrailPreviews.View.ORBIT
            preview.orbitYaw += dx * 0.8f
            preview.orbitPitch = Math.max(-5.0f, Math.min(60.0f, preview.orbitPitch + dy * 0.5f))
            preview.draggedAt = ClientClock.nanos()
        }
        lastX = mx
        lastY = my
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragging = false
    }

    override val isDragging: Boolean
        get() = dragging

    @JvmName("pressMove")
    internal fun pressMove(i: Int) {
        module.previews().big().move = TrailPreview.Move.values()[i]
    }

    @JvmName("pressView")
    internal fun pressView(i: Int) {
        val preview = module.previews()
        when {
            i < 3 -> preview.view = TrailPreviews.View.values()[i]
            i < 5 -> {
                preview.day = i == 4
                MenuMemory.previewDay(module.id, preview.day)
            }
            else -> preview.showOther = !preview.showOther
        }
    }

    override fun tooltip(mx: Float, my: Float): String? {
        for (i in movePills.indices) {
            if (!movePills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "The figure walks (4.3 blocks/s)"
                1 -> "The figure sprints (5.6 blocks/s): Speed Scaling makes the trail longer, wider and brighter"
                2 -> "The figure walks and jumps: each jump draws its arc"
                3 -> "The figure sneaks (only with Sneaking on under Movement, dimmer with Sneak Dim)"
                4 -> "The figure stops: what When I Stop does"
                else -> "The figure throws: the trail on what you shoot and throw (Projectiles, under Extras)"
            }
        }
        for (i in viewPills.indices) {
            if (!viewPills[i].contains(mx, my)) continue
            return when (i) {
                0 -> "The camera sees the whole figure-eight from the side"
                1 -> "The camera follows the figure from behind, like F5"
                2 -> "The camera circles the scene (drag the preview to turn it yourself)"
                3 -> "A dark backdrop, so the trail shows clearly (a dark style's on a lighter slate)"
                4 -> "The preview by day, to check its colors in daylight"
                else -> "A second figure runs along with Other Players' Color (Team color: a player of the red team)"
            }
        }
        return if (my < y + stageH()) "The styles that run, as they look with their settings now. Drag to turn the camera." else null
    }

    companion object {
        private val MOVES = arrayOf("Walk", "Sprint", "Jump", "Sneak", "Stop", "Throw")
        private val VIEWS = arrayOf("Side", "Behind", "Orbit", "Dark", "Day", "Other player")
        private const val RADIUS = 8.0f

        @JvmField var lastShown: TrailPreviewWidget? = null

        private fun pillGap(moves: Boolean, i: Int): Float = if (!moves && (i == 3 || i == 5)) 12.0f else 0.0f
    }
}
