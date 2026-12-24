/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.image

import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import java.awt.image.BufferedImage
import java.awt.image.ColorModel
import java.awt.image.DataBufferInt
import java.awt.image.IndexColorModel
import java.awt.image.Raster
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.stream.MemoryCacheImageInputStream

object ImageLoader {
    const val MAX_BYTES = 0x1900000L
    const val HARD_MAX_SIDE = 16384
    private const val MAX_DECODE_PIXELS = 0x1000000L
    const val CANT_OPEN = "Can't find or open that file."
    const val PICKER_PATTERN = "*.png;*.jpg;*.jpeg;*.jfif;*.gif;*.bmp;*.webp;*.avif;*.heic"
    private val LOG: Logger = LogManager.getLogger("Julia")
    private val REPORTED = HashSet<String>()

    @JvmStatic
    fun isImageName(name: String): Boolean {
        val ext = extension(name) ?: return false
        if (".tga" == ext) {
            return true
        }
        for (f in Format.values()) {
            if (f == Format.HTML || f == Format.VIDEO || f == Format.TEXT || !f.matches(ext)) {
                continue
            }
            return true
        }
        return false
    }

    private fun extension(name: String): String? {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) {
            return null
        }
        return name.substring(dot).lowercase(Locale.ROOT).trim { it <= ' ' }
    }

    @JvmStatic
    @Throws(LoadException::class)
    fun load(file: File, maxSide: Int, shrink: Boolean): Image {
        val bytes = read(file)
        try {
            val image = decode(bytes, file.name, maxSide, shrink)
            LOG.debug("Image {}: {} {}x{}, loaded as {}x{}", file.absolutePath, image.format.shortName, image.fileWidth, image.fileHeight, image.width, image.height)
            return image
        } catch (e: LoadException) {
            val key = file.absolutePath + "|" + bytes.size + "|" + file.lastModified()
            val first = synchronized(REPORTED) { REPORTED.add(key) }
            if (first) {
                LOG.warn("Image {} not loaded: {} ({})", file.absolutePath, e.message, diagnose(bytes), e.cause)
            } else {
                LOG.debug("Image {} not loaded again: {}", file.absolutePath, e.message)
            }
            throw e
        }
    }

    @JvmStatic
    @Throws(LoadException::class)
    fun decodeBytes(bytes: ByteArray, name: String, maxSide: Int, shrink: Boolean): Image {
        if (bytes.size.toLong() > MAX_BYTES) {
            throw LoadException(tooBig(bytes.size.toLong()))
        }
        return decode(bytes, name, maxSide, shrink)
    }

    @JvmStatic
    @Throws(LoadException::class)
    fun readBytes(file: File): ByteArray = read(file)

    @JvmStatic
    @Throws(LoadException::class)
    fun dimensions(bytes: ByteArray, name: String): IntArray {
        val format = detect(bytes)
        if (!format.readable) {
            throw LoadException(unsupported(format, extension(name)))
        }
        var reader: ImageReader? = null
        val input = MemoryCacheImageInputStream(ByteArrayInputStream(bytes))
        try {
            val opened = readerFor(format)
            reader = opened
            opened.setInput(input, true, true)
            val w = opened.getWidth(0)
            val h = opened.getHeight(0)
            if (format == Format.JPEG && jpegOrientation(bytes) >= 5) {
                return intArrayOf(h, w)
            }
            return intArrayOf(w, h)
        } catch (e: IOException) {
            throw LoadException(damaged(format, extension(name)), e)
        } catch (e: RuntimeException) {
            throw LoadException(damaged(format, extension(name)), e)
        } finally {
            reader?.dispose()
            try {
                input.close()
            } catch (ignored: IOException) {
            }
        }
    }

    @Throws(LoadException::class)
    private fun read(file: File): ByteArray {
        val path = file.absolutePath
        if (!file.isFile) {
            LOG.warn("Image {} not loaded: it does not exist or is not a file (exists: {}, folder: {})", path, file.exists(), file.isDirectory)
            throw LoadException(CANT_OPEN)
        }
        val length = file.length()
        if (length > MAX_BYTES) {
            LOG.warn("Image {} not loaded: {} bytes", path, length)
            throw LoadException(tooBig(length))
        }
        val bytes = try {
            Files.readAllBytes(file.toPath())
        } catch (e: IOException) {
            throw unreadable(file, path, length, e)
        } catch (e: RuntimeException) {
            throw unreadable(file, path, length, e)
        }
        if (bytes.size.toLong() > MAX_BYTES) {
            throw LoadException(tooBig(bytes.size.toLong()))
        }
        return bytes
    }

    private fun unreadable(file: File, path: String, length: Long, failure: Exception): LoadException {
        val cloud = isCloudPlaceholder(file)
        LOG.warn("Image {} not loaded: could not read it ({} bytes on disk{})", path, length, if (cloud) ", a cloud file that is not on this PC" else "", failure)
        return LoadException(if (cloud) "Can't find or open that file. It's in OneDrive (or another cloud folder) but not on this PC: open it once, or choose \"Always keep on this device\", then try again." else CANT_OPEN, failure)
    }

    private fun isCloudPlaceholder(file: File): Boolean {
        try {
            val attributes = Files.getAttribute(file.toPath(), "dos:attributes")
            if (attributes is Int) {
                return (attributes and 0x441000) != 0
            }
        } catch (ignored: Exception) {
        } catch (ignored: LinkageError) {
        }
        return false
    }

    @Throws(LoadException::class)
    private fun decode(bytes: ByteArray, name: String, maxSide: Int, shrink: Boolean): Image {
        val format = detect(bytes)
        val ext = extension(name)
        if (!format.readable) {
            throw LoadException(unsupported(format, ext))
        }
        if (format == Format.JPEG) {
            val problem = jpegProblem(bytes)
            if (problem != null) {
                throw LoadException(problem)
            }
        }
        try {
            return decodeAs(bytes, format, maxSide, shrink)
        } catch (e: LoadException) {
            throw e
        } catch (first: IOException) {
            return decodeCleaned(bytes, format, ext, name, maxSide, shrink, first)
        } catch (first: RuntimeException) {
            return decodeCleaned(bytes, format, ext, name, maxSide, shrink, first)
        }
    }

    @Throws(LoadException::class)
    private fun decodeCleaned(bytes: ByteArray, format: Format, ext: String?, name: String, maxSide: Int, shrink: Boolean, first: Exception): Image {
        val cleaned = when (format) {
            Format.PNG -> stripPng(bytes)
            Format.JPEG -> stripJpeg(bytes)
            else -> null
        }
        if (cleaned != null) {
            try {
                val image = decodeAs(cleaned, format, maxSide, shrink)
                LOG.info("Image {}: read without its color profile and optional chunks (the first try said {})", name, first.toString())
                return image
            } catch (second: IOException) {
                first.addSuppressed(second)
            } catch (second: RuntimeException) {
                first.addSuppressed(second)
            }
        }
        throw LoadException(damaged(format, ext), first)
    }

    @Throws(IOException::class, LoadException::class)
    private fun decodeAs(bytes: ByteArray, format: Format, maxSide: Int, shrink: Boolean): Image {
        val reader = readerFor(format)
        val input = MemoryCacheImageInputStream(ByteArrayInputStream(bytes))
        try {
            reader.setInput(input, true, true)
            val w = reader.getWidth(0)
            val h = reader.getHeight(0)
            if (w <= 0 || h <= 0) {
                throw IOException("the header says " + w + "x" + h)
            }
            if (w > HARD_MAX_SIDE || h > HARD_MAX_SIDE) {
                throw LoadException(tooLarge(w, h, HARD_MAX_SIDE))
            }
            if (!(shrink || (w <= maxSide && h <= maxSide))) {
                throw LoadException(tooLarge(w, h, maxSide))
            }
            var f = 1
            if (shrink) {
                while (ceilDiv(w, f) > maxSide || ceilDiv(h, f) > maxSide || ceilDiv(w, f).toLong() * ceilDiv(h, f).toLong() > MAX_DECODE_PIXELS) {
                    ++f
                }
            }
            val param = reader.defaultReadParam
            if (f > 1) {
                param.setSourceSubsampling(f, f, 0, 0)
            }
            val image = reader.read(0, param)
            var argb = toArgb(image, if (format == Format.PNG) pngTransparentKey(bytes) else null)
            var iw = image.width
            var ih = image.height
            var fw = w
            var fh = h
            if (format == Format.JPEG) {
                val orientation = jpegOrientation(bytes)
                if (orientation > 1 && orientation <= 8) {
                    argb = orient(argb, iw, ih, orientation)
                    if (orientation >= 5) {
                        var t = iw
                        iw = ih
                        ih = t
                        t = fw
                        fw = fh
                        fh = t
                    }
                }
            }
            return Image(iw, ih, argb, format, fw, fh)
        } finally {
            reader.dispose()
            try {
                input.close()
            } catch (ignored: IOException) {
            }
        }
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b

    @Throws(IOException::class)
    private fun readerFor(format: Format): ImageReader {
        val name = if (format == Format.JPEG) "jpeg" else format.name.lowercase(Locale.ROOT)
        val readers = ImageIO.getImageReadersByFormatName(name)
        var other: ImageReader? = null
        while (readers.hasNext()) {
            val r = readers.next()
            if (r.javaClass.name.startsWith("com.sun.imageio.")) {
                other?.dispose()
                return r
            }
            if (other == null) {
                other = r
                continue
            }
            r.dispose()
        }
        if (other != null) {
            return other
        }
        throw IOException("Java has no $name reader")
    }

    private fun toArgb(image: BufferedImage, key: IntArray?): IntArray {
        val w = image.width
        val h = image.height
        val out = IntArray(w * h)
        val cm = image.colorModel
        val grey = cm.colorSpace.type == 6 && cm.numComponents <= 2 && cm !is IndexColorModel
        val raster = image.raster
        if (grey) {
            val bands = raster.numBands
            val greyBits = cm.getComponentSize(0)
            val alphaBits = if (bands > 1) cm.getComponentSize(1) else 8
            val alpha = bands > 1 && cm.hasAlpha()
            val sample = IntArray(bands)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    raster.getPixel(x, y, sample)
                    val g = to8(sample[0], greyBits)
                    val a = if (alpha) to8(sample[1], alphaBits) else if (key != null && key.size == 1 && sample[0] == key[0]) 0 else 255
                    out[y * w + x] = (a shl 24) or (g shl 16) or (g shl 8) or g
                }
            }
            return out
        }
        image.getRGB(0, 0, w, h, out, 0, w)
        if (key != null && key.size == 3 && !cm.hasAlpha() && raster.numBands >= 3) {
            val sample = IntArray(raster.numBands)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    raster.getPixel(x, y, sample)
                    if (sample[0] != key[0] || sample[1] != key[1] || sample[2] != key[2]) {
                        continue
                    }
                    val n = y * w + x
                    out[n] = out[n] and 0xFFFFFF
                }
            }
        }
        return out
    }

    private fun to8(value: Int, bits: Int): Int {
        if (bits == 8) {
            return value and 0xFF
        }
        val max = (1 shl bits) - 1
        return Math.round(value.toFloat() * 255.0f / max.toFloat())
    }

    private fun orient(src: IntArray, w: Int, h: Int, orientation: Int): IntArray {
        val nw = if (orientation >= 5) h else w
        val dst = IntArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var dx = x
                var dy = y
                when (orientation) {
                    2 -> {
                        dx = w - 1 - x
                        dy = y
                    }
                    3 -> {
                        dx = w - 1 - x
                        dy = h - 1 - y
                    }
                    4 -> {
                        dx = x
                        dy = h - 1 - y
                    }
                    5 -> {
                        dx = y
                        dy = x
                    }
                    6 -> {
                        dx = h - 1 - y
                        dy = x
                    }
                    7 -> {
                        dx = h - 1 - y
                        dy = w - 1 - x
                    }
                    8 -> {
                        dx = y
                        dy = w - 1 - x
                    }
                }
                dst[dy * nw + dx] = src[y * w + x]
            }
        }
        return dst
    }

    @JvmStatic
    fun detect(b: ByteArray): Format {
        val n = b.size
        if (n == 0) {
            return Format.EMPTY
        }
        if (starts(b, 0, 137, 80, 78, 71, 13, 10, 26, 10)) {
            return Format.PNG
        }
        if (starts(b, 0, 255, 216, 255)) {
            return Format.JPEG
        }
        if (ascii(b, 0, "GIF87a") || ascii(b, 0, "GIF89a")) {
            return Format.GIF
        }
        if (ascii(b, 0, "RIFF") && ascii(b, 8, "WEBP")) {
            return Format.WEBP
        }
        if (ascii(b, 4, "ftyp") && n >= 12) {
            return isoMedia(b)
        }
        if (ascii(b, 0, "BM") && n >= 26) {
            val header = le32(b, 14)
            if (header == 12 || header == 16 || header == 40 || header == 52 || header == 56 || header == 64 || header == 108 || header == 124) {
                return Format.BMP
            }
        }
        if (starts(b, 0, 73, 73, 42, 0) || starts(b, 0, 77, 77, 0, 42)) {
            return Format.TIFF
        }
        if (ascii(b, 0, "8BPS")) {
            return Format.PSD
        }
        if ((starts(b, 0, 0, 0, 1, 0) || starts(b, 0, 0, 0, 2, 0)) && n >= 6 && (b[4].toInt() != 0 || b[5].toInt() != 0)) {
            return Format.ICO
        }
        if (starts(b, 0, 255, 10) || starts(b, 0, 0, 0, 0, 12, 74, 88, 76, 32, 13, 10, 135, 10)) {
            return Format.JXL
        }
        if (ascii(b, 0, "qoif")) {
            return Format.QOI
        }
        return textLike(b)
    }

    private fun isoMedia(b: ByteArray): Format {
        val major = latin1(b, 8, 4)
        if (major == "avif" || major == "avis") {
            return Format.AVIF
        }
        val box = be32(b, 0)
        val end = Math.min(b.size, if (box > 16 && box < 4096) box else 64)
        var heif = major.startsWith("hei") || major.startsWith("hev") || major == "mif1" || major == "msf1"
        var p = 16
        while (p + 4 <= end) {
            val brand = latin1(b, p, 4)
            if (brand == "avif" || brand == "avis") {
                return Format.AVIF
            }
            if (brand.startsWith("hei") || brand.startsWith("hev") || brand == "mif1") {
                heif = true
            }
            p += 4
        }
        return if (heif) Format.HEIC else Format.VIDEO
    }

    private fun textLike(b: ByteArray): Format {
        val start = if (starts(b, 0, 239, 187, 191)) 3 else 0
        var len = Math.min(b.size - start, 1024)
        var cut = len
        while (cut > 0 && cut > len - 4 && (b[start + cut - 1].toInt() and 0xC0) == 128) {
            --cut
        }
        if (cut > 0 && (b[start + cut - 1].toInt() and 0xC0) == 192) {
            --cut
        }
        if (start + len < b.size) {
            len = cut
        }
        val text = try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b, start, len)).toString()
        } catch (e: CharacterCodingException) {
            return Format.UNKNOWN
        }
        for (c in text) {
            if (c >= ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\u000C') {
                continue
            }
            return Format.UNKNOWN
        }
        val head = text.trim { it <= ' ' }.lowercase(Locale.ROOT)
        if (head.startsWith("<!doctype html") || head.startsWith("<html") || head.contains("<html")) {
            return Format.HTML
        }
        if (head.startsWith("<svg") || (head.startsWith("<?xml") && head.contains("<svg"))) {
            return Format.SVG
        }
        return Format.TEXT
    }

    private fun jpegProblem(b: ByteArray): String? {
        var p = 2
        while (p + 4 <= b.size) {
            if ((b[p].toInt() and 0xFF) != 255) {
                return null
            }
            val m = b[p + 1].toInt() and 0xFF
            if (m == 255) {
                ++p
                continue
            }
            if (m == 1 || (m >= 208 && m <= 216)) {
                p += 2
                continue
            }
            if (m == 217 || m == 218) {
                return null
            }
            val len = be16(b, p + 2)
            if (len < 2) {
                return null
            }
            val sof = m >= 192 && m <= 207 && m != 196 && m != 200 && m != 204
            if (sof && p + 10 <= b.size) {
                val precision = b[p + 4].toInt() and 0xFF
                val components = b[p + 9].toInt() and 0xFF
                if (components == 4) {
                    return "This JPEG uses CMYK colors (made for printing), which the mod can't read. Save it as an RGB JPEG or as PNG and try again."
                }
                val rare = m == 195 || m == 199 || m >= 201 || precision != 8
                return if (rare) "This JPEG uses a rare kind of compression the mod can't read. Save it again as a normal JPEG or as PNG and try again." else null
            }
            p += 2 + len
        }
        return null
    }

    private fun jpegOrientation(b: ByteArray): Int {
        var p = 2
        while (p + 4 <= b.size) {
            if ((b[p].toInt() and 0xFF) != 255) {
                return 0
            }
            val m = b[p + 1].toInt() and 0xFF
            if (m == 255) {
                ++p
                continue
            }
            if (m == 217 || m == 218) {
                return 0
            }
            if (m == 1 || (m >= 208 && m <= 216)) {
                p += 2
                continue
            }
            val len = be16(b, p + 2)
            if (len < 2) {
                return 0
            }
            if (m == 225 && len >= 16 && ascii(b, p + 4, "Exif") && b[p + 8].toInt() == 0 && b[p + 9].toInt() == 0) {
                return exifOrientation(b, p + 10, Math.min(b.size, p + 2 + len))
            }
            p += 2 + len
        }
        return 0
    }

    private fun exifOrientation(b: ByteArray, tiff: Int, end: Int): Int {
        if (tiff + 8 > end) {
            return 0
        }
        val little = b[tiff].toInt() == 73 && b[tiff + 1].toInt() == 73
        if (!(little || (b[tiff].toInt() == 77 && b[tiff + 1].toInt() == 77))) {
            return 0
        }
        val ifd = tiff.toLong() + (if (little) (le32(b, tiff + 4).toLong() and 0xFFFFFFFFL) else (be32(b, tiff + 4).toLong() and 0xFFFFFFFFL))
        if (ifd + 2L > end.toLong()) {
            return 0
        }
        val count = if (little) le16(b, ifd.toInt()) else be16(b, ifd.toInt())
        for (i in 0 until count) {
            val e = ifd.toInt() + 2 + i * 12
            if (e + 12 > end) {
                return 0
            }
            val tag = if (little) le16(b, e) else be16(b, e)
            if (tag != 274) {
                continue
            }
            return if (little) le16(b, e + 8) else be16(b, e + 8)
        }
        return 0
    }

    private fun pngTransparentKey(b: ByteArray): IntArray? {
        if (b.size < 33) {
            return null
        }
        val colorType = b[25].toInt() and 0xFF
        if (colorType != 0 && colorType != 2) {
            return null
        }
        var p = 8
        while (p + 12 <= b.size) {
            val len = be32(b, p)
            if (len < 0 || p.toLong() + 12L + len.toLong() > b.size.toLong()) {
                return null
            }
            if (ascii(b, p + 4, "IDAT") || ascii(b, p + 4, "IEND")) {
                return null
            }
            if (ascii(b, p + 4, "tRNS")) {
                if (colorType == 0 && len >= 2) {
                    return intArrayOf(be16(b, p + 8))
                }
                if (colorType == 2 && len >= 6) {
                    return intArrayOf(be16(b, p + 8), be16(b, p + 10), be16(b, p + 12))
                }
                return null
            }
            p += 12 + len
        }
        return null
    }

    private fun stripPng(b: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream(b.size)
        out.write(b, 0, 8)
        var p = 8
        var ended = false
        var data = false
        while (p + 12 <= b.size) {
            val len = be32(b, p)
            if (len < 0 || p.toLong() + 12L + len.toLong() > b.size.toLong()) {
                break
            }
            val type = latin1(b, p + 4, 4)
            if (type == "IHDR" || type == "PLTE" || type == "tRNS" || type == "IDAT" || type == "IEND") {
                out.write(b, p, 12 + len)
                data = data or (type == "IDAT")
            }
            p += 12 + len
            if (type != "IEND") {
                continue
            }
            ended = true
            break
        }
        if (!data) {
            return null
        }
        if (!ended) {
            out.write(byteArrayOf(0, 0, 0, 0, 73, 69, 78, 68, -82, 66, 96, -126), 0, 12)
        }
        return out.toByteArray()
    }

    private fun stripJpeg(b: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream(b.size)
        out.write(b, 0, 2)
        var p = 2
        while (p + 4 <= b.size) {
            if ((b[p].toInt() and 0xFF) != 255) {
                return null
            }
            val m = b[p + 1].toInt() and 0xFF
            if (m == 218) {
                out.write(b, p, b.size - p)
                return out.toByteArray()
            }
            if (m == 255) {
                ++p
                continue
            }
            if (m == 1 || (m >= 208 && m <= 215)) {
                out.write(b, p, 2)
                p += 2
                continue
            }
            val len = be16(b, p + 2)
            if (len < 2 || p + 2 + len > b.size) {
                return null
            }
            val optional = m >= 225 && m <= 239 && m != 238
            if (!optional) {
                out.write(b, p, 2 + len)
            }
            p += 2 + len
        }
        return null
    }

    private fun unsupported(f: Format, ext: String?): String {
        val named = if (ext == null) " with no extension" else if (f.matches(ext)) "" else " with a $ext name"
        when (f) {
            Format.EMPTY -> return "This file is empty (0 bytes). Save the image again and try again."
            Format.HTML -> return "This file is a web page$named, not an image. Open the image by itself in your browser, save it, and try again."
            Format.TEXT -> return "This file is text$named, not an image."
            Format.VIDEO -> return "This file is a video$named, not an image."
            Format.SVG -> return "This file is an SVG drawing$named. Export it as PNG and try again."
            Format.UNKNOWN -> {
                if (".tga" == ext) {
                    return "TGA images can't be used. Save it as PNG and try again."
                }
                return if (ext == null) "This file isn't a PNG, JPG, GIF or BMP image (or it's damaged)." else "This file has a $ext name, but it isn't a PNG, JPG, GIF or BMP image (or it's damaged)."
            }
            else -> {
            }
        }
        return if (named.isEmpty()) f.shortName + " images can't be used. Save it as PNG and try again." else "This file is " + f.description + named + ". Save it as PNG and try again."
    }

    private fun damaged(f: Format, ext: String?): String {
        val named = if (ext != null && !f.matches(ext)) " (named $ext)" else ""
        return "This " + f.shortName + " image" + named + " is damaged or incomplete, so it can't be read. Open it in an image editor, save it again and try again."
    }

    private fun tooBig(bytes: Long): String {
        return String.format(Locale.ROOT, "This file is %.1f MB; images can be up to 25 MB. Save a smaller version and try again.", bytes.toDouble() / 1048576.0)
    }

    private fun tooLarge(w: Int, h: Int, max: Int): String {
        return "This image is " + w + "×" + h + " pixels; the most is " + max + " on each side. Scale it down and try again."
    }

    private fun diagnose(b: ByteArray): String {
        val sb = StringBuilder()
        sb.append(b.size).append(" bytes, starts")
        for (i in 0 until Math.min(16, b.size)) {
            sb.append(' ').append(String.format(Locale.ROOT, "%02X", b[i].toInt() and 0xFF))
        }
        return sb.toString()
    }

    private fun starts(b: ByteArray, at: Int, vararg values: Int): Boolean {
        if (at + values.size > b.size) {
            return false
        }
        for (i in values.indices) {
            if ((b[at + i].toInt() and 0xFF) != (values[i] and 0xFF)) {
                return false
            }
        }
        return true
    }

    private fun ascii(b: ByteArray, at: Int, s: String): Boolean {
        if (at < 0 || at + s.length > b.size) {
            return false
        }
        for (i in s.indices) {
            if ((b[at + i].toInt() and 0xFF) != s[i].code) {
                return false
            }
        }
        return true
    }

    private fun latin1(b: ByteArray, at: Int, n: Int): String {
        if (at + n > b.size) {
            return ""
        }
        return String(b, at, n, StandardCharsets.ISO_8859_1)
    }

    private fun be16(b: ByteArray, at: Int): Int = ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    private fun le16(b: ByteArray, at: Int): Int = ((b[at + 1].toInt() and 0xFF) shl 8) or (b[at].toInt() and 0xFF)

    private fun be32(b: ByteArray, at: Int): Int {
        return ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)
    }

    private fun le32(b: ByteArray, at: Int): Int {
        return ((b[at + 3].toInt() and 0xFF) shl 24) or ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 1].toInt() and 0xFF) shl 8) or (b[at].toInt() and 0xFF)
    }

    enum class Format(@JvmField val description: String, @JvmField val shortName: String, @JvmField val readable: Boolean, private vararg val extensions: String) {
        PNG("a PNG image", "PNG", true, ".png", ".apng"),
        JPEG("a JPEG image", "JPEG", true, ".jpg", ".jpeg", ".jpe", ".jfif", ".jif", ".pjpeg", ".pjp"),
        GIF("a GIF image", "GIF", true, ".gif"),
        BMP("a BMP image", "BMP", true, ".bmp", ".dib"),
        WEBP("a WebP image", "WebP", false, ".webp"),
        AVIF("an AVIF image", "AVIF", false, ".avif"),
        HEIC("a HEIC image", "HEIC", false, ".heic", ".heif", ".hif"),
        JXL("a JPEG XL image", "JPEG XL", false, ".jxl"),
        TIFF("a TIFF image", "TIFF", false, ".tif", ".tiff"),
        PSD("a Photoshop file", "Photoshop", false, ".psd"),
        ICO("an icon file (ICO)", "ICO", false, ".ico", ".cur"),
        QOI("a QOI image", "QOI", false, ".qoi"),
        SVG("an SVG drawing", "SVG", false, ".svg"),
        HTML("a web page", "HTML", false, ".html", ".htm"),
        VIDEO("a video", "video", false, ".mp4", ".mov", ".m4v", ".3gp"),
        TEXT("a text file", "text", false, ".txt"),
        EMPTY("an empty file", "empty", false),
        UNKNOWN("not an image", "unknown", false);

        fun matches(ext: String?): Boolean {
            for (e in extensions) {
                if (e == ext) {
                    return true
                }
            }
            return false
        }

        fun extension(): String = if (extensions.isNotEmpty()) extensions[0] else ""
    }

    class Image internal constructor(
        @JvmField val width: Int,
        @JvmField val height: Int,
        @JvmField val argb: IntArray,
        @JvmField val format: Format,
        @JvmField val fileWidth: Int,
        @JvmField val fileHeight: Int
    ) {
        fun toBufferedImage(): BufferedImage {
            val buffer = DataBufferInt(argb, argb.size)
            val raster = Raster.createPackedRaster(buffer, width, height, width, intArrayOf(0xFF0000, 0xFF00, 0xFF, -16777216), null)
            return BufferedImage(ColorModel.getRGBdefault(), raster, false, null)
        }
    }

    class LoadException : Exception {
        constructor(message: String?) : super(message)

        constructor(message: String?, cause: Throwable?) : super(message, cause)
    }
}
