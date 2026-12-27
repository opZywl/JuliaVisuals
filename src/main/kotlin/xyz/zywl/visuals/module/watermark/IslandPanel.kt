/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

internal interface IslandPanel {
    fun measure(d: IslandDraw, s: IslandStyle, sw: Float, sh: Float, minW: Float, maxH: Float): FloatArray

    fun draw(
        d: IslandDraw, s: IslandStyle, x: Float, y: Float, w: Float, h: Float,
        headerA: Float, rowsT: Float, rowsA: Float, hover: IslandItem.Hit, dt: Float
    )

    fun hit(mx: Float, my: Float, s: IslandStyle, hit: IslandItem.Hit): Boolean

    fun wheel(dwheel: Int): Boolean = false
}
