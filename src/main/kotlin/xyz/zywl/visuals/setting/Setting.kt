/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.setting

import com.google.gson.JsonElement
import java.util.function.BooleanSupplier
import java.util.function.Supplier

abstract class Setting protected constructor(val id: String, val name: String, val description: String) {
    private var customLabel: String? = null
    private var visibility: BooleanSupplier? = null
    private var unavailable: Supplier<String>? = null
    private var nested = false
    private var notSearched = false
    private var notSaved = false
    private val listeners = ArrayList<Runnable>()

    var label: String
        get() = customLabel ?: name
        set(value) {
            customLabel = if (value == name) null else value
        }

    var group: String? = null
        private set

    var owner: SettingStyle? = null
        private set

    var keywords: Array<String> = NO_KEYWORDS
        private set

    var preview: Runnable? = null
        private set

    var isPersonal = false
        private set

    var isFoundAnywhere = false
        private set

    val isVisible: Boolean
        get() {
            val style = owner
            val condition = visibility
            return !((style != null && !style.isShown()) || (condition != null && !condition.asBoolean))
        }

    val isVisibleIgnoringStyle: Boolean
        get() = visibility?.asBoolean ?: true

    val isSearched: Boolean
        get() = !notSearched

    open val isSaved: Boolean
        get() = !notSaved

    @Suppress("UNCHECKED_CAST")
    private fun <S : Setting> self(): S = this as S

    fun <S : Setting> group(group: String?): S {
        this.group = group
        return self()
    }

    fun <S : Setting> visibleWhen(condition: BooleanSupplier): S {
        val previous = visibility
        visibility = if (previous == null) condition else BooleanSupplier { previous.asBoolean && condition.asBoolean }
        return self()
    }

    fun hasCondition(): Boolean = visibility != null

    fun <S : Setting> unavailableWhen(reason: Supplier<String>?): S {
        unavailable = reason
        return self()
    }

    fun unavailableReason(): String? = unavailable?.get()

    fun <S : Setting> preview(action: Runnable?): S {
        preview = action
        return self()
    }

    fun <S : Setting> foundAnywhere(): S {
        isFoundAnywhere = true
        return self()
    }

    fun livesIn(place: SettingStyle?): Boolean {
        val style = owner
        return style === place || style != null && style.tab === place && place != null
    }

    fun <S : Setting> ownedBy(style: SettingStyle?): S {
        owner = style
        return self()
    }

    fun <S : Setting> keywords(vararg words: String): S {
        keywords = arrayOf(*words)
        return self()
    }

    open fun showInMenu(): Boolean = !nested

    fun <S : Setting> nested(): S {
        nested = true
        return self()
    }

    fun <S : Setting> personal(): S {
        isPersonal = true
        return self()
    }

    fun <S : Setting> notSearched(): S {
        notSearched = true
        return self()
    }

    fun <S : Setting> notSaved(): S {
        notSaved = true
        return self()
    }

    fun addListener(listener: Runnable) {
        listeners.add(listener)
    }

    protected fun fireChanged() {
        for (i in listeners.indices) {
            listeners[i].run()
        }
    }

    abstract fun reset()

    abstract fun toJson(): JsonElement?

    abstract fun fromJson(json: JsonElement?)

    private companion object {
        val NO_KEYWORDS = arrayOf<String>()
    }
}
