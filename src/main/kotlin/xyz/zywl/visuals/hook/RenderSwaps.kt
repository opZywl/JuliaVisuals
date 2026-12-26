/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.hook

import java.lang.reflect.Field
import java.util.IdentityHashMap
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.ItemRenderer
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.client.renderer.entity.ArmorStandRenderer
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RenderEntityItem
import net.minecraft.client.renderer.entity.RenderItem
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.client.renderer.entity.RenderPlayer
import net.minecraft.client.renderer.entity.RendererLivingEntity
import net.minecraft.client.renderer.entity.layers.LayerArmorBase
import net.minecraft.client.renderer.entity.layers.LayerCape
import net.minecraft.client.renderer.entity.layers.LayerCustomHead
import net.minecraft.client.renderer.entity.layers.LayerHeldItem
import net.minecraft.client.renderer.entity.layers.LayerRenderer
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.client.renderer.tileentity.RenderItemFrame
import net.minecraft.client.resources.IReloadableResourceManager
import net.minecraft.client.resources.model.IBakedModel
import net.minecraft.client.resources.model.ModelManager
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.entity.item.EntityItem
import net.minecraft.entity.item.EntityItemFrame
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.module.cosmetics.CosmeticHooks
import xyz.zywl.visuals.module.cosmetics.CosmeticLayer
import xyz.zywl.visuals.module.kill.KillHooks
import xyz.zywl.visuals.module.misc.MiscHooks
import xyz.zywl.visuals.module.ui.UiHooks
import xyz.zywl.visuals.module.weapons.WeaponHooks

object RenderSwaps {
    internal val PLAYER_HOOKS = arrayOf("hideShadow", "nametag", "nametagSneak", "nametagOwn")
    internal val LAYER_HOOKS = arrayOf("hideArmor", "hideHead", "heldItem", "heldItemEnd", "hideCape")
    internal val COSMETIC_HOOKS = arrayOf("cosmetics")
    internal val MODEL_HOOKS = arrayOf("armPose", "armorPose")
    internal val FIRST_PERSON_HOOKS = arrayOf("firstPerson", "firstPersonEnd")
    internal val ICON_HOOKS = arrayOf("icon", "iconPlain")
    internal val DROPPED_HOOKS = arrayOf("droppedStart", "droppedItem")
    internal val FRAME_HOOKS = arrayOf("frameStart", "frameItem")
    private const val LAYER_ARMOR = 1
    private const val LAYER_HEAD = 2
    private const val LAYER_HELD = 3
    private const val LAYER_CAPE = 4
    private const val ARMOR_SLOTS = 4
    private val MC_RENDER_ITEM: Field? = Hooks.field(Minecraft::class.java, "renderItem", "field_175621_X")
    private val MC_ITEM_RENDERER: Field? = Hooks.field(Minecraft::class.java, "itemRenderer", "field_175620_Y")
    private val ITEM_TO_RENDER: Field? = Hooks.field(ItemRenderer::class.java, "itemToRender", "field_78453_b")
    private val ENTITY_RENDER_MAP: Field? = Hooks.field(RenderManager::class.java, "entityRenderMap", "field_78729_o")
    private val SKIN_MAP: Field? = Hooks.field(RenderManager::class.java, "skinMap", "field_178636_l")
    private val PLAYER_RENDERER: Field? = Hooks.field(RenderManager::class.java, "playerRenderer", "field_178637_m")
    private val MAIN_MODEL: Field? = Hooks.field(RendererLivingEntity::class.java, "mainModel", "field_77045_g")
    private val LAYERS: Field? = Hooks.field(RendererLivingEntity::class.java, "layerRenderers", "field_177097_h")
    private val ARMOR_LEGGINGS: Field? = Hooks.field(LayerArmorBase::class.java, "modelLeggings", "field_177189_c")
    private val ARMOR_ARMOR: Field? = Hooks.field(LayerArmorBase::class.java, "modelArmor", "field_177186_d")
    private val RELOAD_LISTENERS: Field? = reloadListenersField()
    private val UNDO = ArrayList<() -> Unit>()
    internal var dropped = 0
    internal var framed = 0
    private var failed = false

    private fun reloadListenersField(): Field? = try {
        Hooks.field(Class.forName("net.minecraft.client.resources.SimpleReloadableResourceManager"), "reloadListeners", "field_110546_b")
    } catch (t: Throwable) {
        null
    }

