/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.ambience

import java.util.Collections
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.Supplier
import xyz.zywl.visuals.fx.Rng
import xyz.zywl.visuals.gui.widget.Widget
import xyz.zywl.visuals.render.ColorUtil
import xyz.zywl.visuals.render.Easing
import xyz.zywl.visuals.setting.BooleanSetting
import xyz.zywl.visuals.setting.ColorSetting
import xyz.zywl.visuals.setting.Displayable
import xyz.zywl.visuals.setting.ModeSetting
import xyz.zywl.visuals.setting.Setting
import xyz.zywl.visuals.setting.SettingStyle
import xyz.zywl.visuals.setting.SliderSetting
import xyz.zywl.visuals.setting.WidgetSetting

internal abstract class AmbientStyleBase(
    @JvmField protected val module: AmbienceModule,
    @JvmField protected val type: AmbientStyle,
    @JvmField internal val spec: Spec
) : SettingStyle {
    @JvmField val on: BooleanSetting
    @JvmField val color: ColorSetting
    @JvmField val density: SliderSetting
    @JvmField val size: SliderSetting
    @JvmField val speed: SliderSetting
    @JvmField val opacity: SliderSetting
    @JvmField val glowIntensity: SliderSetting
    @JvmField val followWind: SliderSetting
    @JvmField val customDistance: SliderSetting
    @JvmField val heightMin: SliderSetting
    @JvmField val heightMax: SliderSetting
    @JvmField val cap: SliderSetting
    @JvmField val glow: BooleanSetting
    @JvmField val distanceMode: ModeSetting<DistanceMode>
    @JvmField val time: ModeSetting<TimeRule>
    @JvmField val collides: BooleanSetting?
    @JvmField val preview: WidgetSetting
    private val own = ArrayList<Setting>()
    private val all = ArrayList<Setting>()

    // The public backing field remains null to Java until the first call to ensurePool.
    lateinit var pool: AmbientPool
    @JvmField var presence = 0.0f
    @JvmField var target = 0
    @JvmField protected val rng = Rng()
    private var seeds = 1
    @JvmField protected var wx = 0.0
    @JvmField protected var wy = 0.0
    @JvmField protected var wz = 0.0
    @JvmField protected var rx = 0.0
    @JvmField protected var ry = 0.0
    @JvmField protected var rz = 0.0
    @JvmField protected var dist = 0.0f
    @JvmField protected var fogK = 0.0f
    private var order = IntArray(0)
    private var keys = FloatArray(0)
    private var orderCount = -1

    init {
        rng.seed(type.ordinal * 7919 + 17)
        val k = type.key
        val name = type.displayName()
        on = BooleanSetting(k + ".on", name, "Turns " + name + " on or off. Any number of styles can be on at once.", spec.onByDefault).nested<BooleanSetting>()
        color = spec.color ?: ColorSetting(k + ".color", "Color", "The style's color.", -4204033)
        density = SliderSetting(k + ".density", "Density", spec.densityHelp, 0.0, 200.0, spec.density.toDouble(), 5.0).unit("%")
        density.info(
            Supplier { "\u2248 " + module.formatCount(estimate(radiusSetting())) + " particles" },
            BooleanSupplier { atDensityCap() }
        )
        cap = SliderSetting(k + ".cap", "Max Particles", "The most this style ever shows (the section also has a total cap).", 100.0, 4000.0, spec.cap.toDouble(), 50.0)
        size = SliderSetting(k + ".size", "Size", "Scales every particle.", 0.25, 3.0, 1.0, 0.05).unit("\u00d7")
        speed = SliderSetting(k + ".speed", "Speed", "How fast they move and animate.", 0.1, 3.0, 1.0, 0.05).unit("\u00d7")
        opacity = SliderSetting(k + ".opacity", "Opacity", "How strong they are.", 0.0, 100.0, spec.opacity.toDouble(), 5.0).unit("%")
        glow = BooleanSetting(k + ".glow", "Glow", "A soft glow around them.", spec.glow)
        glowIntensity = SliderSetting(k + ".glowIntensity", "Glow Intensity", "How bright the glow is.", 0.0, 200.0, spec.glowIntensity.toDouble(), 5.0).unit("%")
            .visibleWhen<SliderSetting>(BooleanSupplier { glow.get() })
        followWind = SliderSetting(k + ".followWind", "Follow Wind", "How much the shared wind carries them.", 0.0, 100.0, spec.followWind.toDouble(), 5.0).unit("%")
        distanceMode = ModeSetting(k + ".distanceMode", "Render Distance", "The section's distance or one of its own.", DistanceMode::class.java,
            if (spec.customDistance) DistanceMode.CUSTOM else DistanceMode.SECTION)
        customDistance = SliderSetting(k + ".distance", "Distance", "How far around you this style reaches.", 8.0, 96.0, spec.distance.toDouble(), 1.0).unit(" blocks")
            .visibleWhen<SliderSetting>(BooleanSupplier { distanceMode.get() == DistanceMode.CUSTOM })
        heightMin = SliderSetting(k + ".heightMin", "Lowest", "Lowest height above the ground.", 0.0, spec.heightLimit.toDouble(), spec.heightMin.toDouble(), 0.5).unit(" blocks")
        heightMax = SliderSetting(k + ".heightMax", "Highest", "Highest height above the ground.", 0.0, spec.heightLimit.toDouble(), spec.heightMax.toDouble(), 0.5).unit(" blocks")
        time = ModeSetting(k + ".time", "Time", "When it shows (where there are day and night).", TimeRule::class.java, spec.time)
        collides = spec.collides?.let { BooleanSetting(k + ".collides", "Collides with Blocks", "Never passes into solid blocks.", it) }
        preview = object : WidgetSetting(k + ".preview", "Preview", "The style live, as its settings are now, on a dark backdrop or by day.") {
            override fun createWidget(): Widget = AmbiencePreviewWidget(module, type)
        }
    }

    private fun atDensityCap(): Boolean = estimate(radiusSetting()) >= cap.getInt() && density.get() > 0.0

    protected fun <S : Setting> setting(setting: S): S {
        own.add(setting)
        return setting
    }

    fun getSettings(): List<Setting> {
        if (all.isEmpty()) {
            all.add(preview)
            all.add(color)
            all.addAll(own)
            if (spec.volume) {
                all.add(density)
            }
            all.add(size)
            all.add(speed)
            all.add(opacity)
            all.add(glow)
            all.add(glowIntensity)
            if (spec.volume) {
                all.add(followWind)
                all.add(heightMin)
                all.add(heightMax)
                all.add(distanceMode)
                all.add(customDistance)
            }
            all.add(time)
            if (collides != null) {
                all.add(collides)
            }
            if (spec.volume) {
                all.add(cap)
            }
            for (s in all) {
                s.group<Setting>(type.displayName())
                s.ownedBy<Setting>(this)
            }
        }
        return Collections.unmodifiableList(all)
    }

    final override fun styleName(): String {
        return type.displayName()
    }

    final override fun isShown(): Boolean {
        return module.editing.get() == type
    }

    final override fun isActive(): Boolean {
        return on.get()
    }

    final override fun isMultiple(): Boolean {
        return true
    }

    final override fun show() {
        module.editing.set(type)
    }

    fun getType(): AmbientStyle {
        return type
    }

    fun isOn(): Boolean {
        return on.get()
    }

    private fun radiusSetting(): Float {
        return if (distanceMode.get() == DistanceMode.CUSTOM) customDistance.getFloat() else module.renderDistance.getFloat()
    }

    fun radius(env: AmbientEnv): Float {
        if (env.preview) {
            return env.radius
        }
        val r: Float = if (distanceMode.get() == DistanceMode.CUSTOM) customDistance.getFloat() else module.renderDistance.getFloat()
        return Math.max(4.0f, Math.min(r, module.minecraftDistance()))
    }

    fun lowest(): Float {
        return Math.min(heightMin.getFloat(), heightMax.getFloat())
    }

    fun highest(): Float {
        return Math.max(heightMin.getFloat(), heightMax.getFloat())
    }

    open fun volume(r: Float): Double {
        val band: Float = Math.max(0.5f, highest() - lowest())
        return Math.PI * r.toDouble() * r.toDouble() * Math.min(band, 2.0f * r).toDouble()
    }

    open fun estimate(r: Float): Int {
        if (!spec.volume) {
            return fixedCount()
        }
        val n: Double = spec.baseDensity.toDouble() * density.get() / 100.0 * volume(Math.min(r, module.minecraftDistance()))
        return Math.min(cap.getInt().toLong(), Math.round(n)).toInt()
    }

    open fun fixedCount(): Int {
        return 0
    }

    fun timeAllows(env: AmbientEnv): Boolean {
        if (!env.dayCycle) {
            return true
        }
        return when (time.get()) {
            TimeRule.DAY -> env.daylight > 0.5f
            TimeRule.NIGHT -> env.daylight < 0.5f
            else -> true
        }
    }

    fun ensurePool(env: AmbientEnv) {
        val want: Int = when {
            env.preview -> Math.max(16, env.previewCap)
            spec.volume -> Math.max(cap.getInt(), 16)
            else -> Math.max(fixedCount(), 16)
        }
        if (!this::pool.isInitialized) {
            pool = AmbientPool(want, spec.tail)
        } else {
            pool.ensureCapacity(want)
        }
    }

    protected fun nextSeed(): Int {
        return Rng.mix(seeds++ * -1640531535 + type.ordinal)
    }

    fun tick(env: AmbientEnv, scale: Float, reseed: Boolean, refill: Boolean) {
        val dt: Float = 0.05f
        val want: Boolean = if (env.preview) timeAllows(env) else module.isEnabled && isOn() && timeAllows(env) && env.globalAlpha > 0.002f
        presence = Easing.approach(presence, if (want) 1.0f else 0.0f, 1.25f, dt)
        if (!want && presence <= 0.001f) {
            presence = 0.0f
            if (this::pool.isInitialized) {
                pool.clear()
            }
            return
        }
        ensurePool(env)
        if (reseed) {
            pool.clear()
        }
        val r: Float = radius(env)
        target = if (want) Math.min(pool.capacity, Math.round(estimate(r).toFloat() * scale)) else pool.count
        var budget: Int = Math.max(4, target / (if (reseed || refill) 10 else 20))
        while (pool.count < target && budget-- > 0) {
            val i = pool.add(env.camX, env.camY, env.camZ, nextSeed())
            if (i < 0) break
            if (!spawn(env, i, r, true)) {
                pool.remove(i)
                break
            }
            pool.px!![i] = pool.x!![i]
            pool.py!![i] = pool.y!![i]
            pool.pz!![i] = pool.z!![i]
        }
        var surplus: Int = pool.count - target
        var i2 = pool.count - 1
        while (i2 >= 0 && surplus > 0) {
            if ((pool.flags!![i2] and 1) == 0) {
                pool.flags!![i2] = pool.flags!![i2] or 1
            }
            --surplus
            --i2
        }
        beforeUpdate(env, r)
        val fadeInStep: Float = dt / 0.9f
        val fadeOutStep: Float = dt / 0.7f
        val wake: Boolean = spec.light && !env.preview && module.wakeActive()
        var i3: Int = 0
        while (i3 < pool.count) {
            pool.px!![i3] = pool.x!![i3]
            pool.py!![i3] = pool.y!![i3]
            pool.pz!![i3] = pool.z!![i3]
            val n: Int = i3
            pool.age!![n] = pool.age!![n] + dt
            if (pool.fadeIn!![i3] < 1.0f) {
                pool.fadeIn!![i3] = Math.min(1.0f, pool.fadeIn!![i3] + fadeInStep)
            }
            if ((pool.flags!![i3] and 1) != 0) {
                val n2: Int = i3
                pool.fadeOut!![n2] = pool.fadeOut!![n2] - fadeOutStep
                if (pool.fadeOut!![i3] <= 0.0f) {
                    pool.remove(i3)
                    continue
                }
            }
            if (wake) {
                module.wake(pool, i3, dt)
            }
            var alive = step(env, i3, r, dt)
            if (alive) {
                if (pool.kx!![i3] != 0.0f || pool.ky!![i3] != 0.0f || pool.kz!![i3] != 0.0f) {
                    val n3: Int = i3
                    pool.x!![n3] = pool.x!![n3] + (pool.kx!![i3] * dt).toDouble()
                    val n4: Int = i3
                    pool.y!![n4] = pool.y!![n4] + (pool.ky!![i3] * dt).toDouble()
                    val n5: Int = i3
                    pool.z!![n5] = pool.z!![n5] + (pool.kz!![i3] * dt).toDouble()
                    val n6: Int = i3
                    pool.kx!![n6] = pool.kx!![n6] * 0.9f
                    val n7: Int = i3
                    pool.ky!![n7] = pool.ky!![n7] * 0.9f
                    val n8: Int = i3
                    pool.kz!![n8] = pool.kz!![n8] * 0.9f
                    if (Math.abs(pool.kx!![i3]) + Math.abs(pool.ky!![i3]) + Math.abs(pool.kz!![i3]) < 0.01f) {
                        pool.kz!![i3] = 0.0f
                        pool.ky!![i3] = 0.0f
                        pool.kx!![i3] = 0.0f
                    }
                }
                alive = wrap(env, i3, r)
            }
            if (!alive) {
                if (!spawn(env, i3, r, false)) {
                    pool.remove(i3)
                    continue
                }
                pool.fadeIn!![i3] = 0.0f
                pool.px!![i3] = pool.x!![i3]
                pool.py!![i3] = pool.y!![i3]
                pool.pz!![i3] = pool.z!![i3]
                pool.filled!![i3] = 0
            }
            pool.record(i3)
            ++i3
        }
    }

    protected fun windAt(env: AmbientEnv, i: Int, follow: Float, out: FloatArray) {
        val p = pool
        if (java.lang.Float.isNaN(p.tx!![i]) || (env.tickCount + i.toLong()) % 3L == 0L) {
            env.wind.swirl(p.x!![i], p.y!![i], p.z!![i], out)
            p.tx!![i] = out[0]
            p.ty!![i] = out[1]
            p.tz!![i] = out[2]
        }
        val w = env.wind
        out[0] = (w.dirX * w.speed + p.tx!![i]) * follow
        out[1] = p.ty!![i] * follow
        out[2] = (w.dirZ * w.speed + p.tz!![i]) * follow
    }

    protected open fun beforeUpdate(env: AmbientEnv, r: Float) {
    }

    protected abstract fun spawn(env: AmbientEnv, i: Int, r: Float, fresh: Boolean): Boolean

    protected abstract fun step(env: AmbientEnv, i: Int, r: Float, dt: Float): Boolean

    protected open fun wrap(env: AmbientEnv, i: Int, r: Float): Boolean {
        val dx: Double = pool.x!![i] - env.camX
        val dz: Double = pool.z!![i] - env.camZ
        val d2: Double = dx * dx + dz * dz
        if (d2 <= r.toDouble() * r.toDouble()) {
            return true
        }
        val d: Double = Math.sqrt((d2).toDouble())
        var back: Double = r.toDouble() * 0.96
        if (spec.nearBias > 1.0f) {
            back = Math.max(r.toDouble() * 0.12, Math.sqrt(Math.pow(rng.next().toDouble(), spec.nearBias.toDouble())) * back)
        }
        val k: Double = -back / d
        val turn: Double = rng.signed().toDouble() * 0.35
        val cos: Double = Math.cos((turn).toDouble())
        val sin: Double = Math.sin((turn).toDouble())
        val nx: Double = (dx * cos - dz * sin) * k
        val nz: Double = (dx * sin + dz * cos) * k
        val oldGround: Double = pool.ground!![i]
        val x: Double = env.camX + nx
        val z: Double = env.camZ + nz
        var y: Double = pool.y!![i]
        if (!java.lang.Double.isNaN(oldGround)) {
            var g: Double = if (env.outdoorsOnly) env.groundAt(x, z) else env.floorBelow(x, y + 2.0, z, 24)
            if (!java.lang.Double.isNaN(g)) {
                y = g + (pool.y!![i] - oldGround)
                pool.ground!![i] = g
            }
        }
        if (env.solidAt(x, y, z)) {
            return false
        }
        pool.teleport(i, x, y, z)
        pool.fadeIn!![i] = 0.0f
        return true
    }

    protected fun randomPlace(env: AmbientEnv, i: Int, r: Float, minR: Float): Boolean {
        for (attempt in 0 until 4) {
            var g: Double
            val ang: Double = rng.next().toDouble() * (Math.PI * 2)
            val u: Double = if (spec.nearBias == 1.0f) rng.next().toDouble() else Math.pow(rng.next().toDouble(), spec.nearBias.toDouble())
            val dist: Double = Math.sqrt(((minR * minR).toDouble() + (r * r - minR * minR).toDouble() * u).toDouble())
            val x: Double = env.camX + Math.cos((ang).toDouble()) * dist
            val z: Double = env.camZ + Math.sin((ang).toDouble()) * dist
            var top: Float = highest()
            if (env.outdoorsOnly) {
                g = env.groundAt(x, z)
            } else {
                val ref: Double = env.camY + (rng.signed() * Math.min(r * 0.5f, 12.0f)).toDouble()
                g = env.floorBelow(x, ref, z, 24)
                if (!java.lang.Double.isNaN(g)) {
                    top = Math.min(top, env.headroom(x, g, z, Math.ceil(top.toDouble()).toInt() + 1).toFloat() - 0.3f)
                    if (top < lowest()) continue
                }
            }
            if (g.isNaN()) continue
            val y = g + lowest().toDouble() + ((top - lowest()) * rng.next()).toDouble()
            if (Math.abs(y - env.camY) > r.toDouble() || env.solidAt(x, y, z)) continue
            pool.teleport(i, x, y, z)
            pool.ground!![i] = g
            return true
        }
        return false
    }

    protected fun bandTop(env: AmbientEnv, i: Int): Double {
        var g: Double = pool.ground!![i]
        var top: Float = highest()
        if (!env.outdoorsOnly) {
            top = Math.min(top, env.headroom(pool.x!![i], g, pool.z!![i], Math.ceil(top.toDouble()).toInt() + 1).toFloat() - 0.3f)
        }
        return g + Math.max(lowest(), top).toDouble()
    }

    protected fun lit(env: AmbientEnv, color: Int): Int {
        return if (env.light >= 0.999f) color else ColorUtil.shade(color, env.light)
    }

    protected fun place(env: AmbientEnv, i: Int, cullRadius: Float): Boolean {
        val pt: Float = env.partialTicks
        wx = pool.px!![i] + (pool.x!![i] - pool.px!![i]) * pt.toDouble()
        wy = pool.py!![i] + (pool.y!![i] - pool.py!![i]) * pt.toDouble()
        wz = pool.pz!![i] + (pool.z!![i] - pool.pz!![i]) * pt.toDouble()
        rx = wx - env.viewX
        ry = wy - env.viewY
        rz = wz - env.viewZ
        if (!env.frustum!!.sphere(rx, ry, rz, cullRadius.toDouble())) {
            return false
        }
        val dx: Double = wx - env.eyeX
        val dy: Double = wy - env.eyeY
        val dz: Double = wz - env.eyeZ
        dist = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat()
        fogK = env.fog(dist.toDouble())
        return true
    }

    protected fun fade(env: AmbientEnv, i: Int, r: Float): Float {
        var a: Float = pool.fadeIn!![i] * pool.fadeOut!![i]
        a *= env.edgeFade(wx - env.eyeX, wz - env.eyeZ, r)
        a *= AmbientEnv.nearFade(dist.toDouble())
        return a * presence * env.globalAlpha * opacity.getFloat() / 100.0f
    }

    protected fun fogged(alpha: Float): Float {
        return alpha * (1.0f - fogK)
    }

    protected fun fogColor(env: AmbientEnv, color: Int): Int {
        return if (fogK <= 0.0f) color else
            (ColorUtil.lerp(color, env.fogColor or 0xFF000000.toInt(), fogK) and 0xFFFFFF) or (color and 0xFF000000.toInt())
    }

    protected fun glowK(): Float {
        return if (glow.get()) glowIntensity.getFloat() / 100.0f else 0.0f
    }

    abstract fun draw(env: AmbientEnv)

    open fun drawSky(env: AmbientEnv) {
    }

    protected fun backToFront(env: AmbientEnv): IntArray {
        val n: Int = pool.count
        if (order.size < n) {
            order = IntArray(pool.capacity)
            keys = FloatArray(pool.capacity)
            orderCount = -1
        }
        if (orderCount != n) {
            for (i in 0 until n) {
                order[i] = i
            }
        }
        val pt: Float = env.partialTicks
        for (k in 0 until n) {
            val i: Int = order[k]
            val x: Double = pool.px!![i] + (pool.x!![i] - pool.px!![i]) * pt.toDouble() - env.eyeX
            var y: Double = pool.py!![i] + (pool.y!![i] - pool.py!![i]) * pt.toDouble() - env.eyeY
            val z: Double = pool.pz!![i] + (pool.z!![i] - pool.pz!![i]) * pt.toDouble() - env.eyeZ
            keys[k] = (-(x * x + y * y + z * z)).toFloat()
        }
        val sorted: Boolean = orderCount == n && insertionSort(n, 6 * n)
        if (!sorted) {
            shellSort(n)
        }
        orderCount = n
        return order
    }

    private fun insertionSort(n: Int, budget: Int): Boolean {
        var remainingBudget = budget
        for (k in 1 until n) {
            val key: Float = keys[k]
            val idx: Int = order[k]
            var j: Int = k - 1
            while (j >= 0 && keys[j] > key) {
                keys[j + 1] = keys[j]
                order[j + 1] = order[j]
                if (--remainingBudget < 0) {
                    keys[j + 1] = key
                    order[j + 1] = idx
                    return false
                }
                --j
            }
            keys[j + 1] = key
            order[j + 1] = idx
        }
        return true
    }

    private fun shellSort(n: Int) {
        var gap: Int = 1
        while (gap < n / 3) {
            gap = gap * 3 + 1
        }
        while (gap > 0) {
            for (k in gap until n) {
                val key: Float = keys[k]
                val idx: Int = order[k]
                var j: Int = k
                while (j >= gap && keys[j - gap] > key) {
                    keys[j] = keys[j - gap]
                    order[j] = order[j - gap]
                    j -= gap
                }
                keys[j] = key
                order[j] = idx
            }
            gap /= 3
        }
    }

    protected fun hash(i: Int, k: Int): Float {
        return Rng.hash(pool.seed!![i], k)
    }

    fun count(): Int {
        return if (!this::pool.isInitialized) 0 else pool.count
    }

    fun clear() {
        if (this::pool.isInitialized) {
            pool.clear()
        }
        presence = 0.0f
    }

    open fun describe(): String {
        return String.format(Locale.ROOT, "%s %d", type.displayName(), count())
    }

    enum class DistanceMode(private val label: String, private val details: String) : Displayable {
        SECTION("Section Default", "The section's Render Distance"),
        CUSTOM("Custom", "Its own distance, below");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    enum class TimeRule(private val label: String, private val details: String) : Displayable {
        ALWAYS("Always", "Day and night"),
        DAY("Day Only", "Only while the sun is up"),
        NIGHT("Night Only", "Only at night");

        override fun displayName(): String = label

        override fun description(): String = details
    }

    class Spec {
        @JvmField var baseDensity = 0.002f
        @JvmField var density = 100.0f
        @JvmField var opacity = 80.0f
        @JvmField var glow = true
        @JvmField var glowIntensity = 100.0f
        @JvmField var followWind = 70.0f
        @JvmField var heightMin = 0.5f
        @JvmField var heightMax = 6.0f
        @JvmField var heightLimit = 40.0f
        @JvmField var customDistance = false
        @JvmField var distance = 32
        @JvmField var time = TimeRule.ALWAYS
        @JvmField var cap = 1500
        @JvmField var collides: Boolean? = null
        @JvmField var tail = 0
        @JvmField var volume = true
        @JvmField var light = false
        @JvmField var color: ColorSetting? = null
        @JvmField var onByDefault = false
        @JvmField var densityHelp = "How many there are."
        @JvmField var nearBias = 1.0f
    }

    companion object {
        protected const val TWO_PI = Math.PI * 2
        const val FADE_IN = 0.9f
        const val FADE_OUT = 0.7f
        const val DYING = 1
    }
}
