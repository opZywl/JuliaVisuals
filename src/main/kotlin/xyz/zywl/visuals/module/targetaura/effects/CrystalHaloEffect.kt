/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.targetaura.effects

import xyz.zywl.visuals.module.targetaura.AuraEffect
import xyz.zywl.visuals.module.targetaura.EffectContext
import xyz.zywl.visuals.module.targetaura.EffectType
import xyz.zywl.visuals.module.targetaura.TargetAuraModule
import xyz.zywl.visuals.render.Camera
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class CrystalHaloEffect(module: TargetAuraModule) : AuraEffect(
    module, EffectType.CRYSTAL_HALO, "crystal", ColorSetting("crystal.color", "Color", "Crystal color.", -12590849),
) {
    private val gx = DoubleArray(MAX_GEMS * 6)
    private val gy = DoubleArray(MAX_GEMS * 6)
    private val gz = DoubleArray(MAX_GEMS * 6)
    private val centerX = DoubleArray(MAX_GEMS)
    private val centerY = DoubleArray(MAX_GEMS)
    private val centerZ = DoubleArray(MAX_GEMS)
    private val gemAlpha = FloatArray(MAX_GEMS)
    private val gemColor = IntArray(MAX_GEMS)
    private val gemEdge = FloatArray(MAX_GEMS)
    private var gemCount = 0

    @JvmField val shards: SliderSetting = setting(
        SliderSetting("crystal.shards", "Shards", "Diamond shards orbiting the body.", 0.0, 12.0, 8.0, 1.0),
    )
    @JvmField val motes: SliderSetting = setting(
        SliderSetting("crystal.motes", "Motes", "Small glowing specks drifting around.", 0.0, 30.0, 14.0, 1.0),
    )
    @JvmField val height: SliderSetting = setting(
        SliderSetting("crystal.height", "Height", "Crystal height above the head (clear of nametags).", 0.3, 1.5, 0.85, 0.05).unit(" blocks"),
    )

    override fun render(c: EffectContext) {
        val sz = size(c)
        val inten = intensity(c)
        val spd = speed()
        gemCount = 0
        val pop = Easing.outBack(Easing.clamp01(c.intro / 0.8f), 1.6f)
        val cx = c.x
        val cz = c.z
        val cy = c.y + c.height.toDouble() + height.get() * sz.toDouble() + 0.07 * sz.toDouble() * Math.sin(c.time * 1.9 * spd.toDouble())
        val mainColor = color(c, 0.2f)
        if (pop > 0.001f) {
            val yaw = c.time * 0.9 * spd.toDouble()
            val wobble = 0.12 * Math.sin(c.time * 0.7)
            val cp = Math.cos(yaw)
            val sp = Math.sin(yaw)
            val cw = Math.cos(wobble)
            val sw = Math.sin(wobble)
            addGem(
                cx, cy, cz, cp, 0.0, -sp, sw * sp, cw, sw * cp, cw * sp, -sw, cw * cp,
                0.24 * sz.toDouble() * pop.toDouble(), 0.3 * sz.toDouble() * pop.toDouble(),
                0.13 * sz.toDouble() * pop.toDouble(), mainColor, inten, 0.014f * sz,
            )
            Vfx.sprite(
                Textures.GLOW, cx, cy, cz, (1.7f * sz * pop).toDouble(), 0.0f,
                alpha(mainColor, 0.55f * inten * (0.85f + 0.15f * Math.sin(c.time * 3.0).toFloat())),
            )
        }
        val n = shards.getInt()
        val arrive = Easing.outCubic(Easing.clamp01(c.intro / 0.9f))
        val shardAlpha = inten * Easing.smoothstep(0.0f, 0.6f, c.intro) * 0.85f
        for (i in 0 until n) {
            if (gemCount >= MAX_GEMS) break
            val dir = if (i % 2 == 0) 1.0 else -1.0
            val orbit = (c.width.toDouble() * 0.5 + 0.38 + 0.12 * hash(i, 1).toDouble()) * sz.toDouble() * (1.0 + 1.3 * (1.0 - arrive.toDouble()))
            val baseY = c.y + c.height.toDouble() * (0.15 + 0.7 * (i.toDouble() * 0.618034 % 1.0))
            val w = (0.45 + 0.3 * hash(i, 2).toDouble()) * spd.toDouble() * dir
            val phi = w * c.time + i.toDouble() * (Math.PI * 2) / n.toDouble()
            val tilt = 0.12 + 0.18 * hash(i, 3).toDouble()
            val px = cx + orbit * Math.cos(phi)
            val py = baseY + tilt * Math.sin(phi + i.toDouble())
            val pz = cz + orbit * Math.sin(phi)
            val tx = -Math.sin(phi) * dir
            val tz = Math.cos(phi) * dir
            var ax = tx * 0.6
            var ay = 1.0
            var az = tz * 0.6
            var len = Math.sqrt(ax * ax + ay * ay + az * az)
            val rx = Math.cos(phi)
            val rz = Math.sin(phi)
            ay /= len
            az /= len
            ax /= len
            var xx = ay * rz
            var xy = az * rx - ax * rz
            var xz = -ay * rx
            len = Math.sqrt(xx * xx + xy * xy + xz * xz)
            xy /= len
            xz /= len
            xx /= len
            val zx = xy * az - xz * ay
            val zy = xz * ax - xx * az
            val zz = xx * ay - xy * ax
            val spin = c.time * 2.2 * spd.toDouble() + i.toDouble()
            val cs = Math.cos(spin)
            val ss = Math.sin(spin)
            val sxx = xx * cs + zx * ss
            val sxy = xy * cs + zy * ss
            val sxz = xz * cs + zz * ss
            val szx = zx * cs - xx * ss
            val szy = zy * cs - xy * ss
            val szz = zz * cs - xz * ss
            val scale = (0.8 + 0.4 * hash(i, 4).toDouble()) * sz.toDouble()
            addGem(
                px, py, pz, sxx, sxy, sxz, ax, ay, az, szx, szy, szz, 0.11 * scale, 0.11 * scale, 0.032 * scale,
                color(c, i.toFloat() / Math.max(1, n - 1).toFloat()), shardAlpha, 0.008f * sz,
            )
        }
        drawGems(c.cam)
        if (pop > 0.001f) {
            Vfx.sprite(
                Textures.FLARE, gx[0], gy[0], gz[0], (0.42f * sz * pop).toDouble(), (c.time * 0.8).toFloat(),
                core(mainColor, 0.55f * inten * (0.5f + 0.5f * Math.sin(c.time * 2.3).toFloat())),
            )
        }
        val m = motes.getInt()
        val appear = Easing.smoothstep(0.2f, 1.0f, c.intro) * inten
        if (m > 0 && appear > 0.003f) {
            for (pass in 0 until 2) {
                for (i in 0 until m) {
                    val r = (0.35 + 0.55 * hash(i, 11).toDouble()) * sz.toDouble()
                    val w = (0.25 + 0.5 * hash(i, 12).toDouble()) * (if (hash(i, 13) > 0.5f) 1.0 else -1.0) * spd.toDouble()
                    val ang = hash(i, 14).toDouble() * (Math.PI * 2) + c.time * w
                    val y = c.y + 0.1 + hash(i, 15).toDouble() * (c.height.toDouble() + 0.5) +
                        0.12 * Math.sin(c.time * (0.8 + hash(i, 16).toDouble()) + hash(i, 17).toDouble() * 6.28)
                    val flick = 0.55f + 0.45f * Math.sin(c.time * (2.0 + 3.0 * hash(i, 18).toDouble()) + hash(i, 19).toDouble() * 6.28).toFloat()
                    val x = cx + Math.cos(ang) * r
                    val z = cz + Math.sin(ang) * r
                    val col = color(c, hash(i, 20))
                    if (pass == 0) {
                        Vfx.sprite(Textures.GLOW, x, y, z, (0.24f * sz).toDouble(), 0.0f, alpha(col, 0.32f * appear * flick))
                    } else {
                        Vfx.sprite(Textures.SPARK, x, y, z, ((0.06f + 0.035f * hash(i, 21)) * sz).toDouble(), 0.0f, core(col, appear * flick))
                    }
                }
            }
        }
    }

    private fun addGem(
        cx: Double, cy: Double, cz: Double,
        xx: Double, xy: Double, xz: Double,
        yx: Double, yy: Double, yz: Double,
        zx: Double, zy: Double, zz: Double,
        top: Double, bottom: Double, radius: Double, color: Int, alpha: Float, edge: Float,
    ) {
        val g = gemCount++
        val o = g * 6
        gx[o] = cx + yx * top
        gy[o] = cy + yy * top
        gz[o] = cz + yz * top
        gx[o + 1] = cx - yx * bottom
        gy[o + 1] = cy - yy * bottom
        gz[o + 1] = cz - yz * bottom
        for (k in 0 until 4) {
            val a = k.toDouble() * Math.PI / 2.0
            val cos = Math.cos(a) * radius
            val sin = Math.sin(a) * radius
            gx[o + 2 + k] = cx + xx * cos + zx * sin
            gy[o + 2 + k] = cy + xy * cos + zy * sin
            gz[o + 2 + k] = cz + xz * cos + zz * sin
        }
        centerX[g] = cx
        centerY[g] = cy
        centerZ[g] = cz
        gemAlpha[g] = alpha
        gemColor[g] = color
        gemEdge[g] = edge
    }

    private fun drawGems(cam: Camera?) {
        for (g in 0 until gemCount) {
            val o = g * 6
            for (k in 0 until 4) {
                val e1 = o + 2 + k
                val e2 = o + 2 + (k + 1) % 4
                face(cam, g, o, e1, e2)
                face(cam, g, o + 1, e2, e1)
            }
        }
        for (pass in 0 until 2) {
            for (g in 0 until gemCount) {
                val o = g * 6
                val a = gemAlpha[g]
                val col = if (pass == 0) alpha(gemColor[g], 0.28f * a) else core(gemColor[g], 0.9f * a)
                val width = if (pass == 0) gemEdge[g].toDouble() * 4.0 else gemEdge[g].toDouble()
                val tex = if (pass == 0) Textures.LINE_GLOW else Textures.LINE_CORE
                for (k in 0 until 4) {
                    val e1 = o + 2 + k
                    val e2 = o + 2 + (k + 1) % 4
                    Vfx.line(tex, gx[o], gy[o], gz[o], gx[e1], gy[e1], gz[e1], width, col, col)
                    Vfx.line(tex, gx[o + 1], gy[o + 1], gz[o + 1], gx[e1], gy[e1], gz[e1], width, col, col)
                    Vfx.line(tex, gx[e1], gy[e1], gz[e1], gx[e2], gy[e2], gz[e2], width, col, col)
                }
            }
        }
    }

    private fun face(cam: Camera?, g: Int, a: Int, b: Int, c: Int) {
        val uy = gy[b] - gy[a]
        val vz = gz[c] - gz[a]
        val uz = gz[b] - gz[a]
        val vy = gy[c] - gy[a]
        var nx = uy * vz - uz * vy
        val vx = gx[c] - gx[a]
        val ux = gx[b] - gx[a]
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = Math.sqrt(nx * nx + ny * ny + nz * nz)
        if (len < 1.0E-12) return
        val fx = (gx[a] + gx[b] + gx[c]) / 3.0
        val fy = (gy[a] + gy[b] + gy[c]) / 3.0
        val fz = (gz[a] + gz[b] + gz[c]) / 3.0
        nx /= len
        ny /= len
        nz /= len
        if (nx * (fx - centerX[g]) + ny * (fy - centerY[g]) + nz * (fz - centerZ[g]) < 0.0) {
            nx = -nx
            ny = -ny
            nz = -nz
        }
        val wx = cam!!.posX - fx
        val wy = cam.posY - fy
        val wz = cam.posZ - fz
        val wl = Math.sqrt(wx * wx + wy * wy + wz * wz)
        val facing = if (wl < 1.0E-9) 1.0 else Math.abs((nx * wx + ny * wy + nz * wz) / wl)
        val diffuse = Math.max(0.0, nx * LX + ny * LY + nz * LZ)
        val rim = (1.0 - facing) * (1.0 - facing)
        val light = (0.3 + 0.45 * diffuse + 0.55 * rim).toFloat()
        val alpha = gemAlpha[g]
        val base = gemColor[g]
        val apex = ColorUtil.mulAlpha(ColorUtil.lerp(base, ColorUtil.core(base), Math.min(1.0f, 0.55f + 0.35f * light)), alpha * (0.4f + 0.35f * light))
        val rimColor = ColorUtil.mulAlpha(base, alpha * (0.22f + 0.33f * light))
        Vfx.triangle(gx[a], gy[a], gz[a], gx[b], gy[b], gz[b], gx[c], gy[c], gz[c], apex, rimColor, rimColor)
    }

    private companion object {
        const val MAX_GEMS = 13
        const val LX = 0.3578
        const val LY = 0.8944
        const val LZ = 0.2683
    }
}