    internal fun install() {
        val mc = Minecraft.getMinecraft()
        val rm = mc.renderManager
        val entityMap = entityMap(rm)
        val skinMap = skinMap(rm)
        try {
            installRenderItem(mc, rm, entityMap, skinMap)
            installItemRenderer(mc)
            if (entityMap != null) {
                installWorldItems(entityMap)
            }
            if (skinMap != null) {
                installPlayers(rm, skinMap)
            }
            if (entityMap != null) {
                installArmorStand(entityMap)
                wrapAllLayers(entityMap, skinMap)
            }
        } catch (t: Throwable) {
            Core.LOG.error("Hooks: a rendering hook could not be installed; the ones before it stay", t)
        }
    }

    internal fun uninstall() {
        for (i in UNDO.indices.reversed()) {
            try {
                UNDO[i]()
            } catch (t: Throwable) {
                Core.LOG.error("Hooks: could not undo a rendering hook", t)
            }
        }
        UNDO.clear()
        Hooks.off(*PLAYER_HOOKS)
        Hooks.off(*LAYER_HOOKS)
        Hooks.off(*COSMETIC_HOOKS)
        Hooks.off(*MODEL_HOOKS)
        Hooks.off(*FIRST_PERSON_HOOKS)
        Hooks.off(*ICON_HOOKS)
        Hooks.off(*DROPPED_HOOKS)
        Hooks.off(*FRAME_HOOKS)
        dropped = 0
        framed = 0
    }

    @Suppress("UNCHECKED_CAST")
    private fun entityMap(rm: RenderManager?): MutableMap<Class<*>, Render<*>?>? =
        ENTITY_RENDER_MAP?.let { Swap.get(it, rm) } as? MutableMap<Class<*>, Render<*>?>

    @Suppress("UNCHECKED_CAST")
    private fun skinMap(rm: RenderManager?): MutableMap<String, RenderPlayer?>? =
        SKIN_MAP?.let { Swap.get(it, rm) } as? MutableMap<String, RenderPlayer?>

    @Suppress("UNCHECKED_CAST")
    private fun layers(r: RendererLivingEntity<*>): MutableList<LayerRenderer<*>>? =
        LAYERS?.let { Swap.get(it, r) } as? MutableList<LayerRenderer<*>>

    private fun holders(mc: Minecraft, entityMap: Map<Class<*>, Render<*>?>?, skinMap: Map<String, RenderPlayer?>?): List<Any?> {
        val all = ArrayList<Any?>()
        all.add(mc)
        all.add(mc.entityRenderer)
        all.add(mc.ingameGUI)
        all.add(mc.itemRenderer)
        mc.currentScreen?.let { all.add(it) }
        if (entityMap != null) {
            all.addAll(entityMap.values)
        }
        if (skinMap != null) {
            all.addAll(skinMap.values)
        }
        return all
    }

    private fun installRenderItem(
        mc: Minecraft,
        rm: RenderManager?,
        entityMap: Map<Class<*>, Render<*>?>?,
        skinMap: Map<String, RenderPlayer?>?,
    ) {
        val old = mc.renderItem
        val f = Swap.upgrade(old, RenderItem::class.java, FvRenderItem::class.java)
        if (f == null || MC_RENDER_ITEM == null) {
            return
        }
        if (f !== old) {
            repoint(old, f, mc, entityMap, skinMap)
        }
        Hooks.on(*ICON_HOOKS)
        UNDO.add {
            val cur = mc.renderItem
            if (Swap.ours(cur, FvRenderItem::class.java)) {
                val plain = Swap.downgrade(cur, RenderItem::class.java)
                repoint(cur, plain, mc, entityMap(rm), skinMap(rm))
            }
        }
    }

    private fun repoint(from: Any?, to: Any?, mc: Minecraft, entityMap: Map<Class<*>, Render<*>?>?, skinMap: Map<String, RenderPlayer?>?) {
        for (h in holders(mc, entityMap, skinMap)) {
            Swap.rebind(h, from, to)
        }
        replaceListener(mc, from, to)
    }

