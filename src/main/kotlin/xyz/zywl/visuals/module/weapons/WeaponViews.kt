/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import net.minecraft.client.Minecraft
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.model.ModelRenderer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.init.Items
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.util.MathHelper
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.render.GlSave
import xyz.zywl.visuals.render.GlTarget

internal class WeaponViews(private val module: WeaponsModule, renderer: WeaponRenderer) {
    private val save = GlSave()
    private var view: GlTarget? = null
    private var compareView: GlTarget? = null
    private val cardAtlas = Atlas(6)
    private val tileAtlas = Atlas(2)
    private var failed = false
    private val body = ViewModels.Body()
    private var wideModel: ModelPlayer? = null
    private var slimModel: ModelPlayer? = null
    private var wideRest: FloatArray? = null
    private var slimRest: FloatArray? = null
    private val turn = Mat4()
    private val model = Mat4()
    private val proj = Mat4()
    private val m = Mat4()
    private val box = FloatArray(6)
    private val frame = FloatArray(6)
    private val studio = WeaponStudio(renderer)
    private val fp = FirstPersonRenderer(renderer)
    @JvmField val hands = ViewModels(module, fp)
    @JvmField val vanillaHand = VanillaView(module, hands)

    @JvmSuppressWildcards
    fun drawCards(cards: List<Card>, w: Int, h: Int): Int = drawCards(cardAtlas, cards, w, h)

    @JvmSuppressWildcards
    fun drawTiles(cards: List<Card>, w: Int, h: Int): Int = drawCards(tileAtlas, cards, w, h)

