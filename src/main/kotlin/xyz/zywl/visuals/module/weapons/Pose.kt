/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

internal class Pose {
    @JvmField val rPos = FloatArray(3)
    @JvmField val rRot = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
    @JvmField val wPos = FloatArray(3)
    @JvmField val wRot = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
    @JvmField val lPos = FloatArray(3)
    @JvmField val lRot = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
    @JvmField var lShow = 0.0f
    @JvmField var lFree = 0.0f
    @JvmField var lAtPart: String? = null
    @JvmField var lAt = 0.0f
    @JvmField var released = false
    @JvmField var weaponInView = false
    @JvmField var glint = -1.0f
    @JvmField var reveal = -1.0f
    @JvmField var flare = 0.0f
    @JvmField var bend = 0.0f
    @JvmField var lAlongFrom: FloatArray? = null
    @JvmField var lAlongTo: FloatArray? = null
    @JvmField var lAlong = 0.0f
    @JvmField var lAlongHold = 0.0f
    @JvmField val parts: MutableMap<String, FloatArray> = HashMap()

    fun identity(): Pose {
        clear(rPos)
        clear(wPos)
        clear(lPos)
        Mat4.qidentity(rRot)
        Mat4.qidentity(wRot)
        Mat4.qidentity(lRot)
        lShow = 0.0f
        lFree = 0.0f
        lAtPart = null
        lAt = 0.0f
        released = false
        weaponInView = false
        glint = -1.0f
        reveal = -1.0f
        flare = 0.0f
        bend = 0.0f
        lAlongTo = null
        lAlongFrom = null
        lAlong = 0.0f
        lAlongHold = 0.0f
        parts.clear()
        return this
    }

    fun set(o: Pose): Pose {
        System.arraycopy(o.rPos, 0, rPos, 0, 3)
        System.arraycopy(o.wPos, 0, wPos, 0, 3)
        System.arraycopy(o.lPos, 0, lPos, 0, 3)
        System.arraycopy(o.rRot, 0, rRot, 0, 4)
        System.arraycopy(o.wRot, 0, wRot, 0, 4)
        System.arraycopy(o.lRot, 0, lRot, 0, 4)
        lShow = o.lShow
        lFree = o.lFree
        lAtPart = o.lAtPart
        lAt = o.lAt
        released = o.released
        weaponInView = o.weaponInView
        glint = o.glint
        reveal = o.reveal
        flare = o.flare
        bend = o.bend
        lAlongFrom = o.lAlongFrom
        lAlongTo = o.lAlongTo
        lAlong = o.lAlong
        lAlongHold = o.lAlongHold
        parts.clear()
        for ((part, theirs) in o.parts) {
            parts[part] = theirs.clone()
        }
        return this
    }

    fun add(o: Pose, w: Float): Pose {
        if (w <= 0.0f) {
            return this
        }
        for (i in 0 until 3) {
            rPos[i] = rPos[i] + o.rPos[i] * w
            wPos[i] = wPos[i] + o.wPos[i] * w
            lPos[i] = lPos[i] + o.lPos[i] * w
        }
        addRot(rRot, o.rRot, w)
        addRot(wRot, o.wRot, w)
        addRot(lRot, o.lRot, w)
        lShow = Math.max(lShow, o.lShow * w)
        lFree = Math.max(lFree, o.lFree * w)
        if (o.lAtPart != null && o.lAt * w > lAt) {
            lAtPart = o.lAtPart
            lAt = o.lAt * w
        }
        released = released || (o.released && w > 0.5f)
        if (w > 0.5f && o.weaponInView) {
            weaponInView = true
        }
        if (o.glint >= 0.0f && w > 0.3f) {
            glint = o.glint
        }
        if (o.reveal >= 0.0f && w > 0.3f) {
            reveal = o.reveal
        }
        flare = if (o.flare < 0.0f) Math.min(flare, o.flare * w) else Math.max(flare, o.flare * w)
        bend += o.bend * w
        if (o.lAlongFrom != null && o.lAlongHold * w > lAlongHold) {
            lAlongFrom = o.lAlongFrom
            lAlongTo = o.lAlongTo
            lAlong = o.lAlong
            lAlongHold = o.lAlongHold * w
        }
        for ((part, theirs) in o.parts) {
            var mine = parts[part]
            if (mine == null) {
                mine = floatArrayOf(0.0f, 0.0f, 1.0f, 1.0f)
                parts[part] = mine
            }
            mine[0] = mine[0] + theirs[0] * w
            mine[1] = mine[1] + theirs[1] * w
            mine[2] = mine[2] + (theirs[2] - 1.0f) * w
            mine[3] = if (w > 0.5f) theirs[3] else mine[3]
        }
        return this
    }

    fun blend(o: Pose, k: Float): Pose {
        for (i in 0 until 3) {
            rPos[i] = rPos[i] + (o.rPos[i] - rPos[i]) * k
            wPos[i] = wPos[i] + (o.wPos[i] - wPos[i]) * k
            lPos[i] = lPos[i] + (o.lPos[i] - lPos[i]) * k
        }
        Mat4.slerp(rRot, o.rRot, k, rRot)
        Mat4.slerp(wRot, o.wRot, k, wRot)
        Mat4.slerp(lRot, o.lRot, k, lRot)
        lShow += (o.lShow - lShow) * k
        lFree += (o.lFree - lFree) * k
        if (o.lAtPart != null || lAtPart != null) {
            lAtPart = o.lAtPart ?: lAtPart
            lAt += ((if (o.lAtPart != null) o.lAt else 0.0f) - lAt) * k
        }
        released = if (k > 0.5f) o.released else released
        weaponInView = if (k > 0.5f) o.weaponInView else weaponInView
        glint = if (k > 0.5f) o.glint else glint
        reveal = if (k > 0.5f) o.reveal else reveal
        flare += (o.flare - flare) * k
        bend += (o.bend - bend) * k
        if (o.lAlongFrom != null || lAlongFrom != null) {
            if (o.lAlongFrom != null) {
                lAlongFrom = o.lAlongFrom
                lAlongTo = o.lAlongTo
                lAlong += (o.lAlong - lAlong) * k
            }
            lAlongHold += ((if (o.lAlongFrom != null) o.lAlongHold else 0.0f) - lAlongHold) * k
        }
        for ((part, theirs) in o.parts) {
            var mine = parts[part]
            if (mine == null) {
                mine = floatArrayOf(0.0f, 0.0f, 1.0f, 1.0f)
                parts[part] = mine
            }
            for (i in 0 until 3) {
                mine[i] = mine[i] + (theirs[i] - mine[i]) * k
            }
            mine[3] = if (k > 0.5f) theirs[3] else mine[3]
        }
        return this
    }

    companion object {
        private val ID = floatArrayOf(0.0f, 0.0f, 0.0f, 1.0f)
        private val TMP = FloatArray(4)

        private fun clear(v: FloatArray) {
            v[2] = 0.0f
            v[1] = 0.0f
            v[0] = 0.0f
        }

        private fun addRot(rot: FloatArray, add: FloatArray, w: Float) {
            if (w >= 1.0f) {
                Mat4.qmul(rot, add, rot)
            } else {
                Mat4.slerp(ID, add, w, TMP)
                Mat4.qmul(rot, TMP, rot)
            }
        }

        @JvmStatic
        fun angleOf(q: FloatArray): Float {
            val w = Math.min(1.0f, Math.abs(q[3]))
            return Math.toDegrees(2.0 * Math.acos(w.toDouble())).toFloat()
        }
    }
}
