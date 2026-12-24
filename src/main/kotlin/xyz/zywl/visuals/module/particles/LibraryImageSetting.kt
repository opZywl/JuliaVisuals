/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.setting.HasWidget
import xyz.zywl.visuals.setting.Setting

open class LibraryImageSetting(id: String, name: String, description: String) : Setting(id, name, description), HasWidget {
    private var imageName = ""
    private var checkedName: String? = null
    private var warnedName: String? = null
    private var checkedVersion = -1

    open fun get(): String = imageName

    open fun set(image: String?) {
        val next = image ?: ""
        if (next != imageName) {
            imageName = next
            fireChanged()
        }
    }

    open fun texture(): Int {
        val p = particles()
        if (p == null || imageName.isEmpty()) return -1
        p.ensureLibrary()
        return p.imageTexture(imageName)
    }

    open fun warnedForTest(): String? = warnedName

    open fun warnIfMissing(where: String?, instead: String?) {
        val p = particles()
        if (p == null || imageName.isEmpty() || imageName == warnedName) return
        val version = p.libraryVersion()
        if (imageName == checkedName && version == checkedVersion) return
        checkedName = imageName
        checkedVersion = version
        p.ensureLibrary()
        if (!p.imageNames().contains(imageName)) {
            warnedName = imageName
            Core.chat("$where: the image §f${imageName}§7 isn't in the Particles section's image library any more; $instead.")
        }
    }

    override fun createWidget(): Widget = LibraryImageWidget(this)

    override fun reset() {
        set("")
    }

    override fun toJson(): JsonElement = JsonPrimitive(imageName)

    override fun fromJson(json: JsonElement?) {
        if (json != null && json.isJsonPrimitive) set(json.asString)
    }

    companion object {
        @JvmStatic
        fun particles(): ParticlesModule? = Core.instance?.modules?.get("particles") as? ParticlesModule
    }
}
