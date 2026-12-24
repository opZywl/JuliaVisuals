/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import net.minecraft.client.settings.KeyBinding
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Keybinds
import xyz.zywl.visuals.gui.Ui
import xyz.zywl.visuals.module.weapons.WheelContent
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil

internal class SkinWheelContent(private val skins: Skins) : WheelContent {
    private val favorites = ArrayList<SkinLibrary.Entry>()
    private var builtVersion = -1
    private var previous: SkinLibrary.Entry? = null
    private var hasPrevious = false

    @JvmSuppressWildcards
    fun favorites(): List<SkinLibrary.Entry> {
        val lib = skins.library()
        if (lib.version() != builtVersion) {
            builtVersion = lib.version()
            favorites.clear()
            for (e in lib.sorted(SkinLibrary.Sort.NAME, true, null)) {
                if (!e.favorite || e.state == SkinLibrary.State.ERROR) continue
                favorites.add(e)
            }
        }
        return favorites
    }

    private fun entry(index: Int): SkinLibrary.Entry? {
        val f = favorites()
        return if (index >= 1 && index - 1 < f.size) f[index - 1] else null
    }

    override fun size(): Int = 1 + favorites().size

    override fun perPage(): Int = 0

    override fun current(): Int {
        if (!skins.active()) return 0
        if (skins.tried() != null) return -1
        val f = favorites()
        val worn = skins.wornEntry() ?: return -1
        val i = f.indexOf(worn)
        return if (i < 0) -1 else i + 1
    }

    override fun apply(index: Int): Boolean {
        val was = if (skins.active() && skins.tried() == null) skins.wornEntry() else null
        val accountBefore = !skins.active()
        if (index == 0) {
            if (accountBefore) return false
            previous = was
            hasPrevious = was != null
            skins.wearAccount()
            skins.announce("My account skin")
            return true
        }
        val e = entry(index)
        if (e == null || skins.wearing(e)) return false
        previous = was
        hasPrevious = true
        skins.wear(e)
        skins.announce(e.name)
        return true
    }

    override fun swapBack(): Boolean {
        if (!hasPrevious) return false
        val back = previous
        val now = if (skins.active() && skins.tried() == null) skins.wornEntry() else null
        if (back != null && !skins.library().contains(back)) return false
        previous = now
        if (back == null) {
            if (!skins.active()) return false
            skins.wearAccount()
            skins.announce("My account skin")
        } else {
            skins.wear(back)
            skins.announce(back.name)
        }
        return true
    }

    override fun name(index: Int): String {
        if (index < 0) {
            if (!skins.active()) return "My account skin"
            val trial = skins.tried()
            trial?.name?.let { return it }
            val worn = skins.wornEntry()
            return if (worn == null) "My account skin" else worn.name
        }
        if (index == 0) return "My account skin"
        val e = entry(index)
        return if (e == null) "?" else e.name
    }

    override fun detail(index: Int): String {
        val e = if (index < 0) {
            (if (skins.active() && skins.tried() == null) skins.wornEntry() else null)
                ?: return if (skins.active()) "Not saved" else "Everyone sees it"
        } else {
            if (index == 0) return "Everyone sees it"
            entry(index) ?: return ""
        }
        return (if (e.slim) "Slim" else "Classic") + (if (e.hd()) " \u00b7 HD " + e.size else "")
    }

    override fun target(): String = "Only you see it"

    override fun usable(): Boolean = skins.ownerOn()

    override fun key(): KeyBinding? = Keybinds.skinWheel

    override fun pressed() {
        val lib = skins.library()
        for (e in favorites()) {
            lib.ensureFace(e)
        }
    }

    override fun lit(index: Int) {
    }

    override fun idle() {
    }

    override fun prepare(shown: IntArray, count: Int, lit: Int, middle: Int, slotPx: Int, bigPx: Int, live: Boolean, time: Double) {
    }

    override fun picture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean =
        head(index, x, y, size * 0.74f, alpha)

    override fun bigPicture(index: Int, x: Float, y: Float, size: Float, alpha: Float): Boolean =
        head(index, x, y, size * 0.5f, alpha)

    private fun head(index: Int, x: Float, y: Float, s: Float, alpha: Float): Boolean {
        val color = ColorUtil.withAlpha(-1, Math.max(0.0f, Math.min(1.0f, alpha)))
        val r = s * 0.16f
        val e: SkinLibrary.Entry?
        val account: Boolean
        if (index < 0) {
            val trial = if (skins.active()) skins.tried() else null
            if (trial != null && trial.texture != null) {
                trial.location()?.let { return face(it, x, y, s, r, color) }
            }
            e = if (skins.active()) skins.wornEntry() else null
            account = e == null
        } else {
            account = index == 0
            e = if (account) null else entry(index)
        }
        if (account) {
            return face(SkinHooks.accountSkin(BooleanArray(1)), x, y, s, r, color)
        }
        if (e == null || e.faceTexture() <= 0) return false
        Ui.roundedImage(e.faceTexture(), x - s / 2.0f, y - s / 2.0f, s, s, r, 0.0f, 0.0f, 1.0f, 1.0f, color)
        return true
    }

    private companion object {
        private fun face(skin: ResourceLocation, x: Float, y: Float, s: Float, r: Float, color: Int): Boolean {
            val t = BodyProxy.texture(skin)
            if (t <= 0) return false
            Ui.roundedImagePair(t, x - s / 2.0f, y - s / 2.0f, s, s, r,
                0.125f, 0.125f, 0.25f, 0.25f, true, 0.625f, 0.125f, 0.75f, 0.25f, color)
            return true
        }
    }
}
