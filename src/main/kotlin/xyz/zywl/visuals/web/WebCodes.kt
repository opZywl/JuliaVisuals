/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.web

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

object WebCodes {
    const val PREFIX = "FVP2-"
    private const val MAX_JSON = 0x400000
    private const val CHUNK = 8192

    @JvmStatic
    fun encode(values: JsonObject): String {
        val json = JsJson.stringify(values).toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION)
        try {
            deflater.setInput(json)
            deflater.finish()
            val out = ByteArrayOutputStream(json.size / 3 + 64)
            val buf = ByteArray(CHUNK)
            while (!deflater.finished()) {
                out.write(buf, 0, deflater.deflate(buf))
            }
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
        } finally {
            deflater.end()
        }
    }

    @JvmStatic
    fun isCode(code: String?): Boolean = code != null && code.trim { it <= ' ' }.startsWith(PREFIX)

    @JvmStatic
    fun decode(code: String?): JsonObject? {
        if (code == null || !isCode(code)) {
            return null
        }
        val inflater = Inflater()
        try {
            inflater.setInput(Base64.getUrlDecoder().decode(code.trim { it <= ' ' }.substring(PREFIX.length)))
            val out = ByteArrayOutputStream()
            val buf = ByteArray(CHUNK)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    return null
                }
                out.write(buf, 0, n)
                if (out.size() > MAX_JSON) {
                    return null
                }
            }
            val json = JsonParser().parse(String(out.toByteArray(), StandardCharsets.UTF_8))
            return if (json.isJsonObject) json.asJsonObject else null
        } catch (e: JsonParseException) {
            return null
        } catch (e: IllegalArgumentException) {
            return null
        } catch (e: IllegalStateException) {
            return null
        } catch (e: DataFormatException) {
            return null
        } finally {
            inflater.end()
        }
    }
}
