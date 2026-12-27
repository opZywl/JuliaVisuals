/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core

internal object OutlineBrush {
    private const val LAP = 1800.0

    fun draw(style: OutlineStyle, look: OutlineLook, clock: Double) {
        look.time = (clock % LAP).toFloat()
        look.calm = Core.instance?.isReduceFlashing == true
        style.apply(look)
        if (OutlineShader.usable(style.key)) OutlineShader.draw(style.key, look) else PlainOutline.draw(look)
    }

    fun wander(look: OutlineLook) {
        val t = ClientClock.seconds()
        val x = if (look.eyeX > look.sizeX) look.eyeX - look.sizeX else -look.eyeX
        val z = if (look.eyeZ > look.sizeZ) look.eyeZ - look.sizeZ else -look.eyeZ
        val across = (0.5 + 0.30 * Math.sin(t * 0.83)).toFloat()
        val up = (0.5 + 0.28 * Math.sin(t * 1.21 + 1.0)).toFloat()
        look.aimY = up * look.sizeY
        if (x > z) {
            look.side = if (look.eyeX > look.sizeX) OutlineLook.EAST else OutlineLook.WEST
            look.aimX = if (look.side == OutlineLook.EAST) look.sizeX else 0.0f
            look.aimZ = across * look.sizeZ
        } else {
            look.side = if (look.eyeZ > look.sizeZ) OutlineLook.SOUTH else OutlineLook.NORTH
            look.aimX = across * look.sizeX
            look.aimZ = if (look.side == OutlineLook.SOUTH) look.sizeZ else 0.0f
        }
    }
}