    @Suppress("UNCHECKED_CAST")
    private fun replaceListener(mc: Minecraft, from: Any?, to: Any?) {
        val manager = mc.resourceManager
        if (RELOAD_LISTENERS == null || manager !is IReloadableResourceManager) {
            return
        }
        val list = Swap.get(RELOAD_LISTENERS, manager) as? MutableList<Any?> ?: return
        for (i in list.indices) {
            if (list[i] === from) {
                list[i] = to
            }
        }
    }

    private fun installItemRenderer(mc: Minecraft) {
        val old = mc.itemRenderer
        if (ITEM_TO_RENDER == null || MC_ITEM_RENDERER == null) {
            return
        }
        val f = Swap.upgrade(old, ItemRenderer::class.java, FvItemRenderer::class.java) ?: return
        if (f !== old) {
            Swap.rebind(mc, old, f)
            Swap.rebind(mc.entityRenderer, old, f)
        }
        Hooks.on(*FIRST_PERSON_HOOKS)
        UNDO.add {
            val cur = mc.itemRenderer
            if (Swap.ours(cur, FvItemRenderer::class.java)) {
                val plain = Swap.downgrade(cur, ItemRenderer::class.java)
                Swap.rebind(mc, cur, plain)
                Swap.rebind(mc.entityRenderer, cur, plain)
            }
        }
    }

    internal fun syncWorldItems() {
        val entityMap = entityMap(Minecraft.getMinecraft().renderManager) ?: return
        if (entityMap[EntityItem::class.java]?.javaClass == RenderEntityItem::class.java) {
            swapIn(entityMap, EntityItem::class.java, RenderEntityItem::class.java, FvRenderEntityItem::class.java)
        }
        if (entityMap[EntityItemFrame::class.java]?.javaClass == RenderItemFrame::class.java) {
            swapIn(entityMap, EntityItemFrame::class.java, RenderItemFrame::class.java, FvRenderItemFrame::class.java)
        }
        if (entityMap[EntityArmorStand::class.java]?.javaClass == ArmorStandRenderer::class.java) {
            swapIn(entityMap, EntityArmorStand::class.java, ArmorStandRenderer::class.java, FvArmorStandRenderer::class.java)
        }
    }

    private fun installWorldItems(entityMap: MutableMap<Class<*>, Render<*>?>) {
        if (swapIn(entityMap, EntityItem::class.java, RenderEntityItem::class.java, FvRenderEntityItem::class.java)) {
            Hooks.on(*DROPPED_HOOKS)
        }
        if (swapIn(entityMap, EntityItemFrame::class.java, RenderItemFrame::class.java, FvRenderItemFrame::class.java)) {
            Hooks.on(*FRAME_HOOKS)
        }
    }

    private fun <T : Render<*>, S : T> swapIn(map: MutableMap<Class<*>, Render<*>?>, entityClass: Class<*>, base: Class<T>, sub: Class<S>): Boolean {
        val old = map[entityClass]
        val f = Swap.upgrade(old, base, sub) ?: return false
        if (f !== old) {
            map[entityClass] = f
            rebindLayers(f, old, f)
        }
        UNDO.add {
            val cur = map[entityClass]
            if (cur === f) {
                val plain = Swap.downgrade(cur, base)
                map[entityClass] = plain
                rebindLayers(plain, cur, plain)
            }
        }
        return true
    }

    private fun rebindLayers(renderer: Any?, from: Any?, to: Any?) {
        if (renderer !is RendererLivingEntity<*>) {
            return
        }
        val layers = layers(renderer) ?: return
        for (l in layers) {
            Swap.rebind(l, from, to)
            if (l is FvLayer) {
                Swap.rebind(l.inner, from, to)
            }
        }
    }

    private fun installPlayers(rm: RenderManager?, skinMap: MutableMap<String, RenderPlayer?>) {
        var any = false
        for ((key, old) in ArrayList(skinMap.entries)) {
            val f = Swap.upgrade(old, RenderPlayer::class.java, FvRenderPlayer::class.java) ?: continue
            any = true
            if (f !== old) {
                skinMap[key] = f
                if (PLAYER_RENDERER != null && Swap.get(PLAYER_RENDERER, rm) === old) {
                    Swap.set(PLAYER_RENDERER, rm, f)
                }
                rebindLayers(f, old, f)
            }
            installPlayerModels(f)
            installCosmetics(f)
            UNDO.add {
                val cur = skinMap[key]
                if (cur === f) {
                    val plain = Swap.downgrade(cur, RenderPlayer::class.java)
                    skinMap[key] = plain
                    if (PLAYER_RENDERER != null && Swap.get(PLAYER_RENDERER, rm) === cur) {
                        Swap.set(PLAYER_RENDERER, rm, plain)
                    }
                    rebindLayers(plain, cur, plain)
                }
            }
        }
        if (any) {
            Hooks.on(*PLAYER_HOOKS)
        }
    }

