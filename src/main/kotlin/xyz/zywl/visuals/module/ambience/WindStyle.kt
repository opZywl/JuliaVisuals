/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.SliderSetting

internal class WindStyle(module: AmbienceModule) : AmbientStyleBase(module, AmbientStyle.WIND, spec()) {
    @JvmField val length: SliderSetting
    @JvmField val thickness: SliderSetting
    @JvmField val curlChance: SliderSetting
    @JvmField val loopSize: SliderSetting
    @JvmField val hugTerrain: BooleanSetting
    private val flow = FloatArray(3)
    private var blocked = 0
    private var cacheX = FloatArray(0)
    private var cacheY = FloatArray(0)
    private var cacheZ = FloatArray(0)
    private var cacheN = IntArray(0)
    private var cacheA = FloatArray(0)
    private var cacheFog = FloatArray(0)

    init {
        length = setting(SliderSetting("wind.length", "Length", "How long each streak's tail is.", 2.0, 6.0, 4.0, 0.25).unit(" blocks"))
        thickness = setting(SliderSetting("wind.thickness", "Thickness", "How thick the streaks are.", 0.3, 3.0, 1.0, 0.05).unit("\u00d7"))
        curlChance = setting(SliderSetting("wind.curl", "Curl Chance", "How many streaks curl into a loop on their way.", 0.0, 100.0, 30.0, 5.0).unit("%"))
        loopSize = setting(SliderSetting("wind.loop", "Loop Size", "How big the loops are.", 0.3, 2.5, 0.9, 0.05).unit(" blocks"))
        hugTerrain = setting(BooleanSetting("wind.hug", "Hug Terrain", "Streaks follow the ground's height as they travel (off: they keep their height and rise over what is in the way).", true))
    }

    protected override fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean {
        if (!randomPlace(env, i, r, 0.0f)) {
            return false
        }
        setUp(env, i)
        return true
    }

    private fun setUp(env: AmbientEnv, i: Int) {
        val p = pool
        p.a!![i] = rng.next() * 6.283f
        p.size!![i] = rng.range(5.0f, 15.0f)
        p.b!![i] = if ((rng.next() * 100.0f).toDouble() < curlChance.get()) rng.range(0.25f, 0.7f) else -1.0f
        p.c!![i] = -1.0f
        p.d!![i] = if (p.ground!![i].isNaN()) 2.0f else (p.y!![i] - p.ground!![i]).toFloat()
        p.e!![i] = 0.0f
        p.life!![i] = rng.range(0.8f, 1.25f)
        p.age!![i] = 0.0f
        var n: Int = i
        p.flags!![n] = p.flags!![n] and 1
        p.vz!![i] = 0.0f
        p.vy!![i] = 0.0f
        p.vx!![i] = 0.0f
    }

    protected override fun beforeUpdate(env: AmbientEnv, r: Float) {
        if (!env.wind.gustStarted || pool.count < 6 || presence < 0.5f) {
            return
        }
        var n: Int = Math.min(pool.count / 3, 4 + rng.nextInt(4))
        val ang: Double = rng.signed().toDouble() * 0.9
        val along = (-r * rng.range(0.15f, 0.45f)).toDouble()
        val cx: Double = env.camX + env.wind.dirX.toDouble() * along + (-env.wind.dirZ * r).toDouble() * 0.35 * Math.sin((ang).toDouble())
        val cz: Double = env.camZ + env.wind.dirZ.toDouble() * along + (env.wind.dirX * r).toDouble() * 0.35 * Math.sin((ang).toDouble())
        val spacing: Float = rng.range(0.6f, 1.1f)
        val g0: Double = if (env.outdoorsOnly) env.groundAt(cx, cz) else env.floorBelow(cx, env.camY + 2.0, cz, 16)
        if (java.lang.Double.isNaN(g0)) {
            return
        }
        val h0: Float = lowest() + (highest() - lowest()) * rng.range(0.2f, 0.7f)
        for (k in 0 until n) {
            var oldest: Int = -1
            var best: Float = -1.0f
            for (j in 0 until pool.count) {
                if ((pool.flags!![j] and 1) != 0 || (pool.flags!![j] and 2) != 0 || !(pool.age!![j] > best)) continue
                best = pool.age!![j]
                oldest = j
            }
            if (oldest < 0) break
            val side: Double = (k.toDouble() - (n - 1).toDouble() / 2.0) * spacing.toDouble()
            val x: Double = cx - env.wind.dirZ.toDouble() * side - (env.wind.dirX * k.toFloat()).toDouble() * 0.4
            var z: Double = cz + env.wind.dirX.toDouble() * side - (env.wind.dirZ * k.toFloat()).toDouble() * 0.4
            val g: Double = if (env.outdoorsOnly) env.groundAt(x, z) else g0
            if (g.isNaN()) continue
            val y = g + h0.toDouble() + k.toDouble() * 0.12
            if (env.solidAt(x, y, z)) continue
            pool.teleport(oldest, x, y, z)
            pool.ground!![oldest] = g
            pool.fadeIn!![oldest] = 0.0f
            setUp(env, oldest)
            pool.b!![oldest] = -1.0f
            pool.size!![oldest] = rng.range(10.0f, 16.0f)
            val n2: Int = oldest
            pool.flags!![n2] = pool.flags!![n2] or 2
        }
        var j: Int = 0
        while (j < pool.count) {
            val n3: Int = j++
            pool.flags!![n3] = pool.flags!![n3] and -3
        }
    }

