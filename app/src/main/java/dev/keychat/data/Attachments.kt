package dev.keychat.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.serialization.Serializable

/** data: звичайний текст або base64 для зображень і PDF. */
@Serializable
data class Attachment(val name: String, val mime: String, val data: String, val isText: Boolean)

private const val MAX_BINARY = 8 * 1024 * 1024
private const val MAX_TEXT = 400_000

private fun InputStream.readLimited(limit: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > limit) return null
        out.write(buffer, 0, n)
    }
}

private fun ByteArray.asText(): String? =
    if (contains(0.toByte())) null
    else runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(this)).toString() }.getOrNull()

private fun unzip(input: InputStream): String {
    val text = StringBuilder()
    val skipped = mutableListOf<String>()
    ZipInputStream(input).use { zip ->
        var count = 0
        while (count++ < 2000) {
            val entry = zip.nextEntry ?: break
            if (entry.isDirectory) continue
            val content = zip.readLimited(MAX_TEXT)?.asText()
            if (content == null || text.length + content.length > MAX_TEXT) skipped += entry.name
            else text.append("=== ").append(entry.name).append(" ===\n").append(content).append('\n')
        }
    }
    if (skipped.isNotEmpty()) text.append("Пропущено (бінарні або завеликі): ").append(skipped.joinToString().take(4000))
    return text.toString()
}

fun readAttachment(context: Context, uri: Uri): Attachment {
    val resolver = context.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "file"
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    val stream = requireNotNull(resolver.openInputStream(uri)) { tr("Не вдалося відкрити") + " $name" }
    return stream.use { input ->
        if (name.endsWith(".zip", ignoreCase = true)) {
            Attachment(name, "text/plain", unzip(input), true)
        } else {
            val bytes = requireNotNull(input.readLimited(MAX_BINARY)) { "$name: " + tr("понад 8 МБ") }
            if (mime.startsWith("image/") && mime != "image/svg+xml" || mime == "application/pdf") {
                Attachment(name, mime, Base64.encodeToString(bytes, Base64.NO_WRAP), false)
            } else {
                val text = requireNotNull(bytes.asText()) { "$name: " + tr("цей формат не підтримується") }
                require(text.length <= MAX_TEXT) { "$name: " + tr("забагато тексту") }
                Attachment(name, "text/plain", text, true)
            }
        }
    }
}
