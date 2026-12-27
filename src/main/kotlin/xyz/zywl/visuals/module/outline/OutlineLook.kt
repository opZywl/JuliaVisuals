/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.outline

internal class OutlineLook {
    @JvmField var x = 0.0
    @JvmField var y = 0.0
    @JvmField var z = 0.0
    @JvmField var sizeX = 1.0f
    @JvmField var sizeY = 1.0f
    @JvmField var sizeZ = 1.0f
    @JvmField var eyeX = 0.0f
    @JvmField var eyeY = 0.0f
    @JvmField var eyeZ = 0.0f

    @JvmField var aimX = 0.5f
    @JvmField var aimY = 1.0f
    @JvmField var aimZ = 0.5f
    @JvmField var aim = 1.0f
    @JvmField var side = UP

    @JvmField var colorA = -1
    @JvmField var colorB = -1
    @JvmField var colorC = -1
    @JvmField var line = 0.012f
    @JvmField var reach = 0.3f
    @JvmField var power = 1.0f
    @JvmField var fill = 0.0f
    @JvmField var extent = 0.0f
    @JvmField val option = FloatArray(4)

    @JvmField var opacity = 1.0f
    @JvmField var onlySide = false
    @JvmField var calm = false
    @JvmField var grown = 1.0f
    @JvmField var broken = 0.0f
    @JvmField var breaking = Breaking.OFF
    @JvmField var burst = 0.0f
    @JvmField var time = 0.0f
    @JvmField var seed = 0.0f
    @JvmField val laid = IntArray(FACES)
    @JvmField val buried = IntArray(FACES)

    fun colors(a: Int, b: Int = a, c: Int = b) {
        colorA = a
        colorB = b
        colorC = c
    }

    fun options(a: Float, b: Float = 0.0f, c: Float = 0.0f, d: Float = 0.0f) {
        option[0] = a
        option[1] = b
        option[2] = c
        option[3] = d
    }

    fun reset() {
        opacity = 1.0f
        onlySide = false
        calm = false
        grown = 1.0f
        broken = 0.0f
        breaking = Breaking.OFF
        burst = 0.0f
        aim = 1.0f
        laid.fill(0)
        buried.fill(0)
    }

    fun place(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) {
        x = x0
        y = y0
        z = z0
        sizeX = (x1 - x0).toFloat()
        sizeY = (y1 - y0).toFloat()
        sizeZ = (z1 - z0).toFloat()
    }

    fun seenFrom(eyeX: Double, eyeY: Double, eyeZ: Double) {
        this.eyeX = (eyeX - x).toFloat()
        this.eyeY = (eyeY - y).toFloat()
        this.eyeZ = (eyeZ - z).toFloat()
    }

    fun faces(face: Int): Boolean = when (face) {
        DOWN -> eyeY < 0.0f
        UP -> eyeY > sizeY
        NORTH -> eyeZ < 0.0f
        SOUTH -> eyeZ > sizeZ
        WEST -> eyeX < 0.0f
        else -> eyeX > sizeX
    }

    fun slimness(): Float = 0.45f + 0.55f * Math.min(1.0, Math.cbrt(sizeX.toDouble() * sizeY * sizeZ)).toFloat()

    companion object {
        const val FACES = 6
        const val DOWN = 0
        const val UP = 1
        const val NORTH = 2
        const val SOUTH = 3
        const val WEST = 4
        const val EAST = 5
    }
}