    protected override fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean {
        val p = pool
        val sp: Float = speed.getFloat()
        if (p.e!![i] > 0.0f) {
            var n: Int = i
            p.e!![n] = p.e!![n] + dt / 0.45f
            val ex: Double = p.x!![i] + (p.vx!![i] * dt * 0.4f).toDouble()
            val ey: Double = p.y!![i] + (p.vy!![i] * dt * 0.4f).toDouble()
            val ez: Double = p.z!![i] + (p.vz!![i] * dt * 0.4f).toDouble()
            if (!env.solidAt(ex, ey, ez)) {
                p.x!![i] = ex
                p.y!![i] = ey
                p.z!![i] = ez
            }
            return p.e!![i] < 1.0f
        }
        windAt(env, i, followWind.getFloat() / 100.0f, flow)
        var vx: Float = flow[0]
        var vy: Float = flow[1] * 0.5f
        var vz: Float = flow[2]
        var hs: Float = Math.sqrt((vx * vx + vz * vz).toDouble()).toFloat()
        val min: Float = 2.2f
        if (hs < min) {
            vx += env.wind.dirX * (min - hs)
            vz += env.wind.dirZ * (min - hs)
            hs = min
        }
        val mul: Float = p.life!![i] * sp * (0.85f + 0.3f * env.wind.gustAmount())
        vx *= mul
        vy *= mul
        hs *= mul
        val sway: Float = 0.28f * Math.sin((p.age!![i] * 0.9f * sp + p.a!![i]).toDouble()).toFloat()
        val cos: Float = Math.cos((sway).toDouble()).toFloat()
        val sin: Float = Math.sin((sway).toDouble()).toFloat()
        vz *= mul
        val nvx = vx * cos - vz * sin
        val nvz: Float = vx * sin + vz * cos
        vx = nvx
        vz = nvz
        vy += 0.35f * Math.sin((p.age!![i] * 1.3f * sp + p.a!![i] * 2.1f).toDouble()).toFloat()
        val traveled: Float = p.age!![i] * hs
        if (p.b!![i] >= 0.0f && p.c!![i] < 0.0f && traveled >= p.b!![i] * p.size!![i]) {
            p.c!![i] = 0.0f
        }
        if (p.c!![i] >= 0.0f) {
            val radius: Float = loopSize.getFloat() * size.getFloat()
            val loopTime: Float = (Math.PI * 2 * radius.toDouble() / Math.max(0.5f, hs).toDouble()).toFloat()
            var n: Int = i
            p.c!![n] = p.c!![n] + dt / Math.max(0.25f, loopTime)
            if (p.c!![i] >= 1.0f) {
                p.c!![i] = -2.0f
            } else {
                val t: Float = p.c!![i]
                val turn: Float = (Math.PI * 2 * (t * t * (3.0f - 2.0f * t)).toDouble()).toFloat()
                val dirX: Float = vx / hs
                val dirZ: Float = vz / hs
                var c: Float = Math.cos((turn).toDouble()).toFloat()
                var s: Float = Math.sin((turn).toDouble()).toFloat()
                vx = dirX * hs * c
                vz = dirZ * hs * c
                vy = vy * 0.3f + hs * s
            }
        }
        val nx: Double = p.x!![i] + (vx * dt).toDouble()
        val nz: Double = p.z!![i] + (vz * dt).toDouble()
        var ny: Double = p.y!![i] + (vy * dt).toDouble()
        if (hugTerrain.get() && p.c!![i] < 0.0f) {
            val g: Double = if (env.outdoorsOnly) env.groundAt(nx, nz) else p.ground!![i]
            if (!java.lang.Double.isNaN(g)) {
                var ahead: Double = g
                if (env.outdoorsOnly && hs > 0.01f) {
                    val ux = (vx / hs).toDouble()
                    val uz = (vz / hs).toDouble()
                    for (k in 1..5) {
                        val ga: Double = env.groundAt(nx + ux * k.toDouble(), nz + uz * k.toDouble())
                        if (java.lang.Double.isNaN(ga) || !(ga > ahead) || !(ga - g <= 4.0)) continue
                        ahead = ga
                    }
                }
                val want: Double = ahead + p.d!![i].toDouble()
                var dy: Double = (want - ny) * Math.min(1.0, dt.toDouble() * (if (want > ny) 5.0 else 2.5))
                ny += Math.max((-hs * dt).toDouble() * 0.5, Math.min((hs * dt).toDouble() * 0.85, dy))
                p.ground!![i] = g
            }
        }
        if (env.solidAt(nx, ny, nz)) {
            if (!env.solidAt(nx, ny + 1.0, nz)) {
                ny = Math.floor(ny) + 1.05
                var n: Int = i
                p.d!![n] = p.d!![n] + 0.5f
            } else {
                p.e!![i] = 0.001f
                ++blocked
                return true
            }
        }
        p.vx!![i] = vx
        p.vy!![i] = ((ny - p.y!![i]) / dt.toDouble()).toFloat()
        p.vz!![i] = vz
        p.x!![i] = nx
        p.y!![i] = ny
        p.z!![i] = nz
        if (traveled >= p.size!![i]) {
            p.e!![i] = 0.001f
        }
        return true
    }