    private fun installCosmetics(r: RenderPlayer) {
        val list = layers(r) ?: return
        list.removeAll { it is CosmeticLayer }
        val layer = CosmeticLayer(r)
        list.add(layer)
        Hooks.on(*COSMETIC_HOOKS)
        UNDO.add { list.remove(layer) }
    }

    private fun installPlayerModels(r: RendererLivingEntity<*>) {
        val mainModel = MAIN_MODEL ?: return
        val old = Swap.get(mainModel, r) as ModelBase?
        if (old != null && (old.javaClass == ModelPlayer::class.java || Swap.ours(old, FvModelPlayer::class.java))) {
            val m = Swap.upgrade(old, ModelPlayer::class.java, FvModelPlayer::class.java)
            if (m != null) {
                if (m !== old) {
                    Swap.set(mainModel, r, m)
                    rebindLayers(r, old, m)
                }
                Hooks.on("armPose")
                UNDO.add {
                    val cur = Swap.get(mainModel, r)
                    if (cur === m) {
                        val plain = Swap.downgrade(cur, ModelPlayer::class.java)
                        Swap.set(mainModel, r, plain)
                        rebindLayers(r, cur, plain)
                    }
                }
            }
        }
        val layers = layers(r)
        if (layers == null || ARMOR_LEGGINGS == null || ARMOR_ARMOR == null) {
            return
        }
        for (layerRenderer in layers) {
            val layer = if (layerRenderer is FvLayer) layerRenderer.inner else layerRenderer
            if (layer !is LayerArmorBase<*>) {
                continue
            }
            for (f in arrayOf(ARMOR_LEGGINGS, ARMOR_ARMOR)) {
                val model = Swap.get(f, layer)
                if (model == null || model.javaClass != ModelBiped::class.java) {
                    continue
                }
                val m2 = Swap.upgrade(model, ModelBiped::class.java, FvModelBiped::class.java) ?: continue
                Swap.set(f, layer, m2)
                Hooks.on("armorPose")
                UNDO.add {
                    if (Swap.get(f, layer) === m2) {
                        Swap.set(f, layer, Swap.downgrade(m2, ModelBiped::class.java))
                    }
                }
            }
        }
    }

    private fun installArmorStand(map: MutableMap<Class<*>, Render<*>?>) {
        swapIn(map, EntityArmorStand::class.java, ArmorStandRenderer::class.java, FvArmorStandRenderer::class.java)
    }

    private fun wrapAllLayers(entityMap: Map<Class<*>, Render<*>?>, skinMap: Map<String, RenderPlayer?>?) {
        val seen = IdentityHashMap<Render<*>, Boolean>()
        val all = ArrayList<Render<*>?>(entityMap.values)
        if (skinMap != null) {
            all.addAll(skinMap.values)
        }
        var any = false
        for (render in all) {
            if (render !is RendererLivingEntity<*> || seen.put(render, true) != null) {
                continue
            }
            val layers = layers(render) ?: continue
            for (i in layers.indices) {
                val l = layers[i]
                val kind = when (l) {
                    is LayerArmorBase<*> -> LAYER_ARMOR
                    is LayerCustomHead -> LAYER_HEAD
                    is LayerHeldItem -> LAYER_HELD
                    is LayerCape -> LAYER_CAPE
                    else -> 0
                }
                if (kind == 0) {
                    continue
                }
                layers[i] = FvLayer(l, kind, render)
                any = true
            }
            UNDO.add {
                for (i in layers.indices) {
                    val l = layers[i]
                    if (l is FvLayer) {
                        layers[i] = l.inner
                    }
                }
            }
        }
        if (any) {
            Hooks.on(*LAYER_HOOKS)
        }
    }

