/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.asset

object ShaderFiles {
    private const val MAX_DEPTH = 4

    @JvmStatic
    fun text(path: String?): String? = text(path, 0)

    @JvmStatic
    fun require(path: String?): String {
        return text(path) ?: throw IllegalStateException("shader file " + path + if (AssetSource.ready()) " is missing" else " isn't here yet (no asset pack)")
    }

    private fun text(path: String?, depth: Int): String? {
        val s = AssetSource.text("shaders/$path")
        if (s == null || depth >= MAX_DEPTH || !s.contains("#include")) {
            return s
        }
        val out = StringBuilder(s.length + 256)
        for (line in s.split("\n")) {
            val t = line.trim { it <= ' ' }
            if (t.startsWith("#include \"") && t.endsWith("\"")) {
                val piece = text(t.substring(10, t.length - 1), depth + 1) ?: return null
                out.append(piece)
                if (!piece.endsWith("\n")) {
                    out.append('\n')
                }
                continue
            }
            out.append(line).append('\n')
        }
        out.setLength(out.length - 1)
        return out.toString()
    }
}
