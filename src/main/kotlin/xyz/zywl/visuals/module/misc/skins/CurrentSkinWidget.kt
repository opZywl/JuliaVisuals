/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class CurrentSkinWidget(private val skins: Skins) : Widget() {
    private var yaw = 0.0f
    private var targetYaw = 0.0f
    private var dragging = false
    private var dragX = 0.0f
    private var walk = false
    private var lastSkin: ResourceLocation? = null
    private var lastSlim = false
    private var clock = 0.0
    private val segHover = FloatArray(4)
    private val savePill = Pill()

    override fun height(): Float = when {
        Density.dense() -> 116.0f
        Density.compact() -> 146.0f
        else -> 180.0f
    }

    private fun previewW(): Float = Math.round(previewH() * 0.72f).toFloat()

    private fun previewH(): Float = height() - 8.0f

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        skins.update()
        clock += dt.toDouble()
        if (!dragging) {
            yaw += (targetYaw - yaw) * Math.min(1.0f, dt * 9.0f)
        }
        val lib = skins.library()
        val tried = if (skins.active()) skins.tried() else null
        val entry = if (skins.active() && tried == null) skins.wornEntry() else null
        val skin: ResourceLocation?
        val slim: Boolean
        if (tried != null && tried.texture != null) {
            skin = tried.location()
            slim = tried.slim
        } else if (entry != null && lib.want(entry)) {
            skin = entry.location()
            slim = entry.slim
        } else if ((entry != null || tried != null) && lastSkin != null) {
            skin = lastSkin
            slim = lastSlim
        } else {
            val slimOut = BooleanArray(1)
            skin = SkinHooks.accountSkin(slimOut)
            slim = slimOut[0]
        }
        lastSkin = skin
        lastSlim = slim

        val pw = previewW()
        val ph = previewH()
        val px = x
        val py = y + 4.0f
        val overPreview = mx >= px && mx < px + pw && my >= py && my < py + ph
        val tex = skins.previews().drawBig(skin, slim, Math.round(pw * Ui.px), Math.round(ph * Ui.px), yaw, walk, clock)
        if (tex > 0) {
            Ui.roundedImage(tex, px, py, pw, ph, 9.0f, 0.0f, 1.0f, 1.0f, 0.0f, -1)
        } else {
            Ui.gradientV(px, py, pw, ph, 9.0f, -13881285, -15460836)
        }
        Ui.outline(px, py, pw, ph, 9.0f, 0.8f, if (overPreview || dragging) Theme.OUTLINE_HOVER else 0x24FFFFFF)
        Ui.registerControl(px, py, pw, ph, "skin preview")
        if (overPreview && !dragging) {
            val hint = "Drag to turn"
            val hs = 6.8f
            val hw = Ui.width(hint, hs) + 10.0f
            Ui.roundRect(px + (pw - hw) / 2.0f, py + ph - 17.0f, hw, 12.0f, 6.0f, -1728053248)
            Ui.textMiddle(hint, px + (pw - hw) / 2.0f + 5.0f, py + ph - 11.0f, hs, -788529153, false)
        }

        val tx = px + pw + 14.0f
        val tw = w - pw - 14.0f
        var ty = y + 6.0f
        val dense = Density.dense()
        val name: String? = when {
            tried != null -> tried.name
            entry != null -> entry.name
            else -> "My account skin"
        }
        val ns = if (dense) 10.5f else 12.5f
        Ui.textBold(Ui.ellipsize(name, ns, tw, true), tx, ty, ns, Theme.TEXT)
        val model = if (slim) "Slim model \u00b7 3-pixel arms" else "Classic model \u00b7 4-pixel arms"
        ty += ns + 6.0f
        Ui.text(Ui.ellipsize(model, Density.small(), tw, false), tx, ty, Density.small(), Theme.TEXT_DIM)
        ty += Density.small() + 7.0f
        var bx = tx
        if (tried != null) {
            bx += badge("Not saved", bx, ty) + 5.0f
            val image = tried.image
            if (image != null && image.hd()) {
                bx += badge("HD ${image.size}\u00d7${image.size}", bx, ty) + 5.0f
            }
        }
        if (entry != null && entry.hd()) {
            bx += badge("HD ${entry.size}\u00d7${entry.size}", bx, ty) + 5.0f
        }
        if ((entry == null && tried == null) || (entry != null && entry.account)) {
            bx += badge("Account", bx, ty) + 5.0f
        }
        if (bx > tx) {
            ty += 17.0f
        }
        val custom = entry != null || tried != null
        val note = when {
            !custom -> "Your account skin: everyone sees it"
            entry != null && entry.account -> "Also your account skin"
            else -> "Only you see this skin"
        }
        Ui.circle(tx + 3.0f, ty + 4.5f, 2.6f, if (custom) accent else Theme.TEXT_MUTED)
        Ui.text(Ui.ellipsize(note, Density.small(), tw - 10.0f, false), tx + 10.0f, ty, Density.small(), Theme.TEXT_DIM)
        ty += Density.small() + 8.0f
        savePill.x = -1000.0f
        if (tried != null) {
            val bottom = y + height()
            val controlsInset = if (dense) 24.0f else 30.0f
            if (ty + 20.0f < bottom - controlsInset) {
                savePill.layout(tx, ty, "Save")
                savePill.draw("Save", mx, my, dt, accent, true, true)
            }
        }
        val sy = y + height() - (if (dense) 20.0f else 26.0f)
        val segW = Math.min(110.0f, (tw - 8.0f) / 2.0f)
        segmented(MOVES, if (walk) 1 else 0, tx, sy, segW, mx, my, dt, 0)
        val side = if (Math.abs(wrap(targetYaw)) > 90.0f) 1 else 0
        segmented(SIDES, side, tx + segW + 8.0f, sy, segW, mx, my, dt, 2)
    }

    private fun segH(): Float = if (Density.dense()) 16.0f else 19.0f

    private fun segmented(labels: Array<String>, picked: Int, sx: Float, sy: Float, sw: Float, mx: Float, my: Float, dt: Float, hoverBase: Int) {
        val h = segH()
        val half = sw / 2.0f
        Ui.surface(sx, sy, sw, h, h / 2.0f, Theme.SURFACE)
        for (i in 0 until 2) {
            val hx = sx + i.toFloat() * half
            val over = mx >= hx && mx < hx + half && my >= sy && my < sy + h
            segHover[hoverBase + i] = Easing.approach(segHover[hoverBase + i], if (over) 1.0f else 0.0f, 16.0f, dt)
            if (i == picked) {
                Ui.roundRect(hx + 1.5f, sy + 1.5f, half - 3.0f, h - 3.0f, (h - 3.0f) / 2.0f, Theme.ACCENT_SOFT)
            }
            Ui.registerControl(hx, sy, half, h, labels[i])
            val ts = Density.small()
            val color = if (i == picked) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, segHover[hoverBase + i])
            Ui.textMiddle(labels[i], hx + (half - Ui.width(labels[i], ts)) / 2.0f, sy + h / 2.0f, ts, color, false)
        }
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !contains(mx, my)) {
            return false
        }
        val pw = previewW()
        val ph = previewH()
        val px = x
        val py = y + 4.0f
        if (mx >= px && mx < px + pw && my >= py && my < py + ph) {
            dragging = true
            dragX = mx
            return true
        }

        val tx = px + pw + 14.0f
        val tw = w - pw - 14.0f
        val sy = y + height() - (if (Density.dense()) 20.0f else 26.0f)
        val h = segH()
        val segW = Math.min(110.0f, (tw - 8.0f) / 2.0f)
        if (my >= sy && my < sy + h) {
            if (mx >= tx && mx < tx + segW) {
                val wantsWalk = mx >= tx + segW / 2.0f
                if (wantsWalk != walk) {
                    walk = wantsWalk
                    ModSounds.gui(Sfx.SELECT)
                }
                return true
            }
            val bx = tx + segW + 8.0f
            if (mx >= bx && mx < bx + segW) {
                val back = mx >= bx + segW / 2.0f
                val base = Math.round(yaw / 360.0f).toFloat() * 360.0f
                var target = base + (if (back) 180.0f else 0.0f)
                if (Math.abs(target - yaw) > 180.0f) {
                    target += if (target > yaw) -360.0f else 360.0f
                }
                targetYaw = target
                ModSounds.gui(Sfx.SELECT)
                return true
            }
        }
        return true
    }

    override fun mouseDrag(mx: Float, my: Float) {
        if (dragging) {
            yaw += (mx - dragX) * 1.6f
            targetYaw = yaw
            dragX = mx
        }
    }

    override fun mouseUp(mx: Float, my: Float) {
        dragging = false
    }

    override val isDragging: Boolean
        get() = dragging

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) {
            return null
        }
        if (mx < x + previewW()) {
            return "You in the skin you wear: drag to turn"
        }
        if (savePill.contains(mx, my)) {
            return "Keeps the skin you tried on in your library, named after the player"
        }
        return null
    }

    private companion object {
        val MOVES = arrayOf("Idle", "Walk")
        val SIDES = arrayOf("Front", "Back")

        fun badge(text: String, x: Float, y: Float): Float {
            val s = 6.8f
            val bw = Ui.widthBold(text, s) + 10.0f
            Ui.roundRect(x, y, bw, 12.0f, 6.0f, Theme.ACCENT_SOFT)
            Ui.textMiddle(text, x + 5.0f, y + 6.0f, s, Theme.TEXT, true)
            return bw
        }

        fun wrap(degrees: Float): Float {
            var d = degrees % 360.0f
            if (d > 180.0f) {
                d -= 360.0f
            } else if (d < -180.0f) {
                d += 360.0f
            }
            return d
        }
    }
}
