/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

internal class BowDraw {
    @JvmField var drawing = false
    @JvmField var drawT = 0.0f
    @JvmField var fullT = 0.0f
    @JvmField var releaseT = -1.0f
    @JvmField var releasedPull = 0.0f
    @JvmField var fired = false
    @JvmField var lastCount = 0
    @JvmField var charge = 0.0f
    @JvmField var pluckT = -1.0f

    fun update(using: Boolean, count: Int, pt: Float, dt: Float) {
        if (using) {
            if (!drawing) {
                drawing = true
                drawT = 0.0f
                fullT = 0.0f
                releaseT = -1.0f
            } else {
                drawT += dt
            }
            lastCount = count
            charge = charge(MAX_USE.toFloat() - (count.toFloat() - pt + 1.0f))
            fullT = if (charge >= 1.0f) fullT + dt else 0.0f
            return
        }
        if (drawing) {
            drawing = false
            releasedPull = charge
            fired = fires(MAX_USE - lastCount)
            releaseT = 0.0f
        } else if (releaseT >= 0.0f) {
            releaseT += dt
            if (releaseT > Math.max(SNAP, LET_DOWN) + 0.4f) {
                releaseT = -1.0f
            }
        }
        charge = 0.0f
    }

    fun reset() {
        drawing = false
        releaseT = -1.0f
        pluckT = -1.0f
        charge = 0.0f
        drawT = 0.0f
        fullT = 0.0f
    }

    fun pluck() {
        pluckT = 0.0f
    }

    fun stepPluck(dt: Float) {
        if (pluckT >= 0.0f) {
            pluckT += dt
            if (pluckT > 0.4f) {
                pluckT = -1.0f
            }
        }
    }

    fun pluckShake(): Float {
        if (pluckT < 0.0f) return 0.0f
        return 0.035f * Math.exp((-pluckT / 0.09f).toDouble()).toFloat() *
            Math.sin(pluckT.toDouble() * 2.0 * Math.PI / 0.028f.toDouble()).toFloat()
    }

    fun pull(): Float {
        if (drawing) return charge
        if (releaseT < 0.0f) return 0.0f
        if (fired) {
            val t = releaseT
            return if (t >= SNAP) 0.0f else -0.05f * Math.exp((-t / 0.045f).toDouble()).toFloat() *
                Math.sin(t.toDouble() * 2.0 * Math.PI / 0.032f.toDouble()).toFloat()
        }
        return releasedPull * (1.0f - smooth(releaseT / LET_DOWN))
    }

    fun bend(): Float {
        if (drawing) return charge
        if (releaseT < 0.0f) return 0.0f
        if (fired) {
            val t = releaseT
            if (t >= SNAP) return 0.0f
            val b = releasedPull * Math.exp((-t / 0.018f).toDouble()).toFloat() *
                Math.cos(t.toDouble() * 2.0 * Math.PI / 0.06f.toDouble()).toFloat()
            return Math.max(-0.06f, b)
        }
        return pull()
    }

    fun nocked(): Boolean {
        if (drawing) return drawT >= 0.06f
        return !fired && releaseT >= 0.0f && releaseT < 0.120000005f
    }

    fun handOn(): Float {
        if (drawing) return smooth(drawT / NOCK)
        if (releaseT < 0.0f) return 0.0f
        return 1.0f - smooth(releaseT / (if (fired) 0.25f else LET_DOWN))
    }

    fun dip(): Float = if (drawing && drawT < NOCK) Math.sin(Math.PI * drawT.toDouble() / NOCK.toDouble()).toFloat() else 0.0f

    fun aim(): Float {
        if (drawing) return smooth(Math.min(1.0f, charge * 1.25f))
        if (releaseT < 0.0f) return 0.0f
        val from = smooth(Math.min(1.0f, releasedPull * 1.25f))
        val hold = if (fired) NOCK else 0.0f
        return from * (1.0f - smooth((releaseT - hold) / 0.3f))
    }

    fun tremble(): Float =
        if (drawing) Math.min(1.0f, Math.max(0.0f, (fullT - TREMBLE_AFTER) / 1.5f)) else 0.0f

    companion object {
        const val NOCK = 0.12f
        const val SNAP = 0.15f
        const val LET_DOWN = 0.2f
        const val TREMBLE_AFTER = 1.0f
        const val MAX_USE = 72000

        @JvmStatic
        fun charge(useTicks: Float): Float {
            var f = Math.max(0.0f, useTicks) / 20.0f
            f = (f * f + f * 2.0f) / 3.0f
            return Math.min(1.0f, f)
        }

        @JvmStatic
        fun fires(useTicks: Int): Boolean = charge(useTicks.toFloat()) >= 0.1f

        private fun smooth(u: Float): Float {
            val clamped = Math.max(0.0f, Math.min(1.0f, u))
            return clamped * clamped * (3.0f - 2.0f * clamped)
        }
    }
}
