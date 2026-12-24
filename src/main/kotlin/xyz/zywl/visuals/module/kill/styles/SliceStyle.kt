/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.kill.styles

import java.util.Locale
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.FxFrame
import xyz.zywl.visuals.fx.Neon
import xyz.zywl.visuals.fx.physics.PhysicsClock
import xyz.zywl.visuals.fx.physics.RigidBox
import xyz.zywl.visuals.module.kill.KillEffectsModule
import xyz.zywl.visuals.module.kill.KillFx
import xyz.zywl.visuals.module.kill.KillStyle
import xyz.zywl.visuals.module.kill.KillStyleBase
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.render.PlayerModel
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.SliderSetting

class SliceStyle(module: KillEffectsModule) : KillStyleBase(
    module, KillStyle.SLICE, ColorSetting("slice.color", "Color", "Color of the blade and the cut faces.", -9706497)
) {
    private val cx = DoubleArray(8)
    private val cy = DoubleArray(8)
    private val cz = DoubleArray(8)
    private val c = DoubleArray(3)
    private val r = DoubleArray(9)
    private val now = DoubleArray(9)
    private val slashes = setting(SliderSetting("slice.slashes", "Slash Count", "How many blade arcs sweep across.", 1.0, 3.0, 1.0, 1.0))
    private val slide = setting(SliderSetting("slice.slide", "Slide Speed", "How fast the upper part slides off.", 0.3, 2.0, 1.0, 0.05).unit("x"))
    private val glow = setting(SliderSetting("slice.glow", "Cut Glow", "How bright the cut faces glow.", 0.0, 2.0, 1.0, 0.05).unit("x"))

    override fun seconds(fx: KillFx): Float {
        return 2.6f
    }

    override fun leavesBody(): Boolean {
        return true
    }

    override fun start(fx: KillFx) {
        val s = State()
        fx.data = s
        var dx = fx.ctx.dirX
        var dy = fx.ctx.dirY
        var dz = fx.ctx.dirZ
        val dl = Math.sqrt(dx * dx + dy * dy + dz * dz)
        var sx = fx.ctx.swipeX
        var sy = fx.ctx.swipeY
        var sz = fx.ctx.swipeZ
        dx /= dl
        dy /= dl
        dz /= dl
        val along = sx * dx + sy * dy + sz * dz
        sx -= dx * along
        sy -= dy * along
        sz -= dz * along
        var sl = Math.sqrt(sx * sx + sy * sy + sz * sz)
        if (sl < 1.0E-4) {
            sx = -dz
            sy = 0.0
            sz = dx
            sl = Math.sqrt(sx * sx + sz * sz)
        }
        s.swx = sx / sl
        s.swy = sy / sl
        s.swz = sz / sl
        var nx = s.swy * dz - s.swz * dy
        var ny = s.swz * dx - s.swx * dz
        var nz = s.swx * dy - s.swy * dx
        val nl = Math.sqrt(nx * nx + ny * ny + nz * nz)
        nx /= nl
        ny /= nl
        nz /= nl
        if (ny < 0.0) {
            nx = -nx
            ny = -ny
            nz = -nz
        }
        s.n1x = nx
        s.n1y = ny
        s.n1z = nz
        s.px = fx.ctx.impactX
        s.py = Math.max(fx.ctx.feetY + 0.75, Math.min(fx.ctx.feetY + 1.45, fx.ctx.impactY))
        s.pz = fx.ctx.impactZ
        val qx = fx.ctx.feetX
        val qz = fx.ctx.feetZ
        val d1 = nx * qx + ny * s.py + nz * qz
        val cap = ColorUtil.mulAlpha(color.getColor(0.5f), Math.min(1.0f, 0.55f * glow.getFloat() + 0.1f))
        if (fx.crit) {
            val c = Math.cos(1.22)
            val sn = Math.sin(1.22)
            val cx = dy * nz - dz * ny
            val cy = dz * nx - dx * nz
            val cz = dx * ny - dy * nx
            s.n2x = nx * c + cx * sn
            s.n2y = ny * c + cy * sn
            s.n2z = nz * c + cz * sn
            val d2 = s.n2x * qx + s.n2y * s.py + s.n2z * qz
            piece(fx, s, nx, ny, nz, d1, true, s.n2x, s.n2y, s.n2z, d2, cap, 0.1f)
            piece(fx, s, nx, ny, nz, d1, true, -s.n2x, -s.n2y, -s.n2z, -d2, cap, 0.1f)
        } else {
            piece(fx, s, nx, ny, nz, d1, false, 0.0, 0.0, 0.0, 0.0, cap, 0.1f)
        }
        piece(fx, s, -nx, -ny, -nz, -d1, false, 0.0, 0.0, 0.0, 0.0, cap, 0.35f)
        val k = slide.getFloat().toDouble() * (if (fx.crit) 1.2 else 1.0) * (if (fx.preview) 0.5 else 1.0)
        for (i in 0 until s.count) {
            val mx: Double
            val my: Double
            val mz: Double
            val p = s.getPiece(i)
            val lower = i == s.count - 1
            if (lower) {
                var tx = p.r0[2]
                var tz = p.r0[8]
                if (dx * tx + dz * tz < 0.0) {
                    tx = -tx
                    tz = -tz
                }
                p.vx = dx * 1.2
                p.vy = 0.4
                p.vz = dz * 1.2
                p.wx = tz * 5.0
                p.wy = fx.rng.signed().toDouble() * 0.8
                p.wz = -tx * 5.0
                continue
            }
            val gx = -nx * -ny
            val gy = -1.0 + ny * ny
            val gz = -nz * -ny
            val gl = Math.sqrt(gx * gx + gy * gy + gz * gz)
            if (gl < 0.25) {
                mx = s.swx
                my = 0.15
                mz = s.swz
            } else {
                mx = gx / gl
                my = gy / gl
                mz = gz / gl
            }
            val side = if (fx.crit) if (i == 0) 1.0 else -1.0 else 0.0
            p.vx = (mx + s.n2x * side * 0.8) * 2.3 * k + dx * 0.8
            p.vy = Math.max(my * 2.3 * k, 0.4) + 0.6
            val ax = (mz + s.n2z * side * 0.8) * 2.3 * k + dz * 0.8
            p.vz = ax
            val az = -p.vx
            val al = Math.sqrt(ax * ax + az * az)
            p.wx = if (al < 1.0E-4) 0.0 else ax / al * 3.2
            p.wy = fx.rng.signed().toDouble() * 1.5
            p.wz = if (al < 1.0E-4) 0.0 else az / al * 3.2
        }
    }

    override fun focus(fx: KillFx, out: DoubleArray): Boolean {
        val s = fx.data as? State ?: return false
        var x = 0.0
        var z = 0.0
        var n = 0
        for (i in 0 until s.count) {
            if (s.getPiece(i).empty) continue
            x += s.getPiece(i).box.cx
            z += s.getPiece(i).box.cz
            ++n
        }
        if (n == 0) {
            return false
        }
        out[0] = x / n.toDouble()
        out[1] = z / n.toDouble()
        return true
    }

    private fun piece(fx: KillFx, s: State, n1x: Double, n1y: Double, n1z: Double, d1: Double, clip2: Boolean, n2x: Double, n2y: Double, n2z: Double, d2: Double, cap: Int, delay: Float) {
        val p = Piece()
        val yaw = Math.toRadians(fx.ctx.body.pose.bodyYaw.toDouble())
        val sideX = Math.cos(yaw)
        val sideZ = Math.sin(yaw)
        val frontX = -Math.sin(yaw)
        val frontZ = Math.cos(yaw)
        val r0 = p.r0
        r0[0] = sideX
        r0[2] = frontX
        r0[4] = 1.0
        r0[6] = sideZ
        r0[8] = frontZ
        var minX = 1.0E9
        var minY = 1.0E9
        var minZ = 1.0E9
        var maxX = -1.0E9
        var maxY = -1.0E9
        var maxZ = -1.0E9
        var any = false
        for (i in 0 until 6) {
            val src = fx.parts[i]
            p.start[i].copy(src)
            p.start[i].clip = true
            p.start[i].cnx = n1x
            p.start[i].cny = n1y
            p.start[i].cnz = n1z
            p.start[i].cd = d1
            p.start[i].clip2 = clip2
            p.start[i].c2x = n2x
            p.start[i].c2y = n2y
            p.start[i].c2z = n2z
            p.start[i].c2d = d2
            p.start[i].capColor = cap
            val b = PlayerModel.base(i, fx.ctx.body.slim)
            corners(src, b)
            for (c in 0 until 8) {
                if (!kept(cx[c], cy[c], cz[c], n1x, n1y, n1z, d1, clip2, n2x, n2y, n2z, d2)) continue
                any = true
                val u = cx[c] * sideX + cz[c] * sideZ
                val w = cx[c] * frontX + cz[c] * frontZ
                minX = Math.min(minX, u)
                minY = Math.min(minY, cy[c])
                minZ = Math.min(minZ, w)
                maxX = Math.max(maxX, u)
                maxY = Math.max(maxY, cy[c])
                maxZ = Math.max(maxZ, w)
            }
            for (e in EDGES) {
                for (pl in 0 until (if (clip2) 2 else 1)) {
                    val ax = if (pl == 0) n1x else n2x
                    val ay = if (pl == 0) n1y else n2y
                    val az = if (pl == 0) n1z else n2z
                    val ad = if (pl == 0) d1 else d2
                    val da = cx[e[0]] * ax + cy[e[0]] * ay + cz[e[0]] * az - ad
                    val db = cx[e[1]] * ax + cy[e[1]] * ay + cz[e[1]] * az - ad
                    if ((da >= 0.0) == (db >= 0.0)) continue
                    val t = da / (da - db)
                    val x = cx[e[0]] + (cx[e[1]] - cx[e[0]]) * t
                    val y = cy[e[0]] + (cy[e[1]] - cy[e[0]]) * t
                    val z = cz[e[0]] + (cz[e[1]] - cz[e[0]]) * t
                    if (!kept(x, y, z, n1x, n1y, n1z, d1 - 1.0E-6, clip2, n2x, n2y, n2z, d2 - 1.0E-6)) continue
                    any = true
                    val u = x * sideX + z * sideZ
                    val w = x * frontX + z * frontZ
                    minX = Math.min(minX, u)
                    minY = Math.min(minY, y)
                    minZ = Math.min(minZ, w)
                    maxX = Math.max(maxX, u)
                    maxY = Math.max(maxY, y)
                    maxZ = Math.max(maxZ, w)
                }
            }
        }
        p.empty = !any
        val cu = (minX + maxX) * 0.5
        val cw = (minZ + maxZ) * 0.5
        p.c0x = cu * sideX + cw * frontX
        p.c0y = (minY + maxY) * 0.5
        p.c0z = cu * sideZ + cw * frontZ
        p.n1x = n1x
        p.n1y = n1y
        p.n1z = n1z
        p.d1 = d1
        p.clip2 = clip2
        p.n2x = n2x
        p.n2y = n2y
        p.n2z = n2z
        p.d2 = d2
        p.delay = delay
        if (any) {
            p.box.place(p.c0x, p.c0y, p.c0z, r0, Math.max(0.05, (maxX - minX) * 0.5), Math.max(0.05, (maxY - minY) * 0.5), Math.max(0.05, (maxZ - minZ) * 0.5))
            p.box.restitution = 0.2f
            p.box.friction = 0.6f
        }
        s.pieces[s.count++] = p
    }

    private fun corners(p: BodyProxy.Part, b: PlayerModel.Box) {
        val k = 0.05859375 * p.scale.toDouble()
        for (c in 0 until 8) {
            val lx = (((if ((c and 1) != 0) b.w else 0.0f) + b.x - b.cx()).toDouble()) * k
            val ly = (((if ((c and 2) != 0) b.h else 0.0f) + b.y - b.cy()).toDouble()) * k
            val lz = (((if ((c and 4) != 0) b.d else 0.0f) + b.z - b.cz()).toDouble()) * k
            cx[c] = p.x + p.r[0] * lx + p.r[1] * ly + p.r[2] * lz
            cy[c] = p.y + p.r[3] * lx + p.r[4] * ly + p.r[5] * lz
            cz[c] = p.z + p.r[6] * lx + p.r[7] * ly + p.r[8] * lz
        }
    }

    private fun kept(x: Double, y: Double, z: Double, n1x: Double, n1y: Double, n1z: Double, d1: Double, clip2: Boolean, n2x: Double, n2y: Double, n2z: Double, d2: Double): Boolean {
        return x * n1x + y * n1y + z * n1z >= d1 && (!clip2 || x * n2x + y * n2y + z * n2z >= d2)
    }

    override fun update(fx: KillFx, dt: Float) {
        val s = fx.data as State
        if (!s.sparked && fx.t >= 0.08f) {
            s.sparked = true
            if (!fx.lod) {
                for (i in 0 until fx.count(18.0f, true)) {
                    val o = fx.rng.signed().toDouble() * 0.45
                    fx.particles.spawn(2, s.px + s.swx * o, s.py + s.swy * o, s.pz + s.swz * o, (s.swx * 4.0 + fx.ctx.dirX * 1.5 + fx.rng.signed().toDouble()).toFloat(), (s.swy * 4.0 + 1.0 + fx.rng.signed().toDouble()).toFloat(), (s.swz * 4.0 + fx.ctx.dirZ * 1.5 + fx.rng.signed().toDouble()).toFloat(), 0.35f + fx.rng.next() * 0.25f, 0.02f * fx.size).gravity(8.0f).drag(2.0f).color(color, fx.rng.next()).hot(0.7f).alpha(fx.opacity)
                }
            }
        }
        val steps = s.clock.advance(dt.toDouble())
        for (i in 0 until s.count) {
            val p = s.getPiece(i)
            if (p.empty) continue
            if (!p.moving && fx.t >= p.delay) {
                p.moving = true
                p.box.setVelocity(p.vx, p.vy, p.vz, p.wx, p.wy, p.wz, 0.008333333333333333)
            }
            if (!p.moving) continue
            for (k in 0 until steps) {
                p.box.step(fx.collider(), 26.0, 0.004)
            }
        }
        if (fx.trace && (fx.t * 4.0f).toInt() != ((fx.t - dt) * 4.0f).toInt()) {
            val sb = StringBuilder(String.format(Locale.ROOT, "[slice] t=%.2f", fx.t))
            for (i in 0 until s.count) {
                val p = s.getPiece(i)
                sb.append(String.format(Locale.ROOT, " | piece %d%s c=(%.2f %.2f %.2f) half=(%.2f %.2f %.2f) axisY=(%.2f %.2f %.2f) %s", i, if (p.empty) " empty" else "", p.box.cx - fx.ctx.feetX, p.box.cy - fx.ctx.feetY, p.box.cz - fx.ctx.feetZ, p.box.hx, p.box.hy, p.box.hz, p.box.rot[1], p.box.rot[4], p.box.rot[7], if (p.box.sleeping) "asleep" else if (p.moving) "moving" else "held"))
            }
            Core.LOG.info(sb.toString())
        }
    }

    override fun render(fx: KillFx, f: FxFrame) {
        val s = fx.data as State
        val alpha = s.clock.alpha()
        for (i in 0 until s.count) {
            val p = s.getPiece(i)
            if (p.empty) continue
            if (p.moving) {
                p.box.interpolate(alpha, c, now)
                for (row in 0 until 3) {
                    for (col in 0 until 3) {
                        r[row * 3 + col] = now[row * 3] * p.r0[col * 3] + now[row * 3 + 1] * p.r0[col * 3 + 1] + now[row * 3 + 2] * p.r0[col * 3 + 2]
                    }
                }
            } else {
                c[0] = p.c0x
                c[1] = p.c0y
                c[2] = p.c0z
                System.arraycopy(IDENTITY, 0, r, 0, 9)
            }
            place(p, c, r)
            fx.look.glowAmount = 0.0f
            fx.drawParts(f, p.parts)
        }
        drawSlashes(fx, f, s)
    }

    private fun place(p: Piece, c: DoubleArray, r: DoubleArray) {
        for (i in 0 until 6) {
            val src = p.start[i]
            val dst = p.parts[i]
            dst.copy(src)
            val lx = src.x - p.c0x
            val ly = src.y - p.c0y
            val lz = src.z - p.c0z
            dst.x = c[0] + r[0] * lx + r[1] * ly + r[2] * lz
            dst.y = c[1] + r[3] * lx + r[4] * ly + r[5] * lz
            dst.z = c[2] + r[6] * lx + r[7] * ly + r[8] * lz
            for (row in 0 until 3) {
                for (col in 0 until 3) {
                    dst.r[row * 3 + col] = r[row * 3] * src.r[col] + r[row * 3 + 1] * src.r[3 + col] + r[row * 3 + 2] * src.r[6 + col]
                }
            }
            turnPlane(p.n1x, p.n1y, p.n1z, p.d1, p, c, r, dst, false)
            if (!p.clip2) continue
            turnPlane(p.n2x, p.n2y, p.n2z, p.d2, p, c, r, dst, true)
        }
    }

    private fun turnPlane(nx: Double, ny: Double, nz: Double, d: Double, p: Piece, c: DoubleArray, r: DoubleArray, dst: BodyProxy.Part, second: Boolean) {
        val px = nx * d - p.c0x
        val py = ny * d - p.c0y
        val pz = nz * d - p.c0z
        val qx = c[0] + r[0] * px + r[1] * py + r[2] * pz
        val qy = c[1] + r[3] * px + r[4] * py + r[5] * pz
        val qz = c[2] + r[6] * px + r[7] * py + r[8] * pz
        val mx = r[0] * nx + r[1] * ny + r[2] * nz
        val my = r[3] * nx + r[4] * ny + r[5] * nz
        val mz = r[6] * nx + r[7] * ny + r[8] * nz
        if (second) {
            dst.c2x = mx
            dst.c2y = my
            dst.c2z = mz
            dst.c2d = mx * qx + my * qy + mz * qz
        } else {
            dst.cnx = mx
            dst.cny = my
            dst.cnz = mz
            dst.cd = mx * qx + my * qy + mz * qz
        }
    }

    private fun drawSlashes(fx: KillFx, f: FxFrame, s: State) {
        val n = slashes.getInt() + (if (fx.crit) 1 else 0)
        var offset = 0
        for (k in 0 until n) {
            val start = k.toFloat() * 0.06f
            val p = Easing.clamp01((fx.t - start) / 0.34f)
            if (p <= 0.0f || p >= 1.0f) continue
            var ux = s.swx
            var uy = s.swy
            var uz = s.swz
            if (fx.crit && k == n - 1) {
                val dx = fx.ctx.dirX
                val dy = fx.ctx.dirY
                val dz = fx.ctx.dirZ
                ux = s.n2y * dz - s.n2z * dy
                uy = s.n2z * dx - s.n2x * dz
                uz = s.n2x * dy - s.n2y * dx
                val ul = Math.sqrt(ux * ux + uy * uy + uz * uz)
                ux /= ul
                uy /= ul
                uz /= ul
            }
            var vx = uy * fx.ctx.dirZ - uz * fx.ctx.dirY
            var vy = uz * fx.ctx.dirX - ux * fx.ctx.dirZ
            var vz = ux * fx.ctx.dirY - uy * fx.ctx.dirX
            val vl = Math.sqrt(vx * vx + vy * vy + vz * vz)
            val radius = 1.0 * fx.size.toDouble() * (1.0 - 0.12 * k.toDouble())
            val shift = (k.toDouble() - (n - 1).toDouble() * 0.5) * 0.12
            vx /= vl
            vy /= vl
            vz /= vl
            val ccx = s.px - fx.ctx.dirX * 0.3 - vx * radius * 0.82 + vx * shift
            val ccy = s.py - fx.ctx.dirY * 0.3 - vy * radius * 0.82 + vy * shift
            val ccz = s.pz - fx.ctx.dirZ * 0.3 - vz * radius * 0.82 + vz * shift
            val head = Easing.outCubic(Easing.clamp01(p / 0.45f))
            val a = fx.alpha() * (1.0f - Easing.smoothstep(0.5f, 1.0f, p))
            val pts = Math.max(2, Math.round(36.0f * head))
            for (i in 0 until pts) {
                val t = head * i.toFloat() / (pts - 1).toFloat()
                val th = -SPAN / 2.0 + SPAN * t.toDouble()
                val co = Math.cos(th)
                val si = Math.sin(th)
                Vfx.X[offset + i] = f.rx(ccx + (vx * co + ux * si) * radius)
                Vfx.Y[offset + i] = f.ry(ccy + (vy * co + uy * si) * radius)
                Vfx.Z[offset + i] = f.rz(ccz + (vz * co + uz * si) * radius)
                val taper = Math.pow(Math.sin(Math.PI * t.toDouble()), 0.9).toFloat()
                Vfx.W[offset + i] = (0.2 * fx.size.toDouble() * taper.toDouble() * (1.0f - 0.7f * Easing.smoothstep(0.3f, 1.0f, p)).toDouble()).toFloat()
                Vfx.C[offset + i] = ColorUtil.mulAlpha(color.getColor(1.0f - t), a * (0.3f + 0.7f * taper))
            }
            Neon.add(offset, pts, false)
            offset += pts
        }
        Neon.flush()
    }

    private class Piece {
        val parts = BodyProxy.newParts()
        val start = BodyProxy.newParts()
        val box = RigidBox()
        val r0 = DoubleArray(9)
        var c0x = 0.0
        var c0y = 0.0
        var c0z = 0.0
        var clip2 = false
        var n1x = 0.0
        var n1y = 0.0
        var n1z = 0.0
        var d1 = 0.0
        var n2x = 0.0
        var n2y = 0.0
        var n2z = 0.0
        var d2 = 0.0
        var delay = 0.0f
        var vx = 0.0
        var vy = 0.0
        var vz = 0.0
        var wx = 0.0
        var wy = 0.0
        var wz = 0.0
        var moving = false
        var empty = false
    }

    private class State {
        val pieces = arrayOfNulls<Piece>(3)
        var count = 0
        val clock = PhysicsClock()
        var px = 0.0
        var py = 0.0
        var pz = 0.0
        var n1x = 0.0
        var n1y = 0.0
        var n1z = 0.0
        var n2x = 0.0
        var n2y = 0.0
        var n2z = 0.0
        var swx = 0.0
        var swy = 0.0
        var swz = 0.0
        var sparked = false

        fun getPiece(i: Int): Piece = pieces[i]!!
    }

    companion object {
        private val SPAN = Math.toRadians(122.0)
        private val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        private val EDGES = arrayOf(
            intArrayOf(0, 1), intArrayOf(1, 3), intArrayOf(3, 2), intArrayOf(2, 0),
            intArrayOf(4, 5), intArrayOf(5, 7), intArrayOf(7, 6), intArrayOf(6, 4),
            intArrayOf(0, 4), intArrayOf(1, 5), intArrayOf(2, 6), intArrayOf(3, 7)
        )

        @JvmStatic
        fun piecesForTest(fx: KillFx): Int {
            val s = fx.data as? State ?: return 0
            var n = 0
            for (i in 0 until s.count) {
                if (!s.getPiece(i).empty) n++
            }
            return n
        }
    }
}
