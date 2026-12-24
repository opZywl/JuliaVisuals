/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill

import java.util.IdentityHashMap
import java.util.Locale
import java.util.UUID
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.EnumChatFormatting
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.core.HitConfirmer
import xyz.zywl.visuals.fx.Terrain
import xyz.zywl.visuals.module.hit.HitContext
import xyz.zywl.visuals.module.hit.HitMeasurer
import xyz.zywl.visuals.render.BodyProxy

internal class KillDetector(private val module: KillEffectsModule) {
    private val measurer = HitMeasurer()
    private val waiting = IdentityHashMap<HitConfirmer.Attack, HitContext>()
    private val hits = HashMap<UUID, Hit>()
    private val tracks = HashMap<UUID, Track>()
    private val recent = HashMap<String, Long>()
    private var lastTickNanos = 0L
    private var patterns: List<Pattern> = ArrayList()
    private var patternsVersion = -1
    private var patternsName = ""
    var lastSkip = ""
    var lastChatMatch = ""

    init {
        Core.instance!!.hitConfirmer.addListener(object : HitConfirmer.Listener {
            override fun onConfirmedHit(attack: HitConfirmer.Attack) {
                confirmed(attack)
            }
        })
    }

    fun onAttack(mc: Minecraft, me: EntityPlayerSP, target: Entity?) {
        if (target !is EntityPlayer || target === me) {
            return
        }
        val attack = Core.instance!!.hitConfirmer.lastAttack()
        if (attack != null && attack.target === target) {
            waiting[attack] = measurer.measure(mc, me, target, GameClock.nanos())
        }
    }

    private fun confirmed(attack: HitConfirmer.Attack) {
        if (!module.isEnabled) {
            return
        }
        val ctx = waiting.remove(attack)
        waiting.keys.removeIf { it.targetId == attack.targetId }
        val target = attack.target
        if (target is EntityPlayer && ctx != null) {
            credit(target, ctx, GameClock.nanos())
        }
    }

    fun credit(target: EntityPlayer, ctx: HitContext, nanos: Long) {
        val h = hits.getOrPut(target.uniqueID) { Hit() }
        h.nanos = nanos
        h.ctx = ctx
        module.prefetchSkin(target)
    }

    fun measurer(): HitMeasurer = measurer

    private fun creditWindow(): Long = (module.credit.getFloat() * 1.0E9).toLong()

    private fun creditFor(id: UUID?, now: Long): Hit? {
        val h = (if (id == null) null else hits[id]) ?: return null
        return if (now - h.nanos <= creditWindow()) h else null
    }

    fun tick(mc: Minecraft) {
        val me = mc.thePlayer
        if (me == null || mc.theWorld == null) {
            return
        }
        val now = max(GameClock.nanos(), lastTickNanos + 1L)
        lastTickNanos = now
        measurer.recordLook(me, now)
        for (t in tracks.values) {
            t.missing++
        }
        val players = mc.theWorld.playerEntities
        var i = 0
        while (i < players.size) {
            val p = players[i++]
            if (p === me || p.getDistanceSqToEntity(me) > RANGE * RANGE) {
                continue
            }
            val t = tracks.getOrPut(p.uniqueID) { Track(p.uniqueID) }
            val dead = p.health <= 0.0f || p.deathTime > 0
            val spectator = p.isSpectator
            if (dead && !t.dead && module.detectDeath.get()) {
                candidate(mc, p, t, "death", p.posX, p.posY, p.posZ, null, now)
            }
            if (!dead && module.detectVanish.get()) {
                if (p.isInvisible && !t.invisible) {
                    vanished(mc, t, p, now, "invisible")
                } else if (spectator && !t.spectator) {
                    vanished(mc, t, p, now, "spectator")
                } else if (t.filled > 0 && t.missing == 1) {
                    val dx = p.posX - t.x[t.head]
                    val dy = p.posY - t.y[t.head]
                    val dz = p.posZ - t.z[t.head]
                    if (dx * dx + dy * dy + dz * dz > JUMP * JUMP) {
                        vanished(mc, t, p, now, "teleported")
                    }
                }
            }
            t.dead = dead
            t.invisible = p.isInvisible
            t.spectator = spectator
            t.name = p.name
            t.entity = p
            t.missing = 0
            t.record(p, now)
        }
        val it = tracks.values.iterator()
        while (it.hasNext()) {
            val t = it.next()
            val entity = t.entity
            if (t.missing == 1 && !t.dead && module.detectVanish.get() && entity != null && entity.isDead) {
                vanished(mc, t, entity, now, "removed")
            }
            if (t.missing > FORGET_TICKS) {
                it.remove()
            }
        }
        val keep = creditWindow() + VANISH_WINDOW_NANOS
        hits.values.removeIf { now - it.nanos > keep }
        recent.values.removeIf { now - it > DEDUPE_NANOS }
        if (waiting.isNotEmpty()) {
            val confirmer = Core.instance!!.hitConfirmer
            waiting.keys.removeIf { !confirmer.isPending(it) }
        }
    }

