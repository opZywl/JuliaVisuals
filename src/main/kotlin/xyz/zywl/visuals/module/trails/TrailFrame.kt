/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import net.minecraft.world.World
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.trail.LightCache
import xyz.zywl.visuals.module.ambience.FogCapture
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.Easing

class TrailFrame {
    @JvmField val cam = Camera()
    @JvmField var viewX = 0.0
    @JvmField var viewY = 0.0
    @JvmField var viewZ = 0.0
    @JvmField var eyeX = 0.0
    @JvmField var eyeY = 0.0
    @JvmField var eyeZ = 0.0
    @JvmField var partialTicks = 0.0f
    @JvmField var dt = 0.0f
    @JvmField var now = 0.0
    @JvmField var colorTime = 0.0
    @JvmField var preview = false
    @JvmField var world: World? = null
    @JvmField var nearInner = 0.0f
    @JvmField var nearOuter = 0.0f
    @JvmField var pixelsPerBlock = 0.0f
    @JvmField var fog = false
    @JvmField var lit = false
    private val lights = LightCache()
    private val pieces = arrayOfNulls<FxParticles>(TrailStyle.entries.size)
    @JvmField var pieceCapacity = 768
    private val stores = arrayOfNulls<TrailStyleBase.Store>(TrailStyle.entries.size)

    fun lightAt(x: Double, y: Double, z: Double): Float =
        if (lit) lights.at(world, x, y, z) else 1.0f

    fun updateLight() {
        if (lit) {
            lights.frame(world, partialTicks)
        }
    }

    fun pieces(type: TrailStyle): FxParticles {
        val i = type.ordinal
        val current = pieces[i]
        if (current != null) {
            return current
        }
        val item = FxParticles(pieceCapacity, preview)
        pieces[i] = item
        return item
    }

    fun piecesIfAny(type: TrailStyle): FxParticles? = pieces[type.ordinal]

    fun pieceCount(): Int {
        var n = 0
        for (p in pieces) {
            if (p == null) continue
            n += p.size()
        }
        return n
    }

    fun clearPieces(type: TrailStyle?) {
        for (i in pieces.indices) {
            if (type == null || type.ordinal == i) {
                pieces[i]?.clear()
                stores[i]?.clear()
            }
        }
    }

    fun store(type: TrailStyle): TrailStyleBase.Store? = stores[type.ordinal]

    fun setStore(type: TrailStyle, store: TrailStyleBase.Store?) {
        stores[type.ordinal] = store
    }

    fun allPieces(): Int {
        var n = pieceCount()
        for (s in stores) {
            if (s == null) continue
            n += s.size()
        }
        return n
    }

    fun nearFade(x: Double, y: Double, z: Double): Float {
        if (nearOuter <= 0.0f) {
            return 1.0f
        }
        val dx = x - eyeX
        val dy = y - eyeY
        val dz = z - eyeZ
        val d = Math.sqrt(dx * dx + dy * dy + dz * dz).toFloat()
        return Easing.smoothstep(nearInner, nearOuter, d)
    }

    fun fog(x: Double, y: Double, z: Double): Float {
        if (!fog) {
            return 1.0f
        }
        val dx = x - eyeX
        val dy = y - eyeY
        val dz = z - eyeZ
        return FogCapture.fade(Math.sqrt(dx * dx + dy * dy + dz * dz))
    }

    fun pixels(width: Float, x: Double, y: Double, z: Double): Float {
        val dx = x - eyeX
        val dy = y - eyeY
        val dz = z - eyeZ
        val d = Math.sqrt(dx * dx + dy * dy + dz * dz)
        return if (d < 0.001) Float.MAX_VALUE else ((width * pixelsPerBlock).toDouble() / d).toFloat()
    }
}
