/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import net.minecraft.client.Minecraft
import net.minecraft.client.particle.EffectRenderer
import net.minecraft.client.particle.EntityFX
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.entity.Entity
import net.minecraft.util.EnumParticleTypes
import net.minecraft.world.World
import xyz.zywl.visuals.core.GameClock

object ParticleHooks {
    @JvmField
    val CRIT_ID: Int = EnumParticleTypes.CRIT.particleID

    @JvmField
    val MAGIC_ID: Int = EnumParticleTypes.CRIT_MAGIC.particleID

    private const val EMITTER_SEEN = 64
    private const val VANILLA_RANGE_SQ = 256.0
    internal var module: ParticlesModule? = null
    private var nextEmitMine = false
    private var pendingEmitter = 0
    private var emitterContext = 0
    private var inMultiplier = false
    private var inReplace = false
    private var inBypass = false
    private var spawnResult: EntityFX? = null
    private var rng = System.nanoTime().toInt() or 1
    private val spawnHeadSeen = SeenHook(HookStatus.SPAWN_HEAD)
    private val spawnTailSeen = SeenHook(HookStatus.SPAWN_TAIL)
    private val emitHeadSeen = SeenHook(HookStatus.EMIT_HEAD)
    private val emitterSpawnSeen = SeenHook(HookStatus.EMITTER_SPAWN)
    private val drawParticleSeen = SeenHook(HookStatus.DRAW_PARTICLE)
    private val drawStartSeen = SeenHook(HookStatus.DRAW_START)
    private val drawEndSeen = SeenHook(HookStatus.DRAW_END)
    private val bypassSettingSeen = SeenHook(HookStatus.BYPASS_SETTING)
    private val predictionSeen = SeenHook(HookStatus.CRIT_PREDICTION, HookStatus.SHARP_PREDICTION)
    private val critPacketSeen = SeenHook(HookStatus.CRIT_PACKET)
    internal val BURSTS = IntArray(3)
    internal val SPAWNED = IntArray(3)
    internal val MINE_SPAWNED = IntArray(3)

    private fun activeModule(): ParticlesModule? = module?.takeIf { it.isActive() }

    private fun kindOf(particleId: Int): Int = when (particleId) {
        CRIT_ID -> ParticleTag.CRIT
        MAGIC_ID -> ParticleTag.SHARP
        else -> 0
    }

    private fun kindOf(type: EnumParticleTypes?): Int = when (type) {
        EnumParticleTypes.CRIT -> ParticleTag.CRIT
        EnumParticleTypes.CRIT_MAGIC -> ParticleTag.SHARP
        else -> 0
    }

    private fun nextInt(): Int {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return x
    }

    internal fun nextFloat(): Float = (nextInt() ushr 8).toFloat() * 5.9604645E-8f

    @JvmStatic
    fun spawnHead(
        self: EffectRenderer,
        particleId: Int,
        x: Double,
        y: Double,
        z: Double,
        xSpeed: Double,
        ySpeed: Double,
        zSpeed: Double,
        parameters: IntArray,
    ): Boolean {
        spawnHeadSeen.mark()
        val kind = kindOf(particleId)
        if (kind == 0 || inReplace) {
            return false
        }
        val m = activeModule() ?: return false
        if (!m.shows(kind)) {
            spawnResult = null
            return true
        }
        val amount = m.amount(kind)
        if (amount < 0.999f && nextFloat() >= amount) {
            spawnResult = null
            return true
        }
        val replacement = m.replacement.get()
        if (replacement == ParticlesModule.Replacement.NONE) {
            return false
        }
        inReplace = true
        val fx = try {
            self.spawnEffectParticle(
                replacement.particleId(), x, y, z,
                replacement.speedX(xSpeed), replacement.speedY(ySpeed), replacement.speedZ(zSpeed), *parameters,
            )
        } finally {
            inReplace = false
        }
        if (fx != null) {
            tag(m, fx, kind or ParticleTag.REPLACED)
        }
        spawnResult = fx
        return true
    }

    @JvmStatic
    fun takeSpawnResult(): EntityFX? = spawnResult.also { spawnResult = null }

    @JvmStatic
    fun spawnTail(particleId: Int, fx: EntityFX?) {
        spawnTailSeen.mark()
        if (fx == null || inReplace) {
            return
        }
        val kind = kindOf(particleId)
        if (kind == 0) {
            return
        }
        val m = activeModule() ?: return
        if (ParticleTag.tagOf(fx) == 0) {
            tag(m, fx, kind)
        }
    }

    private fun tag(m: ParticlesModule, fx: EntityFX, bits: Int) {
        val t = ParticleTag.of(fx)
        val seed = nextInt()
        val kind = bits and ParticleTag.KIND_MASK
        val tag = bits or (emitterContext and ParticleTag.MINE) or m.pickImage(kind, seed)
        t.setFvTag(tag)
        t.setFvSeed(seed)
        t.setFvBorn(GameClock.nanos())
        SPAWNED[kind]++
        if ((tag and ParticleTag.MINE) != 0) {
            MINE_SPAWNED[kind]++
        }
    }