    private fun drawCards(at: Atlas, cards: List<Card>, width: Int, height: Int): Int {
        if (failed) return -1
        val w = Math.max(32, Math.min(512, width))
        val h = Math.max(32, Math.min(512, height))
        val n = Math.min(cards.size, MAX_CELLS)
        val rows = Math.max(1, (n + at.cols - 1) / at.cols)
        if (at.target != null && (at.cellW != w || at.cellH != h || rows > at.rows)) {
            GlTarget.delete(at.target)
            at.target = null
        }
        if (at.target == null) {
            at.rows = Math.max(rows, at.rows)
            at.owner = arrayOfNulls(at.cells())
            at.taken = BooleanArray(at.cells())
        }
        val cells = at.cells()
        at.cellW = w
        at.cellH = h
        val now = ClientClock.nanos()
        val due = now - at.drawn >= CARD_FRAME
        at.taken.fill(false)
        for ((i, c) in cards.withIndex()) {
            c.cell = -1
            if (i >= n) continue
            val key = c.key()
            for (k in 0 until cells) {
                if (at.taken[k] || key != at.owner[k]) continue
                c.cell = k
                at.taken[k] = true
                break
            }
            at.fresh[i] = c.cell < 0
        }
        for (i in 0 until n) {
            val c = cards[i]
            if (c.cell >= 0) continue
            for (k in 0 until cells) {
                if (at.taken[k]) continue
                c.cell = k
                at.taken[k] = true
                break
            }
        }
        saveMatrices()
        try {
            begin()
            val target = at.target ?: run {
                val created = GlTarget.create(w * at.cols, h * at.rows, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                if (created == null) {
                    failed = true
                    return -1
                }
                at.target = created
                GlStateManager.clearColor(0.0f, 0.0f, 0.0f, 0.0f)
                GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
                created
            }
            for (i in 0 until n) {
                val c = cards[i]
                if (c.cell < 0 || !due && !at.fresh[i]) continue
                if (!drawCard(c, w * 2, h * 2)) {
                    at.owner[c.cell] = null
                    c.cell = -1
                    continue
                }
                studio.finish(target, c.cell % at.cols * w, c.cell / at.cols * h, w, h, w * 2, h * 2)
                at.owner[c.cell] = c.key()
            }
            if (due) at.drawn = now
            return target.texture
        } catch (e: LinkageError) {
            return failed("The weapon cards' previews are off: they could not be drawn", e)
        } catch (e: RuntimeException) {
            return failed("The weapon cards' previews are off: they could not be drawn", e)
        } finally {
            restoreMatrices()
        }
    }

    private fun drawCard(c: Card, w: Int, h: Int): Boolean {
        val def = c.def!!
        if (def.isVanilla) return itemTurntable(vanillaStack(), c.angle, w, h, CARD_FOV, 0.9f, cardGlow(def))
        val a = WeaponAssets.of(def, WeaponAssets.Tier.CARD)
        a.request(256)
        val pixel = module.pixelOf(def, if (c.style < 0) null else c.style == 1)
        val px = if (pixel) a.pixelTwin() else null
        px?.request(0)
        var waiting = px != null && px.loading()
        if (!a.ready() || waiting) {
            WeaponAssets.pump()
            waiting = px != null && px.loading()
        }
        return a.ready() && !waiting && weaponTurntable(a, 1, module.settingsOf(def), c.angle, w, h, cardGlow(def), pixel)
    }

    fun cellUv(cell: Int, out: FloatArray): FloatArray = cellUv(cardAtlas, cell, out)

    fun tileUv(cell: Int, out: FloatArray): FloatArray = cellUv(tileAtlas, cell, out)

    fun drawPreview(stage: Stage, def: WeaponDef, s: WeaponSettings, width: Int, height: Int, dt: Float): Int {
        stage.loading = false
        stage.compareTexture = -1
        stage.compareLoading = false
        if (failed) return -1
        val w = Math.max(32, Math.min(2048, width))
        val h = Math.max(32, Math.min(2048, height))
        stage.time += dt
        saveMatrices()
        try {
            begin()
            val oldView = view
            if (oldView != null && (oldView.width != w || oldView.height != h)) {
                GlTarget.delete(oldView)
                view = null
            }
            val target = view ?: run {
                val created = GlTarget.create(w, h, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
                if (created == null) {
                    failed = true
                    return -1
                }
                view = created
                created
            }
            val a = if (!def.isVanilla) {
                val asset = WeaponAssets.of(def, WeaponAssets.Tier.FULL)
                asset.request(module.textureSize())
                if (!asset.ready()) WeaponAssets.pump()
                if (asset.state() == WeaponAssets.State.FAILED) return -1
                if (!asset.ready()) {
                    stage.loading = true
                    return -1
                }
                asset
            } else null
            val ww = w * 2
            val wh = h * 2
            val compare = stage.compare && a != null && compareTarget(w, h)
            val style = if (compare) false else null
            val drawn = when (stage.tab) {
                Tab.FIRST_PERSON -> firstPerson(stage, def, s, ww, wh, dt, compare)
                Tab.THIRD_PERSON -> thirdPerson(stage, def, a, ww, wh, style)
                else -> if (def.isVanilla) itemModel(stage, ww, wh) else weaponModel(stage, a!!, s, ww, wh, style)
            }
            if (!drawn) {
                stage.loading = true
                return -1
            }
            studio.finish(target, 0, 0, w, h, ww, wh)
            if (compare) comparePixelated(stage, def, a!!, s, w, h)
            return target.texture
        } catch (e: LinkageError) {
            return failed("The weapon preview is off: it could not be drawn", e)
        } catch (e: RuntimeException) {
            return failed("The weapon preview is off: it could not be drawn", e)
        } finally {
            restoreMatrices()
        }
    }

    private fun saveMatrices() {
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        save.save()
    }

    private fun restoreMatrices() {
        save.restore()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.popMatrix()
    }

    private fun failed(message: String, error: Throwable): Int {
        failed = true
        Core.LOG.warn(message, error)
        return -1
    }

    private fun firstPerson(stage: Stage, def: WeaponDef, s: WeaponSettings, w: Int, h: Int, dt: Float, compare: Boolean): Boolean {
        val mc = Minecraft.getMinecraft()
        val slim = BooleanArray(1)
        skin(mc, slim)
        hands.dualOverride = stage.dual
        hands.previewBlocking = stage.blocking
        hands.compareFx = compare
        if (def.isVanilla) {
            if (!studio.begin(w, h)) return false
            backdrop(-13749699, -15592680, 0.45f, -0.35f, 1.1f, 1.2f, cardGlow(def))
            vanillaFirstPerson(mc, stage, def, s, w, h, dt)
            return true
        }
        body.slim = slim[0]
        val p = mc.thePlayer
        body.sleeveRight = p == null || FirstPersonRenderer.sleeve(p, true)
        body.sleeveLeft = p == null || FirstPersonRenderer.sleeve(p, false)
        body.held = null
        body.walked = stage.time * 1.5f
        if (!hands.preview(def, s, body, dt)) return false
        if (compare) fp.studioStyle(false)
        return firstPersonScene(def, s, w, h)
    }

    private fun firstPersonScene(def: WeaponDef, s: WeaponSettings, w: Int, h: Int): Boolean {
        val mc = Minecraft.getMinecraft()
        val skin = skin(mc, BooleanArray(1))
        if (!studio.begin(w, h)) return false
        backdrop(-13749699, -15592680, 0.45f, -0.35f, 1.1f, 1.2f, cardGlow(def))
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        fp.drawStudio(mc, skin, s.fov.getFloat(), w, h, module.clientTime())
        if (hands.previewVanillaLeft()) {
            GL20.glUseProgram(0)
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
            loadPerspective(70.0f, w.toFloat() / h)
            noLightmap()
            hands.drawPreviewVanillaLeft(mc, vanillaStack(), s.leftHanded.get())
        }
        return true
    }

    private fun compareTarget(w: Int, h: Int): Boolean {
        val old = compareView
        if (old != null && (old.width != w || old.height != h)) {
            GlTarget.delete(old)
            compareView = null
        }
        if (compareView == null) compareView = GlTarget.create(w, h, GL11.GL_RGBA8, GL11.GL_RGBA, true, false)
        return compareView != null
    }

    private fun comparePixelated(stage: Stage, def: WeaponDef, a: WeaponAssets, s: WeaponSettings, w: Int, h: Int) {
        val px = a.pixelTwin()
        px.request(0, true)
        if (px.loading()) {
            WeaponAssets.pump()
            if (px.loading()) {
                stage.compareLoading = true
                return
            }
        }
        val ww = w * 2
        val wh = h * 2
        val drawn = when (stage.tab) {
            Tab.FIRST_PERSON -> {
                fp.studioStyle(true)
                firstPersonScene(def, s, ww, wh)
            }
            Tab.THIRD_PERSON -> thirdPerson(stage, def, a, ww, wh, true)
            else -> weaponModel(stage, a, s, ww, wh, true)
        }
        if (drawn) {
            val target = compareView!!
            studio.finish(target, 0, 0, w, h, ww, wh)
            stage.compareTexture = target.texture
        }
    }

    private fun vanillaFirstPerson(mc: Minecraft, stage: Stage, def: WeaponDef, s: WeaponSettings, w: Int, h: Int, dt: Float) {
        vanillaHand.previewStep(def, s, dt)
        var swing = 0.0f
        if (stage.vanillaSwing >= 0.0f) {
            stage.vanillaSwing += dt
            swing = stage.vanillaSwing / 0.3f
            if (swing >= 1.0f) {
                stage.vanillaSwing = -1.0f
                swing = 0.0f
            }
        }
        var equip = 0.0f
        if (stage.vanillaDraw >= 0.0f) {
            stage.vanillaDraw += dt
            equip = 1.0f - Math.min(1.0f, stage.vanillaDraw / 0.2f)
            if (stage.vanillaDraw >= 0.2f) stage.vanillaDraw = -1.0f
        }
        val stack = vanillaStack()
        GL20.glUseProgram(0)
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        loadPerspective(s.fov.getFloat(), w.toFloat() / h)
        noLightmap()
        val dual = stage.dual && "same" == s.leftWeapon.get()
        for (copy in 0 until (if (dual) 2 else 1)) {
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            RenderHelper.enableStandardItemLighting()
            vanillaHand.transform(s, copy == 1, m)
            GlStateManager.multMatrix(m.buffer())
            if (m.mirrored()) GL11.glFrontFace(GL11.GL_CW)
            try {
                vanillaHold(if (copy == 1) 0.0f else swing, equip, stage.blocking)
                GlStateManager.enableRescaleNormal()
                GlStateManager.enableDepth()
                GlStateManager.enableAlpha()
                mc.renderItem.renderItem(stack, ItemCameraTransforms.TransformType.FIRST_PERSON)
            } finally {
                GL11.glFrontFace(GL11.GL_CCW)
                RenderHelper.disableStandardItemLighting()
            }
        }
    }

    fun previewSwing(stage: Stage, def: WeaponDef) {
        if (def.isVanilla) {
            stage.vanillaSwing = 0.0f
            vanillaHand.hand.anim.cancelInspect()
            vanillaHand.hand.motion.attacked()
        } else {
            hands.previewSwing()
        }
    }

    fun previewDraw(stage: Stage, def: WeaponDef) {
        if (def.isVanilla) {
            stage.vanillaDraw = 0.0f
            vanillaHand.hand.anim.cancelInspect()
        } else {
            hands.previewDraw()
        }
    }

    fun previewInspect(stage: Stage, def: WeaponDef, inspect: String?): Boolean {
        stage.blocking = false
        if (def.isVanilla) {
            val clip = module.inspects.clipFor(def, inspect) ?: return false
            vanillaHand.hand.anim.startInspect(clip, module.inspectSpeed.getFloat())
            return true
        }
        return hands.previewInspect(inspect)
    }

    private fun thirdPerson(stage: Stage, def: WeaponDef, a: WeaponAssets?, w: Int, h: Int, pixel: Boolean?): Boolean {
        val mc = Minecraft.getMinecraft()
        val slimOut = BooleanArray(1)
        val skin = skin(mc, slimOut)
        val slim = slimOut[0]
        if (!studio.begin(w, h)) return false
        backdrop(-13618113, -15526887, 0.0f, -0.25f, 1.3f, 1.1f, cardGlow(def))
        GL20.glUseProgram(0)
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        loadPerspective(BODY_FOV, w.toFloat() / h)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -stage.distance)
        GlStateManager.rotate(stage.orbitPitch, 1.0f, 0.0f, 0.0f)
        GlStateManager.rotate(stage.orbitYaw, 0.0f, 1.0f, 0.0f)
        GlStateManager.translate(0.0f, -0.95f, 0.0f)
        floorShadow()
        val body3 = if (slim) slimModel() else wideModel()
        val dual = stage.dual && !def.twoHanded
        val leftDef = if (dual) module.leftWeaponOf(def) else null
        poseMannequin(body3, (if (slim) slimRest else wideRest)!!, stage, def, dual, slim)
        GlStateManager.pushMatrix()
        try {
            GlStateManager.rotate(180.0f, 0.0f, 1.0f, 0.0f)
            GlStateManager.scale(-1.0f, -1.0f, 1.0f)
            GlStateManager.scale(0.9375f, 0.9375f, 0.9375f)
            GlStateManager.translate(0.0f, -1.5078125f, 0.0f)
            GlStateManager.enableTexture2D()
            GlStateManager.enableDepth()
            GlStateManager.depthMask(true)
            GlStateManager.disableBlend()
            GlStateManager.enableAlpha()
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
            GlStateManager.disableCull()
            GlStateManager.enableRescaleNormal()
            GlStateManager.enableColorMaterial()
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            noLightmap()
            RenderHelper.enableStandardItemLighting()
            mc.textureManager.bindTexture(skin)
            val u = 0.0625f
            body3.bipedHead.render(u)
            body3.bipedBody.render(u)
            body3.bipedRightArm.render(u)
            body3.bipedLeftArm.render(u)
            body3.bipedRightLeg.render(u)
            body3.bipedLeftLeg.render(u)
            body3.bipedHeadwear.render(u)
            body3.bipedBodyWear.render(u)
            body3.bipedRightArmwear.render(u)
            body3.bipedLeftArmwear.render(u)
            body3.bipedRightLegwear.render(u)
            body3.bipedLeftLegwear.render(u)
            RenderHelper.disableStandardItemLighting()
            GlStateManager.disableColorMaterial()
            studio.light.studio(stage.orbitPitch, stage.orbitYaw - 180.0f)
            val tp = module.thirdPerson()
            if (def.isVanilla) {
                heldItem(mc, body3, vanillaStack(), true)
            } else {
                tp.drawStudio(body3, def, a!!, slim, false, true, studio.light, module.clientTime(), pixel, bowPull(stage, def))
            }
            if (leftDef != null) {
                if (leftDef.isVanilla) {
                    heldItem(mc, body3, vanillaStack(), false)
                } else {
                    val la = WeaponAssets.of(leftDef, WeaponAssets.Tier.FULL)
                    la.request(module.textureSize())
                    if (la.ready()) {
                        tp.drawStudio(body3, leftDef, la, slim, false, false, studio.light, module.clientTime(), pixel, -1.0f)
                    }
                }
            }
        } finally {
            GlStateManager.popMatrix()
        }
        return true
    }

    private fun poseMannequin(b: ModelPlayer, rest: FloatArray, stage: Stage, def: WeaponDef, dual: Boolean, slim: Boolean) {
        val parts = parts(b)
        for ((i, p) in parts.withIndex()) {
            p.rotateAngleZ = 0.0f
            p.rotateAngleY = 0.0f
            p.rotateAngleX = 0.0f
            p.rotationPointX = rest[i * 3]
            p.rotationPointY = rest[i * 3 + 1]
            p.rotationPointZ = rest[i * 3 + 2]
        }
        val t = stage.time
        val age = t * 20.0f
        val st = stage.stance
        var limb = 0.0f
        var amount = 0.0f
        if (st == Stance.WALK) {
            limb = t * 12.0f
            amount = 0.62f
        } else if (st == Stance.SPRINT) {
            limb = t * 17.0f
            amount = 0.95f
        }
        var swing = 0.0f
        if (st == Stance.ATTACK) {
            val cycle = t % 0.75f
            swing = if (cycle < 0.3f) cycle / 0.3f else 0.0f
        }
        val blocking = st == Stance.BLOCK && !def.isBow
        val pi = Math.PI.toFloat()
        val right = b.bipedRightArm
        val left = b.bipedLeftArm
        right.rotateAngleX = MathHelper.cos(limb * 0.6662f + pi) * amount
        left.rotateAngleX = MathHelper.cos(limb * 0.6662f) * amount
        b.bipedRightLeg.rotateAngleX = MathHelper.cos(limb * 0.6662f) * 1.4f * amount
        b.bipedLeftLeg.rotateAngleX = MathHelper.cos(limb * 0.6662f + pi) * 1.4f * amount
        right.rotateAngleX = right.rotateAngleX * 0.5f - pi / 10.0f * if (blocking) 3.0f else 1.0f
        if (blocking) right.rotateAngleY = -0.5235988f
        b.heldItemRight = if (blocking) 3 else 1
        b.swingProgress = swing
        b.isSneak = false
        if (swing > 0.0f) {
            b.bipedBody.rotateAngleY = MathHelper.sin(MathHelper.sqrt_float(swing) * pi * 2.0f) * 0.2f
            right.rotationPointZ = MathHelper.sin(b.bipedBody.rotateAngleY) * 5.0f
            right.rotationPointX = -MathHelper.cos(b.bipedBody.rotateAngleY) * 5.0f
            left.rotationPointZ = -MathHelper.sin(b.bipedBody.rotateAngleY) * 5.0f
            left.rotationPointX = MathHelper.cos(b.bipedBody.rotateAngleY) * 5.0f
            right.rotateAngleY += b.bipedBody.rotateAngleY
            left.rotateAngleY += b.bipedBody.rotateAngleY
            left.rotateAngleX += b.bipedBody.rotateAngleY
            var f = 1.0f - swing
            f *= f
            f *= f
            f = 1.0f - f
            val f1 = MathHelper.sin(f * pi)
            val f2 = MathHelper.sin(swing * pi) * -(b.bipedHead.rotateAngleX - 0.7f) * 0.75f
            right.rotateAngleX -= f1 * 1.2f + f2
            right.rotateAngleY += b.bipedBody.rotateAngleY * 2.0f
            right.rotateAngleZ += MathHelper.sin(swing * pi) * -0.4f
        }
        right.rotateAngleZ += MathHelper.cos(age * 0.09f) * 0.05f + 0.05f
        left.rotateAngleZ -= MathHelper.cos(age * 0.09f) * 0.05f + 0.05f
        right.rotateAngleX += MathHelper.sin(age * 0.067f) * 0.05f
        left.rotateAngleX -= MathHelper.sin(age * 0.067f) * 0.05f
        module.thirdPerson().poseArms(b, def, blocking, st == Stance.SPRINT, dual, slim, limb, amount, 0.0f, bowPull(stage, def))
        ModelBase.copyModelAngles(b.bipedRightLeg, b.bipedRightLegwear)
        ModelBase.copyModelAngles(b.bipedLeftLeg, b.bipedLeftLegwear)
        ModelBase.copyModelAngles(b.bipedBody, b.bipedBodyWear)
        ModelBase.copyModelAngles(b.bipedHead, b.bipedHeadwear)
    }

    private fun wideModel(): ModelPlayer {
        val model = wideModel
        if (model != null) return model
        val created = ModelPlayer(0.0f, false)
        wideModel = created
        wideRest = rest(created)
        return created
    }

    private fun slimModel(): ModelPlayer {
        val model = slimModel
        if (model != null) return model
        val created = ModelPlayer(0.0f, true)
        slimModel = created
        slimRest = rest(created)
        return created
    }

    private fun weaponModel(stage: Stage, a: WeaponAssets, s: WeaponSettings, w: Int, h: Int, pixel: Boolean?): Boolean {
        if (!a.frame(0, frame) || !studio.begin(w, h)) return false
        backdrop(-13618113, -15592680, 0.0f, 0.0f, 1.25f, 1.25f, cardGlow(a.def))
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        orbit(stage, frame, w.toFloat() / h)
        studio.light.studio(0.0f, 180.0f)
        val look = WeaponRenderer.Look().set(s)
        look.chainPhase = module.clientTime() * 0.12f
        look.pixel = module.pixelOf(a.def, pixel)
        studio.draw(a, look, 0, model, MODEL_FOV, w, h, module.clientTime())
        return true
    }

    private fun itemModel(stage: Stage, w: Int, h: Int): Boolean {
        if (!studio.begin(w, h)) return false
        backdrop(-13618113, -15592680, 0.0f, 0.0f, 1.25f, 1.25f, cardGlow(module.library.vanilla()))
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        orbit(stage, ITEM_BOX, w.toFloat() / h)
        model.rotate(45.0f, 0.0f, 0.0f, 1.0f)
        drawItem(vanillaStack(), MODEL_FOV, w.toFloat() / h)
        return true
    }

    private fun orbit(stage: Stage, b: FloatArray, aspect: Float) {
        val cx = (b[0] + b[3]) / 2.0f
        val cy = (b[1] + b[4]) / 2.0f
        val cz = (b[2] + b[5]) / 2.0f
        val dx = b[3] - b[0]
        val dy = b[4] - b[1]
        val dz = b[5] - b[2]
        val radius = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat() / 2.0f
        val tanY = Math.tan(Math.toRadians(MODEL_FOV.toDouble()) / 2.0).toFloat()
        val dist = radius / (tanY * Math.min(1.0f, aspect)) / 1.2f
        stage.baseDistance = dist
        stage.tanY = tanY
        stage.aspect = aspect
        model.identity()
        model.translate(stage.panX, stage.panY, -dist / Math.max(0.5f, stage.zoom))
        model.rotate(stage.pitch, 1.0f, 0.0f, 0.0f)
        model.rotate(stage.yaw, 0.0f, 1.0f, 0.0f)
        model.rotate(-62.0f, 0.0f, 0.0f, 1.0f)
        model.translate(-cx, -cy, -cz)
    }

    private fun weaponTurntable(a: WeaponAssets, lod: Int, s: WeaponSettings, angle: Float, w: Int, h: Int, glow: Int, pixel: Boolean): Boolean {
        if (!a.frame(lod, frame) || !studio.begin(w, h)) return false
        backdrop(-13749699, -15461095, -0.05f, -0.1f, 0.95f, 1.2f, glow)
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        val cx = (frame[0] + frame[3]) / 2.0f
        val cy = (frame[1] + frame[4]) / 2.0f
        val cz = (frame[2] + frame[5]) / 2.0f
        val rx = (frame[3] - frame[0]) / 2.0f
        val rz = (frame[5] - frame[2]) / 2.0f
        val r = Math.sqrt((rx * rx + rz * rz).toDouble()).toFloat()
        box[0] = -r
        box[1] = frame[1] - cy
        box[2] = -r
        box[3] = r
        box[4] = frame[4] - cy
        box[5] = r
        turn.identity().rotate(-62.0f, 0.0f, 0.0f, 1.0f)
        studio.fit(box, turn, CARD_FOV, w.toFloat() / h, 0.86f, model)
        model.rotate(angle, 0.0f, 1.0f, 0.0f)
        model.translate(-cx, -cy, -cz)
        studio.light.studio(0.0f, 180.0f)
        val look = WeaponRenderer.Look().set(s)
        look.chainPhase = module.clientTime() * 0.12f
        look.pixel = pixel
        studio.draw(a, look, lod, model, CARD_FOV, w, h, module.clientTime())
        return true
    }

    private fun itemTurntable(stack: ItemStack, angle: Float, w: Int, h: Int, fov: Float, fill: Float, glow: Int): Boolean {
        if (!studio.begin(w, h)) return false
        backdrop(-13749699, -15461095, -0.05f, -0.1f, 0.95f, 1.2f, glow)
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
        turn.identity().rotate(-62.0f, 0.0f, 0.0f, 1.0f)
        studio.fit(ITEM_BOX, turn, fov, w.toFloat() / h, fill, model)
        model.rotate(angle, 0.0f, 1.0f, 0.0f)
        model.rotate(45.0f, 0.0f, 0.0f, 1.0f)
        drawItem(stack, fov, w.toFloat() / h)
        return true
    }

    private fun drawItem(stack: ItemStack, fov: Float, aspect: Float) {
        val mc = Minecraft.getMinecraft()
        GL20.glUseProgram(0)
        loadPerspective(fov, aspect)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
        RenderHelper.enableGUIStandardItemLighting()
        GlStateManager.multMatrix(model.buffer())
        noLightmap()
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)
        GlStateManager.enableAlpha()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        try {
            mc.renderItem.renderItem(stack, ItemCameraTransforms.TransformType.NONE)
        } finally {
            RenderHelper.disableStandardItemLighting()
        }
    }

