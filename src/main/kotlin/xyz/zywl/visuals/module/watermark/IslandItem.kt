/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import java.util.Collections
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting

internal abstract class IslandItem(
    @JvmField protected val wm: WaterMarkModule,
    @JvmField val id: String,
    @JvmField val name: String,
    @JvmField val description: String?,
    @JvmField val listIcon: IslandIcons.Icon?
) {
    @JvmField var shown: BooleanSetting? = null
    private val options = ArrayList<Setting>()
    @JvmField val width = Spring()
    @JvmField var blockX = 0.0f
    @JvmField var blockW = 0.0f
    @JvmField var full = 0.0f
    @JvmField var presence = 0.0f
    @JvmField var inBar = false
    @JvmField var inBarKnown = false
    @JvmField var rowGlow = -1.0f
    private var held = 0.0f
    private var smallerSince = 0L
    @JvmField var iconChoice: IconSetting? = null
    @JvmField var iconTint: ModeSetting<WaterMarkModule.IconTint>? = null
    @JvmField var lastIconColor = 0

    fun <S : Setting> option(setting: S): S {
        options.add(setting)
        return wm.registerNested(setting)
    }

    protected fun shared(setting: Setting) {
        options.add(setting)
    }

    protected fun icons(def: IslandIcons.Icon?, vararg choices: IslandIcons.Icon): IconSetting {
        val choice = iconChoice(def, *choices)
        iconTint = option(
            ModeSetting("$id.iconColor", "Icon Color", "The icon's color.", WaterMarkModule.IconTint::class.java, WaterMarkModule.IconTint.SOFT)
                .visibleWhen<ModeSetting<WaterMarkModule.IconTint>>(BooleanSupplier { iconChoice!!.get() != null })
        )
        return choice
    }

    protected fun iconChoice(def: IslandIcons.Icon?, vararg choices: IslandIcons.Icon): IconSetting {
        val choice = option(IconSetting("$id.icon", "Icon", "The icon before the value, or none.", def, *choices))
        iconChoice = choice
        return choice
    }

    open fun showsIcon(): Boolean = wm.icons.get() && iconChoice?.get() != null

    open fun iconSpace(s: IslandStyle): Float = if (showsIcon()) s.icon + s.gap else 0.0f

    open fun iconColor(s: IslandStyle, x: Float): Int {
        val tint = iconTint
        return wm.tint(if (tint == null) WaterMarkModule.IconTint.SOFT else tint.get(), s, x)
    }

    open fun drawIcon(d: IslandDraw, s: IslandStyle, x: Float, cy: Float): Float {
        if (!showsIcon()) {
            return x
        }
        lastIconColor = iconColor(s, x + s.icon / 2.0f)
        d.icon(iconChoice!!.get(), x, cy - s.icon / 2.0f, s.icon, lastIconColor)
        return x + s.icon + s.gap
    }

    open fun options(): List<Setting> = Collections.unmodifiableList(options)

    open fun available(): Boolean = true

    open fun panelValue(): String? = null

    open fun panelDescription(): String {
        val d = description?.trim { it <= ' ' }.orEmpty()
        return if (d.endsWith(".")) d.dropLast(1) else d
    }

    open fun panelSetup(): String? = null

    open fun tick() {
    }

    open fun frame(dt: Float, d: IslandDraw, s: IslandStyle) {
    }

    abstract fun measure(d: IslandDraw, s: IslandStyle): Float

    abstract fun draw(d: IslandDraw, s: IslandStyle, x: Float, cy: Float)

    open fun hit(mx: Float, my: Float, x: Float, cy: Float, s: IslandStyle, hit: Hit): Boolean = false

    open fun click(hit: Hit, mx: Float, my: Float) {
    }

    fun settle(wanted: Float, nowMs: Long): Float {
        if (wanted >= held || held <= 0.0f) {
            held = wanted
            smallerSince = 0L
        } else if (smallerSince == 0L) {
            smallerSince = nowMs
        } else if (nowMs - smallerSince > 1500L) {
            held = wanted
            smallerSince = 0L
        }
        return held
    }

    fun resetHeld() {
        held = 0.0f
        smallerSince = 0L
    }

    class Hit {
        @JvmField var item: IslandItem? = null
        @JvmField var x = 0.0f
        @JvmField var y = 0.0f
        @JvmField var w = 0.0f
        @JvmField var h = 0.0f
        @JvmField var action = 0
        @JvmField var tooltip: String? = null
        @JvmField var clickable = false

        fun set(item: IslandItem?, x: Float, y: Float, w: Float, h: Float, action: Int, tooltip: String?, clickable: Boolean) {
            this.item = item
            this.x = x
            this.y = y
            this.w = w
            this.h = h
            this.action = action
            this.tooltip = tooltip
            this.clickable = clickable
        }

        fun clear() {
            item = null
            tooltip = null
            clickable = false
            action = 0
        }
    }
}