    private fun fail(t: Throwable) {
        GlRecovery.afterFailure()
        if (!failed) {
            failed = true
            Core.LOG.error("Hooks: a rendering hook threw; it is logged once", t)
        }
    }

    class FvRenderItemFrame(rm: RenderManager?, ri: RenderItem?) : RenderItemFrame(rm, ri) {
        override fun doRender(entity: EntityItemFrame?, x: Double, y: Double, z: Double, entityYaw: Float, partialTicks: Float) {
            WeaponHooks.worldItemEntity(entity, partialTicks)
            framed++
            try {
                super.doRender(entity, x, y, z, entityYaw, partialTicks)
            } finally {
                framed--
            }
        }
    }

    class FvRenderEntityItem(rm: RenderManager?, ri: RenderItem?) : RenderEntityItem(rm, ri) {
        override fun doRender(entity: EntityItem?, x: Double, y: Double, z: Double, entityYaw: Float, partialTicks: Float) {
            WeaponHooks.worldItemEntity(entity, partialTicks)
            dropped++
            try {
                super.doRender(entity, x, y, z, entityYaw, partialTicks)
            } finally {
                dropped--
            }
        }
    }

    class FvRenderItem(tm: TextureManager?, mm: ModelManager?) : RenderItem(tm, mm) {
        override fun renderItemAndEffectIntoGUI(stack: ItemStack?, x: Int, y: Int) {
            if (Bridge.active() && WeaponHooks.icon(stack, x, y, zLevel)) {
                return
            }
            super.renderItemAndEffectIntoGUI(stack, x, y)
        }

        override fun renderItemIntoGUI(stack: ItemStack?, x: Int, y: Int) {
            if (Bridge.active() && WeaponHooks.icon(stack, x, y, zLevel)) {
                return
            }
            super.renderItemIntoGUI(stack, x, y)
        }

        override fun renderItem(stack: ItemStack?, model: IBakedModel?) {
            if (dropped > 0 && Bridge.active() && WeaponHooks.worldItem(stack, false)) {
                return
            }
            super.renderItem(stack, model)
        }

        @Suppress("DEPRECATION")
        override fun renderItem(stack: ItemStack?, type: ItemCameraTransforms.TransformType?) {
            if (framed > 0 && Bridge.active() && WeaponHooks.worldItem(stack, true)) {
                return
            }
            super.renderItem(stack, type)
        }
    }

    class FvItemRenderer(mc: Minecraft?) : ItemRenderer(mc) {
        override fun renderItemInFirstPerson(partialTicks: Float) {
            CameraHooks.handItemStart()
            try {
                if (Bridge.active() && WeaponHooks.firstPerson(Swap.get(ITEM_TO_RENDER, this) as ItemStack?, partialTicks)) {
                    return
                }
                super.renderItemInFirstPerson(partialTicks)
                if (Bridge.active()) {
                    WeaponHooks.firstPersonEnd(partialTicks)
                }
            } finally {
                CameraHooks.handItemEnd()
            }
        }
    }

