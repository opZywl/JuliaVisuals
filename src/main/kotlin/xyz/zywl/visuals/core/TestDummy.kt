/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.core

import com.mojang.authlib.GameProfile
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityOtherPlayerMP
import net.minecraft.util.MathHelper
import xyz.zywl.visuals.fx.Terrain
import java.nio.charset.StandardCharsets
import java.util.UUID

object TestDummy {
    internal const val ENTITY_ID = -4343
    private val PROFILE_ID: UUID = UUID.nameUUIDFromBytes("julia:test-dummy".toByteArray(StandardCharsets.UTF_8))
    private const val JUMP_EVERY_TICKS = 40
    private var dummy: EntityOtherPlayerMP? = null

    @Volatile
    private var jumping = false
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0
    private var vx = 0.0
    private var vy = 0.0
    private var vz = 0.0
    private var yaw = 0.0f
    private var onGround = false
    private var sendsGround = true
    private var ticks = 0
    private var runUntilMs = 0L
    private var runCx = 0.0
    private var runCz = 0.0
    private var runRadius = 0.0
    private var runAngle = 0.0
    private var runJumps = false
    private const val RUN_SPEED = 0.27999999999999997
    private const val RUN_JUMP_EVERY_TICKS = 60
    private var respawnAtMs = 0L
    private const val RESPAWN_MS = 3000L
    private var respawnMs = RESPAWN_MS
    private var name = "Dummy"
    private var sentX = 0.0
    private var sentY = 0.0
    private var sentZ = 0.0
    private var sentOnGround = false

    @JvmStatic
    fun get(): EntityOtherPlayerMP? {
        val mc = Minecraft.getMinecraft()
        val d = dummy
        if (d == null || d.isDead || mc.theWorld == null || d.worldObj !== mc.theWorld || mc.theWorld.getEntityByID(ENTITY_ID) !== d) {
            return null
        }
        return d
    }

    @JvmStatic
    fun setJumping(on: Boolean) {
        jumping = on
    }

    @JvmStatic
    fun isJumping(): Boolean = jumping

    @JvmStatic
    internal fun setSendsGround(on: Boolean) {
        sendsGround = on
        val d = get()
        if (d != null) {
            d.onGround = onGround && sendsGround
        }
    }

    @JvmStatic
    internal fun spawn(mc: Minecraft?) {
        if (place(mc)) {
            Core.chat("Test dummy spawned. Hit it to try the effects; \u00a7f/zywl dummy remove\u00a77 removes it.")
        }
    }

    @JvmStatic
    fun spawnQuietly(mc: Minecraft?): Boolean = place(mc)

    private fun place(mc: Minecraft?): Boolean {
        val p = mc!!.thePlayer
        if (p == null || mc.theWorld == null) {
            return false
        }
        if (!mc.isSingleplayer) {
            Core.chat("The test dummy only works in singleplayer.")
            return false
        }
        remove(mc, false)
        val yawRad = Math.toRadians(p.rotationYaw.toDouble())
        x = p.posX - Math.sin(yawRad) * 3.0
        z = p.posZ + Math.cos(yawRad) * 3.0
        val ground = Terrain.surfaceAt(mc.theWorld, x, z, p.posY, 1.5, 6.0)
        y = if (ground.isNaN()) p.posY else ground
        yaw = MathHelper.wrapAngleTo180_float(p.rotationYaw + 180.0f)
        create(mc)
        return true
    }

    private fun create(mc: Minecraft) {
        vz = 0.0
        vy = 0.0
        vx = 0.0
        onGround = true
        ticks = 0
        val d = EntityOtherPlayerMP(mc.theWorld, GameProfile(PROFILE_ID, name))
        d.setPositionAndRotation(x, y, z, yaw, 0.0f)
        d.prevRotationYawHead = yaw
        d.rotationYawHead = yaw
        d.prevRenderYawOffset = yaw
        d.renderYawOffset = yaw
        d.onGround = sendsGround
        setServerPosition(d)
        sentX = x
        sentY = y
        sentZ = z
        sentOnGround = true
        mc.theWorld.addEntityToWorld(ENTITY_ID, d)
        dummy = d
    }

