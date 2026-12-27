/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.cosmetics

import net.minecraft.client.Minecraft
import xyz.zywl.visuals.core.ClientClock
import xyz.zywl.visuals.module.misc.skins.SkinHooks
import xyz.zywl.visuals.render.BodyProxy
import xyz.zywl.visuals.render.CardAtlas
import xyz.zywl.visuals.render.RenderState
import xyz.zywl.visuals.render.Vfx

internal class CosmeticPreviews(private val module: CosmeticsModule) : CardAtlas<CosmeticStyle, CosmeticPreviews.Worn>("Cosmetics'") {
    class Worn(@JvmField val slot: CosmeticSlot<*>, @JvmField val style: CosmeticStyle) {
        val context = CosmeticContext(64)
    }

    private val body = BodyProxy.Snapshot()
    private val parts = BodyProxy.newParts()
    private val look = BodyProxy.Look()
    private var slot: CosmeticSlot<*>? = null

    fun draw(from: CosmeticSlot<*>, shown: List<Int>, w: Int, h: Int, cells: IntArray): Int {
        slot = from
        return drawCards(shown, w, h, cells, from::styleAt)
    }

    override fun make(key: CosmeticStyle): Worn = Worn(slot!!, key)

    override fun prepare() {
        val mc = Minecraft.getMinecraft()
        val player = mc.thePlayer
        val b = body
        b.skin = SkinHooks.ownSkin()
        b.slim = SkinHooks.ownSlim()
        b.cape = null
        for (i in 0 until 4) b.armor[i] = null
        b.held = null
        b.entity = null
        b.name = mc.session.username
        b.id = if (player != null) player.uniqueID else mc.session.profile.id
        b.entityId = -5
        b.vz = 0.0
        b.vy = 0.0
        b.vx = 0.0
        b.light = 0xF000F0
        b.valid = true
    }

    override fun scene(card: Card<Worn>, w: Int, h: Int) {
        val slot = card.own.slot
        val stage = slot.card
        view(card, w, h, stage.distance, stage.pitch, stage.yawAt(card.time), stage.focus)
        RenderState.begin()
        try {
            Vfx.setCamera(card.camera)
            platform(1.15)
            figure()
        } finally {
            RenderState.end()
        }
        val c = card.own.context
        module.pose(slot, c, card.dt, card.time, CosmeticsModule.Act.NONE)
        c.space(card.camera, 0.0, 0.0, 0.0)
        CosmeticRenderer.onMannequin(c, card.own.style, slot.onHead)
        if (c.flakes.isEmpty()) return
        RenderState.begin()
        try {
            Vfx.setCamera(card.camera)
            c.flakes.draw(0.0, 0.0, 0.0, 1.0f, false)
            c.flakes.draw(0.0, 0.0, 0.0, 1.0f, true)
        } finally {
            RenderState.end()
        }
    }

    private fun figure() {
        val b = body
        b.pose.mannequin((ClientClock.seconds() * 20.0).toFloat(), b.slim, 0.0)
        b.pose.x = 0.0
        b.pose.z = 0.0
        b.pose.bodyYaw = 0.0f
        b.pose.limbSwing = 0.0f
        b.pose.limbSwingAmount = 0.0f
        b.pose.sneaking = false
        BodyProxy.rest(b, parts)
        look.reset()
        look.lightmap = false
        look.cape = false
        BodyProxy.draw(b, parts, look, 0.0, 0.0, 0.0)
        Vfx.flush()
    }
}
