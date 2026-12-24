/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.particles

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.IntBuffer
import java.util.Arrays
import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.particle.EntityFX
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.renderer.vertex.VertexFormat
import net.minecraft.client.renderer.vertex.VertexFormatElement
import net.minecraft.entity.Entity
import xyz.zywl.visuals.core.GameClock
import xyz.zywl.visuals.mixin.AccessorWorldRenderer
import xyz.zywl.visuals.render.GpuTimer
import xyz.zywl.visuals.render.OptiFineCompat
import xyz.zywl.visuals.render.Textures
import xyz.zywl.visuals.setting.ColorSetting

internal class ParticleRenderer(private val sprites: ParticleSprites) {
    private var quads = IntArray(INITIAL_QUADS * QUAD_INTS)
    private var quadTexture = IntArray(INITIAL_QUADS)
    private var quadBatch = IntArray(INITIAL_QUADS)
    private var sorted = IntArray(INITIAL_QUADS * QUAD_INTS)
    private var quadCount = 0
    private val batchTexture = IntArray(MAX_BATCHES)
    private val batchCount = IntArray(MAX_BATCHES)
    private val batchCursor = IntArray(MAX_BATCHES)
    private var glowData = FloatArray(INITIAL_QUADS * GLOW_FLOATS)
    private var glowAverage = IntArray(INITIAL_QUADS)
    private var glowTint = IntArray(INITIAL_QUADS)
    private var glowDist = FloatArray(INITIAL_QUADS)
    private var glowSelect = FloatArray(INITIAL_QUADS)
    private var glowVertices = IntArray(INITIAL_QUADS * QUAD_INTS)
    private var glowCount = 0
    private val scratch = IntArray(QUAD_INTS)
    private val px = FloatArray(4)
    private val py = FloatArray(4)
    private val pz = FloatArray(4)
    private val pu = FloatArray(4)
    private val pv = FloatArray(4)
    private val pc = IntArray(4)
    private val pl = IntArray(4)
    private var viewSource: ByteBuffer? = null
    private var view: IntBuffer? = null
    private var frameActive = false
    private var reroute = false
    private var fastWrite = false
    private var endSeen = true
    private var broken = false
    private var now = 0L
    private var clock = 0.0
    private var colorClock = 0.0
    private var partialTicks = 0.0f
    private var camX = 0.0
    private var camY = 0.0
    private var camZ = 0.0
    private var rX = 0.0f
    private var rZ = 0.0f
    private var uX = 0.0f
    private var uY = 0.0f
    private var uZ = 0.0f
    private var particlesTex = 0
    private var blocksTex = 0
    private var lastWorldRenderer: WorldRenderer? = null
    private var hasAccessor = false
    private var lastFormat: VertexFormat? = null
    private var fStride = 0
    private var fPos = 0
    private var fUv = 0
    private var fColor = 0
    private var fLight = 0
    private val colorSource = IntArray(3)
    private val customColor = arrayOfNulls<ColorSetting>(3)
    private val randomPoint = BooleanArray(3)
    private var colorsMineOnly = false
    private var scale = 0.0f
    private var scaleMask = 0
    private var pulseAmount = 0.0f
    private var pulseHz = 0.0f
    private var pulseRandom = false
    private var pulseMask = 0
    private var spin = false
    private var spinRandomStart = false
    private var spinSpeed = 0.0f
    private var spinVariance = 0.0f
    private var spinDirection = 0
    private var spinMask = 0
    private var flickerAmount = 0.0f
    private var flickerHz = 0.0f
    private var flickerStrobe = false
    private var flickerOpacity = false
    private var flickerRandom = false
    private var flickerMask = 0
    private var fadeOut = 0.0f
    private var fadeMask = 0
    private var closeFade = 0.0f
    private var closeMask = 0
    private var fullbright = false
    private var fullbrightMask = 0
    private var smooth = false
    private var smoothMask = 0
    private var smoothTex = 0
    private var smoothInsetU = 0.0f
    private var smoothInsetV = 0.0f
    private var glow = false
    private var glowCustom = false
    private var glowSize = 0.0f
    private var glowIntensity = 0.0f
    private var glowColorSetting: ColorSetting? = null
    private var glowMask = 0
    private var maxGlow = 0
    private val images = arrayOf(ImageSet.EMPTY, ImageSet.EMPTY, ImageSet.EMPTY)
    private val customLut = arrayOf(IntArray(LUT), IntArray(LUT), IntArray(LUT))
    private val glowLut = IntArray(LUT)
    private var measuring = false
    private var forceMeasuring = false
    private var measureUntil = 0L
    private var profiling = false
    private val gpu = GpuTimer()
    private val profile = LongArray(6)
    private val profileTotal = LongArray(6)
    private var profileFrames = 0
    private var measuredNanos = 0L
    private var frameStart = 0L
    private var lastParticles = 0
    private var lastGlows = 0
    private var lastBatches = 0
    private var lastMillis = 0.0f
    private var lastFrameMillis = 0.0f
    private var frameParticles = 0

    fun isFrameActive(): Boolean {
        return frameActive
    }

    fun setMeasuring(on: Boolean) {
        forceMeasuring = on
    }