    @JvmStatic
    fun runAround(mc: Minecraft?, millis: Long, jumps: Boolean): Boolean {
        val p = mc!!.thePlayer
        if (p == null || mc.theWorld == null) {
            return false
        }
        if (!mc.isSingleplayer) {
            Core.chat("The test dummy only works in singleplayer.")
            return false
        }
        if (get() == null && !place(mc)) {
            return false
        }
        runAround(p.posX, p.posZ, 4.0, millis, jumps)
        return true
    }

    @JvmStatic
    internal fun runAround(cx: Double, cz: Double, radius: Double, millis: Long, jumps: Boolean) {
        runCx = cx
        runCz = cz
        runRadius = radius
        runAngle = Math.atan2(x - cx, z - cz)
        runUntilMs = if (millis == Long.MAX_VALUE) Long.MAX_VALUE else Math.max(1L, GameClock.millis() + millis)
        runJumps = jumps
    }

    @JvmStatic
    fun isRunning(): Boolean = runUntilMs != 0L

    @JvmStatic
    internal fun remove(mc: Minecraft?, tell: Boolean) {
        val wasDead = respawnAtMs != 0L
        respawnAtMs = 0L
        runUntilMs = 0L
        if (dummy != null && mc!!.theWorld != null && mc.theWorld.getEntityByID(ENTITY_ID) === dummy) {
            mc.theWorld.removeEntityFromWorld(ENTITY_ID)
            if (tell) {
                Core.chat("Test dummy removed.")
            }
        } else if (tell) {
            Core.chat(if (wasDead) "Test dummy removed (it will not come back)." else "There is no test dummy.")
        }
        dummy = null
    }

    @JvmStatic
    internal fun onWorldChange() {
        dummy = null
        respawnAtMs = 0L
        runUntilMs = 0L
    }

    @JvmStatic
    internal fun respawnAfterForTest(ms: Long) {
        respawnMs = if (ms > 0L) ms else RESPAWN_MS
    }

    @JvmStatic
    internal fun respawnNowForTest() {
        if (respawnAtMs != 0L) {
            respawnAtMs = Math.max(1L, GameClock.millis())
        }
    }

    @JvmStatic
    internal fun profileId(): UUID = PROFILE_ID

    @JvmStatic
    internal fun nameForTest(n: String?) {
        name = if (n.isNullOrEmpty()) "Dummy" else n
    }

    @JvmStatic
    internal fun ticksForTest(): Int = ticks

    @JvmStatic
    fun kill(mc: Minecraft?): Boolean {
        val d = get()
        if (d == null || respawnAtMs != 0L) {
            return false
        }
        d.setHealth(0.0f)
        vz = 0.0
        vy = 0.0
        vx = 0.0
        respawnAtMs = Math.max(1L, GameClock.millis() + respawnMs)
        return true
    }

    @JvmStatic
    fun isDead(): Boolean = respawnAtMs != 0L

    private fun setServerPosition(d: EntityOtherPlayerMP) {
        d.serverPosX = MathHelper.floor_double(x * 32.0)
        d.serverPosY = MathHelper.floor_double(y * 32.0)
        d.serverPosZ = MathHelper.floor_double(z * 32.0)
    }