    class FvModelBiped(scale: Float) : ModelBiped(scale) {
        override fun setRotationAngles(
            limbSwing: Float,
            limbSwingAmount: Float,
            ageInTicks: Float,
            netHeadYaw: Float,
            headPitch: Float,
            scaleFactor: Float,
            entity: Entity?,
        ) {
            super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entity)
            if (Bridge.active()) {
                WeaponHooks.armorPose(this, entity)
            }
        }
    }

    class FvModelPlayer(scale: Float, smallArms: Boolean) : ModelPlayer(scale, smallArms) {
        override fun setRotationAngles(
            limbSwing: Float,
            limbSwingAmount: Float,
            ageInTicks: Float,
            netHeadYaw: Float,
            headPitch: Float,
            scaleFactor: Float,
            entity: Entity?,
        ) {
            super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entity)
            if (Bridge.active()) {
                WeaponHooks.armPose(this, entity, limbSwing, limbSwingAmount, ageInTicks)
            }
        }
    }

    class FvArmorStandRenderer(rm: RenderManager?) : ArmorStandRenderer(rm) {
        override fun renderLivingLabel(entity: EntityArmorStand?, str: String?, x: Double, y: Double, z: Double, maxDistance: Int) {
            if (Bridge.active() && UiHooks.nametag(this, entity, str, x, y, z, maxDistance)) {
                return
            }
            super.renderLivingLabel(entity, str, x, y, z, maxDistance)
        }
    }

    class FvRenderPlayer(rm: RenderManager?) : RenderPlayer(rm) {
        override fun doRender(entity: AbstractClientPlayer?, x: Double, y: Double, z: Double, entityYaw: Float, partialTicks: Float) {
            try {
                if (Bridge.active() && Bridge.events()?.onRenderPlayer(entity) == true) {
                    return
                }
            } catch (t: Throwable) {
                fail(t)
            }
            super.doRender(entity, x, y, z, entityYaw, partialTicks)
        }

        override fun doRenderShadowAndFire(entity: Entity?, x: Double, y: Double, z: Double, yaw: Float, partialTicks: Float) {
            if (Bridge.active() && KillHooks.hideShadow(entity)) {
                return
            }
            super.doRenderShadowAndFire(entity, x, y, z, yaw, partialTicks)
        }

        override fun renderLivingLabel(entity: AbstractClientPlayer?, str: String?, x: Double, y: Double, z: Double, maxDistance: Int) {
            if (Bridge.active() && UiHooks.nametag(this, entity, str, x, y, z, maxDistance)) {
                return
            }
            super.renderLivingLabel(entity, str, x, y, z, maxDistance)
        }

        override fun renderName(entity: AbstractClientPlayer?, x: Double, y: Double, z: Double) {
            if (Bridge.active() && entity != null && entity.isSneaking && canRenderName(entity) &&
                entity.getDistanceSqToEntity(renderManager.livingPlayer) < 1024.0
            ) {
                GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
                if (UiHooks.nametagSneaking(this, entity, x, y, z)) {
                    return
                }
            }
            super.renderName(entity, x, y, z)
        }

        override fun canRenderName(entity: AbstractClientPlayer?): Boolean =
            (if (Bridge.active()) UiHooks.nametagOwn(entity) else null) ?: super.canRenderName(entity)
    }

    internal class FvLayer(wrapped: LayerRenderer<*>, private val kind: Int, private val owner: RendererLivingEntity<*>) :
        LayerRenderer<EntityLivingBase> {
        @Suppress("UNCHECKED_CAST")
        val inner: LayerRenderer<EntityLivingBase> = wrapped as LayerRenderer<EntityLivingBase>

        override fun doRenderLayer(
            entity: EntityLivingBase?,
            limbSwing: Float,
            limbSwingAmount: Float,
            partialTicks: Float,
            ageInTicks: Float,
            netHeadYaw: Float,
            headPitch: Float,
            scale: Float,
        ) {
            if (!Bridge.active()) {
                inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale)
                return
            }
            if (kind == LAYER_HEAD) {
                if (MiscHooks.hideHead(entity)) {
                    return
                }
                inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale)
                return
            }
            if (kind == LAYER_HELD) {
                val model = owner.getMainModel()
                if (WeaponHooks.heldItem(model, entity, partialTicks)) {
                    return
                }
                inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale)
                WeaponHooks.heldItemEnd(model, entity)
                return
            }
            if (kind == LAYER_CAPE) {
                if (CosmeticHooks.hidesCape(entity)) {
                    return
                }
                inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale)
                return
            }
            val player = entity as? EntityPlayer
            var hidden: Array<ItemStack?>? = null
            if (player != null) {
                val armor = player.inventory.armorInventory
                for (slot in 1..min(ARMOR_SLOTS, armor.size)) {
                    if (armor[slot - 1] == null || !MiscHooks.hideArmor(entity, slot)) {
                        continue
                    }
                    if (hidden == null) {
                        hidden = arrayOfNulls(armor.size)
                    }
                    hidden[slot - 1] = armor[slot - 1]
                    armor[slot - 1] = null
                }
            }
            try {
                inner.doRenderLayer(entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch, scale)
            } finally {
                if (player != null && hidden != null) {
                    val armor = player.inventory.armorInventory
                    for (i in hidden.indices) {
                        if (hidden[i] == null || armor[i] != null) {
                            continue
                        }
                        armor[i] = hidden[i]
                    }
                }
            }
        }

        override fun shouldCombineTextures(): Boolean = inner.shouldCombineTextures()
    }
}
