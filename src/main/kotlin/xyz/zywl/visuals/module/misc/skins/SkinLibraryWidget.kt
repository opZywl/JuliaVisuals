/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.io.File
import java.util.Locale
import net.minecraft.client.gui.GuiScreen
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.gui.Density
import xyz.zywl.visuals.gui.Theme
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.gui.popup.ContextMenu
import xyz.zywl.visuals.gui.popup.Popovers
import xyz.zywl.visuals.gui.search.SearchList
import xyz.zywl.visuals.gui.widget.ColorWidget
import xyz.zywl.visuals.gui.widget.Pill
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.TextSetting
import xyz.zywl.visuals.sound.ModSounds
import xyz.zywl.visuals.sound.Sfx

internal class SkinLibraryWidget(private val skins: Skins) : Widget(), SearchList {
    private val list = ArrayList<SkinLibrary.Entry>()
    private val hovers = HashMap<String, Float>()
    private val undoPill = Pill()
    private var showAccount = true
    private var builtVersion = -1
    private var builtKey = ""
    private var searchKeys: Set<Any>? = null
    private var filter = ""
    private var filterFocused = false
    private var caret = 0.0f
    private var renaming: SkinLibrary.Entry? = null
    private var renameText = ""
    private var hoverKey: String? = null
    private var hoverStart = 0L
    private var clock = 0.0
    private var sortHover = 0.0f
    private var favHover = 0.0f
    private var filterHover = 0.0f

    private fun build() {
        val lib = skins.library()
        val sort = skins.sort.get()
        val fav = skins.favoritesFirst.get()
        val keys = searchKeys
        val key = sort.toString() + "|" + fav + "|" + filter + "|" + (keys?.hashCode()?.toString() ?: "-")
        if (lib.version() == builtVersion && key == builtKey) return
        builtVersion = lib.version()
        builtKey = key
        list.clear()
        for (e in lib.sorted(sort, fav, filter)) {
            if (keys != null && !keys.contains(e.fileName())) continue
            list.add(e)
        }
        val f = filter.trim { it <= ' ' }.lowercase(Locale.ROOT)
        showAccount = !(f.isNotEmpty() && !"my account skin".contains(f) || keys != null && !keys.contains(ACCOUNT))
    }

    private fun count(): Int = list.size + if (showAccount) 1 else 0

    private fun at(slot: Int): SkinLibrary.Entry? =
        if (showAccount) {
            if (slot == 0) null else list[slot - 1]
        } else {
            list[slot]
        }

    private fun columns(): Int {
        if (Density.dense()) return if (w >= 460.0f) 3 else if (w >= 300.0f) 2 else 1
        val min = if (Density.compact()) 78.0f else 98.0f
        val most = if (Density.compact()) 6 else 5
        return Math.max(2, Math.min(most, ((w + GAP) / (min + GAP)).toInt()))
    }

    private fun tileW(): Float {
        val cols = columns()
        return (w - GAP * (cols - 1).toFloat()) / cols.toFloat()
    }

    private fun tileH(): Float =
        if (Density.dense()) 26.0f else Math.round(tileW() * (if (Density.compact()) 1.3f else 1.4f)).toFloat()

    private fun undoH(): Float = if (skins.library().undoEntry() != null) 30.0f else 0.0f
    private fun gridY(): Float = y + HEADER + undoH()
    private fun tileX(slot: Int): Float = x + (slot % columns()).toFloat() * (tileW() + GAP)
    private fun tileY(slot: Int): Float = gridY() + (slot / columns()).toFloat() * (tileH() + GAP)

    override fun height(): Float {
        build()
        val rows = (count() + columns() - 1) / columns()
        val grid = if (rows == 0) HEADER else rows.toFloat() * tileH() + (rows - 1).toFloat() * GAP
        return HEADER + undoH() + grid + 4.0f
    }

