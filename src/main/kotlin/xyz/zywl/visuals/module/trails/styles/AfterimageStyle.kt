/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails.styles

import java.util.Arrays
import java.util.Locale
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.fx.trail.TrailPose
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.trails.PlayerTrail
import xyz.zywl.visuals.module.trails.TrailFrame
import xyz.zywl.visuals.module.trails.TrailStyle
import xyz.zywl.visuals.module.trails.TrailStyleBase
import xyz.zywl.visuals.module.trails.TrailsModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PoseSnapshot
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Silhouette
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.SliderSetting

class AfterimageStyle(module: TrailsModule) : TrailStyleBase(
    module, TrailStyle.AFTERIMAGE,
    spec().color("Ghost", -7362305).size(0.8, 1.2, 1.0, 0.05).sizeUnit("x").length(0.6).anchor(TrailAnchor.WAIST, true).along(TrailStyleBase.ColorAlong.HEAD_TO_TAIL),
) {
    @JvmField val spacing: SliderSetting
    @JvmField val maxGhosts: SliderSetting
    @JvmField val onlySprinting: BooleanSetting
    @JvmField val drift: BooleanSetting
    @JvmField val mode: ModeSetting<Mode>
    private val look = Silhouette.Look()
    private var fillMillis = 0.0f
    private var rimMillis = 0.0f

    init {
        mode = setting(ModeSetting("afterimage.mode", "Mode", "How the ghosts look.", Mode::class.java, Mode.SOLID))
        spacing = setting(SliderSetting("afterimage.spacing", "Spacing", "How far apart the ghosts are left.", 0.4, 3.0, 1.0, 0.1).unit(" blocks"))
        maxGhosts = setting(SliderSetting("afterimage.max", "Max Ghosts per Player", "The most ghosts one player leaves at once.", 1.0, 8.0, 4.0, 1.0))
        onlySprinting = setting(BooleanSetting("afterimage.sprintOnly", "Only While Sprinting", "Ghosts only while sprinting.", true))
        drift = setting(BooleanSetting("afterimage.drift", "Drift", "Ghosts drift a little up and back as they fade.", false))
    }

    protected override fun newStore(): TrailStyleBase.Store {
        return Ghosts()
    }

    override fun worksOnShots(): Boolean = false

    override fun sprintOnly(): Boolean {
        return onlySprinting.get()
    }

    override fun render(p: PlayerTrail, f: TrailFrame) {
        if (p.ghost || p.reduced || onlySprinting.get() && (p.state and 2) == 0) {
            return
        }
        val due = piecesDue(p, 1.0 / spacing.getFloat().toDouble(), 1)
        if (due == 0 || module.piecesFull(f)) {
            return
        }
        val g = store<Ghosts>(f)!!
        val i = g.slot(p.entityId, maxGhosts.getInt())
        val pose = g.pose[i]
        val entity = p.entity
        if (entity != null) {
            pose.capture(entity, f.partialTicks)
        } else {
            fromPose(p.pose, p.slim, pose)
        }
        pose.scale *= size.getFloat()
        g.born[i] = g.clock
        g.life[i] = lengthNow(p.speed)
        g.alpha[i] = p.alpha
        g.speed[i] = p.speed
        val yaw = Math.toRadians(p.pose.bodyYaw.toDouble())
        g.fx[i] = (-Math.sin(yaw)).toFloat()
        g.fz[i] = Math.cos(yaw).toFloat()
        g.owner[i] = p.entityId
        g.seed[i] = (f.now * 1000.0).toInt() + p.entityId * 31
        g.armored[i] = wearsArmor(p)
        g.self[i] = p.self
        g.tint[i] = tint
        g.live[i] = true
    }

    fun passMillisForTest(): String {
        return String.format(Locale.ROOT, "fills %.3f ms, rims %.3f ms", fillMillis, rimMillis)
    }

    fun ghostsForTest(f: TrailFrame, owner: Int): String {
        val g = f.store(type) as Ghosts?
        if (g == null) {
            return "no ghosts"
        }
        var all = 0
        var mine = 0
        var armored = 0
        for (i in 0 until Ghosts.CAP) {
            if (!g.live[i]) continue
            ++all
            if (g.owner[i] != owner) continue
            ++mine
            if (g.armored[i]) ++armored
        }
        return "$all ghosts, $mine of them yours, $armored of those shaped over armor"
    }

    private fun wearsArmor(p: PlayerTrail): Boolean {
        val entity = p.entity ?: return false
        for (slot in 0 until 4) {
            val s = entity.getCurrentArmor(slot)
            if (s == null || MiscHooks.hideArmor(entity, slot + 1)) continue
            return true
        }
        return false
    }

    private fun fromPose(t: TrailPose, slim: Boolean, out: PoseSnapshot) {
        out.mannequin(t.age, slim, t.y)
        out.x = t.x
        out.z = t.z
        out.bodyYaw = t.bodyYaw
        out.limbSwing = t.limbSwing
        out.limbSwingAmount = t.limbAmount
        out.swingProgress = t.swing
        out.sneaking = t.sneaking
        out.heldItemRight = t.held
    }

    protected override fun drawStore(f: TrailFrame, store: TrailStyleBase.Store) {
        val g = store as Ghosts
        Textures.ensureLoaded()
        var n = 0
        for (i in 0 until Ghosts.CAP) {
            if (!g.live[i]) continue
            val ps = g.pose[i]
            val dx = ps.x - f.eyeX
            val dy = ps.y + 0.9 - f.eyeY
            val dz = ps.z - f.eyeZ
            g.dist[i] = dx * dx + dy * dy + dz * dz
            var j = n++
            while (j > 0 && g.dist[g.order[j - 1]] < g.dist[i]) {
                g.order[j] = g.order[j - 1]
                --j
            }
            g.order[j] = i
        }
        val m = mode.get()
        val glowAmount = glow.getFloat() / 100.0f
        val cam = Vfx.camera()
        val t0 = System.nanoTime()
        if (m != Mode.OUTLINE) {
            if (m == Mode.HOLOGRAM) {
                RenderState.additive()
            } else {
                RenderState.translucent(false)
            }
            for (o in 0 until n) {
                val i = g.order[o]
                if (!prepare(g, i, f, m, cam, 0)) continue
                Silhouette.drawPass(g.pose[i], f.viewX, f.viewY, f.viewZ, look, 1)
            }
        }
        RenderState.additive()
        val t1 = System.nanoTime()
        for (o in 0 until n) {
            val i = g.order[o]
            for (copy in 0 until (if (m == Mode.GLITCH) 3 else 1)) {
                if (!prepare(g, i, f, m, cam, copy)) continue
                Silhouette.drawPass(g.pose[i], f.viewX, f.viewY, f.viewZ, look, 2)
            }
        }
        Vfx.flush()
        val t2 = System.nanoTime()
        fillMillis += ((t1 - t0).toFloat() / 1000000.0f - fillMillis) * 0.05f
        rimMillis += ((t2 - t1).toFloat() / 1000000.0f - rimMillis) * 0.05f
        if (m == Mode.HOLOGRAM || m == Mode.GLITCH) {
            for (o in 0 until n) {
                val i = g.order[o]
                if (!prepare(g, i, f, m, cam, 0)) continue
                if (m == Mode.HOLOGRAM) {
                    scanLines(f, cam, g.pose[i], look, look.alpha, if (look.color != null) 0 else look.staticColor, g.seed[i], glowAmount)
                    continue
                }
                glitchBars(f, cam, g.pose[i], look, look.alpha, if (look.color != null) 0 else look.staticColor, g.seed[i], Math.floor(f.now * 14.0).toInt())
            }
        }
        RenderState.additive()
    }

    private fun prepare(g: Ghosts, i: Int, f: TrailFrame, m: Mode, cam: Camera, copy: Int): Boolean {
        val ps = g.pose[i]
        val age = g.clock - g.born[i]
        val u = Math.min(1.0f, age / Math.max(0.05f, g.life[i]))
        val a = opacity.getFloat() / 100.0f * g.alpha[i] * Easing.smoothstep(0.0f, 0.1f, age) * fade(u) * f.fog(ps.x, ps.y + 0.9, ps.z)
        if (a <= 0.004f) {
            return false
        }
        val up = colorAlong.get() == TrailStyleBase.ColorAlong.HEAD_TO_TAIL && g.tint[i] == 0 && !f.lit
        var whole: Int = if (g.tint[i] != 0) g.tint[i] else if (up) 0 else colorAt(0.0f, u, g.speed[i], f.colorTime, 0.0f)
        if (f.lit) {
            whole = lit(whole, f, ps.x, ps.y + 1.0, ps.z)
        }
        look.reset()
        look.color = if (up) color else null
        look.staticColor = whole
        look.levels = if (up) 2 else 1
        look.inflate = if (g.armored[i]) 1.1f else 0.35f
        look.rimWidth = 0.9f
        look.nearInner = f.nearInner
        look.nearOuter = f.nearOuter * 1.4f
        if (drift.get()) {
            look.shiftX = (-g.fx[i]).toDouble() * 0.35 * u.toDouble()
            look.shiftY = 0.25 * u.toDouble()
            look.shiftZ = (-g.fz[i]).toDouble() * 0.35 * u.toDouble()
        }
        when (m) {
            Mode.OUTLINE -> {
                look.fill = 0.0f
                look.rim = 1.2f
                look.alpha = a
            }
            Mode.HOLOGRAM -> {
                look.fill = 0.32f
                look.rim = 0.85f
                look.alpha = a * (0.72f + 0.28f * Math.sin(f.now * 41.0 + g.seed[i].toDouble()).toFloat())
            }
            Mode.GLITCH -> {
                val slot = Math.floor(f.now * 14.0).toInt()
                val jump = if (Rng.hash(slot, g.seed[i]) > 0.7f) (Rng.hash(slot + 7, g.seed[i]) * 2.0f - 1.0f) * 0.12f else 0.0f
                val split = 0.05 + 0.04 * Rng.hash(slot + 3, g.seed[i]).toDouble()
                look.fill = 0.4f
                look.rim = 0.9f
                look.alpha = a
                var shift = jump.toDouble()
                if (copy > 0) {
                    look.fill = 0.0f
                    look.color = null
                    look.staticColor = if (copy == 1) -49810 else -12720385
                    look.alpha = a * 0.6f
                    shift = if (copy == 1) jump.toDouble() - split else jump.toDouble() + split
                }
                look.shiftX += cam.rightX * shift
                look.shiftZ += cam.rightZ * shift
            }
            Mode.SOLID -> {
                look.fill = 0.5f
                look.rim = 1.0f
                look.alpha = a
            }
        }
        return true
    }

    private fun glitchBars(f: TrailFrame, cam: Camera, ps: PoseSnapshot, l: Silhouette.Look, a: Float, whole: Int, seed: Int, slot: Int) {
        if (Rng.hash(slot + 11, seed) < 0.45f) {
            return
        }
        val h = 1.85 * ps.scale.toDouble() / 0.9375 * (if (ps.sneaking) 0.88 else 1.0)
        val cx = ps.x + l.shiftX - f.viewX
        val cz = ps.z + l.shiftZ - f.viewZ
        val base = ps.y + l.shiftY - f.viewY
        val half = 0.42 * ps.scale.toDouble() / 0.9375
        for (k in 0 until 3) {
            val t = 0.08f + 0.84f * Rng.hash(slot * 3 + k, seed)
            val shift = (Rng.hash(slot * 5 + k, seed + 1) * 2.0f - 1.0f).toDouble() * 0.22
            val y = base + t.toDouble() * h
            val x0 = cx + cam.rightX * (shift - half)
            val z0 = cz + cam.rightZ * (shift - half)
            val x1 = cx + cam.rightX * (shift + half)
            val z1 = cz + cam.rightZ * (shift + half)
            val c = ColorUtil.mulAlpha(if (whole != 0) whole else color.getColor(t, f.colorTime), a * 0.7f)
            Vfx.line(Textures.LINE_GLOW, x0, y, z0, x1, y, z1, 0.05 + 0.05 * Rng.hash(slot + k, seed + 2).toDouble(), c, c)
        }
    }

    private fun scanLines(f: TrailFrame, cam: Camera, ps: PoseSnapshot, l: Silhouette.Look, a: Float, whole: Int, seed: Int, glowAmount: Float) {
        val h = 1.85 * ps.scale.toDouble() / 0.9375 * (if (ps.sneaking) 0.88 else 1.0)
        val cx = ps.x + l.shiftX - f.viewX
        val cz = ps.z + l.shiftZ - f.viewZ
        val base = ps.y + l.shiftY - f.viewY
        val half = 0.38 * ps.scale.toDouble() / 0.9375
        for (k in 0 until 6) {
            val t = (f.now * 0.6 + k.toDouble() / 6.0 + Rng.hash(seed, k).toDouble() * 0.05) % 1.0
            val y = base + t * h
            val c = ColorUtil.mulAlpha(if (whole != 0) whole else color.getColor(t.toFloat(), f.colorTime), a * 0.55f * (0.5f + 0.5f * glowAmount))
            Vfx.line(Textures.LINE_GLOW, cx - cam.rightX * half, y, cz - cam.rightZ * half, cx + cam.rightX * half, y, cz + cam.rightZ * half, 0.035, c, c)
        }
    }

    enum class Mode(private val label: String, private val help: String) : Displayable {
        SOLID("Solid", "A flat color with a brighter rim"),
        OUTLINE("Outline", "The rim only"),
        HOLOGRAM("Hologram", "Scan lines and a light flicker"),
        GLITCH("Glitch", "Split red and cyan copies that jump sideways");

        override fun displayName(): String = label

        override fun description(): String = help
    }

    internal class Ghosts : TrailStyleBase.Store {
        companion object { const val CAP = 24 }
        @JvmField val pose = Array(CAP) { PoseSnapshot() }
        @JvmField val born = FloatArray(CAP)
        @JvmField val life = FloatArray(CAP)
        @JvmField val alpha = FloatArray(CAP)
        @JvmField val fx = FloatArray(CAP)
        @JvmField val fz = FloatArray(CAP)
        @JvmField val speed = FloatArray(CAP)
        @JvmField val owner = IntArray(CAP)
        @JvmField val seed = IntArray(CAP)
        @JvmField val tint = IntArray(CAP)
        @JvmField val armored = BooleanArray(CAP)
        @JvmField val self = BooleanArray(CAP)
        @JvmField val live = BooleanArray(CAP)
        @JvmField val order = IntArray(CAP)
        @JvmField val dist = DoubleArray(CAP)
        @JvmField var clock = 0.0f
        @JvmField var count = 0

        @JvmName("slot") internal fun slot(ownerId: Int, max: Int): Int {
            var mine = 0
            var oldestMine: Int = -1
            var oldest: Int = -1
            var free: Int = -1
            for (i in 0 until Ghosts.CAP) {
                if (!live[i]) {
                    if (free >= 0) continue
                    free = i
                    continue
                }
                if (owner[i] == ownerId) {
                    ++mine
                    if (oldestMine < 0 || born[i] < born[oldestMine]) {
                        oldestMine = i
                    }
                }
                if (oldest >= 0 && !(born[i] < born[oldest])) continue
                oldest = i
            }
            if (mine >= max && oldestMine >= 0) {
                return oldestMine
            }
            return if (free >= 0) free else oldest
        }

        override fun update(dt: Float) {
            clock += dt
            count = 0
            for (i in 0 until Ghosts.CAP) {
                if (live[i] && clock - born[i] >= life[i]) {
                    live[i] = false
                }
                if (!live[i]) continue
                ++count
            }
        }

        override fun size(): Int {
            return count
        }

        override fun clear() {
            Arrays.fill(live, false)
            count = 0
        }
    }
}
