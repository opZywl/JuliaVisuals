/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import java.util.Arrays
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.ResourceLocation
import xyz.zywl.visuals.fx.trail.PathRecorder
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailPose
import xyz.zywl.visuals.fx.trail.TrailShape

class PlayerTrail internal constructor(@JvmField val entityId: Int, @JvmField val self: Boolean) {
    @JvmField internal val paths = Array(TrailAnchor.entries.size) { arrayOfNulls<PathRecorder>(2) }
    @JvmField internal val fed = LongArray(TrailAnchor.entries.size)
    @JvmField val pose = TrailPose()
    @JvmField var skin: ResourceLocation? = null
    @JvmField var slim = false
    @JvmField var entity: EntityPlayer? = null
    @JvmField internal val styles = arrayOfNulls<StyleState>(TrailStyle.entries.size)
    @JvmField internal var lastX = 0.0
    @JvmField internal var lastY = 0.0
    @JvmField internal var lastZ = 0.0
    @JvmField internal var hasLast = false
    @JvmField var speed = 0.0f
    @JvmField var moveSpeed = 0.0f
    @JvmField var state = 0
    @JvmField var growing = false
    @JvmField internal var sneak = 0.0f
    @JvmField internal var shown = 1.0f
    @JvmField internal var canShow = false
    @JvmField internal var fadeTime = 0.3f
    @JvmField internal var pickedFrame = 0L
    @JvmField internal var lastSeen = Double.NaN
    @JvmField internal var lookAgain = 0.0
    @JvmField var teamColor = 0
    @JvmField var reduced = false
    @JvmField var light = 1.0f
    @JvmField var matLight = 1.0f
    @JvmField var night = 0.0f
    @JvmField internal var wasSprinting = false
    @JvmField internal var burstAt = Double.NEGATIVE_INFINITY
    @JvmField internal var bubblesDue = 0.0f
    @JvmField var shape: TrailShape? = null
    @JvmField var path: PathRecorder? = null
    @JvmField var side = 0
    @JvmField var headX = 0.0
    @JvmField var headY = 0.0
    @JvmField var headZ = 0.0
    @JvmField var attached = false
    @JvmField var alpha = 0.0f
    @JvmField var widthScale = 0.0f
    @JvmField var maxAge = 0.0f
    @JvmField var style: StyleState? = null
    @JvmField var ghost = false
    @JvmField internal var flying = false
    @JvmField var scale = 1.0f
    @JvmField var maxLength = 0.0f
    @JvmField var density = 1.0f
    @JvmField internal var company = 1
    @JvmField internal var via: DoubleArray? = null
    @JvmField internal var viaCount = 0

    val isShot: Boolean
        get() = pose.point

    @JvmName("path")
    internal fun path(anchor: TrailAnchor, side: Int): PathRecorder {
        val row = paths[anchor.ordinal]
        val previous = row[side]
        if (previous != null) {
            return previous
        }
        val recorder = PathRecorder(CAPACITY)
        row[side] = recorder
        return recorder
    }

    internal fun bend(dx: Double, dy: Double, dz: Double, reach: Double) {
        for (row in paths) for (r in row) r?.bend(dx, dy, dz, reach)
    }

    fun styleOf(type: TrailStyle): StyleState? = styles[type.ordinal]

    fun sneakForTest(): Float = sneak

    @JvmName("style")
    internal fun style(type: TrailStyle): StyleState {
        val i = type.ordinal
        val previous = styles[i]
        if (previous != null) {
            return previous
        }
        val state = StyleState()
        styles[i] = state
        return state
    }

    internal fun faded(styles: Array<TrailStyleBase?>, count: Int): Boolean {
        for (k in 0 until count) {
            val style = styles[k]!!
            val state = styleOf(style.getType()) ?: continue
            if (state.head > GONE || style.whenStop != null && (state.alpha > GONE || state.hasGhost())) return false
        }
        return true
    }

    @JvmName("reset")
    internal fun reset() {
        for (row in paths) {
            for (r in row) {
                r?.reset()
            }
        }
        for (st in styles) {
            st?.reset()
        }
        hasLast = false
        moveSpeed = 0.0f
        speed = 0.0f
        growing = false
    }

    class StyleState {
        @JvmField var alpha = 1.0f
        @JvmField var head = 0.0f
        @JvmField var retract = 0.0f
        @JvmField var retractFrom = 0.0f
        @JvmField var since = Double.NEGATIVE_INFINITY
        @JvmField var frozenAt = Double.NaN
        @JvmField var maxAge = 1.0f
        @JvmField var ghostSince = Double.NEGATIVE_INFINITY
        @JvmField var ghostUntil = Double.NaN
        @JvmField var ghostFrozenAt = Double.NaN
        @JvmField var ghostAlpha = 0.0f
        @JvmField var ghostMaxAge = 0.0f
        @JvmField internal var grew = false
        @JvmField val length = FloatArray(2)
        @JvmField val next = DoubleArray(2)
        @JvmField val vars = DoubleArray(4)

        fun hasGhost(): Boolean = !ghostUntil.isNaN()

        @JvmName("reset")
        internal fun reset() {
            alpha = 1.0f
            head = 0.0f
            retract = 0.0f
            since = Double.NEGATIVE_INFINITY
            frozenAt = Double.NaN
            ghostUntil = Double.NaN
            grew = false
            length[1] = 0.0f
            length[0] = 0.0f
            next[1] = 0.0
            next[0] = 0.0
            Arrays.fill(vars, 0.0)
        }
    }

    companion object {
        internal const val CAPACITY = 512
        private const val GONE = 0.004f
    }
}