    private fun filterW(): Float = Math.max(90.0f, Math.min(180.0f, w * 0.42f))
    private fun sortLabel(): String = "Sort: " + skins.sort.get().displayName()
    private fun favW(): Float = Ui.width("First", Density.small()) + 24.0f
    private fun sortW(): Float = Ui.width(sortLabel(), Density.small()) + 16.0f
    private fun favX(): Float = x + w - favW()
    private fun sortX(): Float = favX() - GAP - sortW()

    override fun render(mx: Float, my: Float, dt: Float, accent: Int) {
        skins.update()
        build()
        clock += dt.toDouble()
        caret += dt
        val lib = skins.library()
        renderHeader(mx, my, dt, accent)
        if (lib.undoEntry() != null) renderUndo(lib, mx, my, dt, accent)
        if (count() == 0) {
            val msg = if (filter.isEmpty()) "No skins yet: upload one, or drop PNG skins into the folder and press Reload." else "No skin is called that."
            Ui.text(msg, x, gridY() + GAP, 8.4f, Theme.TEXT_MUTED)
            return
        }
        var over: String? = null
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val tx = tileX(s)
            val ty = tileY(s)
            if (!(mx >= tx && mx < tx + tw && my >= ty && my < ty + th)) continue
            over = keyOf(at(s))
        }
        if (over != hoverKey) {
            hoverKey = over
            hoverStart = ClientClock.millis()
        }
        val highlight = lib.highlight()
        for (s in 0 until count()) {
            val e = at(s)
            val tx = tileX(s)
            val ty = tileY(s)
            val key = keyOf(e)
            val isOver = key == over
            val h = Easing.approach(hovers[key] ?: 0.0f, if (isOver) 1.0f else 0.0f, 16.0f, dt)
            hovers[key] = h
            if (Ui.clippedOut(tx, ty, tw, th)) continue
            val pointed = e != null && highlight != null && highlight == e.hash
            if (Density.dense()) {
                renderRow(e, tx, ty, tw, th, h, mx, my, accent, pointed)
            } else {
                renderTile(e, tx, ty, tw, th, h, isOver, mx, my, accent, pointed)
            }
        }
        skins.previews().trim()
    }

    private fun renderHeader(mx: Float, my: Float, dt: Float, accent: Int) {
        val ts = Density.small()
        val fh = 18.0f
        val fy = y + 1.0f
        val fw = filterW()
        val overFilter = mx >= x && mx < x + fw && my >= fy && my < fy + fh
        filterHover = Easing.approach(filterHover, if (overFilter || filterFocused) 1.0f else 0.0f, 16.0f, dt)
        Ui.surface(x, fy, fw, fh, fh / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, filterHover))
        if (filterFocused) Ui.accentOutline(x, fy, fw, fh, fh / 2.0f, 0.9f, accent)
        Ui.registerControl(x, fy, fw, fh, "filter skins")
        val textX = x + 9.0f
        val room = fw - 18.0f - if (filter.isEmpty()) 0.0f else 10.0f
        if (filter.isEmpty() && !filterFocused) {
            Ui.textMiddle(FILTER_HINT, textX, fy + fh / 2.0f, ts, Theme.TEXT_MUTED, false)
        } else {
            val shown = tail(filter, ts, room)
            Ui.textMiddle(shown, textX, fy + fh / 2.0f, ts, Theme.TEXT, false)
            if (filterFocused && caret % 1.0f < 0.55f) {
                Ui.rect(textX + Ui.width(shown, ts) + 1.0f, fy + 4.0f, 0.8f, fh - 8.0f, Theme.TEXT)
            }
        }
        if (filter.isNotEmpty()) {
            val cx = x + fw - 9.0f
            val cy = fy + fh / 2.0f
            Ui.line(cx - 2.6f, cy - 2.6f, cx + 2.6f, cy + 2.6f, 1.0f, true, Theme.TEXT_DIM)
            Ui.line(cx - 2.6f, cy + 2.6f, cx + 2.6f, cy - 2.6f, 1.0f, true, Theme.TEXT_DIM)
        }
        val sx = sortX()
        val sw = sortW()
        val overSort = mx >= sx && mx < sx + sw && my >= fy && my < fy + fh
        sortHover = Easing.approach(sortHover, if (overSort) 1.0f else 0.0f, 16.0f, dt)
        if (sx > x + fw + GAP) {
            Ui.surface(sx, fy, sw, fh, fh / 2.0f, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, sortHover))
            Ui.registerControl(sx, fy, sw, fh, "sort")
            Ui.textMiddle(sortLabel(), sx + 8.0f, fy + fh / 2.0f, ts, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, sortHover), false)
        }
        val fx = favX()
        val fw2 = favW()
        val fav = skins.favoritesFirst.get()
        val overFav = mx >= fx && mx < fx + fw2 && my >= fy && my < fy + fh
        favHover = Easing.approach(favHover, if (overFav) 1.0f else 0.0f, 16.0f, dt)
        Ui.surface(fx, fy, fw2, fh, fh / 2.0f, if (fav) Theme.ACCENT_SOFT else ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, favHover))
        Ui.registerControl(fx, fy, fw2, fh, "favorites first")
        ColorWidget.star(fx + 10.0f, fy + fh / 2.0f, 3.6f, if (fav) accent else Theme.TEXT_DIM, fav)
        Ui.textMiddle("First", fx + 17.0f, fy + fh / 2.0f, ts, if (fav) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, favHover), false)
    }

    private fun renderUndo(lib: SkinLibrary, mx: Float, my: Float, dt: Float, accent: Int) {
        val e = lib.undoEntry() ?: return
        val uy = y + HEADER
        val uh = UNDO
        Ui.surface(x, uy, w, uh, 8.0f, Theme.SURFACE)
        val left = Math.max(0.0f, (e.deleteAt - System.currentTimeMillis()).toFloat() / 5000.0f)
        Ui.roundRect(x + 4.0f, uy + uh - 3.0f, (w - 8.0f) * left, 1.4f, 0.7f, accent)
        val label = "Undo"
        val pw = Ui.width(label, 8.8f) + 20.0f
        undoPill.layout(x + w - pw - 4.0f, uy + (uh - 20.0f) / 2.0f, label)
        undoPill.draw(label, mx, my, dt, accent, true, true)
        Ui.textMiddle(Ui.ellipsize("Deleted " + e.name, Density.text(), w - pw - 24.0f, false), x + 10.0f, uy + uh / 2.0f, Density.text(), Theme.TEXT_DIM, false)
    }

    private fun renderTile(e: SkinLibrary.Entry?, tx: Float, ty: Float, tw: Float, th: Float, hover: Float, isOver: Boolean, mx: Float, my: Float, accent: Int, pointed: Boolean) {
        skins.library()
        val wearing = if (e == null) !skins.active() else skins.wearing(e)
        val compact = Density.compact()
        val tex = picture(e, tw, th, isOver)
        if (tex > 0) {
            Ui.roundedImage(tex, tx, ty, tw, th, RADIUS, 0.0f, 1.0f, 1.0f, 0.0f, -1)
        } else {
            Ui.gradientV(tx, ty, tw, th, RADIUS, -13881285, -15460836)
            if (e != null && e.state == SkinLibrary.State.ERROR) {
                errorMark(tx + tw / 2.0f, ty + th * 0.4f, Math.min(tw, th) * 0.14f)
            } else if (e != null && e.faceTexture() > 0) {
                val fs = Math.min(tw, th) * 0.32f
                Ui.image(e.faceTexture(), tx + (tw - fs) / 2.0f, ty + th * 0.38f - fs / 2.0f, fs, fs, 0.0f, 0.0f, 1.0f, 1.0f, -1)
            }
        }
        if (hover > 0.01f) Ui.roundRect(tx, ty, tw, th, RADIUS, ColorUtil.withAlpha(-1, 0.06f * hover))
        val tagS = if (compact) 5.4f else 6.0f
        val tagH = if (compact) 9.5f else 11.0f
        var tagX = tx + 5.0f
        if (e == null) {
            tag("ACCOUNT", tagX, ty + 5.0f, tagS, tagH)
        } else if (e.state == SkinLibrary.State.READY) {
            tagX += tag(if (e.slim) "SLIM" else "CLASSIC", tagX, ty + 5.0f, tagS, tagH) + 3.0f
            if (e.hd() && tagX + Ui.widthBold("HD", tagS) + 8.0f < tx + tw - 22.0f) {
                tagX += tag("HD", tagX, ty + 5.0f, tagS, tagH) + 3.0f
            }
            if (e.account && tagX + Ui.widthBold("ACCOUNT", tagS) + 8.0f < tx + tw - 22.0f) {
                tag("ACCOUNT", tagX, ty + 5.0f, tagS, tagH)
            }
        }
        if (e != null && e.favorite) {
            ColorWidget.star(tx + tw - (if (isOver) 22.0f else 9.0f), ty + 5.0f + tagH / 2.0f, 3.4f, -11686, true)
        }
        if (e != null && isOver) moreButton(tx + tw - 13.0f, ty + 5.0f + tagH / 2.0f, mx, my)
        val shadeTop = ty + th * 0.6f
        Ui.gradientV(tx, shadeTop, tw, ty + th - shadeTop, RADIUS, 0, -805306368)
        val ns = if (compact) 7.6f else 8.8f
        val nameY = ty + th - ns - if (wearing) (if (compact) 13.0f else 15.0f) else 6.0f
        val name = if (e == null) "My account skin" else e.name
        if (e != null && e === renaming) {
            renameField(tx + 4.0f, nameY - 3.0f, tw - 8.0f, ns + 6.0f, ns, accent)
        } else {
            Ui.textBold(Ui.ellipsize(name, ns, tw - 12.0f, true), tx + 6.0f, nameY, ns, if (wearing) -1 else ColorUtil.lerp(-1907990, -1, hover))
        }
        if (wearing) {
            val ws = if (compact) 6.4f else 7.0f
            Ui.circle(tx + 9.0f, ty + th - ws / 2.0f - 6.0f, 2.2f, accent)
            Ui.text("Wearing", tx + 14.0f, ty + th - ws - 6.0f, ws, ColorUtil.lerp(accent, -1, 0.35f))
        } else if (e != null && e.state == SkinLibrary.State.ERROR) {
            Ui.text(Ui.ellipsize("Not a skin", 6.6f, tw - 12.0f, false), tx + 6.0f, ty + th - 13.0f, 6.6f, Theme.DANGER)
        }
        Ui.outline(tx, ty, tw, th, RADIUS, 0.8f, if (wearing) 0 else 0x24FFFFFF)
        Ui.registerControl(tx, ty, tw, th, "skin " + name)
        if (wearing) {
            Ui.glow(tx + tw / 2.0f, ty + th / 2.0f, tw * 1.25f, ColorUtil.withAlpha(accent, 0.2f))
            Ui.accentOutline(tx - 1.5f, ty - 1.5f, tw + 3.0f, th + 3.0f, 8.5f, 1.4f, accent)
        }
        if (pointed) {
            val a = 0.5f + 0.5f * Math.sin(clock * 9.0).toFloat()
            Ui.outline(tx - 2.5f, ty - 2.5f, tw + 5.0f, th + 5.0f, 9.5f, 1.6f, ColorUtil.withAlpha(accent, a))
        }
    }

    private fun renderRow(e: SkinLibrary.Entry?, rx: Float, ry: Float, rw: Float, rh: Float, hover: Float, mx: Float, my: Float, accent: Int, pointed: Boolean) {
        val wearing = if (e == null) !skins.active() else skins.wearing(e)
        Ui.surface(rx, ry, rw, rh, RADIUS, ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_HOVER, hover))
        if (wearing) {
            Ui.roundRect(rx, ry, rw, rh, RADIUS, Theme.ACCENT_SOFT)
            Ui.accentOutline(rx, ry, rw, rh, RADIUS, 1.1f, accent)
        }
        if (pointed) {
            val a = 0.5f + 0.5f * Math.sin(clock * 9.0).toFloat()
            Ui.outline(rx - 1.5f, ry - 1.5f, rw + 3.0f, rh + 3.0f, 8.5f, 1.4f, ColorUtil.withAlpha(accent, a))
        }
        Ui.registerControl(rx, ry, rw, rh, "skin " + (if (e == null) "account" else e.name))
        val hs = rh - 8.0f
        val hx = rx + 4.0f
        val hy = ry + 4.0f
        head(e, hx, hy, hs)
        var right = rx + rw - 6.0f
        val overRow = mx >= rx && mx < rx + rw && my >= ry && my < ry + rh
        if (e != null && overRow) {
            moreButton(right - 5.0f, ry + rh / 2.0f, mx, my)
            right -= 14.0f
        }
        if (e != null && e.favorite) {
            ColorWidget.star(right - 4.0f, ry + rh / 2.0f, 3.2f, -11686, true)
            right -= 12.0f
        }
        val ts = 5.6f
        val model = when {
            e == null -> "ACCOUNT"
            e.state == SkinLibrary.State.ERROR -> "NOT A SKIN"
            else -> (if (e.slim) "SLIM" else "CLASSIC") + (if (e.hd()) " \u00b7 HD" else "") + (if (e.account) " \u00b7 ACCOUNT" else "")
        }
        val mw = Ui.widthBold(model, ts)
        Ui.textMiddle(model, right - mw, ry + rh / 2.0f, ts, if (e != null && e.state == SkinLibrary.State.ERROR) Theme.DANGER else Theme.TEXT_MUTED, true)
        right -= mw + 8.0f
        val nx = hx + hs + 7.0f
        val ns = 7.8f
        val name = if (e == null) "My account skin" else e.name
        if (wearing) {
            val wl = "Wearing"
            val ww = Ui.width(wl, 6.6f)
            Ui.textMiddle(wl, right - ww, ry + rh / 2.0f, 6.6f, accent, false)
            right -= ww + 8.0f
        }
        if (e != null && e === renaming) {
            renameField(nx - 3.0f, ry + 4.0f, Math.max(60.0f, right - nx), rh - 8.0f, ns, accent)
        } else {
            Ui.textBold(Ui.ellipsize(name, ns, right - nx, true), nx, ry + rh / 2.0f - ns / 2.0f - 0.5f, ns, if (wearing) Theme.TEXT else ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.3f + 0.7f * hover))
        }
    }

    private fun head(e: SkinLibrary.Entry?, hx: Float, hy: Float, hs: Float) {
        if (e == null) {
            val slim = BooleanArray(1)
            val r = SkinHooks.accountSkin(slim)
            val t = BodyProxy.texture(r)
            if (t > 0) {
                Ui.roundedImagePair(t, hx, hy, hs, hs, 2.0f, 0.125f, 0.125f, 0.25f, 0.25f, true, 0.625f, 0.125f, 0.75f, 0.25f, -1)
            }
            return
        }
        if (e.faceTexture() > 0) {
            Ui.roundedImage(e.faceTexture(), hx, hy, hs, hs, 2.0f, 0.0f, 0.0f, 1.0f, 1.0f, -1)
        } else if (e.state == SkinLibrary.State.ERROR) {
            Ui.roundRect(hx, hy, hs, hs, 2.0f, -12966872)
            errorMark(hx + hs / 2.0f, hy + hs / 2.0f, hs * 0.3f)
        } else {
            Ui.roundRect(hx, hy, hs, hs, 2.0f, Theme.TRACK)
        }
    }

    private fun picture(e: SkinLibrary.Entry?, tw: Float, th: Float, isOver: Boolean): Int {
        val lib = skins.library()
        val pv = skins.previews()
        val scale = Math.max(2.0f, Ui.px)
        val pw = Math.round(tw * scale)
        val ph = Math.round(th * scale)
        val skin: ResourceLocation?
        val slim: Boolean
        val key: String
        val version: Int
        val ready: Boolean
        if (e == null) {
            val s = BooleanArray(1)
            skin = SkinHooks.accountSkin(s)
            slim = s[0]
            key = "account|" + skin + "|" + slim
            version = 0
            ready = true
        } else {
            if (e.state == SkinLibrary.State.ERROR) return -1
            skin = e.location()
            slim = e.slim
            key = if (e.hash.isEmpty()) e.fileName() else e.hash
            version = e.version
            ready = e.state == SkinLibrary.State.READY && (pv.cardFresh(key, version, slim, pw, ph) || lib.want(e))
        }
        if (isOver && ClientClock.millis() - hoverStart > 250L && (e == null || e.state == SkinLibrary.State.READY && lib.want(e))) {
            val live = pv.drawLive(SkinPreviews.HOVER, key, skin, slim, Math.round(tw * Ui.px), Math.round(th * Ui.px), clock)
            if (live > 0) return live
        }
        return pv.card(key, skin, slim, version, ready, pw, ph)
    }

    private fun renameField(fx: Float, fy: Float, fw: Float, fh: Float, size: Float, accent: Int) {
        Ui.roundRect(fx, fy, fw, fh, 4.0f, -535555048)
        Ui.accentOutline(fx, fy, fw, fh, 4.0f, 0.9f, accent)
        val shown = tail(renameText, size, fw - 10.0f)
        Ui.textMiddle(shown, fx + 4.0f, fy + fh / 2.0f, size, -1, false)
        if (caret % 1.0f < 0.55f) Ui.rect(fx + 4.0f + Ui.width(shown, size) + 1.0f, fy + 2.5f, 0.8f, fh - 5.0f, -1)
    }

    override fun mouseDown(mx: Float, my: Float, button: Int): Boolean {
        if (!contains(mx, my)) {
            if (renaming != null) commitRename()
            filterFocused = false
            return false
        }
        val lib = skins.library()
        val fy = y + 1.0f
        val fh = 18.0f
        if (my >= fy && my < fy + fh) {
            if (mx >= x && mx < x + filterW()) {
                if (filter.isNotEmpty() && mx >= x + filterW() - 16.0f) {
                    filter = ""
                    ModSounds.gui(Sfx.CLICK)
                } else if (!filterFocused) {
                    ModSounds.gui(Sfx.CLICK)
                }
                filterFocused = true
                caret = 0.0f
                return true
            }
            filterFocused = false
            if (mx >= sortX() && mx < sortX() + sortW()) {
                val all = SkinLibrary.Sort.values()
                val i = skins.sort.get().ordinal
                skins.sort.set(all[(i + (if (button == 1) all.size - 1 else 1)) % all.size])
                ModSounds.gui(Sfx.SELECT)
                return true
            }
            if (mx >= favX() && mx < favX() + favW()) {
                skins.favoritesFirst.set(!skins.favoritesFirst.get())
                ModSounds.toggle(skins.favoritesFirst.get())
                return true
            }
            return true
        }
        filterFocused = false
        if (lib.undoEntry() != null && undoPill.contains(mx, my)) {
            skins.undo()
            ModSounds.gui(Sfx.CONFIRM)
            return true
        }
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val tx = tileX(s)
            val ty = tileY(s)
            if (mx < tx || mx >= tx + tw || my < ty || my >= ty + th) continue
            val e = at(s)
            if (renaming != null && renaming !== e) commitRename()
            if (e != null && e === renaming) return true
            val more = e != null && if (Density.dense()) {
                onMore(tx + tw - 11.0f, ty + th / 2.0f, mx, my)
            } else {
                onMore(tx + tw - 13.0f, ty + 5.0f + (if (Density.compact()) 9.5f else 11.0f) / 2.0f, mx, my)
            }
            if (button == 1 || more) {
                if (e != null) {
                    openMenu(e, if (more) tx + tw - 20.0f else mx, if (more) ty + 4.0f else my, if (more) 14.0f else 1.0f, if (more) 12.0f else 1.0f)
                    ModSounds.gui(Sfx.DROPDOWN)
                }
                return true
            }
            if (button == 0) {
                if (e == null) {
                    if (skins.active()) {
                        skins.wearAccount()
                        ModSounds.gui(Sfx.SELECT)
                    }
                } else if (e.state == SkinLibrary.State.ERROR) {
                    ModSounds.gui(Sfx.ERROR)
                } else if (!skins.wearing(e)) {
                    skins.wear(e)
                    ModSounds.gui(Sfx.SELECT)
                }
            }
            return true
        }
        if (renaming != null) commitRename()
        return true
    }

    private fun openMenu(e: SkinLibrary.Entry, ax: Float, ay: Float, aw: Float, ah: Float) {
        val lib = skins.library()
        val ok = e.state != SkinLibrary.State.ERROR
        val m = ContextMenu(e.name)
        m.add("Wear", null, ok && !skins.wearing(e)) { skins.wear(e) }
        m.add("Rename", null, true) {
            renaming = e
            renameText = e.name
            caret = 0.0f
        }
        m.add("Model: Classic", if (e.slim) null else "now", ok && e.slim) {
            lib.setSlim(e, false)
            skins.changed(e)
        }
        m.add("Model: Slim", if (e.slim) "now" else null, ok && !e.slim) {
            lib.setSlim(e, true)
            skins.changed(e)
        }
        m.add(if (e.favorite) "Remove from favorites" else "Add to favorites", null, true) { lib.setFavorite(e, !e.favorite) }
        m.add("Show in folder", null, true) {
            SkinFiles.showInFolder(File(lib.getDir(), e.fileName()))
        }
        m.add("Delete", "Undo for 5 s", true) { skins.delete(e) }
        Popovers.open(m, ax, ay, aw, ah)
    }

    private fun commitRename() {
        val e = renaming
        renaming = null
        if (e != null && skins.library().rename(e, renameText)) skins.changed(e)
    }

    override fun keyTyped(c: Char, key: Int): Boolean {
        if (renaming != null) {
            when {
                key == 1 -> renaming = null
                key == 28 || key == 156 -> commitRename()
                key == 14 -> {
                    if (renameText.isNotEmpty()) renameText = renameText.substring(0, renameText.length - 1)
                }
                GuiScreen.isKeyComboCtrlV(key) -> renameText = TextSetting.clean(renameText + GuiScreen.getClipboardString(), 32)
                GuiScreen.isKeyComboCtrlA(key) -> renameText = ""
                c >= ' ' && c != '\u007f' && renameText.length < 32 -> renameText = TextSetting.clean(renameText + c, 32)
            }
            caret = 0.0f
            ModSounds.key()
            return true
        }
        if (filterFocused) {
            when {
                key == 1 || key == 28 || key == 156 -> filterFocused = false
                key == 14 -> {
                    if (filter.isNotEmpty()) filter = filter.substring(0, filter.length - 1)
                }
                GuiScreen.isKeyComboCtrlV(key) -> filter = TextSetting.clean(filter + GuiScreen.getClipboardString(), 32)
                GuiScreen.isKeyComboCtrlA(key) -> filter = ""
                c >= ' ' && c != '\u007f' && filter.length < 32 -> filter = TextSetting.clean(filter + c, 32)
            }
            caret = 0.0f
            ModSounds.key()
            return true
        }
        return false
    }

    override val isFocused: Boolean
        get() = renaming != null || filterFocused

    override fun unfocus() {
        if (renaming != null) commitRename()
        filterFocused = false
    }

    override fun tooltip(mx: Float, my: Float): String? {
        if (!contains(mx, my)) return null
        val fy = y + 1.0f
        val fh = 18.0f
        if (my >= fy && my < fy + fh) {
            if (mx >= x && mx < x + filterW()) return "Shows only the skins whose name has these letters"
            if (mx >= sortX() && mx < sortX() + sortW()) {
                return skins.sort.get().description() + " (click for the next order; right-click for the one before)"
            }
            if (mx >= favX() && mx < favX() + favW()) {
                return if (skins.favoritesFirst.get()) "Favorites come first (click: in the order alone)" else "Favorites in the order with the rest (click: first)"
            }
            return null
        }
        if (skins.library().undoEntry() != null && undoPill.contains(mx, my)) return "Brings the skin back (and puts it on again if you wore it)"
        val tw = tileW()
        val th = tileH()
        for (s in 0 until count()) {
            val tx = tileX(s)
            val ty = tileY(s)
            if (mx < tx || mx >= tx + tw || my < ty || my >= ty + th) continue
            val e = at(s)
            if (e == null) {
                return if (skins.active()) "Your account's skin: click to wear it again (Use a Custom Skin turns off)" else "Your account's skin: you wear it now"
            }
            if (e.state == SkinLibrary.State.ERROR) return e.fileName() + ": " + e.error
            val model = if (e.slim) "Slim" else "Classic"
            val size = if (e.hd()) ", HD " + e.size + "\u00d7" + e.size else ""
            return e.name + " (" + model + size + "). " + (if (skins.wearing(e)) "You wear it now." else "Click to wear it.") + " \u22ef or right-click for more."
        }
        return null
    }

    override fun searchItems(out: SearchList.Items) {
        out.item(ACCOUNT, "My account skin", "Your account's own skin", "account", "default", "real skin")
        for (e in skins.library().entries()) {
            out.item(e.fileName(), e.name, "A skin of your library" + (if (e.hd()) " (HD)" else ""), if (e.slim) "slim" else "classic")
        }
    }

    @JvmSuppressWildcards
    override fun searchFilter(keys: Set<Any>?) {
        searchKeys = keys
        builtVersion = -1
    }

    override fun reveal(key: Any?): Float {
        build()
        for (s in 0 until count()) {
            if (keyOf(at(s)) != key) continue
            return tileY(s) - y
        }
        return -1.0f
    }

    override fun revealHeight(key: Any?): Float = tileH()
    override fun searchVersion(): Int = skins.library().version()

    private companion object {
        const val GAP = 6.0f
        const val RADIUS = 7.0f
        const val HEADER = 24.0f
        const val UNDO = 26.0f
        const val ACCOUNT = "\u0001account"
        const val FILTER_HINT = "Filter skins\u2026"

        fun keyOf(e: SkinLibrary.Entry?): String = if (e == null) ACCOUNT else e.fileName()

        fun tag(text: String, x: Float, y: Float, size: Float, h: Float): Float {
            val tw = Ui.widthBold(text, size) + 8.0f
            Ui.roundRect(x, y, tw, h, h / 2.0f, -1728053248)
            Ui.textMiddle(text, x + 4.0f, y + h / 2.0f, size, -419430401, true)
            return tw
        }

        fun moreButton(cx: Float, cy: Float, mx: Float, my: Float) {
            val over = Math.abs(mx - cx) < 7.0f && Math.abs(my - cy) < 6.0f
            Ui.roundRect(cx - 7.0f, cy - 5.5f, 14.0f, 11.0f, 5.5f, if (over) -872415232 else -1728053248)
            for (i in -1..1) Ui.circle(cx + i.toFloat() * 3.4f, cy, 1.05f, -251658241)
        }

        fun onMore(cx: Float, cy: Float, mx: Float, my: Float): Boolean = Math.abs(mx - cx) < 8.0f && Math.abs(my - cy) < 7.0f

        fun errorMark(cx: Float, cy: Float, r: Float) {
            Ui.circle(cx, cy, r, -10868176)
            Ui.line(cx, cy - r * 0.5f, cx, cy + r * 0.12f, Math.max(1.0f, r * 0.18f), true, Theme.DANGER)
            Ui.circle(cx, cy + r * 0.45f, Math.max(0.8f, r * 0.1f), Theme.DANGER)
        }

        fun tail(s: String, size: Float, maxWidth: Float): String {
            if (Ui.width(s, size) <= maxWidth) return s
            for (i in 1 until s.length) {
                val t = "\u2026" + s.substring(i)
                if (Ui.width(t, size) <= maxWidth) return t
            }
            return "\u2026"
        }
    }
}
