/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.module.watermark

import xyz.zywl.visuals.asset.ExtensionResources
import java.awt.geom.Path2D
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.regex.Matcher
import java.util.regex.Pattern

class SvgPath private constructor(@JvmField val path: Path2D.Double, @JvmField val viewBox: DoubleArray) {
    companion object {
        private val VIEW_BOX = Pattern.compile("viewBox\\s*=\\s*\"([^\"]+)\"")
        private val D = Pattern.compile("\\sd\\s*=\\s*\"([^\"]+)\"")
        private val NUMBER = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?")

        @JvmStatic
        @Throws(IOException::class)
        fun resource(name: String): SvgPath {
            val input = ExtensionResources.open(name) ?: throw IOException("missing $name")
            try {
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count <= 0) break
                    out.write(buffer, 0, count)
                }
                return of(String(out.toByteArray(), StandardCharsets.UTF_8))
            } finally {
                input.close()
            }
        }

        @JvmStatic
        @Throws(IOException::class)
        fun of(svg: String): SvgPath {
            val data = D.matcher(svg)
            if (!data.find()) throw IOException("no path")
            val declaredBox = VIEW_BOX.matcher(svg)
            val box = if (declaredBox.find()) numbers(declaredBox.group(1)).takeIf { it.size == 4 } else null
            val path = parse(data.group(1))
            if (box != null) return SvgPath(path, box)
            val bounds = path.bounds2D
            return SvgPath(path, doubleArrayOf(bounds.x, bounds.y, bounds.width, bounds.height))
        }

        private fun numbers(s: String): DoubleArray {
            val matcher = NUMBER.matcher(s)
            var out = DoubleArray(16)
            var count = 0
            while (matcher.find()) {
                if (count == out.size) out = out.copyOf(count * 2)
                out[count++] = java.lang.Double.parseDouble(matcher.group())
            }
            return out.copyOf(count)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun parse(data: String): Path2D.Double {
            val path = Path2D.Double(Path2D.WIND_NON_ZERO)
            var i = 0
            var command = '\u0000'
            var x = 0.0
            var y = 0.0
            var startX = 0.0
            var startY = 0.0
            var lastCx = 0.0
            var lastCy = 0.0
            var lastCommand = '\u0000'
            val matcher = NUMBER.matcher(data)
            val at = IntArray(1)
            while (i < data.length) {
                val c = data[i]
                if (separator(c)) {
                    i++
                    continue
                }
                if (Character.isLetter(c) && c != 'e' && c != 'E') {
                    command = c
                    i++
                    if (command == 'Z' || command == 'z') {
                        path.closePath()
                        x = startX
                        y = startY
                        lastCommand = command
                        continue
                    }
                } else if (command == '\u0000') {
                    throw IOException("path data starts without a command")
                }
                val relative = Character.isLowerCase(command)
                val ox = if (relative) x else 0.0
                val oy = if (relative) y else 0.0
                when (Character.toUpperCase(command)) {
                    'M' -> {
                        val a = read(matcher, data, i, at, 2)
                        x = ox + a[0]
                        y = oy + a[1]
                        path.moveTo(x, y)
                        startX = x
                        startY = y
                        command = if (relative) 'l' else 'L'
                    }
                    'L' -> {
                        val a = read(matcher, data, i, at, 2)
                        x = ox + a[0]
                        y = oy + a[1]
                        path.lineTo(x, y)
                    }
                    'H' -> {
                        val a = read(matcher, data, i, at, 1)
                        x = ox + a[0]
                        path.lineTo(x, y)
                    }
                    'V' -> {
                        val a = read(matcher, data, i, at, 1)
                        y = oy + a[0]
                        path.lineTo(x, y)
                    }
                    'C' -> {
                        val a = read(matcher, data, i, at, 6)
                        path.curveTo(ox + a[0], oy + a[1], ox + a[2], oy + a[3], ox + a[4], oy + a[5])
                        lastCx = ox + a[2]
                        lastCy = oy + a[3]
                        x = ox + a[4]
                        y = oy + a[5]
                    }
                    'S' -> {
                        val a = read(matcher, data, i, at, 4)
                        val smooth = lastCommand in "CcSs"
                        val c1x = if (smooth) 2.0 * x - lastCx else x
                        val c1y = if (smooth) 2.0 * y - lastCy else y
                        path.curveTo(c1x, c1y, ox + a[0], oy + a[1], ox + a[2], oy + a[3])
                        lastCx = ox + a[0]
                        lastCy = oy + a[1]
                        x = ox + a[2]
                        y = oy + a[3]
                    }
                    'Q' -> {
                        val a = read(matcher, data, i, at, 4)
                        path.quadTo(ox + a[0], oy + a[1], ox + a[2], oy + a[3])
                        lastCx = ox + a[0]
                        lastCy = oy + a[1]
                        x = ox + a[2]
                        y = oy + a[3]
                    }
                    'T' -> {
                        val a = read(matcher, data, i, at, 2)
                        val smooth = lastCommand in "QqTt"
                        val cx = if (smooth) 2.0 * x - lastCx else x
                        val cy = if (smooth) 2.0 * y - lastCy else y
                        path.quadTo(cx, cy, ox + a[0], oy + a[1])
                        lastCx = cx
                        lastCy = cy
                        x = ox + a[0]
                        y = oy + a[1]
                    }
                    else -> throw IOException("unsupported path command $command")
                }
                i = at[0]
                lastCommand = command
            }
            return path
        }

        private fun separator(c: Char): Boolean = Character.isWhitespace(c) || c == ','

        @Throws(IOException::class)
        private fun read(matcher: Matcher, data: String, from: Int, endAt: IntArray, count: Int): DoubleArray {
            val out = DoubleArray(count)
            var at = from
            for (k in 0 until count) {
                while (at < data.length && separator(data[at])) at++
                if (!matcher.find(at) || matcher.start() != at) throw IOException("expected a number at $at")
                out[k] = java.lang.Double.parseDouble(matcher.group())
                at = matcher.end()
            }
            endAt[0] = at
            return out
        }
    }
}
