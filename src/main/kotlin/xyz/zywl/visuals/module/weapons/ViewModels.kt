/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.Random
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.potion.Potion
import net.minecraft.util.BlockPos
import net.minecraft.util.MathHelper
import net.minecraft.util.MovingObjectPosition
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.fx.FxFrame

internal class ViewModels(
    private val module: WeaponsModule,
    private val fp: FirstPersonRenderer,
) {
    @JvmField var game = false
    @JvmField val right = Hand(false)
    @JvmField val left = Hand(true)
    private val random = Random()
    private val body = Body()
    @JvmField var dualOverride: Boolean? = null
    private var frame = -1L
    private var lastNanos = 0L
    private var lastSlot = -1
    private var lastItem: Item? = null
    private var lastWeapon: String? = null
    private var lastLeft: String? = null
    private var lastSwinging = false
    private var lastSwingInt = 0
    private var showing = false
    private var nextLeft = false
    private val swipe = FloatArray(2)
    private var leftDef: WeaponDef? = null
    private var vanillaLeftSwing = -1.0f
    private var vanillaLeftStart = 0L
    private val fist = Mat4()
    private val fistRot = Mat4()
    private val weapon = Mat4()
    private val basis = Mat4()
    private val pos = FloatArray(3)
    private val tip = FloatArray(3)
    private val edge = FloatArray(3)
    private val v = FloatArray(4)
    private val h = FloatArray(4)
    private val q = FloatArray(4)
    private val bx = FloatArray(3)
    private val by = FloatArray(3)
    private val bz = FloatArray(3)
    private var previewSwing = false
    private var previewDraw = false
    @JvmField var previewBlocking = false
    @JvmField var compareFx = false
    @JvmField var guardUntil = 0L
    private var turnYaw = 0.0f
    private var turnPitch = 0.0f
    private var lastYaw = 0.0f
    private var lastPitch = 0.0f
    private var lookFar = 8.0f
    private var turnFresh = true
    private val eyeAt = FloatArray(4)
    private val eyeLook = FloatArray(3)
    private val eyeHolder = FloatArray(3)

    fun nanos(): Long = if (game) GameClock.nanos() else ClientClock.nanos()

    private fun dual(def: WeaponDef): Boolean = (dualOverride ?: module.dualWield.get()) && (!def.twoHanded || def.dualHold != null)

    fun render(mc: Minecraft, held: ItemStack?, def: WeaponDef, s: WeaponSettings, pt: Float, mask: Boolean, leaving: Boolean): Boolean {
        val player = mc.thePlayer ?: return false
        val a = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
        a.request(module.textureSize())
        if (!a.ready()) {
            WeaponAssets.pump()
            if (!a.ready()) return leaving
        }
        val leftWeapon = if (dual(def)) module.leftWeaponOf(def) else null
        leftDef = leftWeapon
        var la: WeaponAssets? = null
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            la = WeaponAssets.of(leftWeapon, WeaponAssets.Tier.FULL)
            la.request(module.textureSize())
            if (!la.ready()) la = null
        }
        val id = FxFrame.currentFrame()
        if (id != frame || !mask && frame < 0L) {
            frame = id
            val now = nanos()
            val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
            lastNanos = now
            update(player, held, def, s, leaving, pt, dt, now)
        }
        if (leaving && right.anim.left()) return true
        val timing = WeaponsModule.timingForTest && !mask
        val started = if (timing) System.nanoTime() else 0L
        fp.clear()
        fp.fx.frame(player, pt, nanos())
        val leftHanded = s.leftHanded.get()
        val dual = leftWeapon != null
        body.of(player)
        compose(body, right, a, s, def.isBow() != leftHanded, dual, if (dual) null else right.pose)
        if (leftWeapon != null && la != null) {
            compose(body, left, la, module.settingsOf(leftWeapon), !leftHanded, true, null)
        }
        addGhosts()
        fp.draw(mc, pt, s.fov.getFloat(), module.antiAliasing.get(), mask, module.time(), nanos())
        if (timing) WeaponsModule.noteFirstPerson(System.nanoTime() - started)
        if (leftWeapon != null && leftWeapon.isVanilla() && held != null && !mask) {
            drawVanillaLeft(mc, player, held, !leftHanded, pt)
        }
        return true
    }

    fun previewSwing() {
        previewSwing = true
    }

    fun previewDraw() {
        previewDraw = true
    }

    fun preview(def: WeaponDef, s: WeaponSettings, look: Body, dt: Float): Boolean {
        val a = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
        a.request(module.textureSize())
        if (!a.ready()) {
            WeaponAssets.pump()
            if (!a.ready()) return false
        }
        val leftWeapon = if (dual(def)) module.leftWeaponOf(def) else null
        leftDef = leftWeapon
        var la: WeaponAssets? = null
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            la = WeaponAssets.of(leftWeapon, WeaponAssets.Tier.FULL)
            la.request(module.textureSize())
            if (!la.ready()) la = null
        }
        val now = nanos()
        val dual = leftWeapon != null
        turnPitch = 0.0f
        turnYaw = 0.0f
        turnFresh = true
        lookFar = 8.0f
        right.set(def, s, dual)
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            left.set(leftWeapon, module.settingsOf(leftWeapon), true)
        }
        val leftId = leftWeapon?.id
        if (!showing || previewDraw || def.id != lastWeapon || leftId != lastLeft) {
            startDraw(right)
            if (leftWeapon != null && !leftWeapon.isVanilla()) startDraw(left)
            previewDraw = false
        }
        showing = true
        lastWeapon = def.id
        lastLeft = leftId
        if (previewSwing) {
            previewSwing = false
            swingHands(false, 6, dual, now)
        }
        if (previewBlocking) cancelInspects()
        step(right, null, def, s, dual, previewBlocking, 1.0f, dt)
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            step(left, null, leftWeapon, module.settingsOf(leftWeapon), true, previewBlocking, 1.0f, dt)
        }
        if (vanillaLeftSwing >= 0.0f) {
            vanillaLeftSwing = (now - vanillaLeftStart).toFloat() / 1.0E9f / 0.3f
            if (vanillaLeftSwing >= 1.0f) vanillaLeftSwing = -1.0f
        }
        fp.clear()
        fp.fx.frameStill(now)
        fp.fx.update(dt)
        val leftHanded = s.leftHanded.get()
        compose(look, right, a, s, def.isBow() != leftHanded, dual, if (dual) null else right.pose)
        if (leftWeapon != null && la != null) {
            compose(look, left, la, module.settingsOf(leftWeapon), !leftHanded, true, null)
        }
        addGhosts()
        return true
    }

    fun previewInspect(id: String?): Boolean {
        val rightWeapon = right.def ?: return false
        val c = module.inspects.clipFor(rightWeapon, id) ?: return false
        right.anim.startInspect(c, module.inspectSpeed.getFloat())
        val leftWeapon = leftDef
        if (leftWeapon != null && !leftWeapon.isVanilla() && left.def === leftWeapon) {
            val lc = module.inspects.clipFor(leftWeapon, id)
            if (lc != null) left.anim.startInspect(lc, module.inspectSpeed.getFloat())
        }
        return true
    }

    fun previewVanillaLeft(): Boolean = leftDef?.isVanilla() == true

    fun drawPreviewVanillaLeft(mc: Minecraft, stack: ItemStack, leftHanded: Boolean) {
        drawVanillaLeft(mc, null, stack, !leftHanded, 1.0f)
    }

    fun updateOnly(mc: Minecraft, held: ItemStack?, def: WeaponDef, s: WeaponSettings, pt: Float) {
        val player = mc.thePlayer
        val id = FxFrame.currentFrame()
        if (player == null || id == frame) return
        frame = id
        val now = nanos()
        val dt = if (lastNanos == 0L) 0.0f else Math.min(0.1f, (now - lastNanos).toFloat() / 1.0E9f)
        lastNanos = now
        leftDef = if (dual(def)) module.leftWeaponOf(def) else null
        update(player, held, def, s, false, pt, dt, now)
    }

    private fun update(p: EntityPlayerSP, held: ItemStack?, def: WeaponDef, s: WeaponSettings, leaving: Boolean, pt: Float, dt: Float, now: Long) {
        val leftWeapon = leftDef
        val dual = leftWeapon != null
        turning(p, pt, dt)
        right.set(def, s, dual)
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            left.set(leftWeapon, module.settingsOf(leftWeapon), true)
        }
        val slot = p.inventory.currentItem
        val item = held?.getItem()
        val leftId = leftWeapon?.id
        if (leaving) {
            right.anim.leave()
            left.anim.leave()
        } else if (!showing || slot != lastSlot || item !== lastItem || def.id != lastWeapon || leftId != lastLeft) {
            startDraw(right)
            if (leftWeapon != null && !leftWeapon.isVanilla()) startDraw(left)
            lastSwinging = p.isSwingInProgress
            lastSwingInt = p.swingProgressInt
            module.inspects.drawn(right)
        }
        showing = !leaving
        lastSlot = slot
        lastItem = item
        lastWeapon = def.id
        lastLeft = leftId
        val swinging = p.isSwingInProgress
        val si = p.swingProgressInt
        if (!(leaving || !swinging || lastSwinging && si >= lastSwingInt)) swing(p, dual, now)
        lastSwinging = swinging
        lastSwingInt = si
        val blocking = p.isBlocking() || testBlocking || now < guardUntil
        if (blocking || p.isUsingItem()) cancelInspects()
        step(right, p, def, s, dual, blocking, pt, dt)
        if (leftWeapon != null && !leftWeapon.isVanilla()) {
            step(left, p, leftWeapon, module.settingsOf(leftWeapon), true, blocking, pt, dt)
        }
        if (vanillaLeftSwing >= 0.0f) {
            vanillaLeftSwing = (now - vanillaLeftStart).toFloat() / 1.0E9f / (armSwingTicks(p).toFloat() * 0.05f)
            if (vanillaLeftSwing >= 1.0f) vanillaLeftSwing = -1.0f
        }
    }

    private fun cancelInspects() {
        right.anim.cancelInspect()
        left.anim.cancelInspect()
    }

    private fun startDraw(hand: Hand) {
        val d = module.draw.get()
        val def = hand.def!!
        val clip = if (d == WeaponOptions.Draw.OFF) null else module.clips.get(def.draw ?: (def.animations + "_draw"))
        hand.anim.reset()
        hand.anim.startDraw(clip, if (d == WeaponOptions.Draw.QUICK) 2.0f else 1.0f)
        if (def.engine) hand.engine.draw()
    }

    private fun onEvent(hand: Hand, e: Clip.Event) {
        val def = hand.def ?: return
        when (e.type) {
            "ignite" -> {
                hand.ignite = true
                return
            }
            "flare" -> {
                hand.emberBurst = true
                return
            }
            "dust" -> {
                hand.dust = true
                return
            }
            "leaves" -> {
                val n = e.arg?.trim { it <= ' ' }?.toIntOrNull() ?: 3
                hand.leaves = Math.min(12, hand.leaves + Math.max(0, n))
                return
            }
            "spark" -> {
                hand.zap = 1.0f
                hand.arcSparks = true
                return
            }
            "pluck" -> {
                hand.bow.pluck()
                return
            }
            "eye" -> {
                hand.eye.event(e.arg?.trim { it <= ' ' } ?: "")
                return
            }
        }
        if (!def.engine) return
        when (e.type) {
            "rev" -> hand.engine.rev()
            "stall" -> hand.engine.stop()
            "pull" -> if (game) module.chainsawSound.pull()
            "start" -> hand.engine.caught()
            "smoke" -> hand.smoke += 1.0f
        }
    }

    private fun step(hand: Hand, p: EntityPlayerSP?, def: WeaponDef, s: WeaponSettings, dual: Boolean, blocking: Boolean, pt: Float, dt: Float) {
        hand.motion.update(p, pt, dt, s, def.mass, def.twoHanded && !dual)
        hand.stepDangles(dt)
        hand.lastDt = dt
        if (def.engine) {
            if (!hand.engine.running && !hand.anim.inspecting()) hand.engine.start()
            hand.engine.update(dt, s.vibration?.get() ?: true)
            if (hand.engine.running) {
                hand.wisp += dt * (0.45f + 2.2f * hand.engine.throttle)
                if (hand.wisp >= 1.0f) {
                    hand.wisp -= 1.0f
                    hand.smoke += 0.15f + 0.25f * hand.engine.throttle
                }
            }
        }
        val guard: Boolean
        if (def.isBow()) {
            val upt: Float
            val count: Int
            val using: Boolean
            if (p != null && p.isUsingItem() && WeaponRule.isBow(p.getItemInUse())) {
                using = true
                count = p.getItemInUseCount()
                upt = pt
                hand.previewUse = 0.0f
            } else {
                using = blocking
                hand.previewUse = if (using) hand.previewUse + dt * 20.0f else 0.0f
                count = 72000 - Math.floor(hand.previewUse.toDouble()).toInt()
                upt = hand.previewUse - Math.floor(hand.previewUse.toDouble()).toFloat()
            }
            hand.bow.update(using, count, upt, dt)
            hand.bow.stepPluck(dt)
            guard = false
        } else {
            guard = blocking
        }
        hold(def, s, dual, pos, tip, edge)
        Rig.basis(tip, edge, by, bx, bz)
        Mat4.fromBasis(bx, by, bz, q)
        hand.anim.setHold(pos, q)
        hand.anim.update(dt, guard, module.blockHit.get(), hand.pose)
        hand.partsDue = true
        hand.guarding = guard
    }

    private fun swing(p: EntityPlayerSP, dual: Boolean, now: Long) {
        val crit = p.fallDistance > 0.0f && !p.onGround && !p.isOnLadder() && !p.isInWater() && !p.isPotionActive(Potion.blindness) && p.ridingEntity == null
        swingHands(crit, armSwingTicks(p), dual, now)
    }

    private fun swingHands(crit: Boolean, ticks: Int, dual: Boolean, now: Long) {
        if (!dual) {
            startSwing(right, ticks, crit)
            return
        }
        val ds = module.dualSwings.get()
        val leftHand: Boolean
        val rightHand: Boolean
        if (crit || ds == WeaponOptions.DualSwings.BOTH) {
            leftHand = true
            rightHand = true
        } else if (ds == WeaponOptions.DualSwings.RIGHT_ONLY) {
            leftHand = false
            rightHand = true
        } else if (right.settings!!.swingPattern?.get() == WeaponOptions.SwingPattern.DIRECTIONAL && swipe()) {
            leftHand = swipe[0] > 0.0f
            rightHand = !leftHand
        } else {
            leftHand = nextLeft
            rightHand = !nextLeft
            nextLeft = !nextLeft
        }
        if (rightHand) startSwing(right, ticks, crit)
        if (leftHand) {
            if (leftDef?.isVanilla() == true) {
                vanillaLeftStart = now
                vanillaLeftSwing = 0.0f
            } else {
                startSwing(left, ticks, crit)
            }
        }
        cancelInspects()
    }

    private fun swipe(): Boolean {
        if (!module.swipeFromHit(swipe)) module.measurer().screenSwipe(GameClock.nanos(), swipe)
        return Math.sqrt((swipe[0] * swipe[0] + swipe[1] * swipe[1]).toDouble()) >= 0.35
    }

    private fun startSwing(hand: Hand, ticks: Int, crit: Boolean) {
        val def = hand.def ?: return
        cancelInspects()
        hand.motion.attacked()
        if (def.engine) {
            hand.engine.start()
            hand.engine.rev()
        }
        val set = def.animations
        val quick = hand.anim.swinging()
        var clip = if (crit) module.clips.find("crit", def.id, set) else null
        if (clip == null) {
            var variants = if (quick) module.clips.swings(set + "_quick") else null
            if (variants.isNullOrEmpty()) variants = module.clips.swings(def.id)
            if (variants.isEmpty()) variants = module.clips.swings(set)
            if (variants.isNotEmpty()) clip = pick(hand, variants)
        }
        if (clip == null) return
        val seconds = ticks.toFloat() * 0.05f
        hand.anim.startSwing(clip, seconds, hand.pose)
        hand.lastSwing = clip
        hand.newSwing = true
        hand.heatKick = 1.0f
    }

    private fun pick(hand: Hand, variants: List<Clip>): Clip {
        val pattern = hand.settings!!.swingPattern?.get() ?: WeaponOptions.SwingPattern.ALTERNATE
        val n = variants.size
        if (pattern == WeaponOptions.SwingPattern.DIRECTIONAL && swipe()) {
            val sx = if (hand.left) -swipe[0] else swipe[0]
            val sy = swipe[1]
            val len = Math.sqrt((sx * sx + sy * sy).toDouble()).toFloat()
            var best: Clip? = null
            var bestDot = -2.0f
            for (c in variants) {
                if (c.dirX == 0.0f && c.dirY == 0.0f) continue
                val d = (c.dirX * sx + c.dirY * sy) / len
                if (!(d > bestDot)) continue
                bestDot = d
                best = c
            }
            if (best != null) return best
        }
        if (pattern == WeaponOptions.SwingPattern.RANDOM && n > 1) {
            var c: Clip
            do {
                c = variants[random.nextInt(n)]
            } while (c === hand.lastSwing)
            return c
        }
        return variants[hand.swingCount++ % n]
    }

    fun forceDraw() {
        showing = false
    }

    fun reset() {
        showing = false
        lastWeapon = null
        lastLeft = null
        right.anim.reset()
        right.motion.reset()
        left.anim.reset()
        left.motion.reset()
    }

    fun dualLeft(): Hand? {
        val leftWeapon = leftDef ?: return null
        return if (!leftWeapon.isVanilla() && left.def === leftWeapon) left else null
    }

    private fun compose(b: Body, hand: Hand, a: WeaponAssets, s: WeaponSettings, mirrored: Boolean, dual: Boolean, emptyPose: Pose?) {
        val def = hand.def ?: a.def
        val slim = b.slim
        val hideArms = module.hideArms.get()
        val vmScale = placementScale(s)
        val pose = hand.pose
        val m = hand.motion
        hold(def, s, dual, pos, tip, edge)
        if (dual) {
            pos[0] += DUAL_OUT
            pos[1] -= DUAL_DOWN
        }
        if (def.isBow()) aimBow(def, holdFor(def, dual), hand.bow.aim(), pos, tip, edge)
        Rig.basis(tip, edge, by, bx, bz)
        basis.frame(bx, by, bz, 0.0f, 0.0f, 0.0f)
        var fx = pos[0] + m.offset[0] + pose.rPos[0]
        var fy = pos[1] + m.offset[1] + pose.rPos[1]
        var fz = pos[2] + m.offset[2] + pose.rPos[2]
        if (def.engine) {
            fx += hand.engine.shake[0]
            fy += hand.engine.shake[1]
            fz += hand.engine.shake[2]
        }
        val tremble = if (def.isBow()) hand.bow.tremble() else 0.0f
        if (tremble > 0.0f) {
            val t = (nanos() % 3600000000000L).toDouble() / 1.0E9
            val a0 = 0.0035f * tremble
            fx += a0 * (Math.sin(t * 25.1) + 0.5 * Math.sin(t * 41.7 + 1.3)).toFloat()
            fy += a0 * (Math.sin(t * 29.3 + 0.7) + 0.5 * Math.sin(t * 37.9 + 2.1)).toFloat()
        }
        fistRot.identity()
        fistRot.rotate(pose.rRot)
        Mat4.euler(m.pitch, m.yaw, m.roll, q)
        fistRot.rotate(q)
        fistRot.mul(basis)
        fist.identity()
        fist.translate(fx, fy, fz)
        fist.mul(fistRot)
        if (pose.weaponInView) {
            weapon.identity()
            weapon.translate(fx + pose.wPos[0], fy + pose.wPos[1], fz + pose.wPos[2])
            weapon.rotate(pose.wRot)
            weapon.mul(fistRot)
        } else {
            weapon.set(fist)
            weapon.translate(pose.wPos[0], pose.wPos[1], pose.wPos[2])
            weapon.rotate(pose.wRot)
        }
        val hold = holdFor(def, dual)
        val scale = hold.scale * sizeFirst(s) * vmScale
        Rig.gripToFist(def.right, scale, weapon)
        if (hand.partsDue) {
            hand.partsDue = false
            dangle(hand, def, b.pitch)
            if (def.eye != null) eye(hand, def, mirrored)
        }
        if (hand.smoke > 0.0f) exhaust(hand, def, scale, mirrored)
        retract(hand, def, pose)
        hand.hitFlash = Math.max(0.0f, hand.hitFlash - hand.lastDt * 3.0f)
        hand.zap = Math.max(0.0f, hand.zap - hand.lastDt * 3.5f)
        heat(hand, def, pose)
        val pixel = hand.styleShown(def, module.pixelFor(b.held, def), module.switchAnimation.get())
        fp.mosaic = Math.max(fp.mosaic, hand.mosaic())
        effects(hand, def, s, pose, scale, mirrored, pixel, a.arcs(pixel), if (compareFx) a.arcs(!pixel) else null)
        val w = fp.addWeapon(a, mirrored, mirrored)
        if (w != null) {
            w.matrix.set(weapon)
            if (mirrored) w.matrix.mirrorOuterX()
            w.look.set(s)
            w.look.finish = module.ruleFinish(b.held, def)
            w.look.pixel = pixel
            w.look.poses = if (pose.parts.isEmpty()) null else pose.parts
            w.look.eye = if (def.eye != null) hand.eye.pixel else null
            WeaponRenderer.growForPoses(def, a.mesh(0), w.look.poses, w.bounds)
            if (pixel) {
                WeaponRenderer.growForPoses(def, a.pixelTwin().pixelMesh(0), w.look.poses, w.bounds)
                fp.pixelDrawn = true
            }
            w.look.enchant = module.enchantMode(b.held)
            w.look.glint = pose.glint
            w.look.chainPhase = hand.engine.phase
            w.look.flare = Math.max(Math.max(0.0f, pose.flare), if (def.flareOnHit) hand.hitFlash else 0.0f) * (if (calm()) 0.35f else 1.0f)
            lastFlareForTest = w.look.flare
            w.look.reveal = if (pose.reveal >= 0.0f && def.runes != null) def.runes[0] + (def.runes[1] - def.runes[0]) * pose.reveal else 10000.0f
            w.look.heat = if (def.heatIdle > 0.0f) hand.heat else -1.0f
            val bow = def.bow
            if (bow != null) {
                val extra = Math.max(0.0f, pose.bend)
                w.look.bowPull = hand.bow.pull() + extra + hand.bow.pluckShake()
                w.look.bowBend = hand.bow.bend() + extra
                w.look.bowNocked = hand.bow.nocked()
                w.bounds[0] = Math.min(w.bounds[0], bow.nock[0] - bow.draw * Math.max(0.0f, w.look.bowPull) - 0.02f)
                WeaponRenderer.growForFan(def, a.mesh(0), w.bounds)
                if (pixel) WeaponRenderer.growForFan(def, a.pixelTwin().pixelMesh(0), w.bounds)
            } else {
                w.look.bend = pose.bend
            }
        }
        motionBlur(hand, a, w, mirrored)
        if (hideArms) return
        val fistPos = floatArrayOf(fist.tx(), fist.ty(), fist.tz())
        fist.direction(0.0f, 1.0f, 0.0f, h)
        val shoulder = testShoulder ?: hold.shoulder ?: SHOULDER_R
        arm(b, true, fistPos, h, shoulder, vmScale, mirrored, mirrored)
        if (def.twoHanded && def.left != null && !dual) {
            if (def.isBow()) {
                bowHand(def, hand.bow, pose.reveal, hand.bow.pull() + Math.max(0.0f, pose.bend), v)
                weapon.transform(v[0], v[1], v[2], v)
            } else {
                weapon.transform(def.left.x, def.left.y, def.left.z, v)
            }
            val lp = floatArrayOf(v[0] + pose.lPos[0], v[1] + pose.lPos[1], v[2] + pose.lPos[2])
            weapon.direction(def.left.ax, def.left.ay, def.left.az, h)
            reachPart(def, pose, lp, h)
            val free = if (pose.lFree <= 0.0f) 0.0f else Math.min(1.0f, pose.lFree)
            if (free > 0.0f) {
                val k = free * free * (3.0f - 2.0f * free)
                lp[0] += (EMPTY_FIST[0] - lp[0]) * k
                lp[1] += (EMPTY_FIST[1] - 0.6f - lp[1]) * k
                lp[2] += (EMPTY_FIST[2] - lp[2]) * k
                for (i in 0 until 3) h[i] += (EMPTY_HANDLE[i] - h[i]) * k
                Mat4.normalize(h)
            }
            if (free < 0.98f) {
                var ls = hold.leftShoulder ?: SHOULDER_L
                var exact = false
                val onPart = if (pose.lAtPart == null) 0.0f else Math.min(1.0f, pose.lAt)
                if (def.left.reach != null && onPart < 1.0f) {
                    weapon.direction(def.left.reach[0], def.left.reach[1], def.left.reach[2], q)
                    Mat4.normalize(q)
                    val k = onPart * onPart * (3.0f - 2.0f * onPart)
                    val r = floatArrayOf(lp[0] + q[0] * 2.0f, lp[1] + q[1] * 2.0f, lp[2] + q[2] * 2.0f)
                    ls = floatArrayOf(r[0] + (ls[0] - r[0]) * k, r[1] + (ls[1] - r[1]) * k, r[2] + (ls[2] - r[2]) * k)
                    exact = k < 0.5f
                }
                if (free > 0.0f && ls !== SHOULDER_L) {
                    val k = free * free * (3.0f - 2.0f * free)
                    ls = floatArrayOf(ls[0] + (SHOULDER_L[0] - ls[0]) * k, ls[1] + (SHOULDER_L[1] - ls[1]) * k, ls[2] + (SHOULDER_L[2] - ls[2]) * k)
                    exact = exact && k < 0.5f
                }
                arm(b, false, lp, h, ls, vmScale, mirrored, mirrored, exact)
            }
        } else if (emptyPose != null) {
            val share = emptyHandShare(emptyPose, m)
            val f2 = 1.0f - share
            if (f2 > 0.01f) {
                val ep = floatArrayOf(EMPTY_FIST[0] + emptyPose.lPos[0], EMPTY_FIST[1] + emptyPose.lPos[1] - 0.45f * f2 * f2, EMPTY_FIST[2] + emptyPose.lPos[2])
                if (m.sprintHand > 0.0f) ep[1] += Math.sin(b.walked.toDouble() * Math.PI).toFloat() * 0.03f * m.sprintHand
                val eh = EMPTY_HANDLE.clone()
                val r = Mat4().rotate(emptyPose.lRot)
                r.direction(eh[0], eh[1], eh[2], eh)
                slideAlong(def, emptyPose, ep, eh)
                arm(b, false, ep, eh, SHOULDER_L, 1.0f, mirrored, !mirrored)
            }
        }
    }

    private fun motionBlur(hand: Hand, a: WeaponAssets, w: FirstPersonRenderer.Item?, mirrored: Boolean) {
        hand.ghosts = 0
        if (w == null || WeaponsModule.maskPass || !module.motionBlur.get() || !hand.anim.inspecting()) {
            hand.pastCount = 0
            hand.blur = 0.0f
            return
        }
        val now = nanos()
        if (hand.pastCount > 0) {
            if (now > hand.pastAt) {
                val seconds = Math.max(0.001f, (now - hand.pastAt).toFloat() / 1.0E9f)
                val speed = turnBetween(hand.past[0], w.matrix) / seconds
                hand.blur = Math.min(1.0f, (speed - 300.0f) / 700.0f)
            }
            val k = hand.blur
            if (k > 0.0f) {
                for (i in 0 until hand.pastCount) hand.ghostAlpha[i] = 0.24f * k * (1.0f - i.toFloat() / 3.0f)
                hand.ghosts = hand.pastCount
                hand.ghostAssets = a
                hand.ghostMirrored = mirrored
                hand.ghostLook.copy(w.look)
            }
        }
        if (now - hand.pastAt >= 15000000L) {
            val oldest = hand.past[2]
            hand.past[2] = hand.past[1]
            hand.past[1] = hand.past[0]
            hand.past[0] = oldest
            oldest.set(w.matrix)
            hand.pastCount = Math.min(3, hand.pastCount + 1)
            hand.pastAt = now
        }
    }

    private fun turnBetween(a: Mat4, b: Mat4): Float {
        val u = FloatArray(3)
        val v2 = FloatArray(3)
        var most = 0.0f
        for (axis in 0 until 2) {
            a.direction(if (axis == 0) 1.0f else 0.0f, if (axis == 1) 1.0f else 0.0f, 0.0f, u)
            b.direction(if (axis == 0) 1.0f else 0.0f, if (axis == 1) 1.0f else 0.0f, 0.0f, v2)
            Mat4.normalize(u)
            Mat4.normalize(v2)
            val d = Math.max(-1.0f, Math.min(1.0f, u[0] * v2[0] + u[1] * v2[1] + u[2] * v2[2]))
            most = Math.max(most, Math.toDegrees(Math.acos(d.toDouble())).toFloat())
        }
        return most
    }

    private fun addGhosts() {
        for (hand in arrayOf(right, left)) {
            for (i in 0 until hand.ghosts) {
                val g = fp.addWeapon(hand.ghostAssets!!, hand.ghostMirrored, hand.ghostMirrored) ?: return
                g.ghost = true
                g.matrix.set(hand.past[i])
                g.look.copy(hand.ghostLook)
                g.look.alpha = hand.ghostAlpha[i]
            }
            hand.ghosts = 0
        }
    }

    private fun slideAlong(def: WeaponDef, pose: Pose, ep: FloatArray, eh: FloatArray) {
        val hold = pose.lAlongHold
        val f = pose.lAlongFrom
        if (hold <= 0.0f || f == null) return
        val t = pose.lAlongTo!!
        val a = pose.lAlong
        val on = FloatArray(4)
        val x = f[0] + (t[0] - f[0]) * a
        val y = f[1] + (t[1] - f[1]) * a
        val d = Math.max(0.0f, y - def.bendFrom)
        weapon.transform(x + pose.bend * d * d, y, f[2] + (t[2] - f[2]) * a, on)
        val n = FloatArray(3)
        weapon.direction(0.0f, 0.0f, 1.0f, n)
        Mat4.normalize(n)
        if (n[0] * on[0] + n[1] * on[1] + n[2] * on[2] > 0.0f) {
            n[0] = -n[0]
            n[1] = -n[1]
            n[2] = -n[2]
        }
        val along = FloatArray(3)
        weapon.direction(0.0f, 1.0f, 0.0f, along)
        Mat4.normalize(along)
        var k = Math.min(1.0f, hold)
        k = k * k * (3.0f - 2.0f * k)
        for (i in 0 until 3) {
            ep[i] += (on[i] + n[i] * 0.04f - ep[i]) * k
            eh[i] += (along[i] - eh[i]) * k
        }
        Mat4.normalize(eh)
    }

    private fun motes(hand: Hand, def: WeaponDef, accent: Int, scale: Float, mirrored: Boolean, flare: Float) {
        val mo = def.motes ?: return
        val hot = if (def.heatIdle > 0.0f) hand.heat / def.heatIdle else 1.0f + 2.0f * Math.max(0.0f, Math.min(1.0f, flare))
        hand.moteClock += hand.lastDt * mo[6] * hot * hot
        for (n in 0 until 4) {
            if (!(hand.moteClock >= 1.0f)) break
            hand.moteClock -= 1.0f
            fp.fx.mote(motePoint(mo, random.nextFloat(), mirrored), scale, accent, mo[7], def.moteKind)
        }
        hand.moteClock = Math.min(hand.moteClock, 1.0f)
    }

    private fun motePoint(mo: FloatArray, k: Float, mirrored: Boolean): FloatArray {
        if (mo.size < 11) {
            return point(mo[0] + (mo[3] - mo[0]) * k, mo[1] + (mo[4] - mo[1]) * k, mo[2] + (mo[5] - mo[2]) * k, mirrored)
        }
        val a = (1.0f - k) * (1.0f - k)
        val b = 2.0f * (1.0f - k) * k
        val c = k * k
        val p = FloatArray(3)
        for (i in 0 until 3) {
            val control = 2.0f * mo[8 + i] - (mo[i] + mo[3 + i]) * 0.5f
            p[i] = a * mo[i] + b * control + c * mo[3 + i]
        }
        return point(p[0], p[1], p[2], mirrored)
    }

    private fun emberBurst(def: WeaponDef, accent: Int, scale: Float, mirrored: Boolean) {
        val mo = def.motes ?: return
        var push: FloatArray? = null
        if (def.moteBurst != null) {
            val b = def.moteBurst
            val a0 = point(mo[0], mo[1], mo[2], mirrored)
            val a1 = point(mo[0] + b[0], mo[1] + b[1], mo[2] + b[2], mirrored)
            push = floatArrayOf(a1[0] - a0[0], a1[1] - a0[1], a1[2] - a0[2])
        }
        val n = if (calm()) 8 else 26
        for (i in 0 until n) {
            val at = motePoint(mo, random.nextFloat(), mirrored)
            val rise = mo[7] * (1.5f + random.nextFloat())
            if (push == null) {
                fp.fx.mote(at, scale, accent, rise, "ember")
            } else {
                fp.fx.mote(at, scale, accent, rise, "ember", push)
            }
        }
    }

    private fun effects(hand: Hand, def: WeaponDef, s: WeaponSettings, pose: Pose, scale: Float, mirrored: Boolean, pixel: Boolean, arcs: FloatArray?, otherArcs: FloatArray?) {
        if (WeaponsModule.maskPass) return
        val softPixel = module.glowStyle.get() == WeaponOptions.GlowStyle.SOFT || module.drawnAsHd(def)
        val soft = !pixel || softPixel
        val glowSide = if (!compareFx || softPixel) 0 else 1
        val accent = s.accent?.getColor(0.5f) ?: def.accentColor
        var out = 1.0f
        val part = def.glowPart?.let { pose.parts[it] }
        if (part != null) out = part[2]
        if (def.glow != null) {
            val g = def.glow
            val a = point(g[0], g[1], g[2], mirrored)
            if (out > 0.02f) {
                val b = point(g[0] + (g[3] - g[0]) * out, g[1] + (g[4] - g[1]) * out, g[2] + (g[5] - g[2]) * out, mirrored)
                val flare = Math.max(Math.max(0.0f, pose.flare), if (def.flareOnHit) hand.hitFlash else 0.0f)
                var strength = (s.glow?.getFloat() ?: 1.0f) * (1.0f + 1.4f * Math.min(1.0f, flare))
                if (def.core != null && def.heatIdle > 0.0f) strength *= Math.min(1.0f, hand.heat / def.heatIdle * 4.0f)
                if (soft || compareFx) {
                    fp.fx.side = glowSide
                    fp.fx.beam(a, b, g[6] * scale, accent, 0.42f * strength)
                    fp.fx.beam(a, b, g[6] * scale * 0.38f, mix(accent, 0xFFFFFF, 0.45f), 0.38f * strength)
                    fp.fx.side = 0
                }
            }
            if (hand.ignite) {
                hand.ignite = false
                val tip = point(g[3], g[4], g[5], mirrored)
                val dir = floatArrayOf(tip[0] - a[0], tip[1] - a[1], tip[2] - a[2])
                Mat4.normalize(dir)
                fp.fx.sparks(a, dir, if (calm()) 5 else 16, scale, mix(accent, 0xFFFFFF, if (calm()) 0.2f else 0.6f))
            }
        }
        if (def.bow != null && def.bow.stringGlow && (soft || compareFx)) {
            fp.fx.side = glowSide
            stringGlow(hand, def, pose, accent, scale, mirrored, s)
            fp.fx.side = 0
        }
        if (def.motes != null && out > 0.5f) {
            motes(hand, def, accent, scale, mirrored, Math.max(pose.flare, if (def.flareOnHit) hand.hitFlash else 0.0f))
        }
        if (hand.emberBurst) {
            hand.emberBurst = false
            emberBurst(def, accent, scale, mirrored)
        }
        if (hand.dust) {
            hand.dust = false
            if (def.dust != null) fp.fx.dust(point(def.dust[0], def.dust[1], def.dust[2], mirrored), scale, calm())
        }
        if (hand.leaves > 0) {
            val n = hand.leaves
            hand.leaves = 0
            val t = def.trailSpan
            if (t != null) {
                fp.fx.leaves(point(t[0], t[1], t[2], mirrored), point(t[3], t[4], t[5], mirrored), if (calm()) Math.max(1, n / 2) else n, scale)
            }
        }
        if (arcs != null) this.arcs(hand, def, s, pose, accent, scale, mirrored, arcs, pixel, otherArcs)
        if (def.shimmer != null && hand.heat > 0.05f && (s.heatShimmer?.get() ?: true) && !pixel) {
            val g = def.shimmer
            fp.fx.shimmer(point(g[0], g[1], g[2], mirrored), point(g[3], g[4], g[5], mirrored), g[6] * scale, hand.heat)
        }
        trail(hand, def, s, accent, out, scale, mirrored)
    }

    private fun arcs(hand: Hand, def: WeaponDef, s: WeaponSettings, pose: Pose, accent: Int, scale: Float, mirrored: Boolean, g: FloatArray, pixel: Boolean, other: FloatArray?) {
        val dt = hand.lastDt
        if (hand.arcLeft > 0.0f) {
            hand.arcLeft -= dt
        } else {
            hand.arcWait -= dt * (if (hand.anim.swinging()) 7.0f else 1.0f)
            if (hand.arcWait <= 0.0f) {
                hand.arcLeft = 0.05f + 0.1f * random.nextFloat()
                hand.arcWait = (0.35f + 1.3f * random.nextFloat()) / Math.max(0.1f, g[7])
            }
        }
        val calm = calm()
        val big = if (testArcs) 1.0f else Math.max(Math.min(1.0f, pose.flare), Math.max(hand.zap, hand.hitFlash)) * (if (calm) 0.5f else 1.0f)
        if (dt > 0.0f) {
            hand.arcFlicker = random.nextFloat()
            hand.arcJitter = random.nextFloat()
        }
        val flicker = if (calm) 0.6f else 0.55f + 0.45f * hand.arcFlicker
        val strength = Math.max(if (hand.arcLeft > 0.0f) flicker else 0.0f, big * (if (calm) 0.9f else 0.8f + 0.2f * hand.arcJitter))
        val glow = s.glow?.getFloat() ?: 1.0f
        if (strength * glow <= 0.01f) {
            hand.arcSparks = false
            return
        }
        hand.arcClock += dt
        if (hand.arcClock >= (if (calm) 0.12f else 0.04f)) {
            hand.arcClock = 0.0f
            hand.arcSeed = random.nextInt()
        }
        val both = other != null && other !== g
        val at = arcAt(hand, def, pose, accent, scale, mirrored, g, big, strength * glow, calm, if (both) (if (pixel) 2 else 1) else 0)
        if (other != null && both) arcAt(hand, def, pose, accent, scale, mirrored, other, big, strength * glow, calm, if (pixel) 1 else 2)
        if (hand.arcSparks) {
            hand.arcSparks = false
            val va = at[0]
            val vb = at[1]
            val vbow = at[2]
            val dir = floatArrayOf(vbow[0] - (va[0] + vb[0]) * 0.5f, vbow[1] - (va[1] + vb[1]) * 0.5f, vbow[2] - (va[2] + vb[2]) * 0.5f)
            Mat4.normalize(dir)
            fp.fx.sparks(vbow, dir, if (calm) 4 else 12, scale, mix(accent, 0xFFFFFF, if (calm) 0.25f else 0.65f))
        }
    }

    private fun arcAt(hand: Hand, def: WeaponDef, pose: Pose, accent: Int, scale: Float, mirrored: Boolean, g: FloatArray, big: Float, strength: Float, calm: Boolean, side: Int): Array<FloatArray> {
        val a = floatArrayOf(g[0], g[1], g[2])
        val b = floatArrayOf(g[3], g[4], g[5])
        val span = Math.sqrt(((g[3] - g[0]) * (g[3] - g[0]) + (g[4] - g[1]) * (g[4] - g[1]) + (g[5] - g[2]) * (g[5] - g[2])).toDouble()).toFloat()
        val bow = floatArrayOf((g[0] + g[3]) * 0.5f, (g[1] + g[4]) * 0.5f + span * (0.3f + 0.7f * big), (g[2] + g[5]) * 0.5f)
        WeaponRenderer.posedPoint(def, pose.parts, def.arcPart, a)
        WeaponRenderer.posedPoint(def, pose.parts, def.arcPart, b)
        WeaponRenderer.posedPoint(def, pose.parts, def.arcPart, bow)
        val va = point(a[0], a[1], a[2], mirrored)
        val vb = point(b[0], b[1], b[2], mirrored)
        val vbow = point(bow[0], bow[1], bow[2], mirrored)
        val width = g[6] * scale * (1.0f + 0.5f * big)
        fp.fx.side = side
        fp.fx.arc(va, vb, vbow, width, accent, strength, hand.arcSeed, 0.26f + 0.14f * big)
        if (big > 0.35f && !calm) {
            fp.fx.arc(va, vb, vbow, width * 0.6f, accent, strength * 0.8f, hand.arcSeed * 31 + 7, 0.4f)
        }
        fp.fx.side = 0
        return arrayOf(va, vb, vbow)
    }

    private fun trail(hand: Hand, def: WeaponDef, s: WeaponSettings, accent: Int, out: Float, scale: Float, mirrored: Boolean) {
        val mode = s.trail?.get() ?: WeaponOptions.Trail.OFF
        val on = mode == WeaponOptions.Trail.SUBTLE || mode == WeaponOptions.Trail.STRONG || mode == WeaponOptions.Trail.DEFAULT && def.trail != "none"
        val index = if (hand.left) 1 else 0
        if (!on || !hand.anim.swinging() || out < 0.5f) return
        if (hand.newSwing) {
            hand.newSwing = false
            fp.fx.cutTrail(index)
        }
        val span = def.trailSpan ?: def.bounds.let { bb ->
            floatArrayOf(0.0f, bb[1] + (bb[4] - bb[1]) * 0.6f, 0.0f, 0.0f, bb[4], 0.0f)
        }
        val base = point(span[0], span[1], span[2], mirrored)
        val tip = point(span[3], span[4], span[5], mirrored)
        val color = s.trailColor?.getColor(0.5f) ?: accent
        val embers = def.trail == "embers"
        if (embers) {
            val k = if (mode == WeaponOptions.Trail.SUBTLE) 0.5f else if (mode == WeaponOptions.Trail.STRONG) 1.6f else 1.0f
            hand.glintClock += hand.lastDt * 40.0f * k
            for (i in 0 until 4) {
                if (!(hand.glintClock >= 1.0f)) break
                hand.glintClock -= 1.0f
                val f22 = random.nextFloat()
                val at = floatArrayOf(base[0] + (tip[0] - base[0]) * f22, base[1] + (tip[1] - base[1]) * f22, base[2] + (tip[2] - base[2]) * f22)
                fp.fx.mote(at, scale, color, 0.06f, "ember")
            }
            hand.glintClock = Math.min(hand.glintClock, 1.0f)
        }
        if (def.trail == "ice") {
            val k = if (mode == WeaponOptions.Trail.SUBTLE) 0.5f else if (mode == WeaponOptions.Trail.STRONG) 1.6f else 1.0f
            hand.glintClock += hand.lastDt * 70.0f * k
            for (i in 0 until 6) {
                if (!(hand.glintClock >= 1.0f)) break
                hand.glintClock -= 1.0f
                val f22 = random.nextFloat()
                val at = floatArrayOf(base[0] + (tip[0] - base[0]) * f22, base[1] + (tip[1] - base[1]) * f22, base[2] + (tip[2] - base[2]) * f22)
                fp.fx.mote(at, scale, color, 0.0f, "glint")
            }
            hand.glintClock = Math.min(hand.glintClock, 1.0f)
            return
        }
        val strength: Float
        val life: Float
        when {
            mode == WeaponOptions.Trail.SUBTLE -> {
                strength = 0.4f
                life = 0.12f
            }
            mode == WeaponOptions.Trail.STRONG -> {
                strength = 1.0f
                life = 0.16f
            }
            def.trail == "light" -> {
                strength = 0.85f
                life = 0.1f
            }
            def.trail == "glow" -> {
                strength = 0.5f
                life = 0.17f
            }
            embers -> {
                strength = 0.55f
                life = 0.08f
            }
            else -> {
                strength = 0.6f
                life = 0.13f
            }
        }
        fp.fx.trail(index, tip, base, color, strength, life)
    }

    private fun stringGlow(hand: Hand, def: WeaponDef, pose: Pose, accent: Int, scale: Float, mirrored: Boolean, s: WeaponSettings) {
        val b = def.bow ?: return
        val extra = Math.max(0.0f, pose.bend)
        val pull = hand.bow.pull() + extra
        val k = b.bend * (hand.bow.bend() + extra)
        val nock = point(b.nock[0] - b.draw * Math.max(0.0f, pull), b.nock[1], if (hand.bow.nocked()) b.nock[2] else 0.0f, mirrored)
        val strength = (s.glow?.getFloat() ?: 1.0f) * b.glow(pull, pose.flare)
        for (i in 0 until 2) {
            val ty = b.tips[i * 3 + 1]
            val sg = if (ty < 0.0f) -1.0f else 1.0f
            val d = Math.max(0.0f, Math.abs(ty) - b.from)
            val tip = point(b.tips[i * 3] - k * d * d, ty - sg * 0.6667f * k * k * d * d * d, b.tips[i * 3 + 2], mirrored)
            fp.fx.beam(tip, nock, 0.012f * scale, accent, 0.3f * strength)
        }
    }

    private fun point(x: Float, y: Float, z: Float, mirrored: Boolean): FloatArray {
        val p = FloatArray(4)
        weapon.transform(x, y, z, p)
        if (mirrored) p[0] = -p[0]
        return p
    }

    private fun exhaust(hand: Hand, def: WeaponDef, scale: Float, mirrored: Boolean) {
        if (WeaponsModule.maskPass) return
        val amount = hand.smoke
        hand.smoke = 0.0f
        val e = def.exhaust ?: return
        val at = FloatArray(4)
        val dir = FloatArray(3)
        weapon.transform(e[0], e[1], e[2], at)
        weapon.direction(e[3], e[4], e[5], dir)
        Mat4.normalize(dir)
        if (mirrored) {
            at[0] = -at[0]
            dir[0] = -dir[0]
        }
        fp.fx.smoke(at, dir, amount, scale)
    }

    private fun reachPart(def: WeaponDef, pose: Pose, lp: FloatArray, h: FloatArray) {
        val at = pose.lAtPart ?: return
        if (pose.lAt <= 0.0f) return
        val pv = def.pivots[at] ?: return
        val part = pose.parts[at]
        val al = Math.sqrt((pv.axis[0] * pv.axis[0] + pv.axis[1] * pv.axis[1] + pv.axis[2] * pv.axis[2]).toDouble()).toFloat()
        val s = if (part == null || al < 1.0E-6f) 0.0f else part[1] / al
        weapon.transform(pv.origin[0] + pv.axis[0] * s, pv.origin[1] + pv.axis[1] * s, pv.origin[2] + pv.axis[2] * s, v)
        var k = Math.min(1.0f, pose.lAt)
        k = k * k * (3.0f - 2.0f * k)
        weapon.direction(0.0f, 1.0f, 0.0f, q)
        Mat4.normalize(q)
        for (i in 0 until 3) {
            lp[i] += (v[i] - lp[i]) * k
            h[i] += (q[i] - h[i]) * k
        }
        Mat4.normalize(h)
    }

    private fun dangle(hand: Hand, def: WeaponDef, cameraPitch: Float) {
        if (def.dangle.isEmpty()) return
        val pr = Math.toRadians(cameraPitch.toDouble()).toFloat()
        val gx = 0.0f
        val gy = -Math.cos(pr.toDouble()).toFloat()
        val gz = -Math.sin(pr.toDouble()).toFloat()
        val mx = weapon.m[0] * gx + weapon.m[1] * gy + weapon.m[2] * gz
        val my = weapon.m[4] * gx + weapon.m[5] * gy + weapon.m[6] * gz
        val target = Math.toDegrees(Math.atan2(mx.toDouble(), (-my).toDouble())).toFloat()
        for ((part, amount) in def.dangle) {
            val d = hand.dangles[part] ?: floatArrayOf(target * amount, 0.0f, 0.0f).also { hand.dangles[part] = it }
            d[2] = Math.max(-85.0f, Math.min(85.0f, target * amount))
            val clip = hand.pose.parts[part]
            hand.pose.parts[part] = if (clip == null) {
                floatArrayOf(d[0], 0.0f, 1.0f, 1.0f)
            } else {
                floatArrayOf(clip[0] + d[0], clip[1], clip[2], clip[3])
            }
        }
    }

    private fun eye(hand: Hand, def: WeaponDef, mirrored: Boolean) {
        val e = def.eye ?: return
        weapon.transform(e.at[0], e.at[1], e.at[2], eyeAt)
        val far = lookFar
        var lx = far * Math.tan(Math.toRadians(Math.max(-22.0f, Math.min(22.0f, turnYaw * 0.06f)).toDouble())).toFloat()
        val ly = -far * Math.tan(Math.toRadians(Math.max(-16.0f, Math.min(16.0f, turnPitch * 0.06f)).toDouble())).toFloat()
        if (mirrored) lx = -lx
        hand.eye.update(
            hand.lastDt, toModel(lx - eyeAt[0], ly - eyeAt[1], -far - eyeAt[2], eyeLook),
            toModel(-eyeAt[0], -eyeAt[1], -eyeAt[2], eyeHolder), !hand.guarding, e.pixels,
        )
        hand.eye.poses(e, hand.pose.parts)
    }

    private fun toModel(x: Float, y: Float, z: Float, out: FloatArray): FloatArray {
        val mx = weapon.m[0] * x + weapon.m[1] * y + weapon.m[2] * z
        val my = weapon.m[4] * x + weapon.m[5] * y + weapon.m[6] * z
        val mz = weapon.m[8] * x + weapon.m[9] * y + weapon.m[10] * z
        val l = Math.sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()
        if (l < 1.0E-6f) {
            out[0] = 0.0f
            out[1] = 0.0f
            out[2] = 1.0f
        } else {
            out[0] = mx / l
            out[1] = my / l
            out[2] = mz / l
        }
        return out
    }

    private fun turning(p: EntityPlayerSP, pt: Float, dt: Float) {
        val yaw = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt
        val pitch = p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt
        if (!turnFresh && dt > 0.0f) {
            val k = 1.0f - Math.exp((-dt / 0.08f).toDouble()).toFloat()
            turnYaw += (MathHelper.wrapAngleTo180_float(yaw - lastYaw) / dt - turnYaw) * k
            turnPitch += ((pitch - lastPitch) / dt - turnPitch) * k
        }
        turnFresh = false
        lastYaw = yaw
        lastPitch = pitch
        val hit = Minecraft.getMinecraft().objectMouseOver
        lookFar = if (hit != null && hit.hitVec != null && hit.typeOfHit != MovingObjectPosition.MovingObjectType.MISS) {
            Math.max(1.5f, Math.min(20.0f, hit.hitVec.distanceTo(p.getPositionEyes(pt)).toFloat()))
        } else {
            20.0f
        }
    }

    private fun emptyHandShare(pose: Pose, m: Motion): Float = when (module.emptyHand.get()) {
        WeaponOptions.EmptyHand.OFF -> 0.0f
        WeaponOptions.EmptyHand.ALWAYS -> 1.0f
        else -> Math.max(pose.lShow, m.sprintHand)
    }

    private fun arm(b: Body, rightArm: Boolean, at: FloatArray, handle: FloatArray, shoulder: FloatArray, scale: Float, mirrored: Boolean, leftAnchored: Boolean, exact: Boolean = false) {
        val slim = b.slim
        val drawRight = rightArm != mirrored
        val it = fp.addArm(slim, drawRight, if (drawRight) b.sleeveRight else b.sleeveLeft, leftAnchored, false) ?: return
        if (mirrored) {
            val a = floatArrayOf(-at[0], at[1], at[2])
            val hh = floatArrayOf(-handle[0], handle[1], handle[2])
            val sh = floatArrayOf(-shoulder[0], shoulder[1], shoulder[2])
            Rig.arm(a, hh, sh, slim, drawRight, scale, exact, it.matrix)
        } else {
            Rig.arm(at, handle, shoulder, slim, drawRight, scale, exact, it.matrix)
        }
    }

    private fun drawVanillaLeft(mc: Minecraft, player: EntityPlayerSP?, stack: ItemStack, mirrored: Boolean, pt: Float) {
        GlStateManager.pushMatrix()
        try {
            if (mirrored) {
                GlStateManager.scale(-1.0f, 1.0f, 1.0f)
                GL11.glFrontFace(2304)
            }
            if (player != null) {
                val pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * pt
                val yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * pt
                GlStateManager.pushMatrix()
                GlStateManager.rotate(pitch, 1.0f, 0.0f, 0.0f)
                GlStateManager.rotate(yaw, 0.0f, 1.0f, 0.0f)
                RenderHelper.enableStandardItemLighting()
                GlStateManager.popMatrix()
                val light = mc.theWorld.getCombinedLight(BlockPos(player.posX, player.posY + player.getEyeHeight().toDouble(), player.posZ), 0)
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (light and 0xFFFF).toFloat(), (light shr 16).toFloat())
            } else {
                RenderHelper.enableStandardItemLighting()
            }
            GlStateManager.enableRescaleNormal()
            val s = if (vanillaLeftSwing < 0.0f) 0.0f else vanillaLeftSwing
            val root = MathHelper.sqrt_float(s)
            val pi = Math.PI.toFloat()
            GlStateManager.translate(-0.4f * MathHelper.sin(root * pi), 0.2f * MathHelper.sin(root * pi * 2.0f), -0.2f * MathHelper.sin(s * pi))
            GlStateManager.translate(0.61f, -0.56f, -0.72f)
            GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f)
            val f = MathHelper.sin(s * s * pi)
            val f1 = MathHelper.sin(root * pi)
            GlStateManager.rotate(f * -20.0f, 0.0f, 1.0f, 0.0f)
            GlStateManager.rotate(f1 * -20.0f, 0.0f, 0.0f, 1.0f)
            GlStateManager.rotate(f1 * -80.0f, 1.0f, 0.0f, 0.0f)
            GlStateManager.scale(0.4f, 0.4f, 0.4f)
            if (player != null) {
                mc.getItemRenderer().renderItem(player, stack, ItemCameraTransforms.TransformType.FIRST_PERSON)
            } else {
                mc.getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIRST_PERSON)
            }
        } finally {
            GL11.glFrontFace(2305)
            GlStateManager.disableRescaleNormal()
            RenderHelper.disableStandardItemLighting()
            GlStateManager.popMatrix()
        }
    }

    inner class Hand(@JvmField val left: Boolean) {
        @JvmField var def: WeaponDef? = null
        @JvmField var settings: WeaponSettings? = null
        @JvmField val anim = Animator()
        @JvmField val motion = Motion()
        @JvmField val pose = Pose()
        @JvmField val bow = BowDraw()
        @JvmField var previewUse = 0.0f
        internal var swingCount = 0
        internal var lastSwing: Clip? = null
        private var dualGuard = false
        internal val dangles = HashMap<String, FloatArray>()
        @JvmField val engine = Engine()
        internal var smoke = 0.0f
        internal var wisp = 0.0f
        internal var newSwing = false
        internal var ignite = false
        internal var emberBurst = false
        internal var dust = false
        internal var leaves = 0
        @JvmField val eye = EyeMotion()
        internal var partsDue = false
        internal var guarding = false
        internal var lastDt = 0.0f
        internal var moteClock = 0.0f
        internal var glintClock = 0.0f
        internal var arcLeft = 0.0f
        internal var arcWait = 0.5f
        internal var arcClock = 0.0f
        internal var hitFlash = 0.0f
        internal var zap = 0.0f
        internal var arcSeed = 0
        internal var arcSparks = false
        internal var arcFlicker = 0.0f
        internal var arcJitter = 0.0f
        internal var heatKick = 0.0f
        internal var heatFlush = 0.0f
        internal var heat = 0.0f
        internal val past = arrayOf(Mat4(), Mat4(), Mat4())
        internal var pastCount = 0
        internal var pastAt = 0L
        internal var blur = 0.0f
        internal val ghostAlpha = FloatArray(3)
        internal var ghosts = 0
        internal var ghostAssets: WeaponAssets? = null
        internal var ghostMirrored = false
        internal val ghostLook = WeaponRenderer.Look()
        private var shownPixel = false
        private var switchFrom = false
        private var styleDef: WeaponDef? = null
        private var switchStart = -1L

        init {
            anim.events = Animator.Events { _, event -> onEvent(this, event) }
        }

        constructor() : this(false)

        fun styleShown(d: WeaponDef, want: Boolean, animate: Boolean): Boolean {
            val now = nanos()
            if (d !== styleDef) {
                styleDef = d
                shownPixel = want
                switchStart = -1L
                return want
            }
            if (want != shownPixel) {
                if (animate) {
                    val onScreen = if (switchStart >= 0L && now - switchStart < 125000000L) switchFrom else shownPixel
                    if (onScreen != want) {
                        switchStart = now
                        switchFrom = onScreen
                    }
                }
                shownPixel = want
            }
            if (switchStart >= 0L) {
                val t = now - switchStart
                if (t >= SWITCH_NANOS) {
                    switchStart = -1L
                    return want
                }
                return if (t < 125000000L) switchFrom else want
            }
            return want
        }

        fun mosaic(): Float {
            if (switchStart < 0L) return 0.0f
            val t = Math.min(1.0f, (nanos() - switchStart).toFloat() / 2.5E8f)
            val k = if (t < 0.5f) t * 2.0f else (1.0f - t) * 2.0f
            return k * k * (3.0f - 2.0f * k)
        }

        fun hit() {
            val d = def
            if (d != null && (d.arcs != null || d.flareOnHit)) {
                hitFlash = 1.0f
                arcSparks = d.arcs != null
            }
        }

        fun stepDangles(dt: Float) {
            val def = def ?: return
            if (def.dangle.isEmpty()) return
            val n = Math.max(1, Math.ceil((dt / 0.01f).toDouble()).toInt())
            val h = dt / n.toFloat()
            for ((key, _) in def.dangle) {
                val d = dangles[key] ?: continue
                for (i in 0 until n) {
                    val acc = -70.0f * (d[0] - d[2]) - 0.44f * Math.sqrt(70.0).toFloat() * d[1]
                    d[1] += acc * h
                    d[0] += d[1] * h
                }
                d[0] = Math.max(-85.0f, Math.min(85.0f, d[0]))
            }
        }

        fun set(d: WeaponDef, s: WeaponSettings, dual: Boolean) {
            if (d !== def || dual != dualGuard) {
                if (d !== def) {
                    anim.reset()
                    motion.reset()
                    eye.reset()
                }
                def = d
                dualGuard = dual
                val set = d.animations
                val g = if (dual) module.clips.find("dual_guard", d.id, set) else null
                anim.setGuard(g ?: module.clips.find("guard", d.id, set))
            }
            settings = s
        }

        fun set(d: WeaponDef, s: WeaponSettings) {
            set(d, s, false)
        }
    }

    class Body {
        @JvmField var slim = false
        @JvmField var sleeveRight = true
        @JvmField var sleeveLeft = true
        @JvmField var held: ItemStack? = null
        @JvmField var walked = 0.0f
        @JvmField var pitch = 0.0f

        fun of(p: AbstractClientPlayer): Body {
            slim = p.getSkinType() == "slim"
            sleeveRight = FirstPersonRenderer.sleeve(p, true)
            sleeveLeft = FirstPersonRenderer.sleeve(p, false)
            held = p.getHeldItem()
            walked = p.distanceWalkedModified
            pitch = p.rotationPitch
            return this
        }
    }

    companion object {
        @JvmField val SHOULDER_R = floatArrayOf(1.4f, -1.2f, -0.2f)
        @JvmField val SHOULDER_L = floatArrayOf(-1.4f, -1.2f, -0.2f)
        @JvmField val EMPTY_FIST = floatArrayOf(-0.5f, -0.5f, -0.78f)
        @JvmField val EMPTY_HANDLE = floatArrayOf(0.62f, 0.3f, -0.72f)
        private const val DUAL_OUT = 0.05f
        private const val DUAL_DOWN = 0.04f
        private const val SWITCH_NANOS = 250000000L
        @JvmField var testHold: WeaponDef.Hold? = null
        @JvmField var testShoulder: FloatArray? = null
        @JvmField var testBlocking = false
        @JvmField var testArcs = false
        @JvmField var lastFlareForTest = 0.0f

        @JvmStatic
        fun armSwingTicks(p: EntityPlayerSP): Int {
            if (p.isPotionActive(Potion.digSpeed)) return 6 - (1 + p.getActivePotionEffect(Potion.digSpeed).getAmplifier())
            if (p.isPotionActive(Potion.digSlowdown)) return 6 + (1 + p.getActivePotionEffect(Potion.digSlowdown).getAmplifier()) * 2
            return 6
        }

        private fun heat(hand: Hand, def: WeaponDef, pose: Pose) {
            if (def.heatIdle <= 0.0f) {
                hand.heat = 0.0f
                return
            }
            val dt = hand.lastDt
            hand.heatFlush += (hand.heatKick - hand.heatFlush) * (1.0f - Math.exp((-dt * 30.0f).toDouble()).toFloat())
            hand.heatKick *= Math.exp((-dt * 2.2f).toDouble()).toFloat()
            val idle = def.heatIdle
            val f = pose.flare
            val h = if (f >= 0.0f) idle + (1.0f - idle) * Math.min(1.0f, f) else idle * Math.max(0.0f, 1.0f + f)
            val target = Math.max(0.0f, Math.min(1.0f, h + def.heatSwing * hand.heatFlush))
            hand.heat = if (calm()) hand.heat + (target - hand.heat) * (1.0f - Math.exp((-dt * 5.0f).toDouble()).toFloat()) else target
        }

        private fun retract(hand: Hand, def: WeaponDef, pose: Pose) {
            val leave = hand.anim.leaveProgress()
            if (def.extend == null || leave < 0.0f) return
            val k = Math.max(0.001f, 1.0f - leave * 1.8f)
            val e = pose.parts[def.extend]
            if (e == null) {
                pose.parts[def.extend] = floatArrayOf(0.0f, 0.0f, k, 1.0f)
            } else {
                e[2] = Math.min(e[2], k)
            }
        }

        private fun calm(): Boolean = Core.instance?.isReduceFlashing == true

        private fun mix(a: Int, b: Int, k: Float): Int {
            val r = Math.round(((a shr 16) and 0xFF).toFloat() * (1.0f - k) + ((b shr 16) and 0xFF).toFloat() * k)
            val g = Math.round(((a shr 8) and 0xFF).toFloat() * (1.0f - k) + ((b shr 8) and 0xFF).toFloat() * k)
            val bl = Math.round((a and 0xFF).toFloat() * (1.0f - k) + (b and 0xFF).toFloat() * k)
            return (r shl 16) or (g shl 8) or bl
        }

        private fun sizeFirst(s: WeaponSettings): Float = s.sizeFirst?.getFloat() ?: 1.0f

        private fun holdFor(def: WeaponDef, dual: Boolean): WeaponDef.Hold =
            testHold ?: (if (dual && def.dualHold != null) def.dualHold else def.firstPerson)

        @JvmStatic
        fun hold(def: WeaponDef, s: WeaponSettings, dual: Boolean, pos: FloatArray, tip: FloatArray, edge: FloatArray) {
            val hold = holdFor(def, dual)
            val o = placement(s)
            pos[0] = hold.pos[0] + o[0]
            pos[1] = hold.pos[1] + o[1]
            pos[2] = hold.pos[2] + o[2]
            System.arraycopy(hold.tip, 0, tip, 0, 3)
            System.arraycopy(hold.edge, 0, edge, 0, 3)
            val rp = o[3]
            val ry = o[4]
            val rr = o[5]
            if (rp != 0.0f || ry != 0.0f || rr != 0.0f) {
                val r = Mat4()
                r.rotate(ry, 0.0f, 1.0f, 0.0f).rotate(rp, 1.0f, 0.0f, 0.0f)
                val t = FloatArray(3)
                Mat4.normalize(tip)
                val roll = Mat4().rotate(rr, tip[0], tip[1], tip[2])
                roll.direction(edge[0], edge[1], edge[2], t)
                System.arraycopy(t, 0, edge, 0, 3)
                r.direction(tip[0], tip[1], tip[2], t)
                System.arraycopy(t, 0, tip, 0, 3)
                r.direction(edge[0], edge[1], edge[2], t)
                System.arraycopy(t, 0, edge, 0, 3)
            }
        }

        @JvmStatic
        fun aimBow(def: WeaponDef, hold: WeaponDef.Hold, k: Float, pos: FloatArray, tip: FloatArray, edge: FloatArray) {
            if (k <= 0.0f) return
            val aim = def.bow?.aim ?: return
            for (i in 0 until 3) {
                pos[i] += (aim.pos[i] - hold.pos[i]) * k
                tip[i] += (aim.tip[i] - tip[i]) * k
                edge[i] += (aim.edge[i] - edge[i]) * k
            }
        }

        @JvmStatic
        fun bowHand(def: WeaponDef, d: BowDraw, onString: Float, pull: Float, out: FloatArray) {
            val b = def.bow ?: return
            val on = Math.max(d.handOn(), Math.min(1.0f, onString))
            val dip = d.dip()
            val nx = b.nock[0] - b.draw * Math.max(0.0f, pull)
            val ny = b.nock[1]
            val nz = b.nock[2]
            val rx = b.nock[0] + b.rest[0]
            val ry = b.nock[1] + b.rest[1]
            val rz = b.nock[2] + b.rest[2]
            out[0] = rx + (nx - rx) * on + 0.04f * dip
            out[1] = ry + (ny - ry) * on - 0.2f * dip
            out[2] = rz + (nz - rz) * on + 0.06f * dip
        }

        @JvmStatic
        fun placement(s: WeaponSettings): FloatArray = when (s.placement.get()) {
            WeaponOptions.Placement.MINIMAL -> floatArrayOf(0.04f, -0.07f, -0.05f, -4.0f, 0.0f, 0.0f, 0.82f)
            WeaponOptions.Placement.CENTERED -> floatArrayOf(-0.14f, 0.02f, 0.0f, 0.0f, 8.0f, 0.0f, 1.0f)
            WeaponOptions.Placement.CUSTOM -> floatArrayOf(s.offsetX.getFloat(), s.offsetY.getFloat(), s.offsetZ.getFloat(), s.pitch.getFloat(), s.yaw.getFloat(), s.roll.getFloat(), s.size.getFloat())
            else -> floatArrayOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f)
        }

        @JvmStatic
        fun placementScale(s: WeaponSettings): Float = placement(s)[6]
    }
}