    override fun draw(env: AmbientEnv) {
        val glowK: Float = glowK()
        val r: Float = radius(env)
        var n: Int = pool.count
        if (cacheN.size < pool.capacity) {
            val cap: Int = pool.capacity
            cacheX = FloatArray(cap * 72)
            cacheY = FloatArray(cap * 72)
            cacheZ = FloatArray(cap * 72)
            cacheN = IntArray(cap)
            cacheA = FloatArray(cap)
            cacheFog = FloatArray(cap)
        }
        val len: Float = length.getFloat() * size.getFloat()
        for (i in 0 until n) {
            cacheN[i] = 0
            if (!place(env, i, len)) continue
            val a = fade(env, i, r) * (1.0f - Easing.smoothstep(0.0f, 1.0f, pool.e!![i]))
            if (a <= 0.003f || fogK >= 1.0f) continue
            val detail = if (dist < 12.0f) 0 else if (dist < 22.0f) 1 else 2
            val pts = points(env, i, len, detail)
            if (pts < 2) continue
            val o: Int = i * 72
            for (k in 0 until pts) {
                cacheX[o + k] = Vfx.X[k].toFloat()
                cacheY[o + k] = Vfx.Y[k].toFloat()
                cacheZ[o + k] = Vfx.Z[k].toFloat()
            }
            cacheN[i] = pts
            cacheA[i] = a
            cacheFog[i] = fogK
        }
        if (glowK > 0.0f) {
            RenderState.additive()
            for (i in 0 until n) {
                streak(env, i, 0, glowK)
            }
            Vfx.flush()
        }
        RenderState.translucent(false)
        for (i in 0 until n) {
            streak(env, i, 1, glowK)
        }
        Vfx.flush()
        RenderState.additive()
        for (i in 0 until n) {
            streak(env, i, 2, glowK)
        }
        Vfx.flush()
    }

    private fun streak(env: AmbientEnv, i: Int, layer: Int, glowK: Float) {
        var tex: Int
        var alphaK: Float
        var widthK: Float
        var n: Int = cacheN[i]
        if (n < 2) {
            return
        }
        var a: Float = cacheA[i]
        fogK = cacheFog[i]
        val o: Int = i * 72
        for (k in 0 until n) {
            Vfx.X[k] = cacheX[o + k].toDouble()
            Vfx.Y[k] = cacheY[o + k].toDouble()
            Vfx.Z[k] = cacheZ[o + k].toDouble()
        }
        val w0: Float = 0.1f * thickness.getFloat() * size.getFloat()
        when (layer) {
            0 -> {
                widthK = 4.0f
                alphaK = 0.3f * glowK
                tex = Textures.LINE_GLOW
            }
            1 -> {
                widthK = 1.0f
                alphaK = 0.75f
                tex = Textures.LINE_GLOW
            }
            else -> {
                widthK = 0.34f
                alphaK = 1.0f
                tex = Textures.LINE_CORE
            }
        }
        for (k in 0 until n) {
            val t: Float = k.toFloat() / (n - 1).toFloat()
            val taper: Float = Math.pow((1.0f - t).toDouble(), 0.75).toFloat() * Easing.smoothstep(0.0f, 0.06f, t + 0.02f)
            Vfx.W[k] = w0 * widthK * Math.max(0.05f, taper)
            var c: Int = color.getColor(t)
            if (layer == 2) {
                c = Neon.tint(c)
            }
            var fa: Float = a * alphaK * Math.pow((1.0f - t).toDouble(), 1.4).toFloat()
            if (layer == 1) {
                c = fogColor(env, lit(env, c))
            } else {
                fa = fogged(fa)
            }
            Vfx.C[k] = ColorUtil.mulAlpha(c, Math.min(1.0f, fa))
        }
        Vfx.ribbon(tex, 0, n, false)
    }

