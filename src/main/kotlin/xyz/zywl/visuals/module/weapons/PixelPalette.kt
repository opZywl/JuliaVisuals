/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.weapons

import java.util.HashMap
import xyz.zywl.visuals.setting.ColorSetting
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

internal class PixelPalette {
    @JvmField val texels = IntArray(W * H)
    private var texture = -1
    private val upload = BufferUtils.createByteBuffer(W * H * 4)
    private var dirty = true
    private var builtVersion = Int.MIN_VALUE
    private var builtFrame = Long.MIN_VALUE
    private var builtFinish: WeaponOptions.Finish? = null
    @JvmField var animated = false
    @JvmField var pattern = 0
    @JvmField var handle = 0
    @JvmField var edgeGlows = false

    fun update(def: WeaponDef, model: PixelModel, s: WeaponSettings?, finish: WeaponOptions.Finish, frame: Long) {
        val version = s?.version() ?: 0
        if (!(version != builtVersion || finish != builtFinish || animated && frame != builtFrame)) return
        build(def, model, s, finish, ColorSetting.clock())
        builtVersion = version
        builtFinish = finish
        builtFrame = frame
    }

    fun build(def: WeaponDef, model: PixelModel, s: WeaponSettings?, finish: WeaponOptions.Finish, time: Double) {
        texels.fill(0)
        animated = false
        pattern = patternOf(finish)
        edgeGlows = finish == WeaponOptions.Finish.VOID || finish == WeaponOptions.Finish.HARD_LIGHT || finish == WeaponOptions.Finish.INFERNAL
        val handleMat = s?.handleMaterial?.get() ?: WeaponOptions.HandleMaterial.of(def.handleMaterial)
        handle = handleMat.code
        var handleColor = s?.handleColor?.getColor(0.5f, time) ?: def.handleColor
        if (handleMat == WeaponOptions.HandleMaterial.METAL) handleColor = desaturate(handleColor, 0.75f)
        val metal = Ramps.around(def.metalColor)
        val handleRamp = Ramps.around(handleColor)
        val accent = s?.accent
        val paint = s?.paint
        animated = moving(accent) || finish == WeaponOptions.Finish.PAINTED && moving(paint) || moving(s?.handleColor)
        for (a in 0 until ALONG) {
            val pos = a / 31.0f
            val row = ROW_ALONG + a
            val acc = accent?.getColor(pos, time) ?: def.accentColor
            val accentRamp = Ramps.around(acc)
            val blade = bladeRamps(finish, pos, paint, time, accentRamp)
            put(row, 0, blade[0])
            put(row, 1, blade[1])
            put(row, 2, metal)
            put(row, 3, handleRamp)
            put(row, 4, accentRamp)
            put(row, 5, Ramps.energy(acc))
            put(row, 6, accentRamp)
            put(row, 7, CHAIN)
            for (f in 0 until 16) {
                val fixed = model.fixed[f] ?: continue
                put(row, PixelModel.MATERIAL_NAMES.size + f, fixed.shades ?: Ramps.around(fixed.color))
            }
        }
        System.arraycopy(texels, 4096, texels, 0, W)
        for (h in 0 until 6) {
            val r = Ramps.around(PRISM_HUES[h])
            put(ROW_HUES + h, 0, r)
            put(ROW_HUES + h, 1, shiftUp(r, PRISM_HUES[(h + 1) % 6]))
        }
        put(ROW_PURPLE, 0, OBSIDIAN_PURPLE)
        put(ROW_PURPLE, 1, OBSIDIAN_PURPLE)
        put(ROW_STAR, 0, NEBULA_STAR)
        put(ROW_STAR, 1, NEBULA_STAR)
        put(ROW_COLD, 0, BLACKENED_RAMP)
        put(ROW_COLD, 1, BLACKENED_EDGE)
        val moon = Ramps.energy(accent?.getColor(0.5f, time) ?: def.accentColor)
        put(ROW_MOON, 0, moon)
        put(ROW_MOON, 1, moon)
        for (slot in 1 until Math.min(PixelModel.SLOTS, W)) {
            val mat = PixelModel.material(slot)
            val shade = PixelModel.shade(slot)
            val f = if (mat >= PixelModel.MATERIAL_NAMES.size) model.fixed[mat - PixelModel.MATERIAL_NAMES.size] else null
            val glow = mat == 5 || f != null && f.glow || mat == 1 && edgeGlows ||
                (finish == WeaponOptions.Finish.HARD_LIGHT || finish == WeaponOptions.Finish.INFERNAL) && mat == 0
            val alpha = f?.alpha ?: (if (finish == WeaponOptions.Finish.ICE && (mat == 0 || mat == 1)) 0.62f else 1.0f)
            texels[ROW_FLAGS * W + slot] = ((if (glow) 255 else 0) shl 24) or (Math.round(alpha * 255.0f) shl 16) or (mat shl 8) or shade
        }
        dirty = true
    }

