package dev.keychat.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Кожен чат лежить в окремому JSON-файлі, запис іде через тимчасовий файл
class ChatStore(context: Context, private val json: Json) {
    private val dir = File(context.filesDir, "chats").apply { mkdirs() }

    fun loadAll(): List<Chat> =
        dir.listFiles { file -> file.extension == "json" }.orEmpty()
            .mapNotNull { file -> runCatching { json.decodeFromString(Chat.serializer(), file.readText()) }.getOrNull() }
            .sortedByDescending { it.updatedAt }

    fun save(chat: Chat) {
        val tmp = File(dir, "${chat.id}.tmp")
        tmp.writeText(json.encodeToString(Chat.serializer(), chat))
        Files.move(
            tmp.toPath(),
            File(dir, "${chat.id}.json").toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
    }
}
