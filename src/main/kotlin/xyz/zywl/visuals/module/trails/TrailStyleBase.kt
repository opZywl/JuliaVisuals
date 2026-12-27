/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.trails

import java.util.Collections
import java.util.Locale
import java.util.function.BooleanSupplier
import xyz.zywl.visuals.core.Core
import xyz.zywl.visuals.fx.Breeze
import xyz.zywl.visuals.fx.FxParticles
import xyz.zywl.visuals.fx.pass.FxPass
import xyz.zywl.visuals.fx.style.Signature
import xyz.zywl.visuals.fx.style.StyleMaterials
import xyz.zywl.visuals.fx.trail.TrailAnchor
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Vfx
import xyz.zywl.visuals.render.material.Finish
import xyz.zywl.visuals.render.material.Material
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting

abstract class TrailStyleBase protected constructor(
    @JvmField protected val module: TrailsModule,
    @JvmField protected val type: TrailStyle,
    spec: Spec,
) : SettingStyle {
    @JvmField val color: ColorSetting
    @JvmField val colorAlong: ModeSetting<ColorAlong>
    @JvmField val size: SliderSetting
    @JvmField val length: SliderSetting
    @JvmField val opacity: SliderSetting
    @JvmField val glow: SliderSetting
    @JvmField val speedScaling: SliderSetting
    @JvmField val maxLength: SliderSetting?
    @JvmField val taper: SliderSetting?
    @JvmField val smoothing: SliderSetting?
    @JvmField val whenStop: ModeSetting<WhenStop>?
    @JvmField val fadeCurve: ModeSetting<FadeCurve>
    @JvmField val density: SliderSetting?
    @JvmField val followWind: SliderSetting?
    @JvmField val animSpeed: SliderSetting?
    @JvmField val anchor: ModeSetting<TrailAnchor>?
    @JvmField val on: BooleanSetting
    @JvmField internal var tint = 0
    @JvmField internal var light = 1.0f
    @JvmField internal var matLight = 1.0f
    @JvmField internal var night = 0.0f
    @JvmField internal var passFailed = false
    private val fixedAnchor: TrailAnchor?
    private val settings = ArrayList<Setting>()
    private val signature = Signature()
    private var lookTargets: List<SliderSetting>? = null
    private val dueHead = DoubleArray(3)
    private var dueTravel = 0.0
    private var dueBehind = 0.0
    private var dueStep = 0.0

    init {
        val id = type.name.lowercase(Locale.ROOT)
        val name = type.displayName()
        val path = type.isPath()
        val colorDescription = name + "'s color (Global follows the mod's Global Color)."
        color = own(
            if (spec.signature) ColorSetting(id + ".color", spec.colorName, colorDescription, ColorSetting.Mode.STATIC, spec.color, spec.gradientTo, 1.0)
            else ColorSetting(id + ".color", spec.colorName, colorDescription, spec.color),
            "Colors",
        )
        if (spec.signature) signature.add(color, spec.color)
        colorAlong = own(ModeSetting(id + ".colorAlong", "Color Along the Trail", "How the color slot's gradient runs along the trail.", ColorAlong::class.java, spec.along ?: (if (path) ColorAlong.HEAD_TO_TAIL else ColorAlong.BY_AGE)), "Colors")
        val sz = spec.size
        size = own(SliderSetting(id + ".size", "Size", if (path) "How thick the trail is." else "How big its pieces are.", sz[0], sz[1], sz[2], sz[3]).unit(spec.sizeUnit), "Size & strength")
        length = own(SliderSetting(id + ".length", "Length", if (path) "How long the trail lasts behind you." else "How long each piece lasts.", 0.2, 5.0, spec.length, 0.1).unit("s"), "Size & strength")
        maxLength = if (path) own(SliderSetting(id + ".maxLength", "Max Length", "Caps the trail's length at high speed (speed potions, flying, horses).", 1.0, 30.0, 8.0, 0.5).unit(" blocks"), "Size & strength") else null
        opacity = own(SliderSetting(id + ".opacity", "Opacity", "How solid the trail looks.", 0.0, 100.0, 85.0, 1.0).unit("%"), "Size & strength")
        glow = own(SliderSetting(id + ".glow", "Glow", "The soft glow around it.", 0.0, 100.0, 50.0, 1.0).unit("%"), "Size & strength")
        density = if (path) null else own(SliderSetting(id + ".density", "Density", "How many pieces it drops per block traveled.", 0.0, 200.0, 100.0, 5.0).unit("%"), "Size & strength")
        taper = if (path) own(SliderSetting(id + ".taper", "Taper", "How much the trail narrows towards its tail.", 0.0, 100.0, spec.taper, 1.0).unit("%"), "Size & strength") else null
        whenStop = if (path) own(ModeSetting(id + ".whenStop", "When I Stop", "What the trail does when you stop moving.", WhenStop::class.java, WhenStop.FADE), "Motion") else null
        speedScaling = own(SliderSetting(id + ".speedScaling", "Speed Scaling", "Faster movement makes the trail longer, thicker and brighter (walking is 4.3 blocks/s, sprinting 5.6).", 0.0, 100.0, 50.0, 1.0).unit("%"), "Motion")
        smoothing = if (path) own(SliderSetting(id + ".smoothing", "Smoothing", "How smoothly the trail curves; 0% follows every step.", 0.0, 100.0, 60.0, 1.0).unit("%"), "Motion") else null
        fadeCurve = own(ModeSetting(id + ".fadeCurve", "Fade Curve", "How the trail fades with age.", FadeCurve::class.java, spec.fade), "Motion")
        animSpeed = if (spec.animated) own(SliderSetting(id + ".animSpeed", "Animation Speed", "Twinkle, flicker, spin and pulse speed.", 25.0, 300.0, 100.0, 5.0).unit("%"), "Motion") else null
        followWind = if (spec.windy) own(SliderSetting(id + ".followWind", "Follow Wind", "How much its floating pieces drift with Ambience's wind (with the snow and the leaves).", 0.0, 100.0, 30.0, 1.0).unit("%"), "Motion") else null
        fixedAnchor = if (spec.anchorFixed) spec.anchor else null
        anchor = if (spec.anchorFixed) null else own(ModeSetting(id + ".anchor", "Anchor", "Where the trail comes from. Both feet and Hands make two trails, one each side.", TrailAnchor::class.java, spec.anchor).style(ModeSetting.Style.CHIPS), "Style options")
        on = BooleanSetting(id + ".on", name, name + " runs with the other styles switched on (Combine Styles).", type.ordinal == 0)
            .group<BooleanSetting>("Style").nested<BooleanSetting>().ownedBy<BooleanSetting>(this)
        settings.add(on)
    }

    protected fun secondColor(key: String, name: String, description: String, argb: Int, staticWhite: Boolean): ColorSetting {
        val id = type.name.lowercase(Locale.ROOT) + "." + key
        val c = if (staticWhite) ColorSetting(id, name, description, ColorSetting.Mode.STATIC, argb, argb, 1.0).skipSetAll()
            else ColorSetting(id, name, description, argb).secondary()
        c.group<ColorSetting>("Colors")
        c.ownedBy<ColorSetting>(this)
        settings.add(1, c)
        return c
    }

    protected fun signatureColor(key: String, name: String, description: String, argb: Int, gradientTo: Int): ColorSetting {
        val c = ColorSetting(type.name.lowercase(Locale.ROOT) + "." + key, name, description, ColorSetting.Mode.STATIC, argb, gradientTo, 1.0).secondary()
        c.group<ColorSetting>("Colors")
        c.ownedBy<ColorSetting>(this)
        settings.add(1, c)
        signature.add(c, argb)
        return c
    }

    private fun <S : Setting> own(setting: S, group: String): S {
        setting.group<S>(group)
        setting.ownedBy<S>(this)
        settings.add(setting)
        return setting
    }

    protected fun doesNotApply(vararg settings: Setting?) {
        for (setting in settings) {
            if (setting == null) continue
            setting.visibleWhen<Setting>(NEVER)
            setting.notSearched<Setting>()
        }
    }

    protected fun <S : Setting> setting(setting: S): S = own(setting, "Style options")

    fun signature(): Signature = signature

    protected fun signature(slot: ColorSetting, color: Int) {
        signature.add(slot, color)
    }

    protected fun materialSetting(made: Material, description: String): ModeSetting<Material> {
        val m = own(StyleMaterials.material(type.name.lowercase(Locale.ROOT), made, description), "Colors")
        signature.material(m, made)
        return m
    }

    protected fun finishSetting(finish: Finish, material: ModeSetting<Material>): ModeSetting<Finish> =
        own(StyleMaterials.finish(type.name.lowercase(Locale.ROOT), finish, material), "Colors")

    final override fun styleName(): String = type.displayName()

    final override fun isShown(): Boolean = module.style.get() == type

    final override fun isActive(): Boolean = isShown()

    final override fun isMultiple(): Boolean = false

    final override fun show() {
        module.style.set(type)
    }

    final override fun searchGroup(group: String?): String =
        if (group == null || group == type.displayName()) type.displayName() else type.displayName() + " \u203a " + group

    final override fun foundElsewhereByNameOnly(): Boolean = true

    fun getSettings(): List<Setting> = Collections.unmodifiableList(settings)

    fun getType(): TrailStyle = type

    fun anchor(): TrailAnchor = fixedAnchor ?: anchor!!.get()

    fun lookTargets(): List<SliderSetting> {
        lookTargets?.let { return it }
        val out = ArrayList<SliderSetting>()
        out.add(size)
        out.add(length)
        out.add(opacity)
        out.add(glow)
        out.add(speedScaling)
        if (animSpeed != null) out.add(animSpeed)
        addLookTargets(out)
        return Collections.unmodifiableList(out).also { lookTargets = it }
    }

    protected open fun addLookTargets(out: MutableList<SliderSetting>) {}

    open fun sprintOnly(): Boolean = false

    open fun worksOnShots(): Boolean = true

    fun cap(p: PlayerTrail): Float =
        if (maxLength == null) Float.MAX_VALUE else if (p.maxLength > 0.0f) p.maxLength else maxLength.getFloat()

    open fun render(p: PlayerTrail, f: TrailFrame) {}

    open fun passes(): Int = 0

    open fun renderPass(p: PlayerTrail, f: TrailFrame, pass: FxPass) {}

    open fun renderPiecesPass(f: TrailFrame, pass: FxPass) {}

    @JvmName("piecesState")
    internal fun piecesState() {
        tint = 0
        light = 1.0f
        matLight = 1.0f
        night = 0.0f
    }

    protected fun spawnPass(pass: FxPass?): Boolean = pass == null || (passes() and (pass.bit() - 1)) == 0

    protected fun materialFor(chosen: Material): Material = if (tint != 0) Material.CUSTOM else chosen

    open fun stateForTest(): String? = null

    protected open fun newStore(): Store? = null

    @Suppress("UNCHECKED_CAST")
    protected fun <T : Store> store(f: TrailFrame): T? {
        var cached = f.store(type)
        if (cached == null) {
            cached = newStore()
            f.setStore(type, cached)
        }
        return cached as T?
    }

    protected open fun drawStore(f: TrailFrame, store: Store) {}

    open fun update(f: TrailFrame) {
        f.piecesIfAny(type)?.update(f.dt)
        f.store(type)?.update(f.dt)
    }

    open fun renderPieces(f: TrailFrame) {
        tint = 0
        light = 1.0f
        val s = f.store(type)
        if (s != null && s.size() > 0) drawStore(f, s)
        f.piecesIfAny(type)?.render(f.viewX, f.viewY, f.viewZ)
    }

    protected fun piecesDue(p: PlayerTrail, perBlock: Double, max: Int): Int {
        val path = p.path ?: return 0
        if (!p.attached || p.ghost) return 0
        val most = if (p.isShot) max * SHOT_PIECES else max
        val rate = perBlock * (if (density != null) density.getFloat() / 100.0 else 1.0) * (if (p.reduced) 0.5 else 1.0) * p.density
        if (rate <= 0.0) return 0
        val st = p.style!!
        val traveled = path.traveled() + path.sinceLast(p.headX, p.headY, p.headZ)
        val step = 1.0 / rate
        val side = p.side
        if (st.next[side] < traveled - (if (p.isShot) SHOT_BEHIND else 2.0) || st.next[side] > traveled + step * 2.0) {
            st.next[side] = traveled + step * 0.5
        }
        dueHead[0] = p.headX
        dueHead[1] = p.headY
        dueHead[2] = p.headZ
        dueTravel = traveled
        dueBehind = traveled - st.next[side]
        dueStep = step
        var n = 0
        while (st.next[side] <= traveled && n < most) {
            st.next[side] += step
            ++n
        }
        if (st.next[side] <= traveled) st.next[side] = traveled + step * 0.5
        return n
    }

    protected fun crowded(p: PlayerTrail, used: Int, most: Int): Boolean = p.isShot && used > most * SHOT_SHARE

    protected fun lifeOf(p: PlayerTrail, perBlock: Double, most: Int, life: Float): Float {
        if (!p.isShot) return life
        val rate = perBlock * (if (density != null) density.getFloat() / 100.0 else 1.0) * p.density * Math.max(1.0f, p.speed) * p.company
        return Math.min(life, (most * SHOT_SHARE * SHOT_SPARE / rate).toFloat())
    }

    protected fun placePiece(p: PlayerTrail, i: Int) {
        val path = p.path
        if (!p.isShot || path == null) return
        val at = dueTravel - Math.max(0.0, dueBehind - i * dueStep)
        var x = dueHead[0]
        var y = dueHead[1]
        var z = dueHead[2]
        var far = dueTravel
        for (j in path.count() - 1 downTo 0) {
            val near = path.distance(j)
            if (near <= at) {
                val u = if (far - near < 1.0E-6) 0.0 else (at - near) / (far - near)
                x = path.x(j) + (x - path.x(j)) * u
                y = path.y(j) + (y - path.y(j)) * u
                z = path.z(j) + (z - path.z(j)) * u
                break
            }
            x = path.x(j)
            y = path.y(j)
            z = path.z(j)
            far = near
        }
        p.headX = x
        p.headY = y
        p.headZ = z
    }

    protected fun away(p: PlayerTrail, f: TrailFrame, x: Double, y: Double, z: Double): Float {
        if (!p.isShot || f.nearOuter <= 0.0f) return Float.MAX_VALUE
        val dx = x - f.eyeX
        val dy = y - f.eyeY
        val dz = z - f.eyeZ
        return Math.sqrt(dx * dx + dy * dy + dz * dz).toFloat()
    }

    protected fun near(p: PlayerTrail, f: TrailFrame, x: Double, y: Double, z: Double): Float =
        smooth(NEAREST, WHOLE, away(p, f, x, y, z))

    protected fun wind(f: TrailFrame, x: Double, y: Double, z: Double): FloatArray {
        WIND[2] = 0.0f
        WIND[1] = 0.0f
        WIND[0] = 0.0f
        val k = if (followWind == null) 0.0f else followWind.getFloat() / 100.0f
        if (k <= 0.0f) return WIND
        if (f.preview) {
            WIND[0] = 0.7f * k
            WIND[2] = 0.3f * k
            return WIND
        }
        val ambience = Core.instance!!.ambience
        if (ambience != null && ambience.windAt(x, y, z, WIND)) {
            WIND[0] *= k
            WIND[1] *= k
            WIND[2] *= k
        } else {
            WIND[2] = 0.0f
            WIND[1] = 0.0f
            WIND[0] = 0.0f
        }
        return WIND
    }

    protected fun breeze(f: TrailFrame, x: Double, y: Double, z: Double, follow: Float): FloatArray {
        val k = if (followWind != null) followWind.getFloat() / 100.0f else follow
        Breeze.at(x, y, z, f.preview, BREEZE)
        BREEZE[0] *= k
        BREEZE[1] *= k
        BREEZE[2] *= k
        return BREEZE
    }

    open fun pieceCount(f: TrailFrame): Int {
        val p = f.piecesIfAny(type)
        val s = f.store(type)
        return (p?.size() ?: 0) + (s?.size() ?: 0)
    }

    fun lengthNow(speed: Float): Float = length.getFloat() * (1.0f + speedBoost(speed))

    fun speedBoost(speed: Float): Float {
        val s = Math.max(-0.5f, Math.min(1.5f, (speed - WALK) / WALK))
        return s * speedScaling.getFloat() / 100.0f
    }

    fun fade(a: Float): Float {
        val x = Math.max(0.0f, Math.min(1.0f, a))
        return when (fadeCurve.get()) {
            FadeCurve.LINEAR -> 1.0f - x
            FadeCurve.LATE -> 1.0f - x * x * x
            FadeCurve.EASE_OUT -> (1.0f - x) * (1.0f - x)
        }
    }

    fun colorAt(headToTail: Float, age: Float, speed: Float, time: Double, shift: Float): Int {
        val c = gradientAt(headToTail, age, speed, time, shift)
        return if (light < 0.999f) ColorUtil.shade(c, light) else c
    }

    private fun gradientAt(headToTail: Float, age: Float, speed: Float, time: Double, shift: Float): Int {
        if (tint != 0) return tint
        var pos = when (colorAlong.get()) {
            ColorAlong.BY_AGE -> age
            ColorAlong.BY_SPEED -> speedPos(speed)
            ColorAlong.HEAD_TO_TAIL -> headToTail
        }
        pos = Math.max(0.0f, Math.min(1.0f, pos))
        if (shift != 0.0f) {
            pos += shift
            pos -= Math.floor((pos / 2.0f).toDouble()).toFloat() * 2.0f
            if (pos > 1.0f) pos = 2.0f - pos
        }
        return color.getColor(pos, time)
    }

    protected fun slotColor(slot: ColorSetting, pos: Float, time: Double): Int {
        val c = if (tint != 0) tint else slot.getColor(pos, time)
        return if (light < 0.999f) ColorUtil.shade(c, light) else c
    }

    protected fun colorPiece(pool: FxParticles, spot: Float, ageFrom: Float, speed: Float): FxParticles {
        if (tint != 0 || light < 0.999f) return pool.color(colorAt(spot, ageFrom, speed, ColorSetting.clock(), 0.0f))
        return when (colorAlong.get()) {
            ColorAlong.BY_AGE -> pool.color(color, ageFrom).colorAge(1.0f)
            ColorAlong.BY_SPEED -> pool.color(color, speedPos(speed))
            ColorAlong.HEAD_TO_TAIL -> pool.color(color, spot)
        }
    }

    @JvmName("fill")
    internal fun fill(p: PlayerTrail, f: TrailFrame, k: Int, baseWidth: Float, taperAmount: Float, shift: Float): Int {
        val s = p.shape!!
        val from = s.runStart[k]
        val to = s.runEnd[k]
        val maxAge = Math.max(0.05f, p.maxAge)
        val tp = if (taperAmount >= 0.0f) taperAmount else if (taper == null) 0.0f else taper.getFloat() / 100.0f
        val total = Math.max(0.001f, s.length)
        val cap = cap(p)
        val op = opacity.getFloat() / 100.0f * p.alpha
        val thinnest = if (p.isShot) SHOT_PIXELS else PIXELS
        var n = 0
        var i = from
        while (i < to && n < 1024) {
            val wx = s.x[i]
            val wy = s.y[i]
            val wz = s.z[i]
            val u = Math.min(1.0f, s.along[i] / total)
            val age = s.age[i] / maxAge
            val boost = speedBoost(s.speed[i])
            var w = baseWidth * (1.0f - tp * u) * Math.sqrt(Math.max(0.25f, 1.0f + boost).toDouble()).toFloat() * p.widthScale
            var alpha = op * fade(age) * Math.min(1.3f, 1.0f + boost) * smooth(0.0f, 0.3f, s.along[i]) *
                (1.0f - smooth(cap * 0.85f, cap, s.along[i])) * f.nearFade(wx, wy, wz) * f.fog(wx, wy, wz)
            if (p.isShot) w *= near(p, f, wx, wy, wz)
            val px = f.pixels(w, wx, wy, wz)
            if (px < thinnest && px > 0.0f) {
                alpha *= px / thinnest
                w *= thinnest / px
            }
            Vfx.X[n] = wx - f.viewX
            Vfx.Y[n] = wy - f.viewY
            Vfx.Z[n] = wz - f.viewZ
            Vfx.W[n] = w
            POINT_ALPHA[n] = Math.min(1.0f, alpha)
            Vfx.C[n] = ColorUtil.mulAlpha(colorAt(u, age, s.speed[i], f.colorTime, shift), POINT_ALPHA[n])
            ++n
            ++i
        }
        return n
    }

    protected fun recolor(p: PlayerTrail, f: TrailFrame, k: Int, n: Int, shift: Float) {
        val s = p.shape!!
        val from = s.runStart[k]
        val maxAge = Math.max(0.05f, p.maxAge)
        val total = Math.max(0.001f, s.length)
        for (j in 0 until n) {
            val i = from + j
            Vfx.C[j] = ColorUtil.mulAlpha(colorAt(Math.min(1.0f, s.along[i] / total), s.age[i] / maxAge, s.speed[i], f.colorTime, shift), POINT_ALPHA[j])
        }
    }

    enum class ColorAlong(private val label: String, private val details: String) : Displayable {
        HEAD_TO_TAIL("Head to tail", "The gradient from the head to the tail (pieces: along each line, up each ghost, or one spot each)"),
        BY_AGE("By age", "New parts take the start of the gradient, old ones its end"),
        BY_SPEED("By speed", "From walking speed to twice sprinting speed: speeding up shifts the color");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class WhenStop(private val label: String, private val details: String) : Displayable {
        FADE("Fade out", "The whole trail fades out"),
        RETRACT("Retract", "The tail pulls in towards you"),
        FREEZE("Freeze", "The trail stays where it is and fades over its Length");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class FadeCurve(private val label: String, private val details: String) : Displayable {
        LINEAR("Linear", "Fades evenly"),
        EASE_OUT("Ease out", "Fades quickly at first, then slowly"),
        LATE("Late fade", "Stays bright, then fades quickly");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    protected class Spec {
        @JvmField internal var colorName = "Trail"
        @JvmField internal var color = -9447169
        @JvmField internal var size = doubleArrayOf(0.05, 1.0, 0.25, 0.01)
        @JvmField internal var sizeUnit = " blocks"
        @JvmField internal var length = 1.0
        @JvmField internal var taper = 70.0
        @JvmField internal var anchor = TrailAnchor.WAIST
        @JvmField internal var anchorFixed = false
        @JvmField internal var animated = false
        @JvmField internal var windy = false
        @JvmField internal var along: ColorAlong? = null
        @JvmField internal var fade = FadeCurve.EASE_OUT
        @JvmField internal var signature = false
        @JvmField internal var gradientTo = 0

        fun color(name: String, argb: Int): Spec = apply {
            colorName = name
            color = argb
        }

        fun signature(gradientTo: Int): Spec = apply {
            signature = true
            this.gradientTo = gradientTo
        }

        fun size(min: Double, max: Double, def: Double, step: Double): Spec = apply {
            size = doubleArrayOf(min, max, def, step)
        }

        fun sizeUnit(unit: String): Spec = apply { sizeUnit = unit }

        fun length(seconds: Double): Spec = apply { length = seconds }

        fun taper(percent: Double): Spec = apply { taper = percent }

        fun anchor(a: TrailAnchor, fixed: Boolean): Spec = apply {
            anchor = a
            anchorFixed = fixed
        }

        fun animated(): Spec = apply { animated = true }

        fun windy(): Spec = apply { windy = true }

        fun along(a: ColorAlong): Spec = apply { along = a }

        fun fade(curve: FadeCurve): Spec = apply { fade = curve }
    }

    interface Store {
        fun update(dt: Float)
        fun size(): Int
        fun clear()
    }

    companion object {
        const val WALK = 4.3f
        const val SPRINT = 5.6f
        private const val PIXELS = 1.5f
        private const val SHOT_PIXELS = 4.0f
        private const val SHOT_PIECES = 4
        private const val SHOT_BEHIND = 32.0
        private const val SHOT_SHARE = 0.6f
        private const val SHOT_SPARE = 0.9f
        private const val NEAREST = 1.0f
        private const val WHOLE = 10.0f
        private val NEVER = BooleanSupplier { false }
        private val WIND = FloatArray(3)
        private val BREEZE = FloatArray(3)
        @JvmField internal val POINT_ALPHA = FloatArray(1024)

        // The JVM static bridge and its result type are both protected on TrailStyleBase.
        @Suppress("EXPOSED_FUNCTION_RETURN_TYPE")
        @JvmStatic
        protected fun spec(): Spec = Spec()

        @JvmStatic
        protected fun traveledAtHead(p: PlayerTrail): Double {
            val r = p.path ?: return 0.0
            if (r.count() == 0) return 0.0
            if (p.ghost && p.style != null) {
                var i = r.count() - 1
                while (i > 0 && r.time(i) > p.style!!.ghostUntil) --i
                return r.distance(i)
            }
            return r.traveled() + (if (p.attached) r.sinceLast(p.headX, p.headY, p.headZ) else 0.0)
        }

        @JvmStatic
        protected fun lit(color: Int, f: TrailFrame, x: Double, y: Double, z: Double): Int =
            if (f.lit) ColorUtil.shade(color, f.lightAt(x, y, z)) else color

        private fun speedPos(speed: Float): Float = Math.max(0.0f, Math.min(1.0f, (speed - WALK) / 6.8999996f))

        @JvmStatic
        protected fun smooth(a: Float, b: Float, x: Float): Float {
            val t = Math.max(0.0f, Math.min(1.0f, (x - a) / (b - a)))
            return t * t * (3.0f - 2.0f * t)
        }

        @JvmStatic
        protected fun core(color: Int, alpha: Float): Int = ColorUtil.mulAlpha(ColorUtil.core(color), alpha)
    }
}