    @JvmStatic
    internal fun tick(mc: Minecraft?) {
        if (mc!!.isGamePaused) {
            return
        }
        if (respawnAtMs != 0L) {
            if (GameClock.millis() >= respawnAtMs) {
                respawnAtMs = 0L
                if (mc.isSingleplayer && mc.theWorld != null) {
                    if (mc.theWorld.getEntityByID(ENTITY_ID) != null) {
                        mc.theWorld.removeEntityFromWorld(ENTITY_ID)
                    }
                    create(mc)
                }
            }
            return
        }
        val d = get()
        if (d == null) {
            dummy = null
            return
        }
        if (jumping && onGround && ++ticks % JUMP_EVERY_TICKS == 0) {
            vy = 0.42
            onGround = false
        }
        if (runUntilMs != 0L) {
            if (GameClock.millis() >= runUntilMs) {
                runUntilMs = 0L
                d.setSprinting(false)
            } else {
                runAngle += RUN_SPEED / runRadius
                val tx = runCx + Math.sin(runAngle) * runRadius
                val tz = runCz + Math.cos(runAngle) * runRadius
                val dx = tx - x
                val dz = tz - z
                val l = Math.sqrt(dx * dx + dz * dz)
                val step = Math.min(l, 0.44799999999999995)
                vx = if (l > 1.0E-6) dx / l * step else 0.0
                vz = if (l > 1.0E-6) dz / l * step else 0.0
                if (l > 1.0E-6) {
                    yaw = Math.toDegrees(Math.atan2(-vx, vz)).toFloat()
                    d.setRotationYawHead(yaw)
                }
                d.setSprinting(true)
                if (runJumps && onGround && ticks % RUN_JUMP_EVERY_TICKS == 0) {
                    vy = 0.42
                    onGround = false
                }
            }
        }
        val previousY = y
        if (!onGround || vy > 0.0) {
            y += vy
            vy = (vy - 0.08) * 0.98
        }
        val world = mc.theWorld
        x += vx
        z += vz
        val ground = Terrain.surfaceAt(world, x, z, previousY + 0.05, 0.1, 40.0)
        if (!ground.isNaN() && y <= ground) {
            y = ground
            vy = 0.0
            onGround = true
        } else {
            onGround = false
        }
        val friction = if (onGround) 0.546f else 0.91f
        vx *= friction.toDouble()
        vz *= friction.toDouble()
        if (y < -64.0) {
            remove(mc, false)
            return
        }
        val moved = Math.abs(x - sentX) > 0.001 || Math.abs(y - sentY) > 0.001 || Math.abs(z - sentZ) > 0.001
        if (moved || onGround != sentOnGround) {
            d.setPositionAndRotation2(x, y, z, yaw, 0.0f, 3, false)
            d.onGround = onGround && sendsGround
            setServerPosition(d)
            sentX = x
            sentY = y
            sentZ = z
            sentOnGround = onGround
        }
    }

    @JvmStatic
    internal fun simulateClick(mc: Minecraft?) {
        val d = get()
        if (d != null && mc!!.thePlayer != null) {
            hit(mc, d)
        }
    }

    @JvmStatic
    internal fun place(px: Double, py: Double, pz: Double, facing: Float) {
        val d = get() ?: return
        x = px
        y = py
        z = pz
        yaw = facing
        vz = 0.0
        vy = 0.0
        vx = 0.0
        onGround = true
        d.setPositionAndRotation(x, y, z, yaw, 0.0f)
        d.prevRotationYawHead = yaw
        d.rotationYawHead = yaw
        d.prevRenderYawOffset = yaw
        d.renderYawOffset = yaw
        d.setPositionAndRotation2(x, y, z, yaw, 0.0f, 1, false)
        setServerPosition(d)
    }

    @JvmStatic
    internal fun onMouse(mc: Minecraft?, button: Int, buttonstate: Boolean): Boolean {
        if (button != 0 || !buttonstate || mc!!.currentScreen != null || mc.thePlayer == null) {
            return false
        }
        val d = get()
        val over = mc.objectMouseOver
        if (d == null || over == null || over.entityHit !== d) {
            return false
        }
        hit(mc, d)
        return true
    }

    private fun hit(mc: Minecraft, d: EntityOtherPlayerMP) {
        if (respawnAtMs != 0L) {
            return
        }
        val p = mc.thePlayer
        if (!p.isSwingInProgress || p.swingProgressInt >= 3 || p.swingProgressInt < 0) {
            p.swingProgressInt = -1
            p.isSwingInProgress = true
        }
        Core.instance!!.onLocalAttack(p, d)
        if (d.hurtResistantTime > d.maxHurtResistantTime / 2) {
            return
        }
        d.hurtResistantTime = d.maxHurtResistantTime
        d.maxHurtTime = 10
        d.hurtTime = 10
        d.attackedAtYaw = 0.0f
        d.limbSwingAmount = 1.5f
        mc.theWorld.playSound(d.posX, d.posY, d.posZ, "game.player.hurt", 1.0f, (d.rng.nextFloat() - d.rng.nextFloat()) * 0.2f + 1.0f, false)
        val dx = p.posX - x
        val dz = p.posZ - z
        val len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz))
        vx = vx / 2.0 - dx / len * 0.3
        vz = vz / 2.0 - dz / len * 0.3
        vy = Math.min(0.36, vy / 2.0 + 0.36)
        if (p.isSprinting) {
            val yawRad = Math.toRadians(p.rotationYaw.toDouble())
            vx += -Math.sin(yawRad) * 0.35
            vz += Math.cos(yawRad) * 0.35
            vy += 0.05
        }
        onGround = false
    }
}
