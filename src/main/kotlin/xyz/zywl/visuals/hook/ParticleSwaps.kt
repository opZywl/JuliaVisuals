/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import net.minecraft.client.Minecraft
import net.minecraft.client.particle.EffectRenderer
import net.minecraft.client.particle.EntityFX
import net.minecraft.client.particle.EntityParticleEmitter
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumParticleTypes
import net.minecraft.util.ResourceLocation
import net.minecraft.world.IWorldAccess
import net.minecraft.world.World
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.kill.KillHooks
import xyz.zywl.visuals.module.particles.ParticleHooks
import xyz.zywl.visuals.module.particles.ParticleTag

object ParticleSwaps {
    internal val HOOKS = arrayOf(
        "spawnHead", "spawnTail", "emitHead", "drawParticle", "drawStart", "drawEnd", "emitterSpawn",
        "critPrediction", "sharpPrediction", "critPacket",
    )
    internal val WORLD_HOOKS = arrayOf("bypassSetting", "poof")
    private val FX_LAYERS: Field? = Hooks.field(EffectRenderer::class.java, "fxLayers", "field_78876_b")
    private val RENDERER: Field? = Hooks.field(EffectRenderer::class.java, "renderer", "field_78877_c")
    private val EMITTER_ENTITY: Field? = Hooks.field(EntityParticleEmitter::class.java, "attachedEntity", "field_174851_a")
    private val EMITTER_AGE: Field? = Hooks.field(EntityParticleEmitter::class.java, "age", "field_174852_ax")
    private val EMITTER_LIFETIME: Field? = Hooks.field(EntityParticleEmitter::class.java, "lifetime", "field_174850_ay")
    private val EMITTER_TYPE: Field? = Hooks.field(EntityParticleEmitter::class.java, "particleTypes", "field_174849_az")
    private val WORLD_ACCESSES: Field? = Hooks.field(World::class.java, "worldAccesses", "field_73021_x")
    private val PARTICLES = ResourceLocation("textures/particle/particles.png")
    private val EXPLOSION_ID = EnumParticleTypes.EXPLOSION_NORMAL.particleID
    private const val LAYERS = 3
    private const val DEPTH_PASSES = 2
    private const val EMITTER_BURST = 16
    private var installed = false
    private var attacking = false
    private var depth = 0
    private var routing = false
    private var listenedWorld: World? = null
    private var savedSetting = -1
    private var failed = false

    internal fun install() {
        if (FX_LAYERS == null || EMITTER_ENTITY == null || EMITTER_AGE == null || EMITTER_LIFETIME == null || EMITTER_TYPE == null) {
            Core.LOG.warn("Hooks: EffectRenderer's fields were not found; the particle hooks stay off")
            return
        }
        val mc = Minecraft.getMinecraft()
        val f = Swap.upgrade(mc.effectRenderer, EffectRenderer::class.java, FvEffectRenderer::class.java) ?: return
        mc.effectRenderer = f
        installed = true
        Hooks.on(*HOOKS)
    }

    internal fun uninstall() {
        val mc = Minecraft.getMinecraft()
        syncWorld(false)
        if (Swap.ours(mc.effectRenderer, FvEffectRenderer::class.java)) {
            mc.effectRenderer = Swap.downgrade(mc.effectRenderer, EffectRenderer::class.java)
        }
        installed = false
        attacking = false
        Hooks.off(*HOOKS)
    }

    internal fun attack() {
        attacking = true
    }

    internal fun tickEnd() {
        attacking = false
    }

    internal fun syncWorld(on: Boolean) {
        val w = Minecraft.getMinecraft().theWorld
        val old = listenedWorld
        if (old != null && !(on && old === w)) {
            val list = accesses(old)
            if (list != null) {
                for (i in list.indices.reversed()) {
                    if (list[i] is Listener) {
                        list.removeAt(i)
                    }
                }
            }
            listenedWorld = null
            Hooks.off(*WORLD_HOOKS)
        }
        if (!on || w == null || w === listenedWorld) {
            return
        }
        val list = accesses(w) ?: return
        list.add(0, Listener(true))
        list.add(Listener(false))
        listenedWorld = w
        Hooks.on(*WORLD_HOOKS)
    }

    @Suppress("UNCHECKED_CAST")
    private fun accesses(w: World): MutableList<IWorldAccess>? = WORLD_ACCESSES?.let { Swap.get(it, w) } as? MutableList<IWorldAccess>

