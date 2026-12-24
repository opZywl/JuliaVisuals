/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.gui

import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting

object Density {
    private var setting: ModeSetting<Mode>? = null

    @JvmStatic
    fun attach(setting: ModeSetting<Mode>?) {
        this.setting = setting
    }

    @JvmStatic
    fun get(): Mode = setting?.get() ?: Mode.COMPACT

    @JvmStatic
    fun compact(): Boolean = get() != Mode.COMFORTABLE

    @JvmStatic
    fun dense(): Boolean = get() == Mode.DENSE

    @JvmStatic
    fun text(): Float = when (get()) {
        Mode.COMFORTABLE -> 10.0f
        Mode.COMPACT -> 8.8f
        Mode.DENSE -> 8.0f
    }

    @JvmStatic
    fun small(): Float = when (get()) {
        Mode.COMFORTABLE -> 8.5f
        Mode.COMPACT -> 7.8f
        Mode.DENSE -> 7.2f
    }

    @JvmStatic
    fun row(): Float = when (get()) {
        Mode.COMFORTABLE -> 26.0f
        Mode.COMPACT -> 16.0f
        Mode.DENSE -> 14.0f
    }

    @JvmStatic
    fun control(): Float = when (get()) {
        Mode.COMFORTABLE -> 20.0f
        Mode.COMPACT -> 12.5f
        Mode.DENSE -> 11.5f
    }

    @JvmStatic
    fun header(): Float = when (get()) {
        Mode.COMFORTABLE -> 26.0f
        Mode.COMPACT -> 15.0f
        Mode.DENSE -> 13.5f
    }

    @JvmStatic
    fun headerText(): Float = when (get()) {
        Mode.COMFORTABLE -> 8.2f
        Mode.COMPACT -> 7.3f
        Mode.DENSE -> 6.8f
    }

    @JvmStatic
    fun gap(): Float = when (get()) {
        Mode.COMFORTABLE -> 0.0f
        Mode.COMPACT, Mode.DENSE -> 1.0f
    }

    @JvmStatic
    fun cardScale(): Float = when (get()) {
        Mode.COMFORTABLE -> 1.0f
        Mode.COMPACT -> 0.6f
        Mode.DENSE -> 0.46f
    }

    @JvmStatic
    fun textCardH(comfortable: Float): Float = when (get()) {
        Mode.COMFORTABLE -> comfortable
        Mode.COMPACT -> Math.round(comfortable * 0.72f).toFloat()
        Mode.DENSE -> 17.0f
    }

    @JvmStatic
    fun togglesPerRow(width: Float): Int = when (get()) {
        Mode.COMFORTABLE -> 1
        Mode.COMPACT -> if (width >= 230.0f) 2 else 1
        Mode.DENSE -> when {
            width >= 420.0f -> 3
            width >= 210.0f -> 2
            else -> 1
        }
    }

    enum class Mode(private val displayName: String, private val description: String) : Displayable {
        COMFORTABLE("Comfortable", "Roomy rows with the full controls: the original look"),
        COMPACT("Compact", "Thin rows, two toggles to a row: 15 to 20 settings on one screen"),
        DENSE("Dense", "Tighter still, three toggles to a row on a wide panel");

        override fun displayName(): String = displayName

        override fun description(): String = description
    }
}