    private fun vanished(mc: Minecraft, t: Track, p: EntityPlayer, now: Long, how: String) {
        val h = hits[t.id]
        if (h == null || now - h.nanos > VANISH_WINDOW_NANOS || t.filled == 0) {
            return
        }
        val lastHealth = t.health[t.head]
        val limit = module.vanishHealth.getFloat() * 2.0f
        if (lastHealth > limit) {
            lastSkip = "${t.name} vanished ($how) at ${fmt(lastHealth / 2.0f)} hearts: not a kill"
            return
        }
        val at = t.head
        candidate(mc, p, t, "vanished", t.x[at], t.y[at], t.z[at], t.snapshotBefore(now), now)
    }

    fun onChat(mc: Minecraft, text: String?) {
        if (!module.detectChat.get() || mc.thePlayer == null || text == null) {
            return
        }
        val clean = EnumChatFormatting.getTextWithoutFormattingCodes(text)
        if (clean.isNullOrEmpty()) {
            return
        }
        val me = mc.thePlayer.name
        compile(me)
        for (pattern in patterns) {
            val m = pattern.matcher(clean)
            if (!m.find()) {
                continue
            }
            val victim = m.group(1)
            if (victim.equals(me, ignoreCase = true)) {
                continue
            }
            lastChatMatch = clean
            chatKill(mc, victim, GameClock.nanos())
            return
        }
    }

    private fun compile(me: String) {
        val v = module.chatPatterns.version()
        if (v == patternsVersion && me == patternsName) {
            return
        }
        patternsVersion = v
        patternsName = me
        patterns = module.chatPatterns.get().mapNotNull { toRegex(it, me) }
    }

    private fun chatKill(mc: Minecraft, victim: String, now: Long) {
        val t = tracks.values.firstOrNull { it.name?.equals(victim, ignoreCase = true) == true }
        val entity = t?.entity
        if (t == null || entity == null || t.filled == 0) {
            lastSkip = "chat kill of $victim: not seen nearby"
            return
        }
        val at = t.lastBeforeJump()
        val body = if (at == t.head && !t.dead) null else t.snapshotBefore(t.time[at])
        candidate(mc, entity, t, "chat", t.x[at], t.y[at], t.z[at], body, now)
    }

