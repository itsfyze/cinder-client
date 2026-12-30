package dev.cinder.fabric

import com.google.gson.JsonObject
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Locale
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Offline, alphanumeric Cinder share codes. No account or server is involved. */
internal object CinderConfigCode {
    private const val PREFIX = "CND141"
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val MAX_CODE_CHARS = 150_000
    private const val MAX_COMPRESSED = 90_000
    private const val MAX_JSON = CinderConfigFiles.MAX_BYTES

    fun encode(name: String, snapshot: JsonObject): String {
        val payload = JsonObject().apply {
            addProperty("format", 1)
            addProperty("name", name)
            add("data", snapshot.deepCopy())
        }.toString().toByteArray(StandardCharsets.UTF_8)
        require(payload.size <= MAX_JSON) { "Config is too large to share" }
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(payload) }
        val compressed = output.toByteArray()
        require(compressed.size <= MAX_COMPRESSED) { "Config is too large to share" }
        val hash = MessageDigest.getInstance("SHA-256").digest(compressed).copyOf(8)
        return PREFIX + base32(compressed + hash)
    }

    fun decode(input: String): Pair<String, JsonObject> {
        require(input.length <= MAX_CODE_CHARS * 2) { "Share code is too large" }
        require(input.all { it.isWhitespace() || it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }) {
            "Share code must contain letters and numbers"
        }
        val code = input.filterNot(Char::isWhitespace).uppercase(Locale.ROOT)
        require(code.length <= MAX_CODE_CHARS) { "Share code is too large" }
        require(code.startsWith(PREFIX)) { "Expected a CND141 share code" }
        val raw = fromBase32(code.removePrefix(PREFIX))
        require(raw.size in 9..(MAX_COMPRESSED + 8)) { "Invalid share code length" }
        val compressed = raw.copyOfRange(0, raw.size - 8)
        val provided = raw.copyOfRange(raw.size - 8, raw.size)
        val expected = MessageDigest.getInstance("SHA-256").digest(compressed).copyOf(8)
        require(MessageDigest.isEqual(provided, expected)) { "Share code was damaged or changed" }
        val expanded = ByteArrayOutputStream()
        try {
            GZIPInputStream(ByteArrayInputStream(compressed)).use { zipped ->
                val chunk = ByteArray(4096)
                while (true) {
                    val count = zipped.read(chunk)
                    if (count < 0) break
                    require(expanded.size() + count <= MAX_JSON) { "Share code expands beyond the size limit" }
                    expanded.write(chunk, 0, count)
                }
            }
        } catch (failure: IOException) {
            throw IllegalArgumentException("Share code contains damaged compressed data", failure)
        }
        val envelope = try {
            val json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(expanded.toByteArray())).toString()
            CinderConfigFiles.parse(json)
        } catch (failure: Exception) {
            throw IllegalArgumentException("Share code contains invalid settings data", failure)
        }
        val format = envelope.get("format")
        require(format?.isJsonPrimitive == true && format.asJsonPrimitive.isNumber && format.asString == "1") {
            "Unsupported Cinder share code version"
        }
        val label = envelope.get("name")
        require(label.isString()) { "Share code is missing its name" }
        val name = label.asString
        val data = envelope.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
            ?: error("Share code is missing settings")
        return name to data.deepCopy()
    }

    private fun base32(input: ByteArray): String = buildString((input.size * 8 + 4) / 5) {
        var bits = 0
        var buffer = 0
        for (value in input) {
            buffer = (buffer shl 8) or (value.toInt() and 255)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                append(ALPHABET[(buffer ushr bits) and 31])
            }
        }
        if (bits != 0) append(ALPHABET[(buffer shl (5 - bits)) and 31])
    }

    private fun fromBase32(input: String): ByteArray {
        require(input.isNotEmpty() && input.length <= MAX_CODE_CHARS) { "Invalid share code length" }
        require(input.length % 8 in setOf(0, 2, 4, 5, 7)) { "Share code was truncated" }
        val result = ByteArrayOutputStream(input.length * 5 / 8)
        var buffer = 0
        var bits = 0
        for (char in input) {
            val digit = ALPHABET.indexOf(char)
            require(digit >= 0) { "Share code must contain letters and numbers only" }
            buffer = (buffer shl 5) or digit
            bits += 5
            if (bits >= 8) {
                bits -= 8
                result.write((buffer ushr bits) and 255)
            }
        }
        require(bits == 0 || buffer and ((1 shl bits) - 1) == 0) { "Invalid share code padding" }
        return result.toByteArray()
    }
}