    private fun loadPerspective(fov: Float, aspect: Float) {
        proj.perspective(fov, aspect, 0.05f, 50.0f)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.loadIdentity()
        GlStateManager.multMatrix(proj.buffer())
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.loadIdentity()
    }

    fun vanillaStack(): ItemStack {
        val p = Minecraft.getMinecraft().thePlayer
        if (p != null) {
            val vanilla = module.library.vanilla()
            val held = p.heldItem
            if (held != null && module.weaponFor(held) === vanilla) return held
            for (i in 0 until 9) {
                val stack = p.inventory.mainInventory[i]
                if (stack != null && module.weaponFor(stack) === vanilla) return stack
            }
            if (held != null && held.item is ItemSword) return held
        }
        return DIAMOND_SWORD
    }

    fun release() {
        for (at in arrayOf(cardAtlas, tileAtlas)) {
            GlTarget.delete(at.target)
            at.target = null
            at.owner.fill(null)
            at.rows = 0
        }
        GlTarget.delete(view)
        view = null
        GlTarget.delete(compareView)
        compareView = null
        studio.release()
        fp.release()
    }

    enum class Tab(@JvmField val label: String) {
        FIRST_PERSON("First Person"),
        THIRD_PERSON("Third Person"),
        MODEL("Model")
    }

