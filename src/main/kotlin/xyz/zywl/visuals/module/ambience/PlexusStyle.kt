/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import java.util.Arrays
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.SliderSetting

internal class PlexusStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.PLEXUS, spec()) {
    @JvmField val connectDistance: SliderSetting
    @JvmField val maxConnections: SliderSetting
    @JvmField val lineThickness: SliderSetting
    @JvmField val drift: SliderSetting
    private val flow = FloatArray(3)
    private var linkA = IntArray(0)
    private var linkB = IntArray(0)
    private var links = 0
    private var degree = IntArray(0)
    private var cellHead = IntArray(4096)
    private var next = IntArray(0)
    private var connectedTick = -1L

    init {
        connectDistance = setting(SliderSetting("plexus.connect", "Connection Distance", "How close two points must be to be joined.", 0.5, 6.0, 2.6, 0.1).unit(" blocks"))
        maxConnections = setting(SliderSetting("plexus.maxLinks", "Max Connections", "The most lines one point has.", 1.0, 8.0, 3.0, 1.0))
        lineThickness = setting(SliderSetting("plexus.thickness", "Line Thickness", "How thick the lines are.", 0.3, 3.0, 1.0, 0.05).unit("\u00d7"))
        drift = setting(SliderSetting("plexus.drift", "Drift Speed", "How fast the points drift.", 0.0, 3.0, 1.0, 0.05).unit("\u00d7"))
    }

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) {
            return false
        }
        val p = pool
        val ang: Double = rng.next().toDouble() * 6.283
        p.a!![i] = Math.cos((ang).toDouble()).toFloat()
        p.b!![i] = Math.sin((ang).toDouble()).toFloat()
        p.c!![i] = rng.next() * 6.283f
        p.size!![i] = rng.range(0.7f, 1.3f)
        return true
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        val sp: Float = speed.getFloat() * drift.getFloat()
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        val turn: Float = 0.35f * dt * Math.sin((p.age!![i] * 0.3f + p.c!![i]).toDouble()).toFloat()
        val ca: Float = Math.cos((turn).toDouble()).toFloat()
        val sa: Float = Math.sin((turn).toDouble()).toFloat()
        val nxd: Float = p.a!![i] * ca - p.b!![i] * sa
        val nzd: Float = p.a!![i] * sa + p.b!![i] * ca
        p.a!![i] = nxd
        p.b!![i] = nzd
        val nx: Double = p.x!![i] + ((p.a!![i] * 0.3f + flow[0] * 0.2f) * sp * dt).toDouble()
        val nz: Double = p.z!![i] + ((p.b!![i] * 0.3f + flow[2] * 0.2f) * sp * dt).toDouble()
        val ny: Double = p.y!![i] + (0.12f * Math.sin((p.age!![i] * 0.5f + p.c!![i] * 2.0f).toDouble()).toFloat() * sp * dt).toDouble()
        if (!env.solidAt(nx, ny, nz)) {
            p.x!![i] = nx
            p.y!![i] = ny
            p.z!![i] = nz
        }
        return true
    }

    private fun connect(env: AmbientEnv) {
        val p = pool
        val n: Int = p.count
        val dMax: Float = connectDistance.getFloat() * size.getFloat()
        val maxDeg: Int = maxConnections.getInt()
        if (degree.size < n) {
            degree = IntArray(p.capacity)
            next = IntArray(p.capacity)
        }
        val maxLinks = n * maxDeg / 2 + 1
        if (linkA.size < maxLinks) {
            linkA = IntArray(maxLinks + 64)
            linkB = IntArray(maxLinks + 64)
        }
        Arrays.fill(degree, 0, n, 0)
        Arrays.fill(cellHead, -1)
        val mask: Int = cellHead.size - 1
        val inv: Double = 1.0 / dMax.toDouble()
        var i: Int = 0
        while (i < n) {
            val h: Int = hashCell(Math.floor(p.x!![i] * inv).toInt(), Math.floor(p.y!![i] * inv).toInt(), Math.floor(p.z!![i] * inv).toInt()) and mask
            next[i] = cellHead[h]
            cellHead[h] = i++
        }
        links = 0
        val d2Max: Double = dMax.toDouble() * dMax.toDouble()
        for (i2 in 0 until n) {
            if (links >= maxLinks) break
            if (degree[i2] >= maxDeg) continue
            val cx: Int = Math.floor(p.x!![i2] * inv).toInt()
            val cy: Int = Math.floor(p.y!![i2] * inv).toInt()
            val cz: Int = Math.floor(p.z!![i2] * inv).toInt()
            for (ox in -1..1) {
                if (degree[i2] >= maxDeg) break
                for (oy in -1..1) {
                    if (degree[i2] >= maxDeg) break
                    cell@ for (oz in -1..1) {
                        if (degree[i2] >= maxDeg) break
                        var j: Int = cellHead[hashCell(cx + ox, cy + oy, cz + oz) and mask]
                        while (j >= 0) {
                            if (j > i2 && degree[j] < maxDeg) {
                                val dx: Double = p.x!![j] - p.x!![i2]
                                val dy: Double = p.y!![j] - p.y!![i2]
                                val dz: Double = p.z!![j] - p.z!![i2]
                                if (dx * dx + dy * dy + dz * dz < d2Max) {
                                    linkA[links] = i2
                                    linkB[links] = j
                                    ++links
                                    val n2: Int = i2
                                    degree[n2] = degree[n2] + 1
                                    val n3: Int = j
                                    degree[n3] = degree[n3] + 1
                                    if (degree[i2] >= maxDeg || links >= maxLinks) continue@cell
                                }
                            }
                            j = next[j]
                        }
                    }
                }
            }
        }
    }

    private fun heightColor(y: Double, ground: Double): Int {
        val t: Float = if (ground.isNaN()) 0.5f else Easing.clamp01(((y - ground - lowest().toDouble()) / Math.max(0.5f, highest() - lowest()).toDouble()).toFloat())
        return color.getColor(t)
    }

    override fun draw(env: AmbientEnv) {
        if (connectedTick != env.tickCount) {
            connectedTick = env.tickCount
            connect(env)
        }
        val r: Float = radius(env)
        val dMax: Float = connectDistance.getFloat() * size.getFloat()
        val w: Float = 0.018f * lineThickness.getFloat() * size.getFloat()
        val glowK: Float = glowK()
        RenderState.additive()
        for (layer in (if (glowK > 0.0f) 0 else 1) until 2) {
            for (k in 0 until links) {
                val i = linkA[k]
                var j: Int = linkB[k]
                if (i >= pool.count || j >= pool.count || !place(env, j, 0.1f)) continue
                val jx: Double = rx
                val jy: Double = ry
                val jz: Double = rz
                val aj: Float = fogged(fade(env, j, r)) * Easing.smoothstep(1.2f, 3.5f, dist)
                val gj: Double = pool.ground!![j]
                val wj: Double = wy
                if (!place(env, i, dMax)) continue
                val ai: Float = fogged(fade(env, i, r)) * Easing.smoothstep(1.2f, 3.5f, dist)
                val dx: Double = jx - rx
                val dy: Double = jy - ry
                val dz: Double = jz - rz
                val d: Float = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
                val strength: Float = 1.0f - Easing.clamp01(d / dMax)
                if (strength <= 0.01f || ai + aj <= 0.01f) continue
                val ci: Int = heightColor(wy, pool.ground!![i])
                val cj: Int = heightColor(wj, gj)
                if (layer == 0) {
                    Vfx.line(Textures.LINE_GLOW, rx, ry, rz, jx, jy, jz, (w * 5.0f).toDouble(), ColorUtil.mulAlpha(ci, ai * strength * 0.3f * glowK), ColorUtil.mulAlpha(cj, aj * strength * 0.3f * glowK))
                    continue
                }
                Vfx.line(Textures.LINE_CORE, rx, ry, rz, jx, jy, jz, (w).toDouble(), ColorUtil.mulAlpha(Neon.tint(ci), ai * strength), ColorUtil.mulAlpha(Neon.tint(cj), aj * strength))
            }
            Vfx.flush()
        }
        val s0: Float = 0.065f * size.getFloat()
        for (i in 0 until pool.count) {
            if (!place(env, i, s0 * 3.0f)) continue
            val a: Float = fogged(fade(env, i, r)) * Easing.smoothstep(1.2f, 3.5f, dist)
            if (a <= 0.004f) continue
            val c: Int = heightColor(wy, pool.ground!![i])
            if (glowK > 0.0f) {
                Vfx.sprite(Textures.GLOW, rx, ry, rz, (s0 * pool.size!![i] * 5.0f).toDouble(), 0.0f, ColorUtil.mulAlpha(c, a * 0.3f * glowK))
            }
            Vfx.sprite(Textures.SPARK, rx, ry, rz, (s0 * pool.size!![i] * 1.6f).toDouble(), 0.0f, ColorUtil.mulAlpha(Neon.tint(c), a))
        }
        Vfx.flush()
    }

    private companion object {

        private fun spec(): AmbientStyleBase.Spec {
            val s = AmbientStyleBase.Spec()
            s.baseDensity = 0.06f
            s.opacity = 80.0f
            s.followWind = 10.0f
            s.heightMin = 0.5f
            s.heightMax = 5.0f
            s.heightLimit = 30.0f
            s.customDistance = true
            s.distance = 12
            s.cap = 400
            s.densityHelp = "How many points there are."
            return s
        }

        private fun hashCell(x: Int, y: Int, z: Int): Int {
            return (x * 73856093) xor (y * 19349663) xor (z * 83492791)
        }
    }
}
