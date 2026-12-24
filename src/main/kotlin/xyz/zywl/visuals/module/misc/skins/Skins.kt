/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.misc.skins

import java.io.File
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.module.Module
import xyz.zywl.visuals.module.watermark.IslandIcons
import xyz.zywl.visuals.module.weapons.RadialWheel
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.TextSetting

class Skins(
    private val owner: Module,
    @JvmField val on: BooleanSetting,
    @JvmField val worn: TextSetting,
    @JvmField val sort: ModeSetting<SkinLibrary.Sort>,
    @JvmField val favoritesFirst: BooleanSetting,
    @JvmField val autoModel: BooleanSetting,
    @JvmField val rememberSearches: BooleanSetting,
    @JvmField val notify: BooleanSetting,
    @JvmField val askBeforeAccount: BooleanSetting,
) {
    private var library: SkinLibrary? = null
    private var wheel: RadialWheel? = null
    private var wheelContent: SkinWheelContent? = null
    private var previews: SkinPreviews? = null
    private var wornEntry: SkinLibrary.Entry? = null
    private var resolvedFrom: String? = null
    private var shown: Any? = null
    private var warnedAbout: String? = null

    init {
        worn.addListener { resolvedFrom = null }
    }

    fun library(): SkinLibrary {
        val lib = library ?: SkinLibrary(File(Core.instance!!.dataDir, "skins")).also {
            library = it
            it.load()
        }
        lib.autoModel = autoModel.get()
        return lib
    }

    @JvmName("previews")
    internal fun previews(): SkinPreviews = previews ?: SkinPreviews().also { previews = it }

    fun active(): Boolean = owner.isEnabled && on.get() && wornEntry != null

    fun wornEntry(): SkinLibrary.Entry? {
        resolve()
        return wornEntry
    }

    @JvmName("tried")
    internal fun tried(): SkinSearch.Result? = null

    fun update() {
        val lib = library()
        resolve()
        lib.update(shown as? SkinLibrary.Entry)
        if (!active()) {
            show(null)
            return
        }
        if (lib.want(wornEntry)) {
            show(wornEntry)
        } else {
            val previous = shown as? SkinLibrary.Entry
            if (previous != null && previous !== wornEntry) {
                lib.want(previous)
            }
        }
    }

    fun stop() {
        show(null)
    }

    private fun show(what: Any?) {
        shown = what
        if (what is SkinLibrary.Entry) {
            SkinHooks.wear(what.location(), what.slim)
        } else {
            SkinHooks.wear(null, false)
        }
    }

    private fun resolve() {
        val v = worn.get()
        val lib = library()
        val entry = wornEntry
        if (v == resolvedFrom && (entry == null || lib.contains(entry))) {
            return
        }
        resolvedFrom = v
        wornEntry = null
        if (v.isEmpty()) {
            return
        }
        val bar = v.indexOf('|')
        val hash = if (bar < 0) v else v.substring(0, bar)
        val name = if (bar < 0) "" else v.substring(bar + 1)
        var e = lib.byHash(hash)
        if (e == null && name.isNotEmpty()) {
            e = lib.byName(name)
        }
        if (e != null) {
            wornEntry = e
            return
        }
        if (on.get() && owner.isEnabled && v != warnedAbout) {
            warnedAbout = v
            Core.chat("Skins: " + (if (name.isEmpty()) "the skin picked" else "\u00a7f" + name + "\u00a77") +
                " isn't in your skin library, so your account skin shows. Add it in Misc \u203a Skins.")
        }
    }

    fun wear(e: SkinLibrary.Entry?) {
        if (e == null || e.state == SkinLibrary.State.ERROR) {
            return
        }
        val lib = library()
        worn.set(value(e))
        resolvedFrom = null
        resolve()
        lib.worn(e)
        lib.want(e)
        turnOn()
    }

    private fun turnOn() {
        if (!on.get()) {
            on.set(true)
        }
        if (!owner.isEnabled) {
            owner.isEnabled = true
        }
    }

    fun wearAccount() {
        on.set(false)
        show(null)
    }

    fun wearing(e: SkinLibrary.Entry?): Boolean = e != null && active() && e === wornEntry

    fun changed(e: SkinLibrary.Entry?) {
        if (e === wornEntry) {
            worn.set(value(e!!))
            resolvedFrom = worn.get()
            if (shown === e) {
                show(e)
            }
        }
    }

    fun delete(e: SkinLibrary.Entry) {
        val wasWorn = wearing(e)
        if (wasWorn) {
            wearAccount()
        }
        library().delete(e, wasWorn)
        previews?.forget(e.hash)
    }

    fun undo() {
        val wasWorn = BooleanArray(1)
        val e = library().undo(wasWorn)
        if (e != null && wasWorn[0]) {
            wear(e)
        }
    }

    fun shownSkin(): ResourceLocation? = SkinHooks.worn()

    @JvmName("ownerOn")
    internal fun ownerOn(): Boolean = owner.isEnabled

    fun wheel(): RadialWheel? {
        if (wheel == null) {
            val content = SkinWheelContent(this)
            wheelContent = content
            wheel = RadialWheel.create(content)
        }
        return wheel
    }

    @JvmName("announce")
    internal fun announce(name: String?) {
        if (!notify.get()) {
            return
        }
        Core.instance!!.waterMark?.uiNotice("skin", "Skin: " + name, IslandIcons.Icon.SKIN)
    }

    fun cycle(dir: Int) {
        wheel()
        val favs = wheelContent!!.favorites()
        if (favs.isEmpty()) {
            if (notify.get()) {
                Core.instance!!.waterMark?.uiNotice("skin", "No favorite skins yet", IslandIcons.Icon.SKIN)
            }
            return
        }
        val entry = wornEntry
        val at = if (active() && entry != null) favs.indexOf(entry) else -1
        val next = if (at < 0) {
            if (dir > 0) 0 else favs.size - 1
        } else {
            ((at + dir) % favs.size + favs.size) % favs.size
        }
        val e = favs[next]
        wear(e)
        announce(e.name)
    }

    @JvmName("accountRefused")
    internal fun accountRefused(e: SkinLibrary.Entry?): String =
        "Changing your Mojang account's skin needs the internet, which this offline build never uses."

    fun currentWidget(): Widget = CurrentSkinWidget(this)

    fun backWidget(): Widget = SkinBackWidget(this)

    fun addWidget(): Widget = AddSkinsWidget(this)

    fun libraryWidget(): Widget = SkinLibraryWidget(this)

    companion object {
        @JvmStatic
        fun value(e: SkinLibrary.Entry): String = e.hash + "|" + e.name
    }
}
