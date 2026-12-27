/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.media

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

class Spectrum(private val sampleRate: Int) {
    private val ring = FloatArray(SIZE)
    private var at = 0
    private val window = FloatArray(SIZE) { (0.5 - 0.5 * cos(2.0 * PI * it / (SIZE - 1))).toFloat() }
    private val re = FloatArray(SIZE)
    private val im = FloatArray(SIZE)
    private val cosines = FloatArray(SIZE / 2) { cos(2.0 * PI * it / SIZE).toFloat() }
    private val sines = FloatArray(SIZE / 2) { sin(2.0 * PI * it / SIZE).toFloat() }
    private val edges = FloatArray(BANDS + 1) { (LOW * (HIGH / LOW).toDouble().pow(it / BANDS.toDouble())).toFloat() }
    private val loud = FloatArray(BANDS) { QUIET }
    private var loudest = QUIET
    private var bassLoudest = QUIET
    private var bassFloor = QUIET
    private var energy = 0.0f

    @JvmField var bass = 0.0f

    fun add(stereo: ShortArray, samples: Int) {
        var i = 0
        while (i + 1 < samples) {
            ring[at] = (stereo[i] + stereo[i + 1]) / 65536.0f
            at = (at + 1) % SIZE
            i += 2
        }
    }

    fun silence(frames: Int) {
        for (i in 0 until Math.min(frames, SIZE)) {
            ring[at] = 0.0f
            at = (at + 1) % SIZE
        }
    }

    fun isSilent(): Boolean = energy < 1.0e-9f

    fun analyse(seconds: Float, out: FloatArray) {
        energy = 0.0f
        for (i in 0 until SIZE) {
            val v = ring[(at + i) % SIZE]
            energy += v * v / SIZE
            re[i] = v * window[i]
            im[i] = 0.0f
        }
        if (isSilent()) {
            out.fill(0.0f)
            bass = 0.0f
            return
        }
        transform()
        var top = QUIET
        for (b in 0 until BANDS) {
            out[b] = decibels(edges[b], edges[b + 1]) + TILT * b / BANDS
            top = Math.max(top, out[b])
        }
        loudest = follow(loudest, top, seconds, FALL)
        for (b in 0 until BANDS) {
            loud[b] = follow(loud[b], out[b], seconds, FALL)
            val reference = loudest * 0.55f + Math.max(loud[b], loudest - RANGE * 0.8f) * 0.45f
            val level = ((out[b] - (reference - RANGE)) / RANGE).coerceIn(0.0f, 1.0f)
            out[b] = level.toDouble().pow(1.35).toFloat()
        }
        val low = decibels(LOW, 150.0f)
        bassLoudest = follow(bassLoudest, low, seconds, FALL)
        bassFloor = if (low < bassFloor || bassFloor <= QUIET) low else bassFloor + (low - bassFloor) * Math.min(1.0f, seconds * 0.8f)
        val floor = Math.min(bassFloor, bassLoudest - 7.0f)
        bass = ((low - floor) / (bassLoudest - floor)).coerceIn(0.0f, 1.0f)
    }

    private fun follow(old: Float, now: Float, seconds: Float, fall: Float): Float =
        Math.max(now, Math.max(FLOOR, old - fall * seconds))

    private fun decibels(from: Float, to: Float): Float {
        val step = sampleRate.toFloat() / SIZE
        val a = from / step
        val b = Math.max(a + 0.001f, to / step)
        var sum = 0.0
        var weight = 0.0
        var k = Math.floor(a.toDouble()).toInt()
        while (k < b && k < SIZE / 2) {
            val part = Math.min(b, k + 1.0f) - Math.max(a, k.toFloat())
            if (part > 0.0f) {
                val power = re[k].toDouble() * re[k] + im[k].toDouble() * im[k]
                sum += power * part
                weight += part.toDouble()
            }
            k++
        }
        val mean = if (weight <= 0.0) 0.0 else sum / weight
        return (10.0 * log10(mean / (SIZE * SIZE / 16.0) + 1.0e-12)).toFloat()
    }

    private fun transform() {
        var j = 0
        for (i in 1 until SIZE) {
            var bit = SIZE shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val r = re[i]
                re[i] = re[j]
                re[j] = r
            }
        }
        var length = 2
        while (length <= SIZE) {
            val half = length / 2
            val stride = SIZE / length
            var start = 0
            while (start < SIZE) {
                for (k in 0 until half) {
                    val c = cosines[k * stride]
                    val s = -sines[k * stride]
                    val p = start + k
                    val q = p + half
                    val r = re[q] * c - im[q] * s
                    val m = re[q] * s + im[q] * c
                    re[q] = re[p] - r
                    im[q] = im[p] - m
                    re[p] += r
                    im[p] += m
                }
                start += length
            }
            length = length shl 1
        }
    }

    companion object {
        const val BANDS = 24
        private const val SIZE = 2048
        private const val LOW = 45.0f
        private const val HIGH = 12000.0f
        private const val QUIET = -120.0f
        private const val FLOOR = -84.0f
        private const val RANGE = 30.0f
        private const val TILT = 22.0f
        private const val FALL = 2.5f

        @JvmStatic
        fun bar(levels: FloatArray, index: Int, count: Int): Float {
            val from = index * BANDS / count
            val to = Math.max(from + 1, (index + 1) * BANDS / count)
            var most = 0.0f
            var sum = 0.0f
            for (b in from until to) {
                most = Math.max(most, levels[b])
                sum += levels[b]
            }
            return most * 0.6f + sum / (to - from) * 0.4f
        }

        @JvmStatic
        fun imagined(out: FloatArray, seconds: Double): Float {
            val beat = seconds * 2.0
            val kick = Math.exp(-(beat - Math.floor(beat)) * 5.0)
            val off = beat * 2.0 + 0.5
            val hat = Math.exp(-(off - Math.floor(off)) * 6.0)
            for (b in 0 until BANDS) {
                val f = b.toDouble() / BANDS
                val tune = Math.abs(sin(seconds * 2.3 + f * 8.0) * sin(seconds * 3.7 + f * 5.3 + 1.3))
                val voice = sin(seconds * 1.1 + f * 3.0) * 0.5 + 0.5
                val shake = sin(seconds * (9.0 + b * 7 % 5) + b * 2.9) * 0.05
                val low = kick * Math.max(0.0, 1.0 - f * 2.8)
                val high = hat * Math.max(0.0, f * 2.4 - 1.3)
                out[b] = (0.10 + 0.52 * tune + 0.20 * voice + shake + 0.55 * low + 0.34 * high).toFloat().coerceIn(0.0f, 1.0f)
            }
            return kick.toFloat()
        }
    }
}