    fun requestMeasuring() {
        measureUntil = System.nanoTime() + 1000000000L
    }

    fun setProfiling(on: Boolean) {
        profiling = on
        Arrays.fill(profileTotal, 0L)
        profileFrames = 0
    }

    fun profileReport(): String {
        val sb = StringBuilder()
        val names = arrayOf("process", "glow build", "glow draw", "sort", "copy", "draw")
        for (i in 0 until names.size) {
            sb.append(names[i]).append(String.format(Locale.ROOT, " %.3f ms", profileTotal[i].toDouble() / 1000000.0 / Math.max(1, profileFrames).toDouble()))
            sb.append(if (i + 1 < names.size) ", " else "")
        }
        return sb.append(" (").append(profileFrames).append(" frames)").toString()
    }

    fun getParticleCount(): Int {
        return lastParticles
    }

    fun getGlowCount(): Int {
        return lastGlows
    }

    fun getBatchCount(): Int {
        return lastBatches
    }

    fun getMillis(): Float {
        return lastMillis
    }

    fun getFrameMillis(): Float {
        return lastFrameMillis
    }

    fun canUseBatches(): Boolean {
        return !broken && endSeen && HookStatus.has("drawEnd") && AccessorWorldRenderer.available()
    }

    fun isBroken(): Boolean {
        return broken
    }

    fun begin(module: ParticlesModule, partialTicks: Float) {
        frameStart = System.nanoTime()
        measuring = forceMeasuring || frameStart < measureUntil
        if (quadCount > 0) {
            endSeen = false
        }
        quadCount = 0
        glowCount = 0
        frameParticles = 0
        frameActive = !broken && module.isActive() && HookStatus.has("drawParticle")
        if (!frameActive) {
            return
        }
        val t0 = if (measuring) System.nanoTime() else 0L
        now = GameClock.nanos()
        clock = GameClock.seconds()
        colorClock = ColorSetting.clock()
        this.partialTicks = partialTicks
        lastWorldRenderer = Tessellator.getInstance().worldRenderer
        hasAccessor = AccessorWorldRenderer.available()
        reroute = canUseBatches()
        fastWrite = reroute && !OptiFineCompat.shadersActive()
        val cam = ActiveRenderInfo.getPosition()
        camX = cam.xCoord
        camY = cam.yCoord
        camZ = cam.zCoord
        readSettings(module)
        if (measuring) {
            measuredNanos = System.nanoTime() - t0
        }
    }

    private fun readSettings(m: ParticlesModule) {
        for (kind in 1..2) {
            val source = m.colorSource(kind).get()
            colorSource[kind] = when (source) {
                ParticlesModule.ColorSource.NATIVE -> SOURCE_NATIVE
                ParticlesModule.ColorSource.CUSTOM -> SOURCE_CUSTOM
                else -> SOURCE_VANILLA
            }
            customColor[kind] = m.customColor(kind)
            randomPoint[kind] = m.randomPoint(kind).get()
            images[kind] = if (reroute) m.imageSet(kind) else ImageSet.EMPTY
        }
        colorsMineOnly = m.colorScope.get() == ParticlesModule.Scope.MINE
        scale = m.scale.getFloat()
        scaleMask = m.scaleApplies.get().mask
        pulseAmount = m.pulseAmount.getFloat() / 100.0f
        pulseHz = m.pulseSpeed.getFloat()
        pulseRandom = m.pulseRandom.get()
        pulseMask = m.pulseApplies.get().mask
        spin = m.spin.get()
        spinSpeed = Math.toRadians(m.spinSpeed.get()).toFloat()
        spinVariance = m.spinVariance.getFloat() / 100.0f
        spinDirection = m.spinDirection.get().ordinal
        spinRandomStart = m.spinRandomStart.get()
        spinMask = m.spinApplies.get().mask
        flickerAmount = m.flickerAmount.getFloat() / 100.0f
        flickerHz = m.flickerSpeed.getFloat()
        flickerStrobe = m.flickerStyle.get() == ParticlesModule.FlickerStyle.STROBE
        flickerOpacity = m.flickerAffects.get() == ParticlesModule.FlickerTarget.OPACITY
        flickerRandom = m.flickerRandom.get()
        flickerMask = m.flickerApplies.get().mask
        fadeOut = m.fadeOut.getFloat() / 100.0f
        fadeMask = m.fadeApplies.get().mask
        closeFade = m.closeFade.getFloat()
        closeMask = m.closeApplies.get().mask
        fullbright = m.fullbright.get()
        fullbrightMask = m.fullbrightApplies.get().mask
        smooth = m.smoothFiltering.get() && reroute
        smoothMask = m.smoothApplies.get().mask
        smoothTex = if (smooth) sprites.smoothTexture() else -1
        smoothInsetU = 0.5f / Math.max(1, sprites.width()).toFloat()
        smoothInsetV = 0.5f / Math.max(1, sprites.height()).toFloat()
        glow = m.glow.get() && reroute
        glowSize = m.glowSize.getFloat()
        glowIntensity = m.glowIntensity.getFloat()
        glowCustom = m.glowColorMode.get() == ParticlesModule.GlowColor.CUSTOM
        glowColorSetting = m.glowColor
        glowMask = m.glowApplies.get().mask
        maxGlow = m.maxGlowing.getInt()
        for (kind in 1..2) {
            if (colorSource[kind] != SOURCE_CUSTOM) continue
            fillLut(customLut[kind], customColor[kind]!!)
        }
        if (glow && glowCustom) {
            fillLut(glowLut, glowColorSetting!!)
        }
        if (reroute) {
            val tm = Minecraft.getMinecraft().textureManager
            val particles = tm.getTexture(ParticleSprites.PARTICLES)
            val blocks = tm.getTexture(TextureMap.locationBlocksTexture)
            particlesTex = particles?.glTextureId ?: -1
            blocksTex = blocks?.glTextureId ?: -1
            if (particlesTex <= 0 || blocksTex <= 0) {
                reroute = false
                fastWrite = false
                smooth = false
                glow = false
                images[1] = ImageSet.EMPTY
                images[2] = ImageSet.EMPTY
            }
        }
    }