    enum class Stance(@JvmField val label: String) {
        IDLE("Idle"),
        WALK("Walk"),
        SPRINT("Sprint"),
        ATTACK("Attack"),
        BLOCK("Block")
    }

    class Card {
        @JvmField var def: WeaponDef? = null
        @JvmField var angle = 0.0f
        @JvmField var style = -1
        @JvmField var cell = -1

        fun key(): String {
            val id = def!!.id
            return if (style < 0) id else id + if (style == 1) "|px" else "|hd"
        }
    }

    class Atlas(@JvmField val cols: Int) {
        @JvmField var target: GlTarget? = null
        @JvmField var cellW = 0
        @JvmField var cellH = 0
        @JvmField var rows = 0
        @JvmField var owner = arrayOfNulls<String>(0)
        @JvmField var taken = BooleanArray(0)
        @JvmField val fresh = BooleanArray(MAX_CELLS)
        @JvmField var drawn = 0L

        fun cells(): Int = cols * rows
    }

    class Stage {
        @JvmField var tab = Tab.FIRST_PERSON
        @JvmField var stance = Stance.IDLE
        @JvmField var time = 0.0f
        @JvmField var yaw = 0.0f
        @JvmField var pitch = 0.0f
        @JvmField var zoom = 1.0f
        @JvmField var panX = 0.0f
        @JvmField var panY = 0.0f
        @JvmField var orbitYaw = 32.0f
        @JvmField var orbitPitch = 8.0f
        @JvmField var distance = 4.6f
        @JvmField var dual = false
        @JvmField var blocking = false
        @JvmField var compare = false
        @JvmField val splits = floatArrayOf(0.66f, 0.5f, 0.5f)
        @JvmField var compareTexture = -1
        @JvmField var compareLoading = false
        @JvmField var vanillaSwing = -1.0f
        @JvmField var vanillaDraw = -1.0f
        @JvmField var loading = false
        @JvmField var baseDistance = 1.0f
        @JvmField var tanY = 0.2f
        @JvmField var aspect = 1.6f

