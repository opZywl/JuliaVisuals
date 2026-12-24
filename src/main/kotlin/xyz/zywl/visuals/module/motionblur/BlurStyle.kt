/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.motionblur

import xyz.zywl.visuals.setting.Displayable

enum class BlurStyle(private val label: String, private val details: String, private val trails: Boolean, private val camera: Boolean) : Displayable {
    CLASSIC("Classic", "Frame blending: fading trails", true, false),
    REALISTIC("Realistic", "Camera blur, like shader packs", false, true),
    HYBRID("Hybrid", "Camera blur plus faint trails", true, true),
    ;

    override fun displayName(): String = label

    override fun description(): String = details

    fun trails(): Boolean = trails

    fun camera(): Boolean = camera
}
