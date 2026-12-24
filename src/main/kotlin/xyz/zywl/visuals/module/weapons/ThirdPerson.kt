/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.WeakHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.model.ModelRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RenderPlayer
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import net.minecraft.util.MathHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.render.GlSave

internal class ThirdPerson(
    private val module: WeaponsModule,
    private val renderer: WeaponRenderer,
) {
    private val light = WeaponLight()
    private val save = GlSave()
    private val fist = Mat4()
    private val weapon = Mat4()
    private val arm = Mat4()
    private val tmp = Mat4()
    private val v = FloatArray(4)
    private val d = FloatArray(3)
    private val y = FloatArray(3)
    private val x = FloatArray(3)
    private val z = FloatArray(3)
    private var inCopy = false
    private val eyePoses = HashMap<String, FloatArray>()
    private val eyePixel = FloatArray(4)
    private val eyeDir = FloatArray(3)
    private val chains = WeakHashMap<Entity, FloatArray>()
    private var posedBowPull = -1.0f
    private var posedBowFor: Entity? = null
    private val bowPx = Mat4()
    private val armTurn = Mat4()
    private val nock = FloatArray(4)
    private val arrowV = FloatArray(3)
    private val lookV = FloatArray(3)
    private val bowTip = FloatArray(3)
    private val bowEdge = FloatArray(3)
    private val aimV = FloatArray(3)
    private val stance = Mat4()
    private val turn = Mat4()
    private var stanceDef: WeaponDef? = null
    private val tipV = FloatArray(3)
    private val edgeV = FloatArray(3)
    private val grip = FloatArray(4)

    fun weaponOf(entity: Entity?): WeaponDef? {
        val p = entity as? EntityPlayer ?: return null
        val mc = Minecraft.getMinecraft()
        if (p !== mc.thePlayer &&
            (!module.otherPlayers.get() || mc.getRenderViewEntity() == null ||
                p.getDistanceSqToEntity(mc.getRenderViewEntity()) > module.otherDistance.get() * module.otherDistance.get())
        ) return null
        val held = p.getHeldItem() ?: return null
        val def = module.weaponFor(held)
        return if (p.isUsingItem() && WeaponsModule.ownUseAnimation(held, def)) null else def
    }

    private fun eyeOf(look: WeaponRenderer.Look, def: WeaponDef, player: AbstractClientPlayer, pt: Float) {
        val eye = def.eye ?: return
        val head = player.prevRotationYawHead + (player.rotationYawHead - player.prevRotationYawHead) * pt
        val body = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * pt
        val yaw = Math.toRadians(MathHelper.wrapAngleTo180_float(head - body).toDouble()).toFloat()
        val pitch = Math.toRadians((player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * pt).toDouble()).toFloat()
        val bx = -MathHelper.cos(pitch) * MathHelper.sin(yaw)
        val by = MathHelper.sin(pitch)
        val bz = -MathHelper.cos(pitch) * MathHelper.cos(yaw)
        val mx = weapon.m[0] * bx + weapon.m[1] * by + weapon.m[2] * bz
        val my = weapon.m[4] * bx + weapon.m[5] * by + weapon.m[6] * bz
        val mz = weapon.m[8] * bx + weapon.m[9] * by + weapon.m[10] * bz
        val l = Math.sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()
        eyeDir[0] = if (l < 1.0E-6f) 0.0f else mx / l
        eyeDir[1] = if (l < 1.0E-6f) 0.0f else my / l
        eyeDir[2] = if (l < 1.0E-6f) 1.0f else mz / l
        eyePoses.clear()
        EyeMotion.still(eye, eyeDir, module.time().toDouble(), player.getEntityId() * 31, eyePoses, eyePixel)
        look.poses = eyePoses
        look.eye = eyePixel
    }

    private fun chainPhase(p: EntityPlayer): Float {
        val now = module.time()
        val c = chains[p] ?: floatArrayOf(p.getEntityId().toFloat() * 0.37f % 1.0f, 0.0f, now).also { chains[p] = it }
        val dt = Math.max(0.0f, Math.min(0.1f, now - c[2]))
        c[2] = now
        c[1] = if (p.isSwingInProgress) 1.0f else Math.max(0.0f, c[1] - dt / 0.6f)
        c[0] = (c[0] + (0.12f + 4.48f * c[1]) * dt) % 1000.0f
        return c[0]
    }

    private fun dual(def: WeaponDef?): Boolean = def != null && module.dualWield.get() && !def.twoHanded

    fun pose(model: ModelBiped, entity: Entity?, limbSwing: Float, limbSwingAmount: Float, ageInTicks: Float) {
        val def = weaponOf(entity) ?: return
        val p = entity as AbstractClientPlayer
        val me = p === Minecraft.getMinecraft().thePlayer
        val inspect = if (me && module.inspecting3p()) module.inspectWeight3p() else 0.0f
        val bowPull = if (def.isBow()) bowPull(p, ageInTicks - Math.floor(ageInTicks.toDouble()).toFloat()) else -1.0f
        poseArms(model, def, model.heldItemRight == 3, p.isSprinting(), dual(def), p.getSkinType() == "slim", limbSwing, limbSwingAmount, inspect, bowPull)
        posedBowFor = entity
    }

    fun poseArms(
        model: ModelBiped, def: WeaponDef, blocking: Boolean, sprint: Boolean, dual: Boolean, slim: Boolean,
        limbSwing: Float, limbSwingAmount: Float, inspect: Float, bowPull: Float,
    ) {
        val vanilla = def.isVanilla()
        val r = model.bipedRightArm
        val l = model.bipedLeftArm
        posedBowPull = -1.0f
        if (def.isBow()) {
            bowArms(model, def, slim, bowPull, sprint, limbSwing, limbSwingAmount)
        } else if (!vanilla) {
            if (def.twoHanded) {
                stance(model, def, slim, blocking, sprint, model.swingProgress, limbSwing, limbSwingAmount, inspect)
            } else {
                r.rotateAngleX -= 0.12f
                if (blocking) r.rotateAngleY = -0.55f
                if (inspect > 0.0f) {
                    r.rotateAngleX += (-1.15f - r.rotateAngleX) * inspect
                    r.rotateAngleY += (-0.35f - r.rotateAngleY) * inspect
                }
            }
        }
        if (dual) l.rotateAngleX = l.rotateAngleX * 0.5f - 0.31415927f - 0.12f
        if (model is ModelPlayer) {
            ModelBase.copyModelAngles(r, model.bipedRightArmwear)
            ModelBase.copyModelAngles(l, model.bipedLeftArmwear)
        }
    }

    fun copyPose(armor: ModelBiped, entity: Entity?) {
        if (weaponOf(entity) == null) return
        val r: Render<out Entity>? = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject<Entity>(entity)
        if (r !is RenderPlayer) return
        val main = r.getMainModel()
        ModelBase.copyModelAngles(main.bipedRightArm, armor.bipedRightArm)
        ModelBase.copyModelAngles(main.bipedLeftArm, armor.bipedLeftArm)
        armor.bipedBody.rotateAngleY = main.bipedBody.rotateAngleY
    }

    private fun bowArms(model: ModelBiped, def: WeaponDef, slim: Boolean, pull: Float, sprint: Boolean, limbSwing: Float, limbSwingAmount: Float) {
        val bow = def.bow ?: return
        val r = model.bipedRightArm
        val l = model.bipedLeftArm
        val head = model.bipedHead
        if (model.aimedBow) {
            val aimX = -1.5707964f + head.rotateAngleX
            r.rotateAngleX = MathHelper.cos(limbSwing * 0.6662f + PI) * limbSwingAmount * 0.5f - 0.31415927f + (r.rotateAngleX - aimX)
            l.rotateAngleX = MathHelper.cos(limbSwing * 0.6662f) * limbSwingAmount + (l.rotateAngleX - aimX)
            r.rotateAngleY = 0.0f
            l.rotateAngleY = 0.0f
        }
        l.rotateAngleX = l.rotateAngleX * 0.5f - 0.31415927f * (if (sprint) 0.3f else 1.0f)
        val k = bowAim(pull)
        if (k <= 0.0f) return
        val lx = -1.5707964f + head.rotateAngleX
        val ly = BOW_ARM_IN + head.rotateAngleY
        l.rotateAngleX += (lx - l.rotateAngleX) * k
        l.rotateAngleY += (ly - l.rotateAngleY) * k
        l.rotateAngleZ += (0.0f - l.rotateAngleZ) * k
        bowMatrix(model, def, module.settingsOf(def), slim, k, bowPx)
        bowPx.transform(bow.nock[0], bow.nock[1], bow.nock[2], nock)
        bowPx.direction(1.0f, 0.0f, 0.0f, arrowV)
        lookOf(head, lookV)
        val along = Mat4.dot(arrowV, lookV) * bow.draw
        val front = nock[0] * lookV[0] + nock[1] * lookV[1] + nock[2] * lookV[2]
        val shown = if (along > 0.5f) Math.max(0.0f, Math.min(Math.max(0.0f, pull), (front - NOCK_FRONT) / along)) else 0.0f
        posedBowPull = shown
        val back = bow.draw * shown
        val nx = nock[0] - arrowV[0] * back
        val ny = nock[1] - arrowV[1] * back
        val nz = nock[2] - arrowV[2] * back
        val ax = r.rotateAngleX
        val ay = r.rotateAngleY
        val az = r.rotateAngleZ
        val sx = r.rotationPointX
        val sy = r.rotationPointY
        val sz = r.rotationPointZ
        reach(r, true, slim, sx, sy, sz, nx, ny, nz)
        r.rotateAngleX = ax + (r.rotateAngleX - ax) * k
        r.rotateAngleY = ay + MathHelper.wrapAngleTo180_float(Math.toDegrees((r.rotateAngleY - ay).toDouble()).toFloat()) / 180.0f * PI * k
        r.rotateAngleZ = az + (r.rotateAngleZ - az) * k
        r.rotationPointX = sx + (r.rotationPointX - sx) * k
        r.rotationPointY = sy + (r.rotationPointY - sy) * k
        r.rotationPointZ = sz + (r.rotationPointZ - sz) * k
    }

    private fun bowMatrix(model: ModelBiped, def: WeaponDef, s: WeaponSettings, slim: Boolean, aim: Float, out: Mat4) {
        armMatrix(model.bipedLeftArm, out)
        if (model.isSneak) out.translate(0.0f, 3.25f, 0.0f)
        out.scale(16.0f, 16.0f, 16.0f)
        placeBow(model, def, s, slim, aim)
        out.mul(weapon)
    }

    private fun stance(
        model: ModelBiped, def: WeaponDef, slim: Boolean, blocking: Boolean, sprint: Boolean, swing: Float,
        limbSwing: Float, limbSwingAmount: Float, inspect: Float,
    ) {
        val s = module.settingsOf(def)
        val hold = def.thirdPerson
        System.arraycopy(hold.tip, 0, tipV, 0, 3)
        System.arraycopy(hold.edge, 0, edgeV, 0, 3)
        var fx = RIGHT_FIST_2H[0] + hold.pos[0] * 16.0f
        var fy = RIGHT_FIST_2H[1] + hold.pos[1] * 16.0f
        var fz = RIGHT_FIST_2H[2] + hold.pos[2] * 16.0f
        var twist = Math.toRadians(hold.twist.toDouble()).toFloat()
        val onShoulder = hold.shoulderRest && !blocking
        if (onShoulder) twist = 0.0f
        if (blocking) {
            set(tipV, 1.0f, -0.2f, -0.28f)
            set(edgeV, 0.12f, -0.72f, 0.68f)
            fx = -3.4f
            fy = 4.8f
            fz = -7.6f
            twist *= 0.5f
        } else if (sprint && !onShoulder) {
            set(tipV, 0.42f, -0.3f, -0.86f)
            set(edgeV, 0.0f, 0.95f, -0.3f)
            fx = -2.6f
            fy = 8.8f
            fz = -5.4f
            twist *= 0.6f
        }
        if (model.isSneak) {
            fy += 1.2f
            fz -= 1.2f
        }
        fy += MathHelper.cos(limbSwing * 0.6662f * 2.0f) * 0.35f * limbSwingAmount
        if (inspect > 0.0f) {
            fx += (-1.6f - fx) * inspect
            fy += (3.6f - fy) * inspect
            fz += (-6.8f - fz) * inspect
            tipV[0] += (0.3f - tipV[0]) * inspect
            tipV[1] += (-0.92f - tipV[1]) * inspect
            tipV[2] += (-0.25f - tipV[2]) * inspect
        }
        var pitch = 0.0f
        var yaw = 0.0f
        if (swing > 0.0f) {
            val wind = smooth01(swing / 0.25f)
            val strike = smooth01((swing - 0.22f) / 0.3f)
            val back = smooth01((swing - 0.55f) / 0.45f)
            pitch = -0.75f * wind + 1.5f * strike - 0.75f * back
            yaw = -0.45f * (strike - back)
            twist += 0.3f * (strike - back)
        }
        val sy = shoulderY(slim)
        stance.identity()
        if (pitch != 0.0f || yaw != 0.0f) {
            stance.translate(0.0f, sy, 0.0f)
            stance.rotate(Math.toDegrees(yaw.toDouble()).toFloat(), 0.0f, 1.0f, 0.0f)
            stance.rotate(Math.toDegrees(pitch.toDouble()).toFloat(), 1.0f, 0.0f, 0.0f)
            stance.translate(0.0f, -sy, 0.0f)
        }
        stance.translate(fx, fy, fz)
        Rig.basis(tipV, edgeV, y, x, z)
        turn.frame(x, y, z, 0.0f, 0.0f, 0.0f)
        stance.mul(turn)
        Rig.gripToFist(def.right, 16.0f * tpScale(def, s), stance)
        stanceDef = def
        model.bipedBody.rotateAngleY = twist
        val c = MathHelper.cos(twist) * 5.0f
        val sn = MathHelper.sin(twist) * 5.0f
        stance.transform(def.right.x, def.right.y, def.right.z, grip)
        reach(model.bipedRightArm, true, slim, -c, sy, sn, grip[0], grip[1], grip[2])
        val mx = v[0] - grip[0]
        val my = v[1] - grip[1]
        val mz = v[2] - grip[2]
        if (mx != 0.0f || my != 0.0f || mz != 0.0f) {
            tmp.identity().translate(mx, my, mz)
            stance.premul(tmp)
        }
        if (def.left != null && (!onShoulder || inspect > 0.5f)) {
            stance.transform(def.left.x, def.left.y, def.left.z, grip)
            reach(model.bipedLeftArm, false, slim, c, sy, -sn, grip[0], grip[1], grip[2])
        }
    }

    private fun reach(part: ModelRenderer, right: Boolean, slim: Boolean, sx: Float, sy: Float, sz: Float, tx: Float, ty: Float, tz: Float) {
        part.rotationPointX = sx
        part.rotationPointY = sy
        part.rotationPointZ = sz
        d[0] = tx - sx
        d[1] = ty - sy
        d[2] = tz - sz
        Mat4.normalize(d)
        val ax = -Math.acos(Math.max(-1.0f, Math.min(1.0f, d[1])).toDouble()).toFloat()
        val sa = MathHelper.sin(ax)
        val ay = if (Math.abs(sa) < 1.0E-4f) 0.0f else Math.atan2((d[0] / sa).toDouble(), (d[2] / sa).toDouble()).toFloat()
        part.rotateAngleX = ax
        part.rotateAngleY = ay
        part.rotateAngleZ = 0.0f
        armMatrix(part, arm)
        arm.transform(ArmRenderer.fistX(slim, right), 8.0f, 0.0f, v)
        var mx = tx - v[0]
        var my = ty - v[1]
        var mz = tz - v[2]
        val m = Math.sqrt((mx * mx + my * my + mz * mz).toDouble()).toFloat()
        if (m > SLACK) {
            val k = SLACK / m
            mx *= k
            my *= k
            mz *= k
        }
        part.rotationPointX += mx
        part.rotationPointY += my
        part.rotationPointZ += mz
        v[0] += mx
        v[1] += my
        v[2] += mz
    }

    private fun stanceMatrix(def: WeaponDef, sneaking: Boolean, out: Mat4): Boolean {
        if (stanceDef !== def) return false
        out.identity()
        if (sneaking) out.translate(0.0f, 0.2f, 0.0f)
        out.scale(0.0625f, 0.0625f, 0.0625f)
        out.mul(stance)
        return true
    }

    private fun fistMatrix(def: WeaponDef, slim: Boolean, right: Boolean, blocks: Boolean, arm: Mat4, out: Mat4) {
        val hold = def.thirdPerson
        val unit = if (blocks) 0.0625f else 1.0f
        out.set(arm)
        out.translate((ArmRenderer.fistX(slim, right) + hold.pos[0] * 16.0f) * unit, (8.0f + hold.pos[1] * 16.0f) * unit, hold.pos[2] * 16.0f * unit)
        Rig.basis(hold.tip, hold.edge, y, x, z)
        tmp.frame(x, y, z, 0.0f, 0.0f, 0.0f)
        out.mul(tmp)
    }

    private fun tpScale(def: WeaponDef, s: WeaponSettings?): Float =
        def.thirdPerson.scale * (s?.sizeThird?.getFloat() ?: 1.0f)

    fun drawHeld(model: ModelBiped, entity: EntityLivingBase?, pt: Float): Boolean {
        val def = weaponOf(entity) ?: return false
        if (def.isVanilla()) return false
        val a = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
        a.request(module.textureSize())
        if (!a.ready()) return false
        val timing = WeaponsModule.timingForTest
        val started = if (timing) System.nanoTime() else 0L
        val player = entity as AbstractClientPlayer
        drawWeapon(model, player, def, a, pt, !def.isBow())
        if (timing) WeaponsModule.noteThirdPerson(System.nanoTime() - started)
        if (dual(def)) {
            val left = module.leftWeaponOf(def)
            if (left != null && !left.isVanilla()) {
                val la = WeaponAssets.of(left, WeaponAssets.Tier.FULL)
                la.request(module.textureSize())
                if (la.ready()) drawWeapon(model, player, left, la, pt, false)
            }
        }
        return true
    }

    fun drawVanillaCopy(model: ModelBiped, entity: EntityLivingBase?) {
        if (inCopy || entity == null) return
        val def = weaponOf(entity) ?: return
        if (!def.isVanilla() || !dual(def)) return
        val stack = entity.getHeldItem() ?: return
        inCopy = true
        GlStateManager.pushMatrix()
        try {
            model.bipedLeftArm.postRender(0.0625f)
            GlStateManager.translate(0.0625f, 0.4375f, 0.0625f)
            if (entity.isSneaking()) GlStateManager.translate(0.0f, 0.203125f, 0.0f)
            GlStateManager.scale(-1.0f, 1.0f, 1.0f)
            GL11.glFrontFace(2304)
            Minecraft.getMinecraft().getItemRenderer().renderItem(entity, stack, ItemCameraTransforms.TransformType.THIRD_PERSON)
        } finally {
            GL11.glFrontFace(2305)
            GlStateManager.popMatrix()
            inCopy = false
        }
    }

    private fun beamProgram(): WeaponShader.Program? =
        if (WeaponsModule.simpleShading() || !renderer.shaders().supported()) null else renderer.shaders().beam()

    private fun drawWeapon(model: ModelBiped, player: AbstractClientPlayer, def: WeaponDef, a: WeaponAssets, pt: Float, right: Boolean) {
        val mc = Minecraft.getMinecraft()
        val s = module.settingsOf(def)
        val slim = player.getSkinType() == "slim"
        val me = player === mc.thePlayer
        val part = if (right) model.bipedRightArm else model.bipedLeftArm
        val viewer = mc.getRenderViewEntity()
        val dist = if (viewer == null) 0.0 else Math.sqrt(player.getDistanceSqToEntity(viewer))
        val near = module.lodDistance.getFloat().toDouble()
        var lod = if (dist < near) 0 else if (dist < near * 2.5) 1 else 2
        if (me && mc.gameSettings.thirdPersonView == 0) lod = 1
        GlStateManager.pushMatrix()
        save.saveQuick()
        val bowPull = if (def.isBow()) bowPull(player, pt) else -1.0f
        try {
            if (def.isBow()) {
                part.postRender(0.0625f)
                if (player.isSneaking()) GlStateManager.translate(0.0f, 0.203125f, 0.0f)
                placeBow(model, def, s, slim, bowAim(bowPull))
            } else if (!def.twoHanded || !stanceMatrix(def, player.isSneaking(), weapon)) {
                part.postRender(0.0625f)
                if (player.isSneaking()) GlStateManager.translate(0.0f, 0.203125f, 0.0f)
                placeWeapon(def, s, slim, right, if (me && right && module.inspecting3p()) module.inspectPose3p() else null)
            }
            GlStateManager.multMatrix(weapon.buffer())
            val look = WeaponRenderer.Look().set(s)
            look.finish = module.ruleFinish(player.getHeldItem(), def)
            look.pixel = module.pixelFor(player.getHeldItem(), def)
            look.enchant = module.enchantMode(player.getHeldItem())
            if (bowPull >= 0.0f) {
                look.bowPull = if (posedBowFor === player) Math.max(0.0f, posedBowPull) else bowPull
                look.bowBend = bowPull
                look.bowNocked = bowPull >= 0.06f
            }
            if (def.heatIdle > 0.0f) {
                look.heat = Math.min(1.0f, def.heatIdle + def.heatSwing * Math.sin(Math.PI * player.getSwingProgress(pt).toDouble()).toFloat())
            }
            if (def.engine) look.chainPhase = if (me) module.myChainPhase() else chainPhase(player)
            if (def.eye != null) eyeOf(look, def, player, pt)
            val mirrored = weapon.mirrored()
            if (WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null) {
                renderer.setTime(module.time())
                renderer.draw(a, Math.max(1, lod), look, WeaponRenderer.Mode.SIMPLE, mirrored)
            } else {
                var pitch = if (viewer == null) 0.0f else viewer.prevRotationPitch + (viewer.rotationPitch - viewer.prevRotationPitch) * pt
                var yaw = if (viewer == null) 0.0f else viewer.prevRotationYaw + (viewer.rotationYaw - viewer.prevRotationYaw) * pt
                if (mc.gameSettings.thirdPersonView == 2) {
                    yaw += 180.0f
                    pitch = -pitch
                }
                light.updateEntity(mc, player, pt, pitch, yaw)
                GlStateManager.disableLighting()
                GlStateManager.enableDepth()
                GlStateManager.depthMask(true)
                GlStateManager.disableCull()
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
                if (renderer.beginShaded(light, save.fog(), module.time())) {
                    renderer.draw(a, lod, look, WeaponRenderer.Mode.SHADED, mirrored)
                    renderer.endShaded()
                }
            }
            if (def.glow != null && module.softGlow(look)) {
                GL20.glUseProgram(0)
                WeaponFx.drawGlowHere(def, s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f, beamProgram())
            }
            if (def.arcs != null) {
                GL20.glUseProgram(0)
                WeaponFx.drawArcsHere(a.arcs(look.pixel), s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f, player.getEntityId() * 7 + (if (right) 0 else 3), beamProgram(), GameClock.millis())
            }
        } finally {
            save.restore()
            GlStateManager.popMatrix()
        }
    }

    fun drawWorldItem(entity: Entity, stack: ItemStack, frame: Boolean, pt: Float): Boolean {
        if (!module.dropped.get()) return false
        val def = module.weaponFor(stack) ?: return false
        if (def.isVanilla()) return false
        val a = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
        a.request(module.textureSize())
        if (!a.ready()) return false
        val mc = Minecraft.getMinecraft()
        val s = module.settingsOf(def)
        val viewer = mc.getRenderViewEntity()
        val dist = if (viewer == null) 0.0 else Math.sqrt(entity.getDistanceSqToEntity(viewer))
        val lod = if (dist < module.lodDistance.getFloat().toDouble()) 1 else 2
        val b = def.bounds
        val longest = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]))
        val k = 0.95f / Math.max(0.001f, longest)
        GlStateManager.pushMatrix()
        save.saveQuick()
        try {
            if (frame) GlStateManager.rotate(-45.0f, 0.0f, 0.0f, 1.0f)
            GlStateManager.scale(k, k, k)
            GlStateManager.translate(-(b[0] + b[3]) / 2.0f, -(b[1] + b[4]) / 2.0f, -(b[2] + b[5]) / 2.0f)
            val look = WeaponRenderer.Look().set(s)
            look.finish = module.ruleFinish(stack, def)
            look.pixel = module.pixelFor(stack, def)
            look.enchant = module.enchantMode(stack)
            if (WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null) {
                GlStateManager.enableLighting()
                renderer.setTime(module.time())
                renderer.draw(a, 2, look, WeaponRenderer.Mode.SIMPLE, false)
            } else {
                val pitch = if (viewer == null) 0.0f else viewer.prevRotationPitch + (viewer.rotationPitch - viewer.prevRotationPitch) * pt
                val yaw = if (viewer == null) 0.0f else viewer.prevRotationYaw + (viewer.rotationYaw - viewer.prevRotationYaw) * pt
                light.updateEntity(mc, entity, pt, pitch, yaw)
                GlStateManager.disableLighting()
                GlStateManager.enableDepth()
                GlStateManager.depthMask(true)
                GlStateManager.disableCull()
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
                if (renderer.beginShaded(light, save.fog(), module.time())) {
                    renderer.draw(a, lod, look, WeaponRenderer.Mode.SHADED, false)
                    renderer.endShaded()
                }
            }
            if (def.glow != null && module.softGlow(look)) {
                GL20.glUseProgram(0)
                WeaponFx.drawGlowHere(def, s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f, beamProgram())
            }
            if (def.arcs != null) {
                GL20.glUseProgram(0)
                WeaponFx.drawArcsHere(a.arcs(look.pixel), s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f, entity.getEntityId() * 13, beamProgram(), GameClock.millis())
            }
        } finally {
            save.restore()
            GlStateManager.popMatrix()
        }
        return true
    }

    private fun placeBow(model: ModelBiped, def: WeaponDef, s: WeaponSettings, slim: Boolean, aim: Float) {
        set(bowTip, 0.0f, -0.82f, -0.57f)
        set(bowEdge, 0.0f, 0.57f, -0.82f)
        if (aim > 0.0f) {
            val l = model.bipedLeftArm
            armTurn.identity()
            armTurn.rotate(Math.toDegrees(l.rotateAngleZ.toDouble()).toFloat(), 0.0f, 0.0f, 1.0f)
            armTurn.rotate(Math.toDegrees(l.rotateAngleY.toDouble()).toFloat(), 0.0f, 1.0f, 0.0f)
            armTurn.rotate(Math.toDegrees(l.rotateAngleX.toDouble()).toFloat(), 1.0f, 0.0f, 0.0f)
            lookOf(model.bipedHead, aimV)
            toArm(aimV)
            for (i in 0 until 3) bowEdge[i] += (aimV[i] - bowEdge[i]) * aim
            upOf(model.bipedHead, aimV)
            toArm(aimV)
            for (i in 0 until 3) bowTip[i] += (aimV[i] - bowTip[i]) * aim
        }
        val hold = def.thirdPerson
        fist.identity()
        fist.translate((ArmRenderer.fistX(slim, false) - hold.pos[0] * 16.0f) / 16.0f, (8.0f + hold.pos[1] * 16.0f + BOW_OUT * aim) / 16.0f, hold.pos[2])
        Rig.basis(bowTip, bowEdge, y, x, z)
        z[0] = -z[0]
        z[1] = -z[1]
        z[2] = -z[2]
        tmp.frame(x, y, z, 0.0f, 0.0f, 0.0f)
        fist.mul(tmp)
        weapon.set(fist)
        Rig.gripToFist(def.right, tpScale(def, s), weapon)
    }

    private fun toArm(v3: FloatArray) {
        val m = armTurn.m
        val a = m[0] * v3[0] + m[1] * v3[1] + m[2] * v3[2]
        val b = m[4] * v3[0] + m[5] * v3[1] + m[6] * v3[2]
        val c = m[8] * v3[0] + m[9] * v3[1] + m[10] * v3[2]
        v3[0] = a
        v3[1] = b
        v3[2] = c
    }

    private fun placeWeapon(def: WeaponDef, s: WeaponSettings, slim: Boolean, right: Boolean, pose: Pose?) {
        arm.identity()
        fistMatrix(def, slim, true, true, arm, fist)
        weapon.set(fist)
        if (pose != null) {
            weapon.translate(pose.wPos[0], pose.wPos[1], pose.wPos[2])
            weapon.rotate(pose.wRot)
        }
        Rig.gripToFist(def.right, tpScale(def, s), weapon)
        if (!right) {
            val cx = ArmRenderer.fistX(slim, true) / 16.0f
            weapon.m[12] -= cx
            val mirror = Mat4().scale(-1.0f, 1.0f, 1.0f)
            weapon.premul(mirror)
            weapon.mul(mirror)
            weapon.m[12] += ArmRenderer.fistX(slim, false) / 16.0f
        }
    }

    fun drawStudio(
        model: ModelBiped, def: WeaponDef, a: WeaponAssets, slim: Boolean, sneaking: Boolean,
        right: Boolean, studio: WeaponLight, time: Float, pixel: Boolean?, bowPull: Float,
    ) {
        val s = module.settingsOf(def)
        val part = if (right && !def.isBow()) model.bipedRightArm else model.bipedLeftArm
        GlStateManager.pushMatrix()
        try {
            if (def.isBow()) {
                part.postRender(0.0625f)
                if (sneaking) GlStateManager.translate(0.0f, 0.203125f, 0.0f)
                placeBow(model, def, s, slim, bowAim(bowPull))
            } else if (!def.twoHanded || !stanceMatrix(def, sneaking, weapon)) {
                part.postRender(0.0625f)
                if (sneaking) GlStateManager.translate(0.0f, 0.203125f, 0.0f)
                placeWeapon(def, s, slim, right, null)
            }
            GlStateManager.multMatrix(weapon.buffer())
            val look = WeaponRenderer.Look().set(s)
            look.chainPhase = time * 0.12f
            look.pixel = module.pixelOf(def, pixel)
            if (bowPull >= 0.0f) {
                look.bowPull = Math.max(0.0f, if (posedBowPull >= 0.0f) posedBowPull else bowPull)
                look.bowBend = bowPull
                look.bowNocked = bowPull >= 0.06f
            }
            val mirrored = weapon.mirrored()
            if (WeaponsModule.simpleShading() || !renderer.shaders().supported() || renderer.shaders().weapon() == null) {
                renderer.setTime(time)
                renderer.draw(a, 0, look, WeaponRenderer.Mode.SIMPLE, mirrored)
            } else {
                GlStateManager.disableLighting()
                GlStateManager.enableDepth()
                GlStateManager.depthMask(true)
                GlStateManager.disableCull()
                GlStateManager.enableBlend()
                GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771)
                if (renderer.beginShaded(studio, false, time)) {
                    renderer.draw(a, 0, look, WeaponRenderer.Mode.SHADED, mirrored)
                    renderer.endShaded()
                }
                GL20.glUseProgram(0)
            }
            if (def.glow != null && module.softGlow(look)) {
                WeaponFx.drawGlowHere(def, s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f)
            }
            if (def.arcs != null) {
                GL20.glUseProgram(0)
                WeaponFx.drawArcsHere(a.arcs(look.pixel), s.accent?.getColor(0.5f) ?: def.accentColor, s.glow?.getFloat() ?: 1.0f, 1, (time.toDouble() * 1000.0).toLong())
            }
        } finally {
            GlStateManager.popMatrix()
        }
    }

    companion object {
        private val PI = Math.PI.toFloat()
        private const val BOW_ARM_IN = 0.2f
        private const val BOW_OUT = 2.0f
        private const val NOCK_FRONT = 4.0f
        private val RIGHT_FIST_2H = floatArrayOf(-1.2f, 6.6f, -7.2f)
        private const val SLACK = 2.2f

        @JvmStatic
        fun bowPull(p: EntityPlayer, pt: Float): Float {
            if (!p.isUsingItem() || !WeaponRule.isBow(p.getItemInUse())) return -1.0f
            return BowDraw.charge(72000.0f - (p.getItemInUseCount().toFloat() - pt + 1.0f))
        }

        @JvmStatic
        fun bowAim(pull: Float): Float = if (pull <= 0.0f) 0.0f else smooth01(Math.min(1.0f, pull * 4.0f))

        private fun lookOf(head: ModelRenderer, out: FloatArray) {
            val cx = MathHelper.cos(head.rotateAngleX)
            val sxv = MathHelper.sin(head.rotateAngleX)
            val cy = MathHelper.cos(head.rotateAngleY)
            val syv = MathHelper.sin(head.rotateAngleY)
            out[0] = -syv * cx
            out[1] = sxv
            out[2] = -cy * cx
        }

        private fun upOf(head: ModelRenderer, out: FloatArray) {
            val cx = MathHelper.cos(head.rotateAngleX)
            val sxv = MathHelper.sin(head.rotateAngleX)
            val cy = MathHelper.cos(head.rotateAngleY)
            val syv = MathHelper.sin(head.rotateAngleY)
            out[0] = -syv * sxv
            out[1] = -cx
            out[2] = -cy * sxv
        }

        @JvmStatic
        fun shoulderY(slim: Boolean): Float = if (slim) 2.5f else 2.0f

        @JvmStatic
        fun resetShoulders(model: ModelBiped, slim: Boolean) {
            model.bipedRightArm.rotationPointY = shoulderY(slim)
            model.bipedLeftArm.rotationPointY = shoulderY(slim)
        }

        private fun set(a: FloatArray, x: Float, y: Float, z: Float) {
            a[0] = x
            a[1] = y
            a[2] = z
        }

        private fun smooth01(t: Float): Float {
            val k = Math.max(0.0f, Math.min(1.0f, t))
            return k * k * (3.0f - 2.0f * k)
        }

        @JvmStatic
        fun armMatrix(part: ModelRenderer, out: Mat4) {
            out.identity()
            out.translate(part.rotationPointX, part.rotationPointY, part.rotationPointZ)
            out.rotate(Math.toDegrees(part.rotateAngleZ.toDouble()).toFloat(), 0.0f, 0.0f, 1.0f)
            out.rotate(Math.toDegrees(part.rotateAngleY.toDouble()).toFloat(), 0.0f, 1.0f, 0.0f)
            out.rotate(Math.toDegrees(part.rotateAngleX.toDouble()).toFloat(), 1.0f, 0.0f, 0.0f)
        }
    }
}
