/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Anchor
import xyz.zywl.visuals.fx.EffectInstance
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.Lifecycle
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.pass.PassItem
import xyz.zywl.visuals.fx.physics.BlockCollider
import xyz.zywl.visuals.fx.physics.PhysicsClock
import xyz.zywl.visuals.fx.physics.Ragdoll
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.DissolveShader
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.SkinSampler

class KillFx internal constructor(
    @JvmField val style: KillStyleBase,
    @JvmField val ctx: KillContext,
    seed: Int,
    @JvmField val particles: FxParticles,
    m: KillEffectsModule,
    @JvmField val preview: Boolean,
) : EffectInstance(Anchor.fixed(ctx.feetX, ctx.feetY, ctx.feetZ, 0.0, 0.0, 0.0), Lifecycle.ANIMATION, 1000000.0f, 1.0f, seed, ctx.body.entityId),
    PassItem {
    @JvmField
    val parts: Array<BodyProxy.Part> = BodyProxy.newParts()

    @JvmField
    val rest: Array<BodyProxy.Part> = BodyProxy.newParts()

    @JvmField
    val look = BodyProxy.Look()

    @JvmField
    val size: Float = m.size.getFloat()

    @JvmField
    val speed: Float = m.speed.getFloat()

    @JvmField
    val intensity: Float = m.intensity.getFloat()

    @JvmField
    val opacity: Float = m.opacity.getFloat()

    @JvmField
    val glow: Float = if (m.glow.get()) m.glowIntensity.getFloat() else 0.0f

    @JvmField
    val crit: Boolean = ctx.crit && m.critBoost.get()

    @JvmField
    val slowmo: Boolean = m.slowmo.get()

    @JvmField
    val classicRed: Boolean = m.particleStyle.get() == KillEffectsModule.ParticleStyle.CLASSIC_RED

    @JvmField
    val linger: Float = if (preview) min(0.8f, m.linger.getFloat()) else m.linger.getFloat()

    @JvmField
    val bodyEnd: KillEffectsModule.BodyEnd = m.bodyEnd.get()

    @JvmField
    var t = 0.0f

    @JvmField
    val styleSeconds: Float

    @JvmField
    val total: Float

    @JvmField
    var data: Any? = null

    @JvmField
    val rng = Rng()

    private var ragdoll: Ragdoll? = null
    private val clock = PhysicsClock()
    private val collider = BlockCollider(null)
    private var dustSpawned = false

    @JvmField
    var settledAt = -1.0f

    @JvmField
    var trace = false

    private var traceSteps = 0

    internal var passFrame: FxFrame? = null

    @JvmField
    var light = 1.0f

    @JvmField
    var night = 0.0f

    private var sparkleFrame = -1L
    private var sparklesDue = 0.0f
    private var dustDue = 0.0f
    private val sx = FloatArray(MAX_DUST)
    private val sy = FloatArray(MAX_DUST)
    private val sz = FloatArray(MAX_DUST)
    private val sc = IntArray(MAX_DUST)

    init {
        rng.seed(seed)
        BodyProxy.rest(ctx.body, rest)
        for (i in 0 until 6) {
            parts[i].copy(rest[i])
        }
        look.reset()
        look.armor = m.showArmor.get()
        look.heldItem = m.showItem.get() && !preview
        look.cape = m.showCape.get()
        styleSeconds = style.seconds(this)
        total = styleSeconds + (if (style.leavesBody()) linger + END_SECONDS else 0.0f)
        if (preview) {
            collider.setFloor(0.0)
        } else {
            collider.world = Minecraft.getMinecraft().theWorld
            trace = traceNext
            traceNext = false
            if (trace) {
                val pose = ctx.body.pose
                Core.LOG.info(
                    String.format(
                        Locale.ROOT,
                        "[ragdoll] kill: impact (%.2f %.2f %.2f) from the feet, dir (%.2f %.2f %.2f), crit %s, pose yaw %.1f limbs %.2f/%.2f swing %.2f, v (%.2f %.2f %.2f)",
                        ctx.impactX - ctx.feetX,
                        ctx.impactY - ctx.feetY,
                        ctx.impactZ - ctx.feetZ,
                        ctx.dirX,
                        ctx.dirY,
                        ctx.dirZ,
                        crit,
                        pose.bodyYaw,
                        pose.limbSwing,
                        pose.limbSwingAmount,
                        pose.swingProgress,
                        ctx.body.vx,
                        ctx.body.vy,
                        ctx.body.vz,
                    ),
                )
            }
        }
    }

    override fun start() {
        style.start(this)
    }

    override fun update(dt: Float) {
        age += dt
        var k = speed
        if (slowmo && t < SLOWMO_SECONDS) {
            k *= SLOWMO_SPEED
        }
        val sdt = dt * k
        t += sdt
        style.update(this, sdt)
        val doll = ragdoll ?: return
        val steps = clock.advance(sdt.toDouble())
        if (!preview) {
            collider.world = Minecraft.getMinecraft().theWorld
        }
        for (i in 0 until steps) {
            doll.step(collider)
            if (!trace) {
                continue
            }
            traceSteps++
            if (traceSteps % 12 != 0) {
                continue
            }
            val b = doll.parts[1]
            val speeds = StringBuilder()
            for (p in doll.parts) {
                speeds.append(String.format(Locale.ROOT, " %.2f", sqrt(p.rigidStepSq()) * 120.0))
            }
            Core.LOG.info(
                String.format(
                    Locale.ROOT,
                    "[ragdoll] t=%.2f body c=(%.2f %.2f %.2f) axisY=(%.2f %.2f %.2f) sleeping=%s speeds%s",
                    traceSteps / 120.0,
                    b.cx - ctx.feetX,
                    b.cy - ctx.feetY,
                    b.cz - ctx.feetZ,
                    b.rot[1],
                    b.rot[4],
                    b.rot[7],
                    b.sleeping,
                    speeds,
                ),
            )
        }
        if (settledAt < 0.0f && doll.asleep()) {
            settledAt = t
        }
    }

    fun realSeconds(): Float {
        val slow = if (slowmo) min(SLOWMO_SECONDS, total) else 0.0f
        return (slow / SLOWMO_SPEED + (total - slow)) / speed
    }

    override fun isFinished(): Boolean = t >= total || age >= life

    override fun render(f: FxFrame) {
        style.render(this, f)
    }

    override fun passes(): Int = style.passes(this)

    override fun drawPass(pass: FxPass) {
        val f = passFrame ?: return
        style.renderPass(this, f, pass)
    }

    override fun passDistanceSq(): Double = passFrame?.distanceSqToEye(ctx.feetX, ctx.feetY + 0.9, ctx.feetZ) ?: 0.0

    override fun passFailed() {
        age = life
    }

    fun p(): Float = Easing.clamp01(t / styleSeconds)

    fun phase(from: Float, to: Float): Float = Easing.clamp01((t - from) / max(1.0E-4f, to - from))

    fun alpha(): Float = opacity

    fun color(at: Float): Int = style.color.getColor(at)

    fun count(base: Float, critDoubles: Boolean): Int {
        val n = base * intensity * (if (critDoubles && crit) 1.8f else 1.0f) * (if (lod) 0.35f else 1.0f)
        return max(1, Math.round(n))
    }

    fun goreColor(i: Int): Int {
        if (classicRed) {
            return ColorUtil.lerp(GORE_DARK, GORE_LIGHT, Rng.hash(seed, 9000 + i))
        }
        return color(Rng.hash(seed, 9100 + i))
    }

    fun burst(x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double, n: Int, velocity: Float, spread: Float) {
        for (i in 0 until n) {
            val ux = dx + rng.signed() * spread
            val uy = dy + rng.signed() * spread + 0.15
            val uz = dz + rng.signed() * spread
            val ul = sqrt(ux * ux + uy * uy + uz * uz)
            if (ul < 1.0E-6) {
                continue
            }
            val v = velocity * (0.35f + rng.next() * 0.9f) * size
            val vx = (ux / ul * v).toFloat()
            val vy = (uy / ul * v).toFloat()
            val vz = (uz / ul * v).toFloat()
            if (classicRed) {
                particles.spawn(12, x, y, z, vx, vy, vz, 1.4f + rng.next() * 0.8f, (0.035f + rng.next() * 0.045f) * size)
                    .gravity(17.0f).drag(0.5f).ground(ctx.groundY + 0.01, 0, 0.05f).flags(4).color(goreColor(i)).alpha(opacity).fade(0.0f, 0.75f)
            } else if (i % 3 == 0) {
                particles.spawn(10, x, y, z, vx, vy, vz, 0.8f + rng.next() * 0.5f, (0.05f + rng.next() * 0.05f) * size)
                    .gravity(12.0f).drag(1.2f).ground(ctx.groundY + 0.02, 2, 0.35f)
                    .spin(rng.next() * 6.0f, rng.signed() * 9.0f).axis(rng.signed(), rng.signed(), rng.signed())
                    .color(style.color, rng.next()).alpha(opacity).hot(0.3f)
            } else {
                particles.spawn(1, x, y, z, vx, vy, vz, 0.45f + rng.next() * 0.4f, (0.05f + rng.next() * 0.04f) * size)
                    .gravity(9.0f).drag(2.2f).ground(ctx.groundY + 0.02, 1, 0.3f).color(style.color, rng.next()).alpha(opacity).hot(0.7f).end(0.01f)
            }
        }
    }

    fun ragdoll(): Ragdoll = ragdoll ?: Ragdoll().also {
        ragdoll = it
        it.build(parts, ctx.body.slim)
    }

    fun hasRagdoll(): Boolean = ragdoll != null

    fun focus(out: DoubleArray): Boolean {
        val doll = ragdoll ?: return style.focus(this, out)
        out[0] = doll.parts[1].cx
        out[1] = doll.parts[1].cz
        return true
    }

    fun applyRagdoll() {
        ragdoll?.apply(parts, clock.alpha())
    }

    fun collider(): BlockCollider = collider

    fun endPhase(): Float = if (style.leavesBody()) Easing.clamp01((t - styleSeconds - linger) / END_SECONDS) else 0.0f

    fun drawBody(f: FxFrame) {
        applyRagdoll()
        drawParts(f, parts)
    }

    fun drawParts(f: FxFrame, parts: Array<BodyProxy.Part>) {
        val end = endPhase()
        val baseAlpha = look.alpha
        if (end > 0.0f) {
            when (bodyEnd) {
                KillEffectsModule.BodyEnd.SINK -> {
                    val down = Easing.inCubic(end) * SINK_DEPTH
                    for (p in parts) {
                        p.y -= down
                    }
                    look.alpha = baseAlpha * (1.0f - Easing.smoothstep(0.7f, 1.0f, end))
                    if (Rng.hash(seed, (t * 20.0f).toInt()) < 0.35f && !lod) {
                        dustDue += f.dt * 60.0f
                        while (dustDue >= 1.0f) {
                            dustDue -= 1.0f
                            dustPuff()
                        }
                    }
                }
                KillEffectsModule.BodyEnd.DUST -> {
                    if (!dustSpawned) {
                        dustSpawned = true
                        spawnSkinDust(count(160.0f, false), 0.6f, 1.3f)
                    }
                    if (DissolveShader.available()) {
                        look.dissolve = end
                        look.dissolveNoise = 0.55f
                        look.sweepX = 0.0
                        look.sweepY = -1.0
                        look.sweepZ = 0.0
                        look.sweepFrom = -(ctx.feetY + 2.0)
                        look.sweepLength = 2.0
                        look.edgeColor = DUST_EDGE
                        look.edgeWidth = 0.06f
                    } else {
                        look.alpha = baseAlpha * (1.0f - end)
                    }
                }
                else -> look.alpha = baseAlpha * (1.0f - Easing.smoothstep(0.0f, 1.0f, end))
            }
        }
        look.alpha *= opacity
        look.lightmap = !preview
        look.crossfade = lod
        if (look.sweepTo != null && look.sweep > 0.0f && look.sweep < 1.0f && !lod && BodyProxy.sweepCrossfades() && f.frameId != sparkleFrame) {
            sparkleFrame = f.frameId
            sweepSparkles(f.dt)
        }
        look.now = f.now
        BodyProxy.draw(ctx.body, parts, look, f.viewX, f.viewY, f.viewZ)
        look.alpha = baseAlpha
        if (end > 0.0f && bodyEnd == KillEffectsModule.BodyEnd.SINK) {
            val down = Easing.inCubic(end) * SINK_DEPTH
            for (p in parts) {
                p.y += down
            }
        }
    }

    private fun sweepSparkles(dt: Float) {
        sparklesDue += dt * 45.0f * intensity
        val b = parts[1]
        while (sparklesDue >= 1.0f) {
            sparklesDue -= 1.0f
            val x: Double
            val y: Double
            val z: Double
            if (look.sweepMode == 2) {
                val u = rng.signed().toDouble()
                val v = rng.signed().toDouble()
                val w = rng.signed().toDouble()
                val l = sqrt(u * u + v * v + w * w)
                if (l < 0.001) {
                    continue
                }
                val r = (look.sweep * look.sweepSpan).toDouble() / l
                x = look.sweepOX + u * r
                y = look.sweepOY + v * r
                z = look.sweepOZ + w * r
                if (abs(x - b.x) > 0.45 || abs(z - b.z) > 0.45 || y < ctx.feetY - 0.1 || y > ctx.feetY + 2.0) {
                    continue
                }
            } else {
                val up = if (look.sweepMode == 1) 1.0 - look.sweep else look.sweep.toDouble()
                val a = rng.next() * PI * 2.0
                val r = 0.22 + 0.12 * rng.next()
                x = b.x + cos(a) * r
                y = look.sweepOY + up * look.sweepSpan
                z = b.z + sin(a) * r
            }
            particles.spawn(
                5,
                x,
                y,
                z,
                rng.signed() * 0.15f,
                0.15f + rng.next() * 0.25f,
                rng.signed() * 0.15f,
                0.35f + rng.next() * 0.25f,
                (0.06f + rng.next() * 0.04f) * size,
            ).color(look.sweepEdgeColor or OPAQUE).alpha(opacity).end(0.01f)
        }
    }

    private fun dustPuff() {
        val b = parts[1]
        val gx = b.x + rng.signed() * 0.5
        val gz = b.z + rng.signed() * 0.5
        particles.spawn(8, gx, ctx.groundY + 0.05, gz, rng.signed() * 0.3f, 0.4f + rng.next() * 0.3f, rng.signed() * 0.3f, 0.9f, 0.35f)
            .end(0.7f).drag(1.5f).color(DUST_PUFF)
    }

    fun spawnSkinDust(n: Int, lift: Float, lifetime: Float) {
        val wanted = min(n, sc.size)
        val per = max(1, wanted / 6)
        var k = 0
        for (part in 0 until 6) {
            if (parts[part].visible) {
                k += SkinSampler.sample(ctx.body, part, per, rng, sx, sy, sz, sc, k, color(0.5f))
            }
        }
        for (i in 0 until k) {
            val p = parts[min(5, i / per)]
            val wx = p.x + p.r[0] * sx[i] + p.r[1] * sy[i] + p.r[2] * sz[i]
            val wy = p.y + p.r[3] * sx[i] + p.r[4] * sy[i] + p.r[5] * sz[i]
            val wz = p.z + p.r[6] * sx[i] + p.r[7] * sy[i] + p.r[8] * sz[i]
            val delay = rng.next() * 0.8f
            particles.spawn(12, wx, wy, wz, rng.signed() * 0.25f, lift * (0.5f + rng.next()), rng.signed() * 0.25f, lifetime, 0.04f * size)
                .drag(0.8f).color(sc[i]).spin(rng.next() * 6.0f, rng.signed() * 4.0f).end(0.01f).delay(delay)
        }
    }

    companion object {
        private const val SLOWMO_SECONDS = 0.3f
        private const val SLOWMO_SPEED = 0.35f
        private const val END_SECONDS = 1.0f
        private const val SINK_DEPTH = 1.1
        private const val MAX_DUST = 512
        private const val GORE_DARK = 0xFF7A0A0A.toInt()
        private const val GORE_LIGHT = 0xFFD41E1E.toInt()
        private const val DUST_EDGE = 0xFFB0A090.toInt()
        private const val DUST_PUFF = 0xFF8A7C6A.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        @JvmField
        var traceNext = false
    }
}
