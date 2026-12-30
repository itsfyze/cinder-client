package dev.cinder.fabric

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.WRITE

internal object CinderConfigFiles {
    const val MAX_BYTES = 512_000

    fun parse(text: String): JsonObject = JsonReader(text.reader()).use { reader ->
        reader.strictness = Strictness.STRICT
        reader.nestingLimit = 32
        val objectValue = JsonParser.parseReader(reader)
        require(objectValue.isJsonObject && reader.peek() == com.google.gson.stream.JsonToken.END_DOCUMENT) {
            "Expected one Cinder settings object"
        }
        objectValue.asJsonObject
    }

    fun read(path: Path, limit: Int = MAX_BYTES): String {
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) throw IOException("File is missing or inaccessible")
        return Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
            val bytes = input.readNBytes(limit + 1)
            require(bytes.size <= limit) { "Config file exceeds the size limit" }
            UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        }
    }

    fun backup(path: Path): Path = path.resolveSibling("${path.fileName}.bak")

    /** Prefer an atomic replacement, falling back when the filesystem cannot provide one. */
    private fun move(source: Path, target: Path) {
        PortableFileMoves.moveReplacing(source, target)
    }

    fun write(path: Path, text: String, limit: Int = MAX_BYTES) {
        val bytes = text.toByteArray(UTF_8)
        require(bytes.size <= limit) { "Config file exceeds the size limit" }
        val directory = path.toAbsolutePath().parent
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".cinder-", ".tmp")
        try {
            FileChannel.open(temporary, WRITE).use { file ->
                val data = ByteBuffer.wrap(bytes)
                while (data.hasRemaining()) file.write(data)
                file.force(true)
            }
            move(temporary, path)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