    @JvmStatic
    fun emitHead(self: EffectRenderer, entity: Entity?, type: EnumParticleTypes?): Boolean {
        emitHeadSeen.mark()
        val mine = nextEmitMine
        nextEmitMine = false
        val kind = kindOf(type)
        val m = activeModule()
        if (kind == 0 || entity == null || m == null) {
            pendingEmitter = 0
            return false
        }
        if (!m.shows(kind)) {
            pendingEmitter = 0
            return true
        }
        BURSTS[kind]++
        if (!inMultiplier) {
            val extra = m.multiplier(kind, mine) - 1
            if (extra > 0) {
                inMultiplier = true
                try {
                    repeat(extra) {
                        nextEmitMine = mine
                        self.emitParticleAtEntity(entity, type)
                    }
                } finally {
                    inMultiplier = false
                    nextEmitMine = false
                }
            }
        }
        pendingEmitter = kind or (if (mine) ParticleTag.MINE else 0)
        return false
    }

    @JvmStatic
    fun emitterSpawn(
        emitter: Any,
        world: World,
        type: EnumParticleTypes?,
        force: Boolean,
        x: Double,
        y: Double,
        z: Double,
        xOffset: Double,
        yOffset: Double,
        zOffset: Double,
        parameters: IntArray,
    ) {
        emitterSpawnSeen.mark()
        val saved = emitterContext
        val t = ParticleTag.of(emitter)
        var tag = t.getFvTag()
        if (tag == 0) {
            tag = pendingEmitter or EMITTER_SEEN
            pendingEmitter = 0
            t.setFvTag(tag)
        }
        emitterContext = tag
        try {
            world.spawnParticle(type, force, x, y, z, xOffset, yOffset, zOffset, *parameters)
        } finally {
            emitterContext = saved
        }
    }

    internal fun emitMine(target: Entity, type: EnumParticleTypes) {
        val renderer = Minecraft.getMinecraft().effectRenderer ?: return
        nextEmitMine = true
        try {
            renderer.emitParticleAtEntity(target, type)
        } finally {
            nextEmitMine = false
        }
    }

    @JvmStatic
    fun prediction(@Suppress("UNUSED_PARAMETER") target: Entity?): Boolean {
        predictionSeen.mark()
        val m = activeModule() ?: return false
        if (m.realHitsOnly()) {
            return true
        }
        nextEmitMine = true
        return false
    }

    @JvmStatic
    fun critPacket(renderer: EffectRenderer, entity: Entity?, type: EnumParticleTypes?) {
        critPacketSeen.mark()
        val m = activeModule()
        if (m == null || entity == null) {
            renderer.emitParticleAtEntity(entity, type)
            return
        }
        val mine = m.attackedRecently(entity)
        if (mine && m.realHitsOnly()) {
            return
        }
        nextEmitMine = mine
        try {
            renderer.emitParticleAtEntity(entity, type)
        } finally {
            nextEmitMine = false
        }
    }

    @JvmStatic
    fun bypassSetting(
        particleId: Int,
        ignoreRange: Boolean,
        x: Double,
        y: Double,
        z: Double,
        xOffset: Double,
        yOffset: Double,
        zOffset: Double,
        parameters: IntArray,
    ): Boolean {
        bypassSettingSeen.mark()
        if (inBypass || kindOf(particleId) == 0) {
            return false
        }
        val m = activeModule() ?: return false
        if (!m.ignoreParticleSetting.get()) {
            return false
        }
        val mc = Minecraft.getMinecraft()
        val view = mc.renderViewEntity
        if (mc.gameSettings.particleSetting == 0 || view == null || mc.effectRenderer == null) {
            return false
        }
        if (!ignoreRange) {
            val dx = view.posX - x
            val dy = view.posY - y
            val dz = view.posZ - z
            if (dx * dx + dy * dy + dz * dz > VANILLA_RANGE_SQ) {
                spawnResult = null
                return true
            }
        }
        inBypass = true
        try {
            spawnResult = mc.effectRenderer.spawnEffectParticle(particleId, x, y, z, xOffset, yOffset, zOffset, *parameters)
        } finally {
            inBypass = false
        }
        return true
    }

    @JvmStatic
    fun drawStart(partialTicks: Float) {
        drawStartSeen.mark()
        module?.let { it.renderer.begin(it, partialTicks) }
    }

    @JvmStatic
    fun drawParticle(
        particle: EntityFX,
        wr: WorldRenderer,
        entity: Entity?,
        partialTicks: Float,
        rotationX: Float,
        rotationZ: Float,
        rotationYZ: Float,
        rotationXY: Float,
        rotationXZ: Float,
    ) {
        drawParticleSeen.mark()
        val renderer = module?.renderer
        if (renderer == null || !renderer.isFrameActive() || (ParticleTag.tagOf(particle) and ParticleTag.KIND_MASK) == 0) {
            particle.renderParticle(wr, entity, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ)
            return
        }
        renderer.draw(particle, wr, entity, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ)
    }

    @JvmStatic
    fun drawEnd() {
        drawEndSeen.mark()
        module?.renderer?.end()
    }

    internal fun reset() {
        nextEmitMine = false
        pendingEmitter = 0
        emitterContext = 0
    }

    private class SeenHook(private vararg val hooks: String) {
        private var marked = false

        fun mark() {
            if (marked) {
                return
            }
            marked = true
            for (hook in hooks) {
                HookStatus.seen(hook)
            }
        }
    }
}