        fun split(): Float = splits[tab.ordinal]

        fun split(at: Float) {
            splits[tab.ordinal] = Math.max(0.0f, Math.min(1.0f, at))
        }
    }

    companion object {
        private const val MAX_CELLS = 96
        private const val CARD_FRAME = 25000000L
        private const val CARD_FOV = 20.0f
        private const val MODEL_FOV = 24.0f
        private const val BODY_FOV = 30.0f
        private val ITEM_BOX = floatArrayOf(-0.12f, -0.62f, -0.12f, 0.12f, 0.62f, 0.12f)
        private val DIAMOND_SWORD = ItemStack(Items.diamond_sword)

        private fun cellUv(at: Atlas, cell: Int, out: FloatArray): FloatArray {
            val cellW = at.cellW
            val cellH = at.cellH
            val aw = (cellW * at.cols).toFloat()
            val ah = (cellH * Math.max(1, at.rows)).toFloat()
            val cx = cell % at.cols * cellW
            val cy = cell / at.cols * cellH
            out[0] = cx / aw
            out[2] = (cx + cellW) / aw
            out[1] = (cy + cellH) / ah
            out[3] = cy / ah
            return out
        }

        private fun cardGlow(def: WeaponDef): Int =
            if (def.isVanilla) 982497535 else (def.accentColor and 0xFFFFFF) or 0x3C000000

        private fun vanillaHold(swing: Float, equip: Float, blocking: Boolean) {
            val pi = Math.PI.toFloat()
            if (!blocking) {
                val root = MathHelper.sqrt_float(swing)
                GlStateManager.translate(
                    -0.4f * MathHelper.sin(root * pi), 0.2f * MathHelper.sin(root * pi * 2.0f),
                    -0.2f * MathHelper.sin(swing * pi)
                )
            }
            val sw = if (blocking) 0.0f else swing
            GlStateManager.translate(0.56f, -0.52f, -0.72f)
            GlStateManager.translate(0.0f, equip * -0.6f, 0.0f)
            GlStateManager.rotate(45.0f, 0.0f, 1.0f, 0.0f)
            val f = MathHelper.sin(sw * sw * pi)
            val f1 = MathHelper.sin(MathHelper.sqrt_float(sw) * pi)
            GlStateManager.rotate(f * -20.0f, 0.0f, 1.0f, 0.0f)
            GlStateManager.rotate(f1 * -20.0f, 0.0f, 0.0f, 1.0f)
            GlStateManager.rotate(f1 * -80.0f, 1.0f, 0.0f, 0.0f)
            GlStateManager.scale(0.4f, 0.4f, 0.4f)
            if (blocking) {
                GlStateManager.translate(-0.5f, 0.2f, 0.0f)
                GlStateManager.rotate(30.0f, 0.0f, 1.0f, 0.0f)
                GlStateManager.rotate(-80.0f, 1.0f, 0.0f, 0.0f)
                GlStateManager.rotate(60.0f, 0.0f, 1.0f, 0.0f)
            }
        }

        private fun heldItem(mc: Minecraft, body3: ModelPlayer, stack: ItemStack, right: Boolean) {
            GlStateManager.pushMatrix()
            try {
                (if (right) body3.bipedRightArm else body3.bipedLeftArm).postRender(0.0625f)
                if (right) {
                    GlStateManager.translate(-0.0625f, 0.4375f, 0.0625f)
                } else {
                    GlStateManager.translate(0.0625f, 0.4375f, 0.0625f)
                    GlStateManager.scale(-1.0f, 1.0f, 1.0f)
                    GL11.glFrontFace(GL11.GL_CW)
                }
                GL20.glUseProgram(0)
                RenderHelper.enableStandardItemLighting()
                GlStateManager.enableRescaleNormal()
                GlStateManager.enableAlpha()
                mc.renderItem.renderItem(stack, ItemCameraTransforms.TransformType.THIRD_PERSON)
            } finally {
                GL11.glFrontFace(GL11.GL_CCW)
                RenderHelper.disableStandardItemLighting()
                GlStateManager.popMatrix()
            }
        }

        @JvmStatic
        fun bowPull(stage: Stage, def: WeaponDef): Float {
            if (!def.isBow || stage.stance != Stance.BLOCK) return -1.0f
            val c = stage.time % 2.4f
            return if (c < 2.0f) BowDraw.charge(c * 20.0f) else -1.0f
        }

        private fun parts(b: ModelPlayer): Array<ModelRenderer> = arrayOf(
            b.bipedHead, b.bipedHeadwear, b.bipedBody, b.bipedRightArm, b.bipedLeftArm, b.bipedRightLeg, b.bipedLeftLeg
        )

        private fun rest(b: ModelPlayer): FloatArray {
            val parts = parts(b)
            val out = FloatArray(parts.size * 3)
            for ((i, p) in parts.withIndex()) {
                out[i * 3] = p.rotationPointX
                out[i * 3 + 1] = p.rotationPointY
                out[i * 3 + 2] = p.rotationPointZ
            }
            return out
        }

        private fun begin() {
            GL20.glUseProgram(0)
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
        }

        private fun noLightmap() {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        }

        private fun backdrop(top: Int, bottom: Int, cx: Float, cy: Float, rx: Float, ry: Float, glow: Int) {
            GL20.glUseProgram(0)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.disableTexture2D()
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.disableLighting()
            GlStateManager.shadeModel(GL11.GL_SMOOTH)
            GlStateManager.disableBlend()
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR)
            color(wr.pos(-1.0, -1.0, 0.0), bottom).endVertex()
            color(wr.pos(1.0, -1.0, 0.0), bottom).endVertex()
            color(wr.pos(1.0, 1.0, 0.0), top).endVertex()
            color(wr.pos(-1.0, 1.0, 0.0), top).endVertex()
            t.draw()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE)
            wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR)
            color(wr.pos(cx.toDouble(), cy.toDouble(), 0.0), glow).endVertex()
            val rim = glow and 0xFFFFFF
            for (i in 0..48) {
                val a = i / 48.0 * Math.PI * 2.0
                color(wr.pos(cx + Math.cos(a) * rx, cy + Math.sin(a) * ry, 0.0), rim).endVertex()
            }
            t.draw()
            GlStateManager.disableBlend()
            GlStateManager.enableTexture2D()
            GlStateManager.depthMask(true)
            GlStateManager.enableDepth()
        }

        private fun floorShadow() {
            GlStateManager.disableTexture2D()
            GlStateManager.disableCull()
            GlStateManager.disableLighting()
            GlStateManager.depthMask(false)
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE)
            val t = Tessellator.getInstance()
            val wr = t.worldRenderer
            wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR)
            wr.pos(0.0, 0.001, 0.0).color(0, 0, 0, 120).endVertex()
            for (i in 0..40) {
                val a = -i / 40.0 * Math.PI * 2.0
                wr.pos(Math.cos(a) * 0.75, 0.001, Math.sin(a) * 0.75).color(0, 0, 0, 0).endVertex()
            }
            t.draw()
            wr.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR)
            for (i in 0..64) {
                val a = i / 64.0 * Math.PI * 2.0
                val c = Math.cos(a)
                val s = Math.sin(a)
                wr.pos(c * 1.02, 0.002, s * 1.02).color(255, 255, 255, 30).endVertex()
                wr.pos(c * 1.06, 0.002, s * 1.06).color(255, 255, 255, 0).endVertex()
            }
            t.draw()
            GlStateManager.disableBlend()
            GlStateManager.depthMask(true)
            GlStateManager.enableTexture2D()
        }

        private fun color(wr: WorldRenderer, argb: Int): WorldRenderer =
            wr.color((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF, argb ushr 24)

        @JvmStatic
        fun skin(mc: Minecraft?, slim: BooleanArray): ResourceLocation {
            slim[0] = SkinHooks.ownSlim()
            return SkinHooks.ownSkin()
        }
    }
}
