/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.hit

import kotlin.math.max
import xyz.zywl.visuals.fx.Anchor
import xyz.zywl.visuals.fx.Basis
import xyz.zywl.visuals.fx.EffectInstance
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.look.KeepVisible
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.PassItem

class HitFx internal constructor(
    @JvmField val style: HitStyleBase,
    @JvmField val hit: HitContext,
    anchor: Anchor,
    life: Float,
    timeScale: Float,
    seed: Int,
    @JvmField val particles: FxParticles,
    @JvmField val size: Float,
    @JvmField val opacity: Float,
    @JvmField val density: Float,
    @JvmField val crit: Boolean,
    @JvmField val preview: Boolean,
) : EffectInstance(anchor, style.lifecycle(), life, timeScale, seed, hit.targetId), PassItem {
    @JvmField
    val basis = Basis()

    @JvmField
    var fade = 1.0f

    @JvmField
    var data: Any? = null

    internal var cut = -1.0f

    internal var passFrame: FxFrame? = null

    @JvmField
    var light = 1.0f

    @JvmField
    var night = 0.0f

    @JvmField
    val keep = KeepVisible()

    init {
        basis.set(hit.dirX, hit.dirY, hit.dirZ)
    }

    override fun start() {
        style.start(this)
    }

    override fun render(f: FxFrame) {
        style.render(this, f)
    }

    override fun finished() {
        style.finish(this)
    }

    override fun passes(): Int = style.passes(this)

    override fun drawPass(pass: FxPass) {
        val f = passFrame ?: return
        style.renderPass(this, f, pass)
    }

    override fun passDistanceSq(): Double = passFrame?.distanceSqToEye(cx(), cy(), cz()) ?: 0.0

    override fun passFailed() {
        age = life
    }

    override fun update(dt: Float) {
        super.update(dt)
        if (cut >= 0.0f) {
            cut += dt
            if (cut >= CUT_SECONDS) {
                age = life
            }
        }
    }

    fun ix(): Double = anchor.x

    fun iy(): Double = anchor.y

    fun iz(): Double = anchor.z

    fun cx(): Double = anchor.feetX()

    fun cy(): Double = anchor.feetY() + hit.height * 0.5

    fun cz(): Double = anchor.feetZ()

    fun alpha(): Float {
        val a = opacity * fade
        return if (cut < 0.0f) a else a * max(0.0f, 1.0f - cut / CUT_SECONDS)
    }

    fun count(base: Float, critDoubles: Boolean): Int = max(1, Math.round(base * density * (if (critDoubles && crit) 2.0f else 1.0f)))

    fun seconds(base: Float): Float = base * timeScale

    private companion object {
        private const val CUT_SECONDS = 0.12f
    }
}