    private fun candidate(mc: Minecraft, p: EntityPlayer, t: Track, method: String, x: Double, y: Double, z: Double, body: BodyProxy.Snapshot?, now: Long) {
        val me = mc.thePlayer
        val name = t.name ?: p.name
        val hit = creditFor(t.id, now)
        val chat = method == "chat"
        val mine = hit != null || chat
        if (!mine && module.showFor.get() != KillEffectsModule.ShowFor.EVERY_DEATH) {
            lastSkip = "$method of $name: not your kill"
            return
        }
        val key = t.id?.toString() ?: name.lowercase(Locale.ROOT)
        val last = recent[key]
        if (last != null && now - last < DEDUPE_NANOS) {
            lastSkip = "$method of $name: already played"
            return
        }
        val dx = x - me.posX
        val dy = y - me.posY
        val dz = z - me.posZ
        if (dx * dx + dy * dy + dz * dz > MAX_DISTANCE * MAX_DISTANCE) {
            lastSkip = "$method of $name: too far away"
            return
        }
        if (y < 0.0) {
            lastSkip = "$method of $name: into the void"
            return
        }
        recent[key] = now
        val ctx = KillContext()
        if (body != null) {
            ctx.body.copy(body)
        } else {
            ctx.body.capture(p, 1.0f)
        }
        val pose = ctx.body.pose
        val sneak = if (pose.sneaking && body == null) -0.125 else 0.0
        pose.x = x
        pose.y = y + (if (body == null) sneak else pose.y - body.pose.y)
        pose.z = z
        pose.deathAngle = 0.0f
        if (body != null || chat || method == "vanished") {
            ctx.body.vx = 0.0
            ctx.body.vy = 0.0
            ctx.body.vz = 0.0
        } else {
            val v = sqrt(ctx.body.vx * ctx.body.vx + ctx.body.vy * ctx.body.vy + ctx.body.vz * ctx.body.vz)
            if (v > MAX_SPEED) {
                ctx.body.vx *= MAX_SPEED / v
                ctx.body.vy *= MAX_SPEED / v
                ctx.body.vz *= MAX_SPEED / v
            }
        }
        ctx.feetX = x
        ctx.feetY = y
        ctx.feetZ = z
        ctx.victimName = name
        ctx.method = method
        ctx.mine = mine
        ctx.time = now
        val ground = Terrain.surfaceAt(mc.theWorld, x, z, y + 0.5, 1.5, 8.0)
        ctx.groundY = if (ground.isNaN()) y else ground
        val h = hit?.ctx
        if (hit != null && h != null) {
            ctx.impactX = x + h.offX
            ctx.impactY = y + h.offY
            ctx.impactZ = z + h.offZ
            ctx.dirX = h.dirX
            ctx.dirY = h.dirY
            ctx.dirZ = h.dirZ
            ctx.swipeX = h.swipeX
            ctx.swipeY = h.swipeY
            ctx.swipeZ = h.swipeZ
            ctx.crit = h.crit
            ctx.hitTime = hit.nanos
        } else {
            fromViewer(ctx, me.posX, me.posY + me.eyeHeight, me.posZ)
        }
        lastSkip = ""
        module.onKill(ctx, p)
    }

    fun clear() {
        waiting.clear()
        hits.clear()
        tracks.clear()
        recent.clear()
    }

    private class Track(val id: UUID?) {
        var name: String? = null
        var entity: EntityPlayer? = null
        val x = DoubleArray(HISTORY)
        val y = DoubleArray(HISTORY)
        val z = DoubleArray(HISTORY)
        val health = FloatArray(HISTORY)
        val time = LongArray(HISTORY)
        var head = -1
        var filled = 0
        val snaps = Array(SNAPSHOTS) { BodyProxy.Snapshot() }
        val snapTime = LongArray(SNAPSHOTS)
        var snapHead = -1
        var ticks = 0
        var dead = false
        var invisible = false
        var spectator = false
        var missing = 0

        fun record(p: EntityPlayer, now: Long) {
            head = (head + 1) % HISTORY
            x[head] = p.posX
            y[head] = p.posY
            z[head] = p.posZ
            health[head] = p.health
            time[head] = now
            if (filled < HISTORY) {
                filled++
            }
            if (ticks++ % SNAPSHOT_EVERY == 0 && p.health > 0.0f && !p.isInvisible && p.deathTime == 0) {
                snapHead = (snapHead + 1) % SNAPSHOTS
                snaps[snapHead].capture(p, 1.0f)
                snapTime[snapHead] = now
            }
        }

        fun lastBeforeJump(): Int {
            var k = 0
            while (k + 1 < filled) {
                val i = (head - k + HISTORY) % HISTORY
                val j = (i - 1 + HISTORY) % HISTORY
                val dx = x[i] - x[j]
                val dy = y[i] - y[j]
                val dz = z[i] - z[j]
                if (dx * dx + dy * dy + dz * dz > JUMP * JUMP) {
                    return j
                }
                k++
            }
            return head
        }