    private fun put(row: Int, material: Int, ramp: IntArray) {
        for (k in 0 until 5) {
            val slot = PixelModel.slot(material, k)
            if (slot >= W) continue
            texels[row * W + slot] = 0xFF000000.toInt() or ramp[k]
        }
    }

    fun texture(): Int {
        if (texture < 0) {
            texture = TextureUtil.glGenTextures()
            GlStateManager.bindTexture(texture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP)
            fill()
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, W, H, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, upload)
            dirty = false
        } else if (dirty) {
            GlStateManager.bindTexture(texture)
            fill()
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, W, H, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, upload)
            dirty = false
        }
        return texture
    }

    private fun fill() {
        upload.clear()
        for (c in texels) upload.put((c shr 16).toByte()).put((c shr 8).toByte()).put(c.toByte()).put((c ushr 24).toByte())
        upload.flip()
    }

    fun delete() {
        if (texture >= 0) {
            TextureUtil.deleteTexture(texture)
            texture = -1
        }
        builtVersion = Int.MIN_VALUE
    }

    fun color(slot: Int, px: Int, py: Int, pz: Int, axis: Int, edge: Boolean, front: Boolean, along: Float, wear: Float, seed: Int): Int {
        if (slot <= 0 || slot >= W) return 0
        val flags = texels[ROW_FLAGS * W + slot]
        val mat = (flags shr 8) and 0xFF
        val shade = flags and 0xFF
        var k = shade
        var row = ROW_ALONG + Math.max(0, Math.min(31, (along * 32.0f).toInt()))
        val u = if (axis == 2) px else if (axis == 0) pz else px
        val v = if (axis == 1) pz else py
        if (mat == 0 || mat == 1) {
            when (pattern) {
                BRUSHED -> if (hash(px * 7 + pz, floorDiv(py, 4), 11) > 0.72f) ++k
                DAMASCUS -> {
                    val wave = py + Math.round(1.6f * Math.sin(px * 0.9 + py * 0.25).toFloat())
                    if (floorMod(floorDiv(wave, 2), 2) == 1) --k
                }
                NEBULA -> if (mat == 0 && front && hash(px, py * 31 + pz, 23) > 0.965f) {
                    row = ROW_STAR
                    k = 4
                }
                PRISM -> row = ROW_HUES + floorMod(floorDiv(u + v, 3), 6)
                OBSIDIAN -> if (k >= 3 || hash(px, py * 31 + pz, 29) > 0.93f) row = ROW_PURPLE
                INFERNAL -> if (floorMod(py + floorDiv(px, 2) + (hash(px, 0, 83) * 3.0f).toInt(), 7) == 0) ++k
                BONE -> if (mat == 0 && hash(px - py, floorDiv(px + py, 4), 91) > 0.93f) --k
                DRAGONSCALE -> if (mat == 0) k += scaleShade(px, py)
                MOONSILVER -> {
                    val h = hash(px, py * 31 + pz, 37)
                    if (mat == 0 && front && h > MOON_STARS) {
                        row = ROW_MOON
                        k = if (h > 0.975f) 4 else 3
                    }
                }
                LIVING_WOOD -> if (mat == 0) {
                    if (hash(px + pz - py, floorDiv(py, 3), 53) > 0.78f) ++k
                    val clump = hash(floorDiv(px, 2) + pz * 3, floorDiv(py, 2), 61)
                    if (clump > LIVING_MOSS_AT) return texels[row * W + PixelModel.slot(1, if (clump > 0.93f) 3 else 2)]
                    if (front && hash(px, py * 31 + pz, 67) > LIVING_CRACKS) {
                        row = ROW_MOON
                        k = 2
                    }
                }
            }
        } else if (mat == 3) {
            k += handleShade(handle, u, v)
        }
        if (edge && wear > 0.0f && (mat == 0 || mat == 1 || mat == 2)) {
            val h = hash(px * 13 + pz, py, 41 + seed)
            if (h < wear * 0.35f) ++k
            else if (h > 1.0f - wear * 0.12f) k = 0
        }
        k = Math.max(0, Math.min(4, k))
        return texels[row * W + slot - shade + k]
    }

    class Ramps {
        companion object {
            private val COOL = Math.atan2(-0.312, -0.032)
            private val WARM = Math.atan2(0.199, -0.071)
            private val DL = doubleArrayOf(-0.22, -0.11, 0.0, 0.1, 0.2)
            private val CHROMA = doubleArrayOf(0.85, 1.05, 1.0, 0.9, 0.62)
            private val CACHE = HashMap<Int, IntArray>()

            @JvmStatic
            fun around(rgb: Int): IntArray {
                val key = rgb and 0xFFFFFF
                var c = CACHE[key]
                if (c == null) {
                    if (CACHE.size > 4096) CACHE.clear()
                    c = compute(key)
                    CACHE[key] = c
                }
                return c
            }

            @JvmStatic
            fun energy(rgb: Int): IntArray {
                val r = around(rgb).clone()
                r[4] = mix(r[4], 0xFFFFFF, 0.7f)
                r[3] = mix(r[3], 0xFFFFFF, 0.35f)
                return r
            }

            private fun compute(rgb: Int): IntArray {
                val lab = lab(rgb)
                val l = lab[0]
                val c = Math.hypot(lab[1], lab[2])
                val h = Math.atan2(lab[2], lab[1])
                val contrast = 0.5 + l
                val out = IntArray(5)
                for (k in out.indices) {
                    val lk = Math.max(0.05, Math.min(0.97, l + DL[k] * contrast))
                    val shift = if (k < 2) (2 - k) / 2.0 else (k - 2) / 2.0
                    val target = if (k < 2) COOL else WARM
                    val hk: Double
                    val ck: Double
                    if (c < 0.02) {
                        hk = target
                        ck = c + 0.012 * shift
                    } else {
                        val d = Math.atan2(Math.sin(target - h), Math.cos(target - h))
                        hk = h + Math.max(-0.26 * shift, Math.min(0.26 * shift, d))
                        ck = c * CHROMA[k]
                    }
                    out[k] = fromLab(lk, ck * Math.cos(hk), ck * Math.sin(hk))
                }
                out[2] = rgb
                return out
            }

            @JvmStatic
            fun mix(a: Int, b: Int, t: Float): Int {
                val r0 = (a shr 16) and 0xFF
                val g0 = (a shr 8) and 0xFF
                val b0 = a and 0xFF
                val r = (r0 + (((b shr 16) and 0xFF) - r0) * t).toInt()
                val g = (g0 + (((b shr 8) and 0xFF) - g0) * t).toInt()
                val bl = (b0 + ((b and 0xFF) - b0) * t).toInt()
                return (r shl 16) or (g shl 8) or bl
            }

            @JvmStatic
            fun lab(rgb: Int): DoubleArray {
                val r = lin(((rgb shr 16) and 0xFF) / 255.0)
                val g = lin(((rgb shr 8) and 0xFF) / 255.0)
                val b = lin((rgb and 0xFF) / 255.0)
                val l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
                val m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
                val s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
                return doubleArrayOf(0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s, 1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s, 0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s)
            }

            @JvmStatic
            fun fromLab(ll: Double, a: Double, bb: Double): Int {
                var l = ll + 0.3963377774 * a + 0.2158037573 * bb
                var m = ll - 0.1055613458 * a - 0.0638541728 * bb
                var s = ll - 0.0894841775 * a - 1.291485548 * bb
                l = l * l * l
                m = m * m * m
                s = s * s * s
                return (ch(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s) shl 16) or
                    (ch(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s) shl 8) or
                    ch(-0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s)
            }

            private fun lin(c: Double): Double = if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

            private fun ch(c: Double): Int {
                val v = Math.max(0.0, Math.min(1.0, c))
                return Math.round((if (v <= 0.0031308) v * 12.92 else 1.055 * Math.pow(v, 0.4166666666666667) - 0.055) * 255.0).toInt()
            }
        }
    }

    companion object {
        const val W = 128
        const val H = 48
        const val ROW_FLAGS = 1
        const val ROW_HUES = 2
        const val ROW_PURPLE = 12
        const val ROW_STAR = 13
        const val ROW_COLD = 14
        const val ROW_MOON = 15
        const val ROW_ALONG = 16
        const val ALONG = 32
        const val PLAIN = 0
        const val BRUSHED = 1
        const val DAMASCUS = 2
        const val NEBULA = 3
        const val PRISM = 4
        const val OBSIDIAN = 5
        const val VOID = 6
        const val HARD_LIGHT = 7
        const val ICE = 8
        const val INFERNAL = 9
        const val BONE = 10
        const val DRAGONSCALE = 11
        const val MOONSILVER = 12
        const val LIVING_WOOD = 13
        const val MOON_STARS = 0.94f
        const val LIVING_MOSS_AT = 0.86f
        const val LIVING_CRACKS = 0.965f
        @JvmField val STEEL = intArrayOf(1975088, 4871270, 9082278, 12831702, 15922416)
        @JvmField val STEEL_EDGE = intArrayOf(4871270, 9082278, 12831702, 0xE6EAEE, 0xFFFFFF)
        @JvmField val BRUSHED_RAMP = intArrayOf(0x232833, 5266026, 9213604, 12371150, 0xE2E6E6)
        @JvmField val BRUSHED_EDGE = intArrayOf(5266026, 9213604, 12371150, 14541542, 0xF4F6F6)
        @JvmField val DAMASCUS_RAMP = intArrayOf(1842982, 4080976, 6910591, 10134447, 13226200)
        @JvmField val DAMASCUS_EDGE = intArrayOf(4080976, 6910591, 10134447, 13226200, 15659508)
        @JvmField val BLACKENED_RAMP = intArrayOf(658190, 1382171, 0x22252B, 3224893, 4541011)
        @JvmField val BLACKENED_EDGE = intArrayOf(4871270, 8160918, 11450308, 14015459, 15791093)
        @JvmField val GOLD_RAMP = intArrayOf(3874566, 8145424, 13143592, 15581779, 16773286)
        @JvmField val GOLD_EDGE = intArrayOf(8145424, 13143592, 15581779, 16770442, 16776160)
        @JvmField val NEBULA_STAR = intArrayOf(10259696, 13154559, 15787263, 0xFFF4FC, 0xFFFFFF)
        @JvmField val PRISM_HUES = intArrayOf(15216714, 15764004, 15258682, 3984234, 3065056, 8019184)
        @JvmField val OBSIDIAN_RAMP = intArrayOf(328712, 854802, 1578271, 2498865, 3682375)
        @JvmField val OBSIDIAN_EDGE = intArrayOf(1578271, 3024960, 4865894, 8023200, 12101864)
        @JvmField val OBSIDIAN_PURPLE = intArrayOf(2034234, 3806310, 6038176, 9193174, 12486911)
        @JvmField val VOID_RAMP = intArrayOf(393996, 1050656, 1838646, 2889296, 4333678)
        @JvmField val YEW_RAMP = intArrayOf(3808272, 6961692, 10641964, 13604432, 15781004)
        @JvmField val YEW_EDGE = intArrayOf(6961692, 10641964, 13604432, 15582590, 16772548)
        @JvmField val INFERNAL_RAMP = intArrayOf(3803654, 8001032, 12728846, 15757340, 16756800)
        @JvmField val INFERNAL_EDGE = intArrayOf(12728846, 15757340, 16752688, 16765040, 0xFFF0C0)
        @JvmField val BONE_RAMP = intArrayOf(5917238, 9206366, 12759182, 14866104, 16183518)
        @JvmField val BONE_EDGE = intArrayOf(9206366, 12759182, 14866104, 16183518, 0xFFFDF4)
        @JvmField val CRIMSON_RAMP = intArrayOf(2753544, 5506830, 9047576, 12065828, 14696506)
        @JvmField val CRIMSON_EDGE = intArrayOf(9047576, 12852256, 15740970, 16738898, 16756890)
        @JvmField val SAPPHIRE_RAMP = intArrayOf(397358, 925784, 1718926, 3038400, 5932774)
        @JvmField val SAPPHIRE_EDGE = intArrayOf(5932774, 9352434, 12375802, 14478079, 0xF4FAFF)
        @JvmField val DRAGONSCALE_RAMP = intArrayOf(2885638, 6033424, 9575446, 12858910, 15493684)
        @JvmField val MOONSILVER_RAMP = intArrayOf(2765896, 6057094, 10267328, 13424356, 15922940)
        @JvmField val MOONSILVER_EDGE = intArrayOf(6057094, 10267328, 13424356, 0xE8EEF8, 0xFFFFFF)
        @JvmField val LIVING_RAMP = intArrayOf(1970696, 3810324, 5913122, 8016948, 10121288)
        @JvmField val LIVING_MOSS = intArrayOf(1980942, 3432474, 5147174, 7254068, 10146906)
        @JvmField val CHAIN = intArrayOf(1447963, 2764082, 4540751, 6843764, 9541280)
        @JvmField val NEBULA_STEPS = arrayOf(intArrayOf(854566, 2168920, 3746698, 5851326, 9208036), intArrayOf(1313326, 3282538, 5448860, 8013002, 11306220), intArrayOf(1837106, 4723310, 7479460, 10372814, 13404910), intArrayOf(2623530, 6557792, 10362510, 13518516, 15764186))

        private fun bladeRamps(finish: WeaponOptions.Finish, pos: Float, paint: ColorSetting?, time: Double, accentRamp: IntArray): Array<IntArray> =
            when (finish) {
                WeaponOptions.Finish.STEEL_BRUSHED -> arrayOf(BRUSHED_RAMP, BRUSHED_EDGE)
                WeaponOptions.Finish.DAMASCUS -> arrayOf(DAMASCUS_RAMP, DAMASCUS_EDGE)
                WeaponOptions.Finish.BLACKENED -> arrayOf(BLACKENED_RAMP, BLACKENED_EDGE)
                WeaponOptions.Finish.GOLD -> arrayOf(GOLD_RAMP, GOLD_EDGE)
                WeaponOptions.Finish.NEBULA -> {
                    val step = NEBULA_STEPS[Math.min(3, (pos * 4.0f).toInt())]
                    arrayOf(step, shiftUp(step, 16771322))
                }
                WeaponOptions.Finish.PRISM -> arrayOf(Ramps.around(PRISM_HUES[0]), Ramps.around(PRISM_HUES[1]))
                WeaponOptions.Finish.OBSIDIAN -> arrayOf(OBSIDIAN_RAMP, OBSIDIAN_EDGE)
                WeaponOptions.Finish.PAINTED -> {
                    val r = Ramps.around(paint?.getColor(pos, time) ?: 16732120)
                    arrayOf(r, shiftUp(r, 0xFFFFFF))
                }
                WeaponOptions.Finish.VOID -> arrayOf(VOID_RAMP, accentRamp)
                WeaponOptions.Finish.HARD_LIGHT -> arrayOf(Ramps.energy(accentRamp[2]), Ramps.energy(accentRamp[2]))
                WeaponOptions.Finish.ICE -> arrayOf(intArrayOf(4090506, 7316680, 11064558, 13954810, 0xF4FCFF), intArrayOf(7316680, 11064558, 13954810, 0xF4FCFF, 0xFFFFFF))
                WeaponOptions.Finish.YEW -> arrayOf(YEW_RAMP, YEW_EDGE)
                WeaponOptions.Finish.INFERNAL -> arrayOf(INFERNAL_RAMP, INFERNAL_EDGE)
                WeaponOptions.Finish.BONE -> arrayOf(BONE_RAMP, BONE_EDGE)
                WeaponOptions.Finish.CRIMSON -> arrayOf(CRIMSON_RAMP, CRIMSON_EDGE)
                WeaponOptions.Finish.SAPPHIRE -> arrayOf(SAPPHIRE_RAMP, SAPPHIRE_EDGE)
                WeaponOptions.Finish.DRAGONSCALE -> arrayOf(DRAGONSCALE_RAMP, GOLD_EDGE)
                WeaponOptions.Finish.MOONSILVER -> arrayOf(MOONSILVER_RAMP, MOONSILVER_EDGE)
                WeaponOptions.Finish.LIVING_WOOD -> arrayOf(LIVING_RAMP, LIVING_MOSS)
                else -> arrayOf(STEEL, STEEL_EDGE)
            }

        @JvmStatic
        fun patternOf(f: WeaponOptions.Finish): Int = when (f) {
            WeaponOptions.Finish.STEEL_BRUSHED, WeaponOptions.Finish.YEW -> BRUSHED
            WeaponOptions.Finish.DAMASCUS -> DAMASCUS
            WeaponOptions.Finish.NEBULA -> NEBULA
            WeaponOptions.Finish.PRISM -> PRISM
            WeaponOptions.Finish.OBSIDIAN -> OBSIDIAN
            WeaponOptions.Finish.VOID -> VOID
            WeaponOptions.Finish.HARD_LIGHT -> HARD_LIGHT
            WeaponOptions.Finish.ICE -> ICE
            WeaponOptions.Finish.INFERNAL -> INFERNAL
            WeaponOptions.Finish.BONE -> BONE
            WeaponOptions.Finish.DRAGONSCALE -> DRAGONSCALE
            WeaponOptions.Finish.MOONSILVER -> MOONSILVER
            WeaponOptions.Finish.LIVING_WOOD -> LIVING_WOOD
            else -> PLAIN
        }

        private fun moving(c: ColorSetting?): Boolean = c != null && c.effectiveMode != ColorSetting.Mode.STATIC

        private fun shiftUp(r: IntArray, top: Int): IntArray = intArrayOf(r[1], r[2], r[3], r[4], top and 0xFFFFFF)

        private fun desaturate(c: Int, by: Float): Int {
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val l = (r * 3 + g * 6 + b) / 10
            return ((r + (l - r) * by).toInt() shl 16) or ((g + (l - g) * by).toInt() shl 8) or (b + (l - b) * by).toInt()
        }

        @JvmStatic
        fun scaleShade(px: Int, py: Int): Int {
            val row = floorDiv(py, 2)
            val lx = floorMod(px + (if (floorMod(row, 2) == 1) 2 else 0), 4)
            if (floorMod(py, 2) == 0) return if (lx == 1 || lx == 2) 1 else 0
            return if (lx == 0) -1 else 0
        }

        @JvmStatic
        fun handleShade(material: Int, u: Int, v: Int): Int = when (material) {
            1 -> if (floorMod(u + v, 3) == 0) -1 else 0
            2 -> if (hash(u, floorDiv(v, 3), 5) > 0.68f) -1 else 0
            3 -> if (floorMod(v, 2) == 0) -1 else 0
            4 -> if (floorMod(u + v, 4) == 0 || floorMod(u - v, 4) == 0) -1 else 1
            else -> if (floorMod(u + v, 2) == 0) 0 else -1
        }

        @JvmStatic
        fun floorDiv(a: Int, b: Int): Int = Math.floorDiv(a, b)

        @JvmStatic
        fun floorMod(a: Int, b: Int): Int = Math.floorMod(a, b)

        @JvmStatic
        fun hash(x: Int, y: Int, seed: Int): Float {
            var px = fract(x * 443.8975f)
            var py = fract(y * 397.2973f)
            var pz = fract(seed * 491.1871f)
            var d = px * (py + 19.19f) + py * (pz + 19.19f) + pz * (px + 19.19f)
            px = fract(fract(px + d) * 443.8975f)
            py = fract(fract(py + d) * 397.2973f)
            pz = fract(fract(pz + d) * 491.1871f)
            d = px * (py + 19.19f) + py * (pz + 19.19f) + pz * (px + 19.19f)
            return fract(((px + d) + (py + d)) * (pz + d))
        }

        private fun fract(v: Float): Float = v - Math.floor(v.toDouble()).toFloat()
    }
}