    fun draw(fx: EntityFX, wr: WorldRenderer, entity: Entity?, pt: Float, rotationX: Float, rotationZ: Float, rotationYZ: Float, rotationXY: Float, rotationXZ: Float) {
        if (wr !== lastWorldRenderer) {
            lastWorldRenderer = wr
            hasAccessor = AccessorWorldRenderer.available()
        }
        val start = vertexCount(wr)
        fx.renderParticle(wr, entity, pt, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ)
        val end = vertexCount(wr)
        val n = end - start
        if (n < 4 || (n and 3) != 0) {
            return
        }
        val timed = (measuring || profiling) && (frameParticles and 7) == 0
        val t0 = if (timed) System.nanoTime() else 0L
        rX = rotationX
        rZ = rotationYZ
        uX = rotationXY
        uY = rotationZ
        uZ = rotationXZ
        try {
            process(fx, ParticleTag.of(fx), wr, start, end)
            ++frameParticles
        } catch (e: LinkageError) {
            broken = true
            frameActive = false
            ParticlesModule.reportRenderError(e)
        } catch (e: RuntimeException) {
            broken = true
            frameActive = false
            ParticlesModule.reportRenderError(e)
        }
        if (timed) {
            val dt = (System.nanoTime() - t0) * 8L
            measuredNanos += dt
            profile[0] = profile[0] + dt
        }
    }

    private fun vertexCount(wr: WorldRenderer): Int {
        return if (hasAccessor) AccessorWorldRenderer.of(wr).fvVertexCount else wr.vertexCount
    }

    private fun view(buffer: ByteBuffer): IntBuffer {
        if (buffer !== viewSource) {
            viewSource = buffer
            val d = buffer.duplicate()
            d.order(ByteOrder.nativeOrder())
            d.clear()
            view = d.asIntBuffer()
        }
        return view!!
    }

    private fun layout(format: VertexFormat): Boolean {
        if (format === lastFormat) {
            return fStride > 0
        }
        lastFormat = format
        fStride = 0
        fLight = -1
        fColor = -1
        fUv = -1
        fPos = -1
        val elements = format.elements
        for (i in elements.indices) {
            val e = elements[i] as VertexFormatElement
            val offset = format.func_181720_d(i)
            when (e.usage) {
                VertexFormatElement.EnumUsage.POSITION -> {
                    if (e.type == VertexFormatElement.EnumType.FLOAT && e.elementCount == 3) fPos = offset
                }
                VertexFormatElement.EnumUsage.UV -> {
                    if (e.index == 0 && e.type == VertexFormatElement.EnumType.FLOAT && e.elementCount == 2) {
                        fUv = offset
                    } else if (e.index == 1 && e.type == VertexFormatElement.EnumType.SHORT && e.elementCount == 2) {
                        fLight = offset
                    }
                }
                VertexFormatElement.EnumUsage.COLOR -> {
                    if (e.type == VertexFormatElement.EnumType.UBYTE && e.elementCount == 4) fColor = offset
                }
                else -> Unit
            }
        }
        if (fPos >= 0 && fUv >= 0 && fColor >= 0) {
            fStride = format.getNextOffset()
        }
        return fStride > 0
    }