        fun snapshotBefore(nanos: Long): BodyProxy.Snapshot? {
            var best: BodyProxy.Snapshot? = null
            var bestTime = Long.MIN_VALUE
            for (i in 0 until SNAPSHOTS) {
                if (!snaps[i].valid || snapTime[i] > nanos || snapTime[i] <= bestTime) {
                    continue
                }
                best = snaps[i]
                bestTime = snapTime[i]
            }
            return best
        }
    }

    private class Hit {
        var nanos = 0L
        var ctx: HitContext? = null
    }

    companion object {
        private const val DEDUPE_NANOS = 3_000_000_000L
        private const val VANISH_WINDOW_NANOS = 1_000_000_000L
        private const val HISTORY = 40
        private const val SNAPSHOTS = 4
        private const val SNAPSHOT_EVERY = 10
        private const val FORGET_TICKS = 50
        private const val JUMP = 8.0
        private const val RANGE = 64.0
        private const val MAX_SPEED = 12.0
        private const val ME = "{me}"
        private const val VICTIM = "{victim}"
        private const val NOT_WORD_BEFORE = "(?<![A-Za-z0-9_])"
        private const val NOT_WORD_AFTER = "(?![A-Za-z0-9_])"
        const val MAX_DISTANCE = 48.0

        private fun fmt(v: Float): String = String.format(Locale.ROOT, "%.1f", v)

        @JvmStatic
        fun toRegex(pattern: String?, me: String): Pattern? {
            if (pattern == null || KillPatternSetting.problem(pattern) != null) {
                return null
            }
            val p = pattern.trim { it <= ' ' }
            val sb = StringBuilder()
            var i = 0
            while (i < p.length) {
                when {
                    p.startsWith(ME, i) -> {
                        sb.append(NOT_WORD_BEFORE).append(Pattern.quote(me)).append(NOT_WORD_AFTER)
                        i += ME.length
                    }
                    p.startsWith(VICTIM, i) -> {
                        sb.append(NOT_WORD_BEFORE).append("([A-Za-z0-9_]{1,16})").append(NOT_WORD_AFTER)
                        i += VICTIM.length
                    }
                    p[i] == '*' -> {
                        sb.append(".*?")
                        i++
                    }
                    else -> {
                        var next = p.length
                        val a = p.indexOf(ME, i)
                        val b = p.indexOf(VICTIM, i)
                        val c = p.indexOf('*', i)
                        if (a >= 0) {
                            next = min(next, a)
                        }
                        if (b >= 0) {
                            next = min(next, b)
                        }
                        if (c >= 0) {
                            next = min(next, c)
                        }
                        sb.append(Pattern.quote(p.substring(i, next)))
                        i = next
                    }
                }
            }
            return try {
                Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE)
            } catch (e: RuntimeException) {
                null
            }
        }

        @JvmStatic
        fun fromViewer(ctx: KillContext, ex: Double, ey: Double, ez: Double) {
            var cx = ctx.feetX - ex
            var cy = ctx.feetY + 1.1 - ey
            var cz = ctx.feetZ - ez
            var len = sqrt(cx * cx + cy * cy + cz * cz)
            if (len < 1.0E-4) {
                cx = 0.0
                cy = 0.0
                cz = 1.0
                len = 1.0
            }
            ctx.dirX = cx / len
            ctx.dirY = cy / len
            ctx.dirZ = cz / len
            val hl = sqrt(ctx.dirX * ctx.dirX + ctx.dirZ * ctx.dirZ)
            val hx = if (hl < 1.0E-4) 0.0 else ctx.dirX / hl
            val hz = if (hl < 1.0E-4) 1.0 else ctx.dirZ / hl
            ctx.impactX = ctx.feetX - hx * 0.3
            ctx.impactY = ctx.feetY + 1.1
            ctx.impactZ = ctx.feetZ - hz * 0.3
            ctx.swipeX = -hz
            ctx.swipeY = 0.0
            ctx.swipeZ = hx
        }
    }
}
