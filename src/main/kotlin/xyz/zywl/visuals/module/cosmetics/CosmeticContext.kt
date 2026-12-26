/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import java.util.Random
import xyz.zywl.visuals.module.cosmetics.art.ArtLook
import xyz.zywl.visuals.module.cosmetics.art.Placed
import xyz.zywl.visuals.module.cosmetics.capes.CapeCloth
import xyz.zywl.visuals.module.cosmetics.wings.WingBend
import xyz.zywl.visuals.render.Camera

internal class CosmeticContext(room: Int) {
    @JvmField var time = 0.0
    @JvmField var dt = 0.0f
    @JvmField var light = 1.0f
    @JvmField var preview = false
    @JvmField var shedding = true
    @JvmField var worn = false
    @JvmField var size = 1.0
    @JvmField var open = 1.0
    @JvmField var tempo = 1.0
    @JvmField var strength = 1.0
    @JvmField var glow = 1.0f
    @JvmField var lift = 0.0
    @JvmField var tilt = 0.0
    @JvmField var loose = 1.0

    @JvmField val move = CosmeticMotion()
    @JvmField val cam = Camera()
    @JvmField val flakes = Flakes(room)
    @JvmField val random = Random(20261226L)
    @JvmField val look = ArtLook()
    @JvmField val bend = WingBend()
    @JvmField val place = Placed()
    val cloth: CapeCloth by lazy { CapeCloth() }

    @JvmField var spaceX = 0.0
    @JvmField var spaceY = 0.0
    @JvmField var spaceZ = 0.0
    private var space: Camera? = null
    private var offX = 0.0
    private var offY = 0.0
    private var offZ = 0.0
    private val debt = DoubleArray(4)

    fun space(cam: Camera?, x: Double, y: Double, z: Double) {
        space = cam
        offX = x
        offY = y
        offZ = z
    }

    val canShed: Boolean
        get() = shedding && space != null && dt > 0.0f

    fun toSpace(x: Double, y: Double, z: Double): Boolean {
        val s = space ?: return false
        val dx = (x - cam.posX) * SCALE
        val dy = (y - cam.posY) * SCALE
        val dz = (z - cam.posZ) * SCALE
        val r = dx * cam.rightX + dy * cam.rightY + dz * cam.rightZ
        val u = dx * cam.upX + dy * cam.upY + dz * cam.upZ
        val f = dx * cam.forwardX + dy * cam.forwardY + dz * cam.forwardZ
        spaceX = offX + s.posX + s.rightX * r + s.upX * u + s.forwardX * f
        spaceY = offY + s.posY + s.rightY * r + s.upY * u + s.forwardY * f
        spaceZ = offZ + s.posZ + s.rightZ * r + s.upZ * u + s.forwardZ * f
        return true
    }

    fun due(slot: Int, perSecond: Double): Int {
        val rate = perSecond * loose
        if (!canShed || rate <= 0.0) return 0
        debt[slot] += rate * dt
        val n = Math.min(6, debt[slot].toInt())
        debt[slot] -= n.toDouble()
        if (debt[slot] > 1.0) debt[slot] = 0.0
        return n
    }

    fun rnd(): Double = random.nextDouble()

    fun rnd(from: Double, to: Double): Double = from + (to - from) * random.nextDouble()

    companion object {
        const val SCALE = 0.9375
    }
}