    private fun process(fx: EntityFX, tag: ParticleTag, wr: WorldRenderer, start: Int, end: Int) {
        val format = wr.vertexFormat
        if (!layout(format)) {
            return
        }
        val batchable = reroute && hasAccessor && format === DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP && fLight >= 0
        val buf = wr.byteBuffer
        val t = tag.getFvTag()
        val kind = t and 3
        val bit = 1 shl kind
        val seed = tag.getFvSeed()
        val mine = (t and 4) != 0
        val layer = fx.getFXLayer()
        val life = if (fadeOut > 0.0f || colorSource[kind] == SOURCE_CUSTOM || glowCustom) {
            Math.max(0.0f, Math.min(1.0f, (tag.getFvAge().toFloat() + partialTicks) / Math.max(1, tag.getFvMaxAge()).toFloat()))
        } else 0.0f
        val set = images[kind]
        var image = -1
        if ((t and 0x10) != 0 && batchable && set.textures.isNotEmpty()) {
            val slot = ((t and 0xFF00) ushr 8) % set.textures.size
            if (set.textures[slot] > 0) image = slot
        }
        var s = 1.0f
        if ((scaleMask and bit) != 0) {
            s *= scale
        }
        if (pulseAmount > 0.0f && (pulseMask and bit) != 0) {
            val cycles = clock * pulseHz.toDouble() + (if (pulseRandom) (seed and 0xFF).toFloat() * 0.00390625f else 0.0f).toDouble()
            s *= Math.max(0.0f, 1.0f + pulseAmount * sin((cycles - Math.floor(cycles)).toFloat() * TWO_PI))
        }
        if (image >= 0) {
            s *= set.scale
        }
        var angle = 0.0f
        if (spin && (spinMask and bit) != 0) {
            val dir = when (spinDirection) {
                1 -> 1.0f
                2 -> -1.0f
                else -> if (((seed ushr 8) and 1) == 0) -1.0f else 1.0f
            }
            val speed = spinSpeed * (1.0f + spinVariance * (((seed ushr 9) and 0xFF).toFloat() * 0.007843138f - 1.0f))
            val startAngle = if (spinRandomStart) ((seed ushr 17) and 0xFF).toFloat() * 0.024543693f else 0.0f
            angle = startAngle + dir * speed * ((now - tag.getFvBorn()).toDouble() * 1.0E-9).toFloat()
        }
        var source = colorSource[kind]
        if (colorsMineOnly && !mine) {
            source = SOURCE_VANILLA
        }
        if ((t and 8) != 0 && image < 0 && source == SOURCE_NATIVE) {
            source = SOURCE_VANILLA
        }
        val custom = if (source == SOURCE_CUSTOM) customLut[kind][if (randomPoint[kind]) (seed ushr 25) and 0x3F else lutIndex(life)] else 0
        var bright = 1.0f
        var alpha = 1.0f
        if (flickerAmount > 0.0f && (flickerMask and bit) != 0) {
            val k = flicker(seed)
            if (flickerOpacity) {
                alpha *= k
            } else {
                bright *= k
            }
        }
        if (fadeOut > 0.0f && (fadeMask and bit) != 0 && life > 1.0f - fadeOut) {
            val f = Math.max(0.0f, Math.min(1.0f, (1.0f - life) / fadeOut))
            alpha *= f * f * (3.0f - 2.0f * f)
        }
        val smoothed = batchable && image < 0 && smooth && smoothTex > 0 && layer != 1 && (smoothMask and bit) != 0
        val glows = glow && batchable && (glowMask and bit) != 0
        val full = glows || fullbright && (fullbrightMask and bit) != 0
        val closeFades = closeFade > 0.0f && (closeMask and bit) != 0
        val seeThrough = alpha < 1.0f || closeFades || source == SOURCE_CUSTOM && (custom ushr 24) < 255
        val batch = batchable && (image >= 0 || smoothed || glows || seeThrough && fx.getAlpha() == 1.0f)
        val cos = if (angle == 0.0f) 1.0f else cos(angle)
        val sin = if (angle == 0.0f) 0.0f else sin(angle)
        val moves = s != 1.0f || angle != 0.0f
        for (v0 in start until end step 4) {
            val texture: Int
            val base = v0 * fStride
            for (i in 0 until 4) {
                val o = base + i * fStride
                px[i] = buf.getFloat(o + fPos)
                py[i] = buf.getFloat(o + fPos + 4)
                pz[i] = buf.getFloat(o + fPos + 8)
                pu[i] = buf.getFloat(o + fUv)
                pv[i] = buf.getFloat(o + fUv + 4)
                pc[i] = buf.getInt(o + fColor)
                pl[i] = if (fLight >= 0) buf.getInt(o + fLight) else 0
            }
            val cx = (px[0] + px[1] + px[2] + px[3]) * 0.25f
            val cy = (py[0] + py[1] + py[2] + py[3]) * 0.25f
            val cz = (pz[0] + pz[1] + pz[2] + pz[3]) * 0.25f
            val uMin = Math.min(Math.min(pu[0], pu[1]), Math.min(pu[2], pu[3]))
            val uMax = Math.max(Math.max(pu[0], pu[1]), Math.max(pu[2], pu[3]))
            val vMin = Math.min(Math.min(pv[0], pv[1]), Math.min(pv[2], pv[3]))
            val vMax = Math.max(Math.max(pv[0], pv[1]), Math.max(pv[2], pv[3]))
            val oa = (px[0] - cx) * rX + (pz[0] - cz) * rZ
            val ob = (px[0] - cx) * uX + (py[0] - cy) * uY + (pz[0] - cz) * uZ
            val half = Math.max(Math.abs(oa), Math.abs(ob))
            if (moves && angle == 0.0f) {
                for (i in 0 until 4) {
                    px[i] = cx + (px[i] - cx) * s
                    py[i] = cy + (py[i] - cy) * s
                    pz[i] = cz + (pz[i] - cz) * s
                }
            } else if (moves) {
                val sc = s * cos
                val ss = s * sin
                for (i in 0 until 4) {
                    val ox = px[i] - cx
                    val oy = py[i] - cy
                    val oz = pz[i] - cz
                    val a = ox * rX + oz * rZ
                    val b = ox * uX + oy * uY + oz * uZ
                    val na = a * sc - b * ss
                    val nb = a * ss + b * sc
                    px[i] = cx + na * rX + nb * uX
                    py[i] = cy + nb * uY
                    pz[i] = cz + na * rZ + nb * uZ
                }
            }
            var quadAlpha = alpha
            if (closeFades) {
                val dx = cx - camX.toFloat()
                val dy = cy - camY.toFloat()
                val dz = cz - camZ.toFloat()
                val f = Math.min(1.0f, Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble()).toFloat() / closeFade)
                quadAlpha *= f * f * (3.0f - 2.0f * f)
            }
            if (pc[0] == pc[1] && pc[1] == pc[2] && pc[2] == pc[3]) {
                val c = shade(pc[0], source, custom, bright, quadAlpha)
                pc[3] = c
                pc[2] = c
                pc[1] = pc[3]
                pc[0] = pc[3]
            } else {
                for (i in 0 until 4) {
                    pc[i] = shade(pc[i], source, custom, bright, quadAlpha)
                }
            }
            if (full) {
                pl[3] = LIGHT_FULL
                pl[2] = LIGHT_FULL
                pl[1] = LIGHT_FULL
                pl[0] = LIGHT_FULL
            }
            if (image >= 0) {
                texture = set.textures[image]
                val du = uMax - uMin
                val dv = vMax - vMin
                val iu = if (du > 0.0f) 1.0f / du else 0.0f
                val ivv = if (dv > 0.0f) 1.0f / dv else 0.0f
                for (i in 0 until 4) {
                    pu[i] = if (du > 0.0f) (pu[i] - uMin) * iu else 0.5f
                    pv[i] = if (dv > 0.0f) (pv[i] - vMin) * ivv else 0.5f
                }
            } else if (smoothed) {
                texture = smoothTex
                val du = uMax - uMin
                val dv = vMax - vMin
                if (du > 2.0f * smoothInsetU && dv > 2.0f * smoothInsetV) {
                    val ku = (du - 2.0f * smoothInsetU) / du
                    val kv = (dv - 2.0f * smoothInsetV) / dv
                    for (i in 0 until 4) {
                        pu[i] = uMin + smoothInsetU + (pu[i] - uMin) * ku
                        pv[i] = vMin + smoothInsetV + (pv[i] - vMin) * kv
                    }
                }
            } else {
                texture = if (layer == 1) blocksTex else particlesTex
            }
            if (glows) {
                val strength: Float
                val average: Int
                if (image >= 0) {
                    average = set.averages[image]
                    strength = set.glowStrength[image]
                } else if (layer == 1) {
                    average = sprites.snowballAverage()
                    strength = 1.0f
                } else {
                    val cell = ParticleSprites.cell(uMin, vMin)
                    average = sprites.cellAverage(cell)
                    strength = sprites.cellGlowStrength(cell)
                }
                addGlow(cx, cy, cz, half * s * glowSize, average, strength, pc[0], life)
            }
            if (batch) {
                store(texture)
                continue
            }
            for (i in 0 until 4) {
                val o = base + i * fStride
                buf.putFloat(o + fPos, px[i])
                buf.putFloat(o + fPos + 4, py[i])
                buf.putFloat(o + fPos + 8, pz[i])
                buf.putInt(o + fColor, pc[i])
                if (fLight < 0) continue
                buf.putInt(o + fLight, pl[i])
            }
        }
        if (batch) {
            AccessorWorldRenderer.of(wr).fvVertexCount = start
        }
    }

    private fun flicker(seed: Int): Float {
        val x = clock * flickerHz.toDouble() + (if (flickerRandom) rand(seed, 6).toDouble() * 64.0 else 0.0)
        if (flickerStrobe) {
            return if (x - Math.floor(x) < 0.5) 1.0f else 1.0f - flickerAmount
        }
        val i = Math.floor(x).toLong()
        val f = (x - i.toDouble()).toFloat()
        val salt = if (flickerRandom) seed else 0
        val n0 = hash01(salt, i.toInt())
        val n1 = hash01(salt, (i + 1L).toInt())
        val k = f * f * (3.0f - 2.0f * f)
        return 1.0f - flickerAmount * (n0 + (n1 - n0) * k)
    }

    private fun fillLut(lut: IntArray, color: ColorSetting) {
        for (i in 0 until LUT) {
            lut[i] = color.getColor(i.toFloat() / 63.0f, colorClock)
        }
    }

    private fun glowColor(average: Int, strength: Float, tint: Int, life: Float): Int {
        var b: Int
        var g: Int
        var r: Int
        var a = (tint ushr 24).toFloat() / 255.0f * glowIntensity * strength
        if (glowCustom) {
            val c = glowLut[lutIndex(life)]
            r = (c shr 16) and 0xFF
            g = (c shr 8) and 0xFF
            b = c and 0xFF
            a *= (c ushr 24).toFloat() * 0.003921569f
            val lum = Math.max(tint and 0xFF, Math.max((tint ushr 8) and 0xFF, (tint ushr 16) and 0xFF))
            r = mul255(r, lum)
            g = mul255(g, lum)
            b = mul255(b, lum)
        } else {
            r = mul255((average shr 16) and 0xFF, tint and 0xFF)
            g = mul255((average shr 8) and 0xFF, (tint ushr 8) and 0xFF)
            b = mul255(average and 0xFF, (tint ushr 16) and 0xFF)
        }
        if (a > 1.0f) {
            r = Math.min(255, (r.toFloat() * a).toInt())
            g = Math.min(255, (g.toFloat() * a).toInt())
            b = Math.min(255, (b.toFloat() * a).toInt())
            a = 1.0f
        }
        return ((a * 255.0f + 0.5f).toInt() shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun store(texture: Int) {
        if (quadCount == quadTexture.size) {
            val n = quadCount * 2
            val q = IntArray(n * QUAD_INTS)
            System.arraycopy(quads, 0, q, 0, quadCount * QUAD_INTS)
            quads = q
            val tx = IntArray(n)
            System.arraycopy(quadTexture, 0, tx, 0, quadCount)
            quadTexture = tx
            quadBatch = IntArray(n)
            sorted = IntArray(n * QUAD_INTS)
        }
        var o = quadCount * QUAD_INTS
        val q = quads
        var i = 0
        while (i < 4) {
            q[o] = px[i].toRawBits()
            q[o + 1] = py[i].toRawBits()
            q[o + 2] = pz[i].toRawBits()
            q[o + 3] = pu[i].toRawBits()
            q[o + 4] = pv[i].toRawBits()
            q[o + 5] = pc[i]
            q[o + 6] = pl[i]
            ++i
            o += VERTEX_INTS
        }
        quadTexture[quadCount++] = texture
    }

    private fun addGlow(x: Float, y: Float, z: Float, half: Float, average: Int, strength: Float, tint: Int, life: Float) {
        if ((tint ushr 24) == 0 || half <= 0.0f) {
            return
        }
        if (glowCount == glowTint.size) {
            val n = glowCount * 2
            val d = FloatArray(n * GLOW_FLOATS)
            System.arraycopy(glowData, 0, d, 0, glowCount * GLOW_FLOATS)
            glowData = d
            val a = IntArray(n)
            System.arraycopy(glowAverage, 0, a, 0, glowCount)
            glowAverage = a
            val t = IntArray(n)
            System.arraycopy(glowTint, 0, t, 0, glowCount)
            glowTint = t
            val dist = FloatArray(n)
            System.arraycopy(glowDist, 0, dist, 0, glowCount)
            glowDist = dist
            glowSelect = FloatArray(n)
            glowVertices = IntArray(n * QUAD_INTS)
        }
        val o = glowCount * GLOW_FLOATS
        glowData[o] = x
        glowData[o + 1] = y
        glowData[o + 2] = z
        glowData[o + 3] = half
        glowData[o + 4] = strength
        glowData[o + 5] = life
        glowAverage[glowCount] = average
        glowTint[glowCount] = tint
        val dx = x - camX.toFloat()
        val dy = y - camY.toFloat()
        val dz = z - camZ.toFloat()
        glowDist[glowCount] = dx * dx + dy * dy + dz * dz
        ++glowCount
    }

    fun end() {
        endSeen = true
        lastParticles = frameParticles
        if (!frameActive || quadCount == 0 && glowCount == 0) {
            lastGlows = 0
            lastBatches = 0
            finishMeasure(0L)
            quadCount = 0
            glowCount = 0
            return
        }
        val t0 = if (measuring) System.nanoTime() else 0L
        if (profiling) {
            gpu.begin()
        }
        try {
            val tess = Tessellator.getInstance()
            val wr = tess.worldRenderer
            GlStateManager.enableBlend()
            GlStateManager.depthMask(false)
            GlStateManager.alphaFunc(516, 0.003921569f)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            lastGlows = if (glowCount > 0) drawGlows(tess, wr) else 0
            GlStateManager.blendFunc(770, 771)
            lastBatches = if (quadCount > 0) drawQuads(tess, wr) else 0
        } catch (e: LinkageError) {
            broken = true
            ParticlesModule.reportRenderError(e)
        } catch (e: RuntimeException) {
            broken = true
            ParticlesModule.reportRenderError(e)
        } finally {
            GlStateManager.depthMask(true)
            GlStateManager.blendFunc(770, 771)
            GlStateManager.disableBlend()
            GlStateManager.alphaFunc(516, 0.1f)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            quadCount = 0
            glowCount = 0
            if (profiling) {
                gpu.end()
            }
        }
        finishMeasure(if (measuring) System.nanoTime() - t0 else 0L)
    }

    fun getGpuMillis(): Float {
        return gpu.millis()
    }

    private fun finishMeasure(endNanos: Long) {
        lastFrameMillis = (System.nanoTime() - frameStart).toFloat() / 1000000.0f
        if (measuring) {
            lastMillis = (measuredNanos + endNanos).toFloat() / 1000000.0f
            measuredNanos = 0L
        }
        if (profiling) {
            for (i in 0 until profile.size) {
                val n = i
                profileTotal[n] = profileTotal[n] + profile[i]
                profile[i] = 0L
            }
            ++profileFrames
        }
    }

    private fun drawQuads(tess: Tessellator, wr: WorldRenderer): Int {
        val t0 = if (profiling) System.nanoTime() else 0L
        var batches = 0
        for (i in 0 until quadCount) {
            val texture = quadTexture[i]
            var b = 0
            while (b < batches && batchTexture[b] != texture) ++b
            if (b == batches) {
                if (batches == MAX_BATCHES) {
                    b = 0
                } else {
                    batchTexture[batches] = texture
                    batchCount[batches] = 0
                    ++batches
                }
            }
            val n = b
            batchCount[n] = batchCount[n] + 1
            quadBatch[i] = b
        }
        var cursor = 0
        for (b in 0 until batches) {
            batchCursor[b] = cursor
            cursor += batchCount[b]
        }
        for (i in 0 until quadCount) {
            val n = quadBatch[i]
            val n2 = batchCursor[n]
            batchCursor[n] = n2 + 1
            System.arraycopy(quads, i * QUAD_INTS, sorted, n2 * QUAD_INTS, QUAD_INTS)
        }
        val t1 = if (profiling) System.nanoTime() else 0L
        var first = 0
        for (b in 0 until batches) {
            GlStateManager.bindTexture(batchTexture[b])
            wr.begin(7, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP)
            val w0 = if (profiling) System.nanoTime() else 0L
            write(wr, sorted, first * QUAD_INTS, batchCount[b] * QUAD_INTS)
            val w1 = if (profiling) System.nanoTime() else 0L
            tess.draw()
            if (profiling) {
                profile[4] = profile[4] + (w1 - w0)
                profile[5] = profile[5] + (System.nanoTime() - w1)
            }
            first += batchCount[b]
        }
        if (profiling) {
            profile[3] = profile[3] + (t1 - t0)
        }
        return batches
    }

    private fun write(wr: WorldRenderer, src: IntArray, off: Int, len: Int) {
        if (fastWrite && wr.vertexFormat === DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP) {
            val buffer = wr.byteBuffer
            val acc = AccessorWorldRenderer.of(wr)
            val count = acc.fvVertexCount
            if ((count.toLong() * VERTEX_INTS + len.toLong()) * 4L <= buffer.capacity().toLong()) {
                val iv = view(buffer)
                iv.position(count * VERTEX_INTS)
                iv.put(src, off, len)
                acc.fvVertexCount = count + len / VERTEX_INTS
                return
            }
        }
        val bulk = wr.vertexFormat === DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP
        for (o in off until off + len step QUAD_INTS) {
            if (bulk) {
                System.arraycopy(src, o, scratch, 0, QUAD_INTS)
                wr.addVertexData(scratch)
                continue
            }
            var i = 0
            var v = o
            while (i < 4) {
                val c = src[v + 5]
                val l = src[v + 6]
                wr.pos(Float.fromBits(src[v]).toDouble(), Float.fromBits(src[v + 1]).toDouble(), Float.fromBits(src[v + 2]).toDouble())
                    .tex(Float.fromBits(src[v + 3]).toDouble(), Float.fromBits(src[v + 4]).toDouble())
                    .color(c and 0xFF, (c ushr 8) and 0xFF, (c ushr 16) and 0xFF, c ushr 24)
                    .lightmap((l ushr 16) and 0xFFFF, l and 0xFFFF)
                    .endVertex()
                ++i
                v += VERTEX_INTS
            }
        }
    }

    private fun drawGlows(tess: Tessellator, wr: WorldRenderer): Int {
        val t0 = if (profiling) System.nanoTime() else 0L
        var limit = Float.MAX_VALUE
        var allowed = glowCount
        if (glowCount > maxGlow) {
            System.arraycopy(glowDist, 0, glowSelect, 0, glowCount)
            limit = select(glowSelect, glowCount, maxGlow - 1)
            allowed = maxGlow
        }
        var drawn = 0
        val out = glowVertices
        for (i in 0 until glowCount) {
            if (drawn >= allowed) break
            if (glowDist[i] > limit) continue
            val o = i * GLOW_FLOATS
            val x = glowData[o]
            val y = glowData[o + 1]
            val z = glowData[o + 2]
            val h = glowData[o + 3]
            val argb = glowColor(glowAverage[i], glowData[o + 4], glowTint[i], glowData[o + 5])
            if ((argb ushr 24) == 0) continue
            val c = ((argb shr 16) and 0xFF) or (argb and 0xFF00) or ((argb and 0xFF) shl 16) or (argb and -0x1000000)
            val v = drawn * QUAD_INTS
            glowVertex(out, v, x - rX * h - uX * h, y - uY * h, z - rZ * h - uZ * h, 1.0f, 1.0f, c)
            glowVertex(out, v + 7, x - rX * h + uX * h, y + uY * h, z - rZ * h + uZ * h, 1.0f, 0.0f, c)
            glowVertex(out, v + 14, x + rX * h + uX * h, y + uY * h, z + rZ * h + uZ * h, 0.0f, 0.0f, c)
            glowVertex(out, v + 21, x + rX * h - uX * h, y - uY * h, z + rZ * h - uZ * h, 0.0f, 1.0f, c)
            ++drawn
        }
        if (drawn == 0) {
            return 0
        }
        val t1 = if (profiling) System.nanoTime() else 0L
        Textures.ensureLoaded()
        GlStateManager.bindTexture(Textures.GLOW)
        GlStateManager.blendFunc(770, 1)
        wr.begin(7, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP)
        write(wr, out, 0, drawn * QUAD_INTS)
        tess.draw()
        GlStateManager.blendFunc(770, 771)
        if (profiling) {
            val t2 = System.nanoTime()
            profile[1] = profile[1] + (t1 - t0)
            profile[2] = profile[2] + (t2 - t1)
        }
        return drawn
    }

    internal class ImageSet(
        @JvmField val textures: IntArray,
        @JvmField val averages: IntArray,
        @JvmField val scale: Float,
    ) {
        @JvmField val glowStrength = FloatArray(averages.size) { ParticleRenderer.glowStrength(averages[it]) }

        companion object {
            @JvmField val EMPTY = ImageSet(IntArray(0), IntArray(0), 1.0f)
        }
    }

    companion object {
        const val SOURCE_VANILLA = 0
        const val SOURCE_NATIVE = 1
        const val SOURCE_CUSTOM = 2
        private const val VERTEX_INTS = 7
        private const val QUAD_INTS = 28
        private const val INITIAL_QUADS = 512
        private const val MAX_BATCHES = 64
        private const val LIGHT_FULL = 0xF000F0
        private const val TWO_PI = 6.2831855f
        private const val GLOW_FLOATS = 6
        private const val LUT = 64
        private const val TRIG = 1024
        private val SIN = FloatArray(TRIG + 1) { Math.sin(it.toDouble() * Math.PI * 2.0 / TRIG.toDouble()).toFloat() }

        @JvmStatic
        fun glowStrength(average: Int): Float {
            return Math.max(0.3f, Math.sqrt(((average ushr 24).toFloat() / 255.0f).toDouble()).toFloat())
        }

        private fun lutIndex(position: Float): Int {
            val i = (position * 63.0f + 0.5f).toInt()
            return i.coerceIn(0, LUT - 1)
        }

        private fun mul255(x: Int, y: Int): Int {
            val t = x * y + 128
            return (t + (t shr 8)) shr 8
        }

        private fun shade(c: Int, source: Int, custom: Int, bright: Float, alpha: Float): Int {
            var r = c and 0xFF
            var g = (c ushr 8) and 0xFF
            var b = (c ushr 16) and 0xFF
            var a = c ushr 24
            if (source == SOURCE_NATIVE) {
                b = 255
                g = 255
                r = 255
            } else if (source == SOURCE_CUSTOM) {
                r = (custom shr 16) and 0xFF
                g = (custom shr 8) and 0xFF
                b = custom and 0xFF
                a = mul255(a, custom ushr 24)
            }
            if (bright != 1.0f) {
                r = (r.toFloat() * bright).toInt()
                g = (g.toFloat() * bright).toInt()
                b = (b.toFloat() * bright).toInt()
            }
            if (alpha != 1.0f) {
                a = Math.min(255, (a.toFloat() * alpha + 0.5f).toInt())
            }
            return r or (g shl 8) or (b shl 16) or (a shl 24)
        }

        private fun glowVertex(out: IntArray, o: Int, x: Float, y: Float, z: Float, u: Float, v: Float, color: Int) {
            out[o] = x.toRawBits()
            out[o + 1] = y.toRawBits()
            out[o + 2] = z.toRawBits()
            out[o + 3] = u.toRawBits()
            out[o + 4] = v.toRawBits()
            out[o + 5] = color
            out[o + 6] = LIGHT_FULL
        }

        private fun select(a: FloatArray, n: Int, k: Int): Float {
            var lo = 0
            var hi = n - 1
            while (lo < hi) {
                val pivot = a[(lo + hi) ushr 1]
                var i = lo
                var j = hi
                while (i <= j) {
                    while (a[i] < pivot) {
                        ++i
                    }
                    while (a[j] > pivot) {
                        --j
                    }
                    if (i > j) continue
                    val t = a[i]
                    a[i] = a[j]
                    a[j] = t
                    ++i
                    --j
                }
                if (k <= j) {
                    hi = j
                    continue
                }
                if (k < i) break
                lo = i
            }
            return a[k]
        }

        @JvmStatic
        fun sin(radians: Float): Float {
            val x = radians * 162.97466f
            var i = x.toInt()
            if (x < i.toFloat()) {
                --i
            }
            val f = x - i.toFloat()
            i = i and (TRIG - 1)
            return SIN[i] + (SIN[i + 1] - SIN[i]) * f
        }

        @JvmStatic
        fun cos(radians: Float): Float {
            return sin(radians + 1.5707964f)
        }

        @JvmStatic
        fun rand(seed: Int, salt: Int): Float {
            var h = seed * -1640531527 + salt * -2048144789
            h = h xor (h ushr 16)
            h *= 2146121005
            h = h xor (h ushr 15)
            h *= -2073254261
            h = h xor (h ushr 16)
            return (h ushr 8).toFloat() * 5.9604645E-8f
        }

        private fun hash01(seed: Int, i: Int): Float {
            return rand(seed xor 0x5BD1E995, i)
        }
    }
}