    internal fun fail(t: Throwable) {
        GlRecovery.afterFailure()
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a particle hook threw; it is logged once", t)
        }
    }

    internal inline fun guarded(block: () -> Unit) {
        try {
            block()
        } catch (e: LinkageError) {
            fail(e)
        } catch (e: RuntimeException) {
            fail(e)
        }
    }

    private fun route(self: EffectRenderer, entity: Entity?, type: EnumParticleTypes?): Boolean {
        if (routing || type != EnumParticleTypes.CRIT && type != EnumParticleTypes.CRIT_MAGIC) {
            return false
        }
        if (attacking) {
            return ParticleHooks.prediction(entity)
        }
        routing = true
        try {
            ParticleHooks.critPacket(self, entity, type)
        } finally {
            routing = false
        }
        return true
    }

    private fun poof(x: Double, y: Double, z: Double): Boolean {
        val world = Minecraft.getMinecraft().theWorld ?: return false
        for (p in world.playerEntities) {
            val w = p.width.toDouble()
            if (p.deathTime != 20 || !p.isDead || x < p.posX - w || x > p.posX + w || z < p.posZ - w || z > p.posZ + w ||
                y < p.posY || y > p.posY + p.height.toDouble()
            ) {
                continue
            }
            return KillHooks.skipPoof(p)
        }
        return false
    }

    internal class Listener(private val first: Boolean) : IWorldAccess {
        override fun spawnParticle(
            particleID: Int,
            ignoreRange: Boolean,
            x: Double,
            y: Double,
            z: Double,
            xOffset: Double,
            yOffset: Double,
            zOffset: Double,
            vararg parameters: Int,
        ) {
            val mc = Minecraft.getMinecraft()
            if (!first) {
                if (savedSetting >= 0) {
                    mc.gameSettings.particleSetting = savedSetting
                    savedSetting = -1
                }
                return
            }
            if (!Bridge.active()) {
                return
            }
            try {
                var handled = particleID == EXPLOSION_ID && poof(x, y, z)
                if (!handled && ParticleHooks.bypassSetting(particleID, ignoreRange, x, y, z, xOffset, yOffset, zOffset, parameters)) {
                    ParticleHooks.takeSpawnResult()
                    handled = true
                }
                if (handled && savedSetting < 0) {
                    savedSetting = mc.gameSettings.particleSetting
                    mc.gameSettings.particleSetting = 2
                }
            } catch (t: Throwable) {
                fail(t)
            }
        }

        override fun markBlockForUpdate(pos: BlockPos?) {
        }

        override fun notifyLightSet(pos: BlockPos?) {
        }

        override fun markBlockRangeForRenderUpdate(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int) {
        }

        override fun playSound(soundName: String?, x: Double, y: Double, z: Double, volume: Float, pitch: Float) {
        }

        override fun playSoundToNearExcept(except: EntityPlayer?, soundName: String?, x: Double, y: Double, z: Double, volume: Float, pitch: Float) {
        }

        override fun onEntityAdded(entityIn: Entity?) {
        }

        override fun onEntityRemoved(entityIn: Entity?) {
        }

        override fun playRecord(recordName: String?, blockPosIn: BlockPos?) {
        }

        override fun broadcastSound(soundID: Int, pos: BlockPos?, data: Int) {
        }

        override fun playAuxSFX(player: EntityPlayer?, sfxType: Int, blockPosIn: BlockPos?, data: Int) {
        }

        override fun sendBlockBreakProgress(breakerId: Int, pos: BlockPos?, progress: Int) {
        }
    }

    class FvParticleEmitter(world: World?, entity: Entity?, type: EnumParticleTypes?) : EntityParticleEmitter(world, entity, type) {
        override fun onUpdate() {
            try {
                emit()
            } catch (failure: LinkageError) {
                fail(failure)
                setDead()
            } catch (failure: RuntimeException) {
                fail(failure)
                setDead()
            }
        }

        private fun emit() {
            val e = Swap.get(EMITTER_ENTITY, this) as Entity
            val type = Swap.get(EMITTER_TYPE, this) as EnumParticleTypes?
            for (i in 0 until EMITTER_BURST) {
                val d0 = (rand.nextFloat() * 2.0f - 1.0f).toDouble()
                val d1 = (rand.nextFloat() * 2.0f - 1.0f).toDouble()
                val d2 = (rand.nextFloat() * 2.0f - 1.0f).toDouble()
                if (d0 * d0 + d1 * d1 + d2 * d2 > 1.0) {
                    continue
                }
                val x = e.posX + d0 * e.width.toDouble() / 4.0
                val y = e.entityBoundingBox.minY + (e.height / 2.0f).toDouble() + d1 * e.height.toDouble() / 4.0
                val z = e.posZ + d2 * e.width.toDouble() / 4.0
                ParticleHooks.emitterSpawn(this, worldObj, type, false, x, y, z, d0, d1 + 0.2, d2, IntArray(0))
            }
            val age = Swap.getInt(EMITTER_AGE, this) + 1
            Swap.setInt(EMITTER_AGE, this, age)
            if (age >= Swap.getInt(EMITTER_LIFETIME, this)) {
                setDead()
            }
        }
    }

    class FvEffectRenderer(world: World?, tm: TextureManager?) : EffectRenderer(world, tm) {
        override fun spawnEffectParticle(
            particleId: Int,
            x: Double,
            y: Double,
            z: Double,
            xSpeed: Double,
            ySpeed: Double,
            zSpeed: Double,
            vararg parameters: Int,
        ): EntityFX? {
            guarded {
                if (ParticleHooks.spawnHead(this, particleId, x, y, z, xSpeed, ySpeed, zSpeed, parameters)) {
                    return ParticleHooks.takeSpawnResult()
                }
            }
            val fx = super.spawnEffectParticle(particleId, x, y, z, xSpeed, ySpeed, zSpeed, *parameters)
            guarded { ParticleHooks.spawnTail(particleId, fx) }
            return fx
        }

        override fun emitParticleAtEntity(entity: Entity?, type: EnumParticleTypes?) {
            depth++
            try {
                guarded {
                    if (depth == 1 && route(this, entity, type)) {
                        return
                    }
                    if (ParticleHooks.emitHead(this, entity, type)) {
                        return
                    }
                }
                addEffect(FvParticleEmitter(worldObj, entity, type))
            } finally {
                depth--
            }
        }

        override fun renderParticles(entity: Entity?, partialTicks: Float) {
            guarded { ParticleHooks.drawStart(partialTicks) }
            @Suppress("UNCHECKED_CAST")
            val layers = Swap.get(FX_LAYERS, this) as Array<Array<MutableList<EntityFX>>>?
            var saved: Array<Array<MutableList<EntityFX>?>>? = null
            var pulled: Array<Array<MutableList<EntityFX>?>>? = null
            try {
                if (layers != null) {
                    for (i in 0 until LAYERS) {
                        for (k in 0 until DEPTH_PASSES) {
                            val list = layers[i][k]
                            var mine: ArrayList<EntityFX>? = null
                            for (n in 0 until list.size) {
                                val fx = list[n]
                                if ((ParticleTag.tagOf(fx) and 3) == 0) {
                                    continue
                                }
                                if (mine == null) {
                                    mine = ArrayList()
                                }
                                mine.add(fx)
                            }
                            if (mine == null) {
                                continue
                            }
                            if (saved == null || pulled == null) {
                                saved = Array(LAYERS) { arrayOfNulls<MutableList<EntityFX>>(DEPTH_PASSES) }
                                pulled = Array(LAYERS) { arrayOfNulls<MutableList<EntityFX>>(DEPTH_PASSES) }
                            }
                            saved[i][k] = ArrayList(list)
                            pulled[i][k] = mine
                            list.removeAll(mine)
                        }
                    }
                }
                super.renderParticles(entity, partialTicks)
                if (pulled != null) {
                    drawPulled(pulled, entity, partialTicks)
                }
            } finally {
                if (saved != null && layers != null) {
                    for (i in 0 until LAYERS) {
                        for (k in 0 until DEPTH_PASSES) {
                            val back = saved[i][k] ?: continue
                            layers[i][k].clear()
                            layers[i][k].addAll(back)
                        }
                    }
                }
                guarded { ParticleHooks.drawEnd() }
            }
        }

        private fun drawPulled(pulled: Array<Array<MutableList<EntityFX>?>>, entity: Entity?, partialTicks: Float) {
            val rx = ActiveRenderInfo.getRotationX()
            val rz = ActiveRenderInfo.getRotationZ()
            val ryz = ActiveRenderInfo.getRotationYZ()
            val rxy = ActiveRenderInfo.getRotationXY()
            val rxz = ActiveRenderInfo.getRotationXZ()
            val tm = Swap.get(RENDERER, this) as TextureManager?
            GlStateManager.enableBlend()
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.003921569f)
            for (i in 0 until LAYERS) {
                for (k in 0 until DEPTH_PASSES) {
                    val mine = pulled[i][k] ?: continue
                    GlStateManager.depthMask(k == 1)
                    tm?.bindTexture(if (i == 1) TextureMap.locationBlocksTexture else PARTICLES)
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
                    val tessellator = Tessellator.getInstance()
                    val wr = tessellator.worldRenderer
                    wr.begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP)
                    guarded {
                        for (fx in mine) {
                            ParticleHooks.drawParticle(fx, wr, entity, partialTicks, rx, rxz, rz, ryz, rxy)
                        }
                    }
                    tessellator.draw()
                }
            }
            GlStateManager.depthMask(true)
            GlStateManager.disableBlend()
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        }
    }
}