    private fun points(env: AmbientEnv, i: Int, maxLen: Float, detail: Int): Int {
        val p = pool
        val filled: Int = p.filled!![i]
        if (filled < 1) {
            return 0
        }
        var samples: Int = 0
        SX[samples] = rx
        SY[samples] = ry
        SZ[samples] = rz
        ++samples
        val stride: Int = if (detail >= 2) 2 else 1
        var k = 1
        while (k < filled && samples < SX.size) {
            val h: Int = p.historyIndex(i, k)
            SX[samples] = p.hx!![h] - env.viewX
            SY[samples] = p.hy!![h] - env.viewY
            SZ[samples] = p.hz!![h] - env.viewZ
            ++samples
            k += stride
        }
        var n: Int = 0
        var used: Double = 0.0
        var lx: Double = SX[0]
        var ly: Double = SY[0]
        var lz: Double = SZ[0]
        Vfx.X[n] = lx
        Vfx.Y[n] = ly
        Vfx.Z[n] = lz
        ++n
        var s: Int = 0
        while (s + 1 < samples && n < 69) {
            val s0: Int = Math.max(0, s - 1)
            val s2: Int = s + 1
            val s3: Int = Math.min(samples - 1, s + 2)
            val gx: Double = SX[s2] - SX[s]
            val gy: Double = SY[s2] - SY[s]
            val gz: Double = SZ[s2] - SZ[s]
            val gap: Double = gx * gx + gy * gy + gz * gz
            val subs: Int = when {
                detail > 0 -> 1
                gap > 0.12249999999999998 -> 3
                gap > 0.0225 -> 2
                else -> 1
            }
            for (sub in 1..subs) {

                val t: Float = sub.toFloat() / subs.toFloat()
                val x: Double = cr(SX[s0], SX[s], SX[s2], SX[s3], t)
                val dx: Double = x - lx
                val y = cr(SY[s0], SY[s], SY[s2], SY[s3], t)
                val dy = y - ly
                val z = cr(SZ[s0], SZ[s], SZ[s2], SZ[s3], t)
                val dz = z - lz
                val seg = Math.sqrt(dx * dx + dy * dy + dz * dz)
                if (used + seg >= maxLen.toDouble()) {
                    var k: Double = if (seg < 1.0E-9) 0.0 else (maxLen.toDouble() - used) / seg
                    Vfx.X[n] = lx + dx * k
                    Vfx.Y[n] = ly + dy * k
                    Vfx.Z[n] = lz + dz * k
                    return n + 1
                }
                used += seg
                Vfx.X[n] = x
                Vfx.Y[n] = y
                Vfx.Z[n] = z
                ++n
                lx = x
                ly = y
                lz = z
            }
            ++s
        }
        return n
    }

    fun blockedForTest(): Int {
        return blocked
    }

    private companion object {
        private const val TAIL = 34
        private const val MAX_POINTS = 72
        private val SX = DoubleArray(36)
        private val SY = DoubleArray(36)
        private val SZ = DoubleArray(36)

        private fun spec(): AmbientStyleBase.Spec {
            var s = AmbientStyleBase.Spec()
            s.baseDensity = 0.005f
            s.nearBias = 1.3f
            s.opacity = 75.0f
            s.followWind = 100.0f
            s.heightMin = 0.5f
            s.heightMax = 6.0f
            s.heightLimit = 30.0f
            s.cap = 400
            s.tail = 34
            s.onByDefault = true
            s.collides = null
            s.densityHelp = "How many streaks there are."
            return s
        }

        private fun cr(p0: Double, p1: Double, p2: Double, p3: Double, t: Float): Double {
            val t2: Float = t * t
            val t3: Float = t2 * t
            return 0.5 * (2.0 * p1 + (-p0 + p2) * t.toDouble() + (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * t2.toDouble() + (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * t3.toDouble())
        }
    }
}
